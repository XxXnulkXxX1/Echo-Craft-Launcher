package com.echocraft.launcher.domain.skin

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/** 皮肤来源。正版账户走官方皮肤 URL，其他情况用本地导入或内置。 */
enum class SkinSource { DEFAULT, ACCOUNT, LOCAL }

/**
 * 当前皮肤选择。true 表示纤细（Alex）手臂模型。
 */
data class SkinState(
    val source: SkinSource = SkinSource.DEFAULT,
    val path: String? = null,
    val url: String? = null,
    val slim: Boolean = false,
    val label: String = "内置皮肤",
) {
    val hasCustom: Boolean get() = source != SkinSource.DEFAULT
}

/**
 * 皮肤仓库：负责选择、导入、缓存与解码。
 *
 * 皮肤贴图按 Minecraft 标准 64×64 展开图存放，`filesDir/skins/` 下保留导入的 PNG；
 * 正版皮肤从 Mojang 的 textures 域名拉取后同样缓存到本地，避免每次进来都重新下载。
 */
class SkinRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("echo_skin", Context.MODE_PRIVATE)
    private val skinDir: File = File(context.filesDir, "skins").apply { mkdirs() }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<SkinState> = _state.asStateFlow()

    private fun load(): SkinState = SkinState(
        source = runCatching { SkinSource.valueOf(prefs.getString("source", "DEFAULT")!!) }
            .getOrDefault(SkinSource.DEFAULT),
        path = prefs.getString("path", null),
        url = prefs.getString("url", null),
        slim = prefs.getBoolean("slim", false),
        label = prefs.getString("label", "内置皮肤") ?: "内置皮肤",
    )

    private fun persist(state: SkinState) {
        prefs.edit()
            .putString("source", state.source.name)
            .putString("path", state.path)
            .putString("url", state.url)
            .putBoolean("slim", state.slim)
            .putString("label", state.label)
            .apply()
        _state.value = state
    }

    fun useDefault() = persist(SkinState())

    fun useAccountSkin(url: String?, slim: Boolean, owner: String) {
        if (url.isNullOrBlank()) return
        persist(
            SkinState(
                source = SkinSource.ACCOUNT,
                url = url,
                slim = slim,
                label = "$owner 的正版皮肤",
            ),
        )
    }

    fun toggleSlim(slim: Boolean) = persist(_state.value.copy(slim = slim))

    /** 从系统文件选择器导入一张皮肤展开图（只接受 64×64）。 */
    suspend fun importFrom(uri: Uri, resolver: ContentResolver): Result<SkinState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: error("读不到这张图片")
                if (bitmap.width != 64 || bitmap.height != 64) {
                    error("需要 64×64 的皮肤展开图，当前是 ${bitmap.width}×${bitmap.height}")
                }
                val target = File(skinDir, "skin_${System.currentTimeMillis()}.png")
                target.outputStream().use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) error("保存皮肤失败")
                }
                val slim = detectSlim(bitmap)
                val state = SkinState(
                    source = SkinSource.LOCAL,
                    path = target.absolutePath,
                    slim = slim,
                    label = "本地皮肤 · ${if (slim) "纤细" else "经典"}",
                )
                persist(state)
                EchoLog.i("Skin", "已导入皮肤 ${target.name} (slim=$slim)")
                state
            }
        }

    /**
     * 纤细模型判断：经典皮肤的手臂贴图占满 4 像素宽，纤细模型则为 3 像素，
     * 于是 (54,20) 这一列在纤细皮肤里是透明的。
     */
    private fun detectSlim(bitmap: Bitmap): Boolean {
        if (bitmap.width != 64 || bitmap.height != 64) return false
        return Color.alpha(bitmap.getPixel(54, 20)) == 0
    }

    /** 解码当前皮肤；网络皮肤会先落到缓存再读。 */
    suspend fun loadBitmap(state: SkinState = _state.value): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            when (state.source) {
                SkinSource.DEFAULT -> defaultSkin().asImageBitmap()
                SkinSource.LOCAL -> state.path?.let { path ->
                    BitmapFactory.decodeFile(path)?.asImageBitmap()
                }
                SkinSource.ACCOUNT -> state.url?.let { url -> remoteSkin(url).asImageBitmap() }
            }
        }.onFailure { EchoLog.w("Skin", "皮肤解码失败: ${it.message}") }.getOrNull()
    }

    private fun remoteSkin(url: String): Bitmap {
        val cache = File(skinDir, "remote_${url.md5()}.png")
        if (cache.isFile && cache.length() > 0) {
            BitmapFactory.decodeFile(cache.absolutePath)?.let { return it }
        }
        val request = Request.Builder().url(url).header("User-Agent", Http.USER_AGENT).build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("皮肤下载失败 HTTP ${response.code}")
            val bytes = response.body?.bytes() ?: error("皮肤响应为空")
            cache.writeBytes(bytes)
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("皮肤图片无法解析")
        }
    }

    private fun String.md5(): String =
        MessageDigest.getInstance("MD5").digest(toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        /** 内置皮肤：按 64×64 布局直接画一张 Steve 风格的贴图，避免额外资源文件。 */
        fun defaultSkin(): Bitmap {
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint().apply { isAntiAlias = false }

            fun fill(x: Int, y: Int, w: Int, h: Int, color: Int) {
                paint.color = color
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
            }

            val hair = Color.rgb(0x33, 0x22, 0x18)
            val skin = Color.rgb(0xC8, 0x8E, 0x6A)
            val shirt = Color.rgb(0x1F, 0x9E, 0xA8)
            val shirtDark = Color.rgb(0x17, 0x7C, 0x86)
            val pants = Color.rgb(0x3A, 0x49, 0x8F)
            val shoe = Color.rgb(0x4A, 0x4A, 0x4A)

            // 头部：先铺皮肤色，再盖头发（顶 12 行 + 两侧）
            fill(0, 0, 64, 16, hair)
            fill(8, 8, 8, 8, skin)      // 正面
            fill(0, 8, 8, 8, skin)      // 右
            fill(16, 8, 8, 8, skin)     // 左
            fill(24, 8, 8, 8, hair)     // 后脑
            fill(8, 6, 8, 2, hair)      // 刘海
            fill(10, 12, 1, 1, Color.rgb(0x2B, 0x2B, 0x2B))  // 眼
            fill(13, 12, 1, 1, Color.rgb(0x2B, 0x2B, 0x2B))
            fill(11, 15, 2, 1, Color.rgb(0x8A, 0x5A, 0x40)) // 嘴

            // 身体
            fill(16, 16, 24, 16, shirt)
            fill(20, 20, 8, 12, shirt)
            fill(16, 20, 4, 12, shirtDark)
            fill(28, 20, 4, 12, shirt)
            fill(32, 20, 8, 12, shirtDark)

            // 手臂（经典 4 像素宽）
            fill(40, 16, 16, 16, shirt)
            fill(44, 20, 4, 12, shirt)
            fill(48, 20, 4, 8, shirt)
            fill(48, 28, 4, 4, skin)
            fill(52, 20, 4, 12, shirtDark)

            // 腿
            fill(0, 16, 16, 16, pants)
            fill(4, 20, 4, 12, pants)
            fill(0, 20, 4, 8, pants)
            fill(0, 28, 4, 4, shoe)
            fill(8, 20, 4, 12, pants)
            fill(12, 20, 4, 12, pants)

            // 第二层（帽子/外套）留空，渲染时忽略
            return bmp
        }
    }
}
