package com.echocraft.launcher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 我的世界版本清单（version json）的本地模型。
 *
 * 只映射启动器真正会用到的字段，其余字段由 JSON 的 ignoreUnknownKeys 忽略。
 * 字段名与官方清单保持一致，避免再做一层转换。
 */
@Serializable
data class VersionMeta(
    val id: String = "",
    val type: String = "release",
    val mainClass: String? = null,
    val inheritsFrom: String? = null,
    val assets: String? = null,
    val assetIndex: AssetIndex? = null,
    val downloads: GameDownloads? = null,
    val libraries: List<Library> = emptyList(),
    val arguments: Arguments? = null,
    @SerialName("minecraftArguments") val legacyArguments: String? = null,
    val javaVersion: JavaVersion? = null,
    val releaseTime: String? = null,
    val time: String? = null,
)

@Serializable
data class AssetIndex(
    val id: String = "",
    val sha1: String? = null,
    val size: Long = 0,
    val totalSize: Long = 0,
    val url: String = "",
)

@Serializable
data class GameDownloads(
    val client: Artifact? = null,
    val server: Artifact? = null,
)

@Serializable
data class Artifact(
    val path: String? = null,
    val sha1: String? = null,
    val size: Long = 0,
    val url: String = "",
)

@Serializable
data class Library(
    val name: String = "",
    val downloads: LibraryDownloads? = null,
    val rules: List<Rule> = emptyList(),
    val natives: Map<String, String> = emptyMap(),
    val extract: Extract? = null,
)

@Serializable
data class LibraryDownloads(
    val artifact: Artifact? = null,
    val classifiers: Map<String, Artifact> = emptyMap(),
)

@Serializable
data class Rule(
    val action: String = "allow",
    val os: OsRule? = null,
    val features: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class OsRule(
    val name: String? = null,
    val arch: String? = null,
    val version: String? = null,
)

@Serializable
data class Extract(
    val exclude: List<String> = emptyList(),
)

@Serializable
data class Arguments(
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList(),
)

@Serializable
data class JavaVersion(
    val component: String = "jre-legacy",
    @SerialName("majorVersion") val majorVersion: Int = 8,
)

/** 版本清单索引（version_manifest_v2.json）。 */
@Serializable
data class VersionManifest(
    val latest: LatestVersions = LatestVersions(),
    val versions: List<RemoteVersion> = emptyList(),
)

@Serializable
data class LatestVersions(
    val release: String = "",
    val snapshot: String = "",
)

@Serializable
data class RemoteVersion(
    val id: String = "",
    val type: String = "release",
    val url: String = "",
    val time: String? = null,
    @SerialName("releaseTime") val releaseTime: String? = null,
    val sha1: String? = null,
    @SerialName("complianceLevel") val complianceLevel: Int = 0,
)

/** 资源索引（assets/<id>.json）。 */
@Serializable
data class AssetIndexFile(
    val objects: Map<String, AssetObject> = emptyMap(),
)

@Serializable
data class AssetObject(
    val hash: String = "",
    val size: Long = 0,
)
