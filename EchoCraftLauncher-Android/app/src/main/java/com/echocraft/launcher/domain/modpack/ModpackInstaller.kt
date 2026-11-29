package com.echocraft.launcher.domain.modpack

import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.ensureDir
import com.echocraft.launcher.core.readableSize
import com.echocraft.launcher.core.readTextSafe
import com.echocraft.launcher.domain.VersionInstaller
import com.echocraft.launcher.domain.VersionScanner
import com.echocraft.launcher.domain.model.InstallProgress
import com.echocraft.launcher.domain.model.LauncherSettings
import com.echocraft.launcher.net.DownloadSource
import com.echocraft.launcher.net.Downloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

/**
 * Modrinth 整合包（.mrpack）安装器。
 *
 * .mrpack 本质是一个 zip：`modrinth.index.json` 描述要下载的文件与依赖的
 * 游戏/加载器版本，`overrides/` 里是需要直接落盘的配置与资源。
 *
 * 落地方式与 FCL 的“实例”一致：在 `versions/<实例名>/` 建一个完整实例目录，
 * 把 overrides 铺进去、把依赖文件按索引下载进去，再补一份可启动的版本 json。
 * 加载器（Fabric/Forge）如果本地没有，会提示先安装对应版本——启动器不冒充安装器。
 */
