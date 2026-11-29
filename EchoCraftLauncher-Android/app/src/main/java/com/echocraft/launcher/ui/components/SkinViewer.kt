package com.echocraft.launcher.ui.components

import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.echocraft.launcher.ui.theme.EchoPrimary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 皮肤 3D 预览：正交投影 + 画家算法，把 64×64 展开图按六个面贴到 6 个方块上。
 *
 * 没有引入 OpenGL：每个面在正交投影下都是平行四边形，正好可以用仿射矩阵 +
 * BitmapShader 贴图，既轻量又能在 Compose 里直接拖拽旋转。
 */
@Composable
fun SkinViewer(
    bitmap: ImageBitmap?,
    slim: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    initialYaw: Float = -28f,
    initialPitch: Float = -8f,
) {
    var yaw by remember { mutableFloatStateOf(initialYaw) }
    var pitch by remember { mutableFloatStateOf(initialPitch) }

    Box(modifier, contentAlignment = Alignment.Center) {
        if (bitmap == null) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = EchoPrimary)
            return@Box
        }
        val androidBitmap = remember(bitmap) { bitmap.asAndroidBitmap() }

        Canvas(
            Modifier.fillMaxSize().let { base ->
                if (!interactive) base else base.pointerInput(Unit) {
                    detectDragGestures { _, drag ->
                        yaw += drag.x * 0.45f
                        pitch = (pitch + drag.y * 0.35f).coerceIn(-45f, 45f)
                    }
                }
            },
        ) {
            val unit = min(size.width, size.height) / 42f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radYaw = Math.toRadians(yaw.toDouble())
            val radPitch = Math.toRadians(pitch.toDouble())

            fun project(v: V3): V3 {
                val x1 = (v.x * cos(radYaw) - v.z * sin(radYaw)).toFloat()
                val z1 = (v.x * sin(radYaw) + v.z * cos(radYaw)).toFloat()
                val y2 = (v.y * cos(radPitch) - z1 * sin(radPitch)).toFloat()
                val z2 = (v.y * sin(radPitch) + z1 * cos(radPitch)).toFloat()
                return V3(x1, y2, z2)
            }

            val faces = buildFaces(slim)
            val projected = faces.mapNotNull { face ->
                val n = cross(face.du, face.dv)
                val rn = project(n)
                if (rn.z <= 0.01f) return@mapNotNull null
                val corners = listOf(
                    face.p0,
                    face.p0 + face.du,
                    face.p0 + face.du + face.dv,
                    face.p0 + face.dv,
                ).map { project(it) }
                val depth = corners.sumOf { it.z.toDouble() }.toFloat() / 4f
                Projected(corners, depth, face.tex)
            }.sortedBy { it.depth }

            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                isFilterBitmap = false
            }
            val shader = BitmapShader(androidBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            paint.shader = shader
            val shaderMatrix = android.graphics.Matrix()
            val vertexMatrix = android.graphics.Matrix()

            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas
                // 地面投影，让立体感更明确
                val shadowPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.argb(60, 120, 200, 190)
                }
                nativeCanvas.drawOval(
                    cx - unit * 9f,
                    cy + unit * 17f,
                    cx + unit * 9f,
                    cy + unit * 20f,
                    shadowPaint,
                )

                projected.forEach { face ->
                    val p0 = face.corners[0]
                    val p1 = face.corners[1]
                    val p3 = face.corners[3]
                    val a = p1.x - p0.x
                    val b = p1.y - p0.y
                    val c = p3.x - p0.x
                    val d = p3.y - p0.y
                    val e = cx + p0.x * unit
                    val f = cy + p0.y * unit
                    if (abs(a * d - b * c) < 0.001f) return@forEach

                    vertexMatrix.setValues(
                        floatArrayOf(
                            a * unit, c * unit, e,
                            b * unit, d * unit, f,
                            0f, 0f, 1f,
                        ),
                    )
                    shaderMatrix.setScale(face.tex.w.toFloat(), face.tex.h.toFloat())
                    shaderMatrix.postTranslate(face.tex.x.toFloat(), face.tex.y.toFloat())
                    shader.setLocalMatrix(shaderMatrix)

                    nativeCanvas.save()
                    nativeCanvas.concat(vertexMatrix)
                    nativeCanvas.drawRect(-0.002f, -0.002f, 1.002f, 1.002f, paint)
                    nativeCanvas.restore()
                }
            }
        }
    }
}

