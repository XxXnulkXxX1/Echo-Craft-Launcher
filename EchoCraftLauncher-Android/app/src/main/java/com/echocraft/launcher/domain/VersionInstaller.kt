package com.echocraft.launcher.domain

import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.ensureDir
import com.echocraft.launcher.core.readTextSafe
import com.echocraft.launcher.domain.model.AssetIndexFile
import com.echocraft.launcher.domain.model.InstallProgress
import com.echocraft.launcher.domain.model.LauncherSettings
import com.echocraft.launcher.domain.model.VersionManifest
import com.echocraft.launcher.domain.model.VersionMeta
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
 * 版本安装器：把“版本清单里描述的版本”真正落到磁盘上。
 *
 * 步骤与 FCL/HMCL 一致：
 * 1. 拉取 version_manifest_v2 -> 找到目标版本 json
 * 2. 下载版本 json（含继承链需要时也一并补齐）
 * 3. 下载 client.jar
 * 4. 下载 libraries（按 rules 过滤 + natives 解压）
 * 5. 下载资源索引与资源文件（可选，关闭时只装索引）
 */
class VersionInstaller(
    private val gameDirProvider: () -> File,
    private val downloaderProvider: (DownloadSource) -> Downloader,
) {

    suspend fun fetchManifest(source: DownloadSource): VersionManifest = withContext(Dispatchers.IO) {
        val text = downloaderProvider(source).fetchText(
            "https://launchermeta.mojang.com/mc/game/version_manifest_v2.json",
        )
        McJson.decodeFromString(text)
    }

    suspend fun install(
        versionId: String,
        settings: LauncherSettings,
        onProgress: (InstallProgress) -> Unit = {},
        log: (String) -> Unit = {},
    ) {
        val gameDir = gameDirProvider()
        val versionDir = gameDir.child("versions", versionId).ensureDir()
        val librariesDir = gameDir.child("libraries").ensureDir()
        val assetsDir = gameDir.child("assets").ensureDir()

        // 1. 版本 json
        onProgress(InstallProgress("获取版本信息", 0, 1, versionId))
        log("正在获取 $versionId 的版本清单…")
        val manifest = fetchManifest(settings.downloadSource.toNet())
        val remote = manifest.versions.firstOrNull { it.id == versionId }
            ?: error("版本清单中不存在 $versionId")
        val downloader = downloaderProvider(settings.downloadSource.toNet())

        val jsonText = downloader.fetchText(remote.url)
        val jsonFile = File(versionDir, "$versionId.json")
        jsonFile.writeText(jsonText)
        log("版本清单已保存: ${jsonFile.name}")

        // 继承链上的父版本 json 也要落地，否则启动时解析不到
        val chain = ArrayList<VersionMeta>()
        var currentId: String? = versionId
        var guard = 0
        while (!currentId.isNullOrBlank() && guard++ < 16) {
            val file = File(gameDir.child("versions", currentId), "$currentId.json")
            val text = if (file.isFile) file.readTextSafe() else null
            val meta = text?.let { runCatching { McJson.decodeFromString<VersionMeta>(it) }.getOrNull() }
                ?: break
            chain += meta
            val parentId: String? = meta.inheritsFrom
            if (parentId == null) break
            val parentFile = File(gameDir.child("versions", parentId), "$parentId.json")
            if (!parentFile.isFile) {
                log("补齐父版本清单: $parentId")
                val parentRemote = manifest.versions.firstOrNull { it.id == parentId }
                if (parentRemote != null) {
                    val parentDir = gameDir.child("versions", parentId).ensureDir()
                    File(parentDir, "$parentId.json").writeText(downloader.fetchText(parentRemote.url))
                }
            }
            currentId = parentId
        }

        // 2. client.jar
        val mergedClient = chain.asSequence()
            .mapNotNull { it.downloads?.client }
            .firstOrNull()
        if (mergedClient == null) {
            log("该版本没有 client 下载项（可能是服务端或安装器描述）")
        } else {
            val jar = File(versionDir, "$versionId.jar")
            log("下载客户端核心: ${jar.name}")
            downloader.fetch(mergedClient.url, jar, mergedClient.sha1, mergedClient.size) { done, total ->
                onProgress(InstallProgress("下载客户端", done.toInt(), total.toInt().coerceAtLeast(1), jar.name))
            }
        }

        // 3. libraries + natives
        val ctx = RuleContext()
        val libTasks = ArrayList<Pair<com.echocraft.launcher.domain.model.Artifact, Boolean>>()
        chain.asReversed().forEach { meta ->
            meta.libraries.forEach { library ->
                if (!LibraryRules.allows(library, ctx)) return@forEach
                val artifact = LibraryRules.artifactFor(library, ctx) ?: return@forEach
                if (artifact.url.isBlank()) return@forEach
                libTasks += artifact to LibraryRules.isNativeOnly(library, ctx)
            }
        }

        val libDone = AtomicInteger()
        val libTotal = libTasks.size.coerceAtLeast(1)
        log("需要下载 ${libTasks.size} 个依赖库")
        installParallel(libTasks, settings.maxConcurrentDownloads) { task ->
            val artifact = task.first
            val path = artifact.path ?: return@installParallel
            val dest = librariesDir.child(path)
            downloader.fetch(artifact.url, dest, artifact.sha1, artifact.size) { done, total ->
                onProgress(
                    InstallProgress(
                        stage = "下载依赖库",
                        current = libDone.get(),
                        total = libTotal,
                        detail = "${dest.name}  ${(done / 1024 / 1024)}/${(total / 1024 / 1024)} MB",
                    ),
                )
            }
            if (task.second) {
                extractNatives(dest, gameDir.child("versions", versionId, "natives").ensureDir())
            }
            val finished = libDone.incrementAndGet()
            onProgress(InstallProgress("下载依赖库", finished, libTotal, dest.name))
        }

        // 4. 资源索引 + 资源文件
        val assetIndex = chain.asSequence().mapNotNull { it.assetIndex }.firstOrNull()
        if (assetIndex != null) {
            val indexFile = assetsDir.child("indexes", "${assetIndex.id}.json")
            log("下载资源索引: ${assetIndex.id}")
            downloader.fetch(assetIndex.url, indexFile, assetIndex.sha1, assetIndex.size) { done, total ->
                onProgress(InstallProgress("下载资源索引", done.toInt(), total.toInt().coerceAtLeast(1), assetIndex.id))
            }
            if (settings.downloadAssets) {
                val indexText = indexFile.readTextSafe()
                val index = indexText?.let { runCatching { McJson.decodeFromString<AssetIndexFile>(it) }.getOrNull() }
                val objects = index?.objects.orEmpty()
                log("资源文件共 ${objects.size} 个，开始下载（可随时返回，断点会保留）")
                val done = AtomicInteger()
                val total = objects.size.coerceAtLeast(1)
                val tasks = objects.values.distinctBy { it.hash }
                installParallel(tasks, settings.maxConcurrentDownloads) { obj ->
                    val prefix = obj.hash.take(2)
                    val dest = assetsDir.child("objects", prefix, obj.hash)
                    downloader.fetch(
                        "https://resources.download.minecraft.net/$prefix/${obj.hash}",
                        dest,
                        obj.hash,
                        obj.size,
                    )
                    val finished = done.incrementAndGet()
                    if (finished % 20 == 0 || finished == tasks.size) {
                        onProgress(InstallProgress("下载资源文件", finished, total, "${finished}/${tasks.size}"))
                    }
                }
                log("资源文件下载完成")
            }
        }

        onProgress(InstallProgress("安装完成", 1, 1, versionId))
        EchoLog.i("Installer", "版本安装完成: $versionId")
        log("✅ $versionId 安装完成")
    }

    private suspend fun <T> installParallel(
        tasks: List<T>,
        concurrency: Int,
        block: suspend (T) -> Unit,
    ) = coroutineScope {
        val semaphore = Semaphore(concurrency.coerceIn(1, 16))
        tasks.forEach { task ->
            launch {
                semaphore.withPermit {
                    runCatching { block(task) }
                        .onFailure { EchoLog.w("Installer", "任务失败: ${it.message}") }
                }
            }
        }
    }

    /** 解压 natives：只取 .so（Android 上 JVM 能加载的动态库），跳过 META-INF 等元数据。 */
    private suspend fun extractNatives(jar: File, target: File) = withContext(Dispatchers.IO) {
        if (!jar.isFile) return@withContext
        runCatching {
            ZipInputStream(jar.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (!name.endsWith(".so")) continue
                    val out = File(target, File(name).name)
                    out.outputStream().use { output -> zip.copyTo(output) }
                    out.setExecutable(true)
                }
            }
        }.onFailure { EchoLog.w("Installer", "解压 natives 失败 ${jar.name}: ${it.message}") }
    }
}

private fun com.echocraft.launcher.domain.model.DownloadSourceSetting.toNet(): DownloadSource =
    when (this) {
        com.echocraft.launcher.domain.model.DownloadSourceSetting.BMCLAPI -> DownloadSource.BMCLAPI
        com.echocraft.launcher.domain.model.DownloadSourceSetting.OFFICIAL -> DownloadSource.OFFICIAL
    }