class ModpackInstaller(
    private val gameDirProvider: () -> File,
    private val versions: VersionScanner,
    private val versionInstaller: VersionInstaller,
    private val downloaderProvider: (DownloadSource) -> Downloader,
) {

    suspend fun install(
        project: ModrinthHit,
        client: ModrinthClient,
        settings: LauncherSettings,
        onProgress: (InstallProgress) -> Unit,
        log: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val gameDir = gameDirProvider()
        val downloader = downloaderProvider(settings.downloadSource.toSource())
        val instanceName = sanitizeName(project.slug.ifBlank { project.title })

        log("整合包: ${project.title} / 实例名 $instanceName")
        onProgress(InstallProgress("获取整合包信息", 0, 1, project.title))
        val version = client.latestVersion(project.projectId)
        val file = client.primaryFile(version)
        log("版本: ${version.name} (${version.versionNumber})，文件 ${file.filename} ${file.size.readableSize()}")

        // 1. 下载 .mrpack
        val cacheDir = gameDir.child("cache", "modpacks").ensureDir()
        val archive = File(cacheDir, file.filename)
        downloader.fetch(file.url, archive, file.hashes.sha1, file.size) { done, total ->
            onProgress(
                InstallProgress(
                    "下载整合包",
                    done.toInt(),
                    total.toInt().coerceAtLeast(1),
                    "${(done / 1024 / 1024)}/${(total / 1024 / 1024)} MB",
                ),
            )
        }

        // 2. 读索引 + 铺 overrides
        val instanceDir = gameDir.child("versions", instanceName).ensureDir()
        val index = readIndex(archive) ?: error("整合包缺少 modrinth.index.json")
        log("依赖: ${index.dependencies.entries.joinToString { "${it.key}=${it.value}" }}")
        onProgress(InstallProgress("解包 overrides", 0, 1, instanceName))
        val extracted = extractOverrides(archive, instanceDir)
        log("已铺开 $extracted 个 overrides 文件")

        // 3. 下载索引里的文件
        val downloads = index.files.filter { it.env["client"] != "unsupported" && it.downloads.isNotEmpty() }
        log("需要下载 ${downloads.size} 个文件")
        val done = AtomicInteger()
        val total = downloads.size.coerceAtLeast(1)
        val semaphore = Semaphore(settings.maxConcurrentDownloads.coerceIn(1, 16))
        coroutineScope {
            downloads.forEach { item ->
                launch {
                    semaphore.withPermit {
                        val target = safeResolve(instanceDir, item.path) ?: return@withPermit
                        runCatching {
                            downloader.fetch(
                                item.downloads.first(),
                                target,
                                item.hashes.sha1,
                                item.fileSize,
                            )
                        }.onFailure { error ->
                            EchoLog.w("Modpack", "文件下载失败 ${item.path}: ${error.message}")
                        }
                        val finished = done.incrementAndGet()
                        onProgress(
                            InstallProgress(
                                "下载整合包文件",
                                finished,
                                total,
                                target.name,
                            ),
                        )
                    }
                }
            }
        }

        // 4. 选基础版本：优先找已有同游戏版本 + 加载器的实例
        val mcVersion = index.dependencies["minecraft"]
        val loader = when {
            index.dependencies.containsKey("fabric-loader") -> "fabric"
            index.dependencies.containsKey("quilt-loader") -> "quilt"
            index.dependencies.containsKey("neoforge") -> "neoforge"
            index.dependencies.containsKey("forge") -> "forge"
            else -> null
        }
        val local = versions.scan()
        val base = local.firstOrNull { candidate ->
            candidate.id != instanceName &&
                candidate.installed &&
                candidate.id.contains(mcVersion ?: "", ignoreCase = true) &&
                (loader == null || candidate.id.contains(loader, ignoreCase = true))
        }

        if (base != null) {
            log("使用本地 ${base.id} 作为启动基础")
            copyVersionShell(base.dir, instanceName, instanceDir)
        } else {
            log(
                "本地没有匹配 ${mcVersion ?: ""}${loader?.let { " + $it" } ?: ""} 的版本，" +
                    "将安装原版 ${mcVersion ?: ""} 作为基础（加载器需另行安装）",
            )
            if (mcVersion != null) {
                versionInstaller.install(
                    versionId = mcVersion,
                    settings = settings,
                    onProgress = { p ->
                        onProgress(InstallProgress("安装基础版本 ${p.stage}", p.current, p.total, p.detail))
                    },
                )
                val baseDir = gameDir.child("versions", mcVersion)
                copyVersionShell(baseDir, instanceName, instanceDir)
            }
        }

        // 5. 写实例说明
        val manifest = buildString {
            append("{\n")
            append("  \"name\": \"${jsonEscape(index.name.ifBlank { instanceName })}\",\n")
            append("  \"versionId\": \"${jsonEscape(index.versionId)}\",\n")
            append("  \"source\": \"modrinth\",\n")
            append("  \"projectId\": \"${jsonEscape(project.projectId)}\",\n")
            append("  \"gameVersion\": \"${jsonEscape(mcVersion ?: "")}\",\n")
            append("  \"loader\": \"${loader ?: "vanilla"}\",\n")
            append("  \"files\": ${index.files.size},\n")
            append("  \"installedAt\": ${System.currentTimeMillis()}\n")
            append("}\n")
        }
        File(instanceDir, "echo-modpack.json").writeText(manifest)

        onProgress(InstallProgress("安装完成", 1, 1, instanceName))
        log("✅ 整合包已安装为实例 $instanceName")
        instanceName
    }

    private fun readIndex(archive: File): MrpackIndex? {
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "modrinth.index.json") {
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    return runCatching { McJson.decodeFromString<MrpackIndex>(text) }.getOrNull()
                }
            }
        }
        return null
    }

    private fun extractOverrides(archive: File, instanceDir: File): Int {
        var count = 0
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name
                if (!name.startsWith("overrides/")) continue
                val relative = name.removePrefix("overrides/")
                val target = safeResolve(instanceDir, relative) ?: continue
                target.parentFile?.mkdirs()
                target.outputStream().use { output -> zip.copyTo(output) }
                count++
            }
        }
        return count
    }

    /**
     * 把一个完整版本目录复制成新实例的“壳”：版本 json 改名并改写 id，
     * client.jar 一并复制，保证新实例能出现在版本列表里且可启动。
     */
    private fun copyVersionShell(baseDir: File, instanceName: String, instanceDir: File) {
        val baseJson = File(baseDir, "${baseDir.name}.json")
        val text = baseJson.readTextSafe() ?: return
        val rewritten = text.replaceFirst(
            Regex("\"id\"\\s*:\\s*\"[^\"]*\""),
            "\"id\": \"$instanceName\"",
        )
        File(instanceDir, "$instanceName.json").writeText(rewritten)

        val baseJar = File(baseDir, "${baseDir.name}.jar")
        val targetJar = File(instanceDir, "$instanceName.jar")
        if (baseJar.isFile && !targetJar.exists()) {
            baseJar.inputStream().use { input -> targetJar.outputStream().use { output -> input.copyTo(output) } }
        }
        // natives 也一并带过来，省得再解压一次
        val baseNatives = File(baseDir, "natives")
        if (baseNatives.isDirectory) {
            baseNatives.copyRecursively(File(instanceDir, "natives"), overwrite = true)
        }
    }

    private fun safeResolve(root: File, relative: String): File? {
        val normalized = relative.replace('\\', '/')
        if (normalized.contains("..")) return null
        return File(root, normalized)
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_\\-.]"), "_").ifBlank { "modpack" }

    private fun jsonEscape(text: String): String =
        text.replace("\\", "\\\\").replace("\"", "\\\"")
}

private fun com.echocraft.launcher.domain.model.DownloadSourceSetting.toSource(): DownloadSource =
    when (this) {
        com.echocraft.launcher.domain.model.DownloadSourceSetting.BMCLAPI -> DownloadSource.BMCLAPI
        com.echocraft.launcher.domain.model.DownloadSourceSetting.OFFICIAL -> DownloadSource.OFFICIAL
    }
