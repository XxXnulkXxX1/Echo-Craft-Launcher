package com.echocraft.launcher.domain

import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.sizeSafe
import com.echocraft.launcher.domain.model.ContentEntry
import java.io.File

/**
 * 内容扫描：模组 / 资源包 / 光影 / 存档。
 * 版本隔离开启时，读 versions/<id>/ 下的目录，否则读游戏根目录。
 */
class ContentScanner(
    private val gameDirProvider: () -> File,
    private val settingsProvider: () -> com.echocraft.launcher.domain.model.LauncherSettings,
) {

    enum class Category(val label: String, val folder: String, val extensions: List<String>) {
        MODS("模组", "mods", listOf("jar", "zip", "disabled")),
        RESOURCE_PACKS("资源包", "resourcepacks", listOf("zip", "jar")),
        SHADERS("光影", "shaderpacks", listOf("zip", "jar")),
        WORLDS("世界", "saves", emptyList()),
    }

    fun baseDir(versionId: String?): File {
        val gameDir = gameDirProvider()
        val settings = settingsProvider()
        return if (settings.isolatedGameDir && versionId != null) gameDir.child("versions", versionId)
        else gameDir
    }

    fun list(category: Category, versionId: String?): List<ContentEntry> {
        val dir = baseDir(versionId).child(category.folder)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { file ->
                if (category == Category.WORLDS) file.isDirectory
                else file.isFile && category.extensions.any { file.name.lowercase().endsWith(".$it") }
            }
            ?.map { file ->
                ContentEntry(
                    name = file.name,
                    file = file,
                    sizeBytes = if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.sizeSafe() }
                    else file.sizeSafe(),
                    isDirectory = file.isDirectory,
                    description = if (file.isDirectory) "世界存档" else file.extension.uppercase(),
                )
            }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }
}
