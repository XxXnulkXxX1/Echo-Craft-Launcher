package com.echocraft.launcher.domain.model

import java.io.File

/** 模组加载器类型，用于列表筛选与图标着色。 */
enum class ModLoader(val label: String) {
    VANILLA("原版"),
    FORGE("Forge"),
    NEOFORGE("NeoForge"),
    FABRIC("Fabric"),
    QUILT("Quilt"),
    OPTIFINE("OptiFine"),
    LITELOADER("LiteLoader"),
    UNKNOWN("未知"),
}

/**
 * 本地已安装版本的“摘要视图”，列表页只需要这些字段，避免每帧都去解析完整 JSON。
 */
data class LocalVersion(
    val id: String,
    val dir: File,
    val jsonFile: File,
    val type: String,
    val releaseTime: String,
    val loader: ModLoader,
    val javaMajor: Int,
    val clientJar: File?,
    val diskUsage: Long,
) {
    val installed: Boolean get() = clientJar?.exists() == true
    val typeLabel: String
        get() = when (type) {
            "release" -> "正式版"
            "snapshot" -> "快照"
            "old_beta" -> "远古 Beta"
            "old_alpha" -> "远古 Alpha"
            else -> type
        }
    val javaLabel: String get() = "Java $javaMajor"
}

/**
 * 合并 inheritsFrom 继承链之后的完整版本描述。
 * 顺序为“父在前、子在后”，子版本字段覆盖父版本。
 */
data class ResolvedVersion(
    val meta: VersionMeta,
    val chain: List<VersionMeta>,
) {
    val clientArtifact: Artifact? get() = meta.downloads?.client
}

/** 下载/安装进度。 */
data class InstallProgress(
    val stage: String = "",
    val current: Int = 0,
    val total: Int = 0,
    val detail: String = "",
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (current.toFloat() / total).coerceIn(0f, 1f)
}

/** 内容目录条目（模组 / 资源包 / 光影 / 存档）。 */
data class ContentEntry(
    val name: String,
    val file: File,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val description: String = "",
)
