package com.echocraft.launcher.domain

import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.readTextSafe
import com.echocraft.launcher.core.sizeSafe
import com.echocraft.launcher.domain.model.LocalVersion
import com.echocraft.launcher.domain.model.ModLoader
import com.echocraft.launcher.domain.model.VersionMeta
import java.io.File

/**
 * 扫描 <gameDir>/versions/<id>/<id>.json，把本地已安装的版本读成列表。
 *
 * 与 FCL 一致：版本以“目录 + 同名 json”为单位，加载器整合包（Forge/Fabric 等）
 * 同样是 versions 下的一个子目录，因此这里不需要额外的注册表。
 */
class VersionScanner(private val gameDirProvider: () -> File) {

    fun versionsDir(): File = gameDirProvider().child("versions")

    fun scan(): List<LocalVersion> {
        val root = versionsDir()
        if (!root.isDirectory) return emptyList()
        val result = ArrayList<LocalVersion>()
        root.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val json = File(dir, "${dir.name}.json")
            if (!json.isFile) return@forEach
            val text = json.readTextSafe() ?: return@forEach
            val meta = runCatching { McJson.decodeFromString<VersionMeta>(text) }.getOrNull() ?: return@forEach
            result += LocalVersion(
                id = meta.id.ifBlank { dir.name },
                dir = dir,
                jsonFile = json,
                type = meta.type,
                releaseTime = meta.releaseTime ?: meta.time.orEmpty(),
                loader = detectLoader(dir.name, meta),
                javaMajor = meta.javaVersion?.majorVersion ?: 8,
                clientJar = File(dir, "${dir.name}.jar"),
                diskUsage = dir.walkTopDown().filter { it.isFile }.sumOf { it.sizeSafe() },
            )
        }
        return result.sortedByDescending { it.releaseTime }
    }

    fun detectLoader(id: String, meta: VersionMeta): ModLoader {
        val lower = id.lowercase()
        val libs = meta.libraries.joinToString(" ") { it.name }.lowercase()
        return when {
            lower.contains("neoforge") -> ModLoader.NEOFORGE
            lower.contains("forge") -> ModLoader.FORGE
            lower.contains("fabric") || libs.contains("net.fabricmc") -> ModLoader.FABRIC
            lower.contains("quilt") -> ModLoader.QUILT
            lower.contains("optifine") -> ModLoader.OPTIFINE
            lower.contains("liteloader") -> ModLoader.LITELOADER
            else -> ModLoader.VANILLA
        }
    }
}