private data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: V3) = V3(x + other.x, y + other.y, z + other.z)
}

private data class Tex(val x: Int, val y: Int, val w: Int, val h: Int)

private class Face(val p0: V3, val du: V3, val dv: V3, val tex: Tex)

private class Projected(val corners: List<V3>, val depth: Float, val tex: Tex)

private fun cross(a: V3, b: V3) = V3(
    a.y * b.z - a.z * b.y,
    a.z * b.x - a.x * b.z,
    a.x * b.y - a.y * b.x,
)

/**
 * 按皮肤布局把 6 个盒子拆成 36 个面。
 * 尺寸沿用 Minecraft 的像素单位：头 8³、身 8×12×4、四肢 4×12×4（纤细模型手臂 3 宽）。
 */
private fun buildFaces(slim: Boolean): List<Face> {
    val faces = ArrayList<Face>(36)
    val armW = if (slim) 3f else 4f

    fun box(center: V3, size: V3, front: Tex, right: Tex, back: Tex, left: Tex, top: Tex, bottom: Tex) {
        val hw = size.x / 2f
        val hh = size.y / 2f
        val hd = size.z / 2f
        val c = center
        faces += Face(V3(c.x - hw, c.y - hh, c.z + hd), V3(size.x, 0f, 0f), V3(0f, size.y, 0f), front)
        faces += Face(V3(c.x + hw, c.y - hh, c.z - hd), V3(-size.x, 0f, 0f), V3(0f, size.y, 0f), back)
        faces += Face(V3(c.x + hw, c.y - hh, c.z + hd), V3(0f, 0f, -size.z), V3(0f, size.y, 0f), right)
        faces += Face(V3(c.x - hw, c.y - hh, c.z - hd), V3(0f, 0f, size.z), V3(0f, size.y, 0f), left)
        faces += Face(V3(c.x - hw, c.y - hh, c.z - hd), V3(size.x, 0f, 0f), V3(0f, 0f, size.z), top)
        faces += Face(V3(c.x - hw, c.y + hh, c.z + hd), V3(size.x, 0f, 0f), V3(0f, 0f, -size.z), bottom)
    }

    // 头：-16 ~ -8
    box(
        V3(0f, -12f, 0f), V3(8f, 8f, 8f),
        Tex(8, 8, 8, 8), Tex(0, 8, 8, 8), Tex(24, 8, 8, 8), Tex(16, 8, 8, 8),
        Tex(8, 0, 8, 8), Tex(16, 0, 8, 8),
    )

    // 身体：-8 ~ 4
    box(
        V3(0f, -2f, 0f), V3(8f, 12f, 4f),
        Tex(20, 20, 8, 12), Tex(16, 20, 4, 12), Tex(32, 20, 8, 12), Tex(28, 20, 4, 12),
        Tex(20, 16, 8, 4), Tex(28, 16, 8, 4),
    )

    // 右臂（观察者左侧）与左臂
    val armX = 4f + armW / 2f
    box(
        V3(-armX, -2f, 0f), V3(armW, 12f, 4f),
        Tex(44, 20, armW.toInt(), 12), Tex(40, 20, armW.toInt(), 12),
        Tex(52, 20, armW.toInt(), 12), Tex(48, 20, armW.toInt(), 12),
        Tex(44, 16, armW.toInt(), 4), Tex(48, 16, armW.toInt(), 4),
    )
    box(
        V3(armX, -2f, 0f), V3(armW, 12f, 4f),
        Tex(36, 52, armW.toInt(), 12), Tex(32, 52, armW.toInt(), 12),
        Tex(44, 52, armW.toInt(), 12), Tex(40, 52, armW.toInt(), 12),
        Tex(36, 48, armW.toInt(), 4), Tex(40, 48, armW.toInt(), 4),
    )

    // 双腿：4 ~ 16
    box(
        V3(-2f, 10f, 0f), V3(4f, 12f, 4f),
        Tex(4, 20, 4, 12), Tex(0, 20, 4, 12), Tex(12, 20, 4, 12), Tex(8, 20, 4, 12),
        Tex(4, 16, 4, 4), Tex(8, 16, 4, 4),
    )
    box(
        V3(2f, 10f, 0f), V3(4f, 12f, 4f),
        Tex(20, 52, 4, 12), Tex(16, 52, 4, 12), Tex(28, 52, 4, 12), Tex(24, 52, 4, 12),
        Tex(20, 48, 4, 4), Tex(24, 48, 4, 4),
    )

    return faces
}
