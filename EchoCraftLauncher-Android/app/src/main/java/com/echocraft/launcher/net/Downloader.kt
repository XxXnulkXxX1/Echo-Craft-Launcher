package com.echocraft.launcher.net

import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.core.copyInto
import com.echocraft.launcher.core.ensureParent
import com.echocraft.launcher.core.sha1Of
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * 带校验的断点式下载器。
 *
 * 流程：已存在且哈希一致的直接跳过 -> 下载到 .part -> 校验 SHA-1 -> 原子改名。
 * 任何一步失败都只留下 .part 文件，不会让半截文件冒充完整文件。
 */
class Downloader(private val source: DownloadSource) {

    suspend fun fetch(
        url: String,
        dest: File,
        sha1: String? = null,
        expectedSize: Long = 0L,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ) {
        if (dest.exists() && sha1 != null && runCatching { sha1Of(dest).equals(sha1, true) }.getOrDefault(false)) {
            onProgress(dest.length(), dest.length())
            return
        }
        withContext(Dispatchers.IO) {
            dest.ensureParent()
            val temp = File(dest.parentFile, dest.name + ".part")
            val request = Request.Builder()
                .url(source.map(url))
                .header("User-Agent", Http.USER_AGENT)
                .build()
            try {
                Http.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code} @ ${source.map(url)}")
                    val body = response.body ?: throw IOException("空响应: $url")
                    val total = if (body.contentLength() > 0) body.contentLength() else expectedSize
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                        }
                    }
                }
                if (sha1 != null) {
                    val actual = sha1Of(temp)
                    if (!actual.equals(sha1, true)) {
                        temp.delete()
                        throw IOException("文件校验失败（期望 $sha1，实际 $actual）: ${dest.name}")
                    }
                }
                if (dest.exists()) dest.delete()
                if (!temp.renameTo(dest)) {
                    temp.copyInto(dest)
                    temp.delete()
                }
            } catch (t: Throwable) {
                EchoLog.w("Downloader", "下载失败 ${dest.name}: ${t.message}")
                throw t
            }
        }
    }

    suspend fun fetchText(url: String): String = Http.getText(source.map(url))
}
