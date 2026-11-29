package com.echocraft.launcher.domain

import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.readTextSafe
import com.echocraft.launcher.domain.model.Arguments
import com.echocraft.launcher.domain.model.ResolvedVersion
import com.echocraft.launcher.domain.model.VersionMeta
import java.io.File

/**
 * 读取版本 JSON 并处理 inheritsFrom 继承链。
 *
 * 我的世界所有“加载器版本”（Forge/Fabric/OptiFine…）都是通过 inheritsFrom 指向
 * 一个原版版本，本身只描述增量内容。启动前必须先把整条链合并成一份完整描述，
 * 否则会出现缺库、缺主类的问题——这正是各家启动器最容易踩的坑。
 */
class VersionResolver(private val gameDirProvider: () -> File) {

    fun jsonFile(versionId: String): File =
        gameDirProvider().child("versions", versionId, "$versionId.json")

    fun readMeta(versionId: String): VersionMeta? {
        val text = jsonFile(versionId).readTextSafe() ?: return null
        return runCatching { McJson.decodeFromString<VersionMeta>(text) }.getOrNull()
    }

    fun resolve(versionId: String): ResolvedVersion? {
        val chain = ArrayList<VersionMeta>()
        var current: String? = versionId
        var guard = 0
        while (!current.isNullOrBlank() && guard++ < 16) {
            val meta = readMeta(current) ?: break
            chain += meta
            current = meta.inheritsFrom
        }
        if (chain.isEmpty()) return null
        // 反向：父版本在前，子版本在后
        val ordered = chain.reversed()
        return ResolvedVersion(meta = merge(ordered), chain = ordered)
    }

    private fun merge(chain: List<VersionMeta>): VersionMeta {
        val child = chain.last()
        val libraries = LinkedHashMap<String, com.echocraft.launcher.domain.model.Library>()
        chain.forEach { meta ->
            meta.libraries.forEach { library ->
                // 同 artifact 以子版本为准
                libraries[library.name] = library
            }
        }
        val jvmArgs = chain.flatMap { it.arguments?.jvm.orEmpty() }
        val gameArgs = chain.flatMap { it.arguments?.game.orEmpty() }
        return VersionMeta(
            id = child.id,
            type = child.type,
            mainClass = chain.firstNotNullOfOrNull { it.mainClass },
            inheritsFrom = null,
            assets = chain.firstNotNullOfOrNull { it.assets },
            assetIndex = chain.firstNotNullOfOrNull { it.assetIndex },
            downloads = chain.firstNotNullOfOrNull { meta -> meta.downloads?.takeIf { it.client != null } },
            libraries = libraries.values.toList(),
            arguments = Arguments(game = gameArgs, jvm = jvmArgs),
            legacyArguments = chain.firstNotNullOfOrNull { it.legacyArguments },
            javaVersion = chain.firstNotNullOfOrNull { it.javaVersion },
            releaseTime = child.releaseTime,
            time = child.time,
        )
    }
}
