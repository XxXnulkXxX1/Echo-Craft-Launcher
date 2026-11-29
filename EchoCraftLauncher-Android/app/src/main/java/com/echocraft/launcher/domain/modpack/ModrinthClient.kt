package com.echocraft.launcher.domain.modpack

import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.net.Http
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder

@Serializable
data class ModrinthHit(
    @SerialName("project_id") val projectId: String = "",
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("icon_url") val iconUrl: String? = null,
    val downloads: Long = 0,
    val follows: Int = 0,
    val categories: List<String> = emptyList(),
    @SerialName("versions") val versions: List<String> = emptyList(),
)

@Serializable
data class ModrinthSearch(
    val hits: List<ModrinthHit> = emptyList(),
    val total_hits: Int = 0,
)

@Serializable
data class ModrinthVersion(
    val id: String = "",
    val name: String = "",
    @SerialName("version_number") val versionNumber: String = "",
    val files: List<ModrinthFile> = emptyList(),
    val dependencies: List<ModrinthDependency> = emptyList(),
    @SerialName("game_versions") val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
)

@Serializable
data class ModrinthFile(
    val url: String = "",
    val filename: String = "",
    val hashes: ModrinthHashes = ModrinthHashes(),
    val size: Long = 0,
    val primary: Boolean = false,
)

@Serializable
data class ModrinthHashes(val sha1: String? = null, val sha512: String? = null)

@Serializable
data class ModrinthDependency(
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("version_id") val versionId: String? = null,
    @SerialName("dependency_type") val dependencyType: String = "required",
)

@Serializable
data class MrpackIndex(
    val formatVersion: Int = 1,
    val name: String = "",
    val versionId: String = "",
    val summary: String? = null,
    val files: List<MrpackFile> = emptyList(),
    val dependencies: Map<String, String> = emptyMap(),
)

@Serializable
data class MrpackFile(
    val path: String = "",
    val hashes: ModrinthHashes = ModrinthHashes(),
    val env: Map<String, String> = emptyMap(),
    val downloads: List<String> = emptyList(),
    val fileSize: Long = 0,
)

/**
 * Modrinth 开放 API 客户端（无需 token）。
 * 只做整合包浏览与文件下载，不涉及仓库写入。
 */
class ModrinthClient {

    suspend fun searchModpacks(query: String, offset: Int = 0, limit: Int = 20): ModrinthSearch {
        val facets = """[["project_type:modpack"]]"""
        val encodedFacets = URLEncoder.encode(facets, "UTF-8")
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.modrinth.com/v2/search?query=$encodedQuery&facets=$encodedFacets" +
            "&limit=$limit&offset=$offset&index=downloads"
        val response = Http.getRaw(url, headers = mapOf("Accept" to "application/json"))
        if (!response.ok) error("Modrinth 搜索失败（HTTP ${response.code}）")
        return McJson.decodeFromString(response.body)
    }

    /** 取项目最新版本；有 gameVersion 时优先挑对应版本。 */
    suspend fun latestVersion(projectId: String, gameVersion: String? = null): ModrinthVersion {
        val response = Http.getRaw(
            "https://api.modrinth.com/v2/project/$projectId/version",
            headers = mapOf("Accept" to "application/json"),
        )
        if (!response.ok) error("获取整合包版本失败（HTTP ${response.code}）")
        val versions = McJson.decodeFromString<List<ModrinthVersion>>(response.body)
        if (versions.isEmpty()) error("该整合包没有可用版本")
        val preferred = versions.firstOrNull { version ->
            version.files.any { it.primary } &&
                (gameVersion == null || version.gameVersions.contains(gameVersion))
        }
        return preferred ?: versions.firstOrNull { it.files.any { file -> file.primary } } ?: versions.first()
    }

    fun primaryFile(version: ModrinthVersion): ModrinthFile =
        version.files.firstOrNull { it.primary } ?: version.files.firstOrNull()
        ?: error("该版本没有可下载文件")
}
