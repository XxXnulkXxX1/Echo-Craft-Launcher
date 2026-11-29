package com.echocraft.launcher.domain

import com.echocraft.launcher.core.child
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.LauncherSettings
import com.echocraft.launcher.domain.model.ResolvedVersion
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * 一次启动所需的全部信息。UI 只展示 [prettyCommand]，真正交给后端的是 [commandLine]。
 */
data class LaunchPlan(
    val versionId: String,
    val javaPath: String,
    val jvmArgs: List<String>,
    val classpath: List<String>,
    val mainClass: String,
    val gameArgs: List<String>,
    val nativesDir: String,
    val gameDir: String,
    val requiredJavaMajor: Int,
) {
    fun commandLine(): List<String> =
        listOf(javaPath) + jvmArgs +
            listOf("-cp", classpath.joinToString(File.pathSeparator), mainClass) + gameArgs

    fun prettyCommand(): String = commandLine()
        .joinToString(" ") { if (it.contains(' ')) "\"$it\"" else it }
        .replace(" -", "\n-")
}

/**
 * 启动命令构建器。
 *
 * 负责：合并继承链后的库路径、natives 目录、占位符替换（${auth_player_name} 等）、
 * 内存与渲染器参数。这样做的目的与 FCL 一致——把“启动器该做的事”和
 * “JVM 运行后端该做的事”解耦，后端换成 Amethyst 或 Pojav 都不需要改这里。
 */
class LaunchCommandBuilder(
    private val gameDirProvider: () -> File,
    private val resolver: VersionResolver,
) {

    fun build(
        versionId: String,
        account: Account,
        settings: LauncherSettings,
        javaPath: String,
        resolution: Pair<Int, Int> = 0 to 0,
    ): LaunchPlan {
        val resolved = resolver.resolve(versionId)
            ?: error("找不到版本 $versionId 的版本文件")
        val gameDir = gameDirProvider()
        val versionDir = gameDir.child("versions", versionId)
        val nativeDir = versionDir.child("natives")
        val librariesDir = gameDir.child("libraries")
        val assetsDir = gameDir.child("assets")
        val ctx = RuleContext()

        val classpath = buildList {
            add(versionDir.child("$versionId.jar").absolutePath)
            resolved.meta.libraries.forEach { library ->
                if (!LibraryRules.allows(library, ctx)) return@forEach
                if (LibraryRules.isNativeOnly(library, ctx)) return@forEach
                val artifact = LibraryRules.artifactFor(library, ctx) ?: return@forEach
                val path = artifact.path
                    ?: LibraryRules.mavenPath(library.name)
                    ?: return@forEach
                add(librariesDir.child(path).absolutePath)
            }
        }.distinct()

        val major = resolved.meta.javaVersion?.majorVersion ?: 8
        val memory = if (settings.autoMemory) autoMemoryMb() else settings.globalMemoryMb

        val placeholders = mapOf(
            "auth_player_name" to account.username,
            "version_name" to versionId,
            "game_directory" to effectiveGameDir(gameDir, settings, versionId).absolutePath,
            "assets_root" to assetsDir.absolutePath,
            "assets_index_name" to (resolved.meta.assetIndex?.id ?: resolved.meta.assets ?: "legacy"),
            "auth_uuid" to account.uuid.replace("-", ""),
            "auth_access_token" to (account.accessToken ?: "0"),
            "auth_session" to (account.accessToken ?: "-"),
            "user_type" to if (account.isOffline) "legacy" else "msa",
            "version_type" to resolved.meta.type,
            "user_properties" to "{}",
            "clientid" to "",
            "auth_xuid" to "",
            "game_assets" to assetsDir.child("virtual", "legacy").absolutePath,
            "library_directory" to librariesDir.absolutePath,
            "classpath_separator" to File.pathSeparator,
            "launcher_name" to "EchoCraftLauncher",
            "launcher_version" to "1.0.0",
            "resolution_width" to (resolution.first.takeIf { it > 0 } ?: settings.resolutionWidth)
                .takeIf { it > 0 }?.toString().orEmpty(),
            "resolution_height" to (resolution.second.takeIf { it > 0 } ?: settings.resolutionHeight)
                .takeIf { it > 0 }?.toString().orEmpty(),
            "natives_directory" to nativeDir.absolutePath,
            "classpath" to classpath.joinToString(File.pathSeparator),
        )

        val jvmArgs = ArrayList<String>()
        // 内存与 GC：安卓设备多为 4~8 GB，使用 G1 更稳
        jvmArgs += "-Xmx${memory}M"
        jvmArgs += "-Xms${minOf(512, memory / 2)}M"
        jvmArgs += "-Dfile.encoding=UTF-8"
        jvmArgs += "-Djava.library.path=${nativeDir.absolutePath}"
        jvmArgs += "-Dminecraft.launcher.brand=EchoCraftLauncher"
        jvmArgs += "-Dminecraft.launcher.version=1.0.0"
        jvmArgs += "-Dorg.lwjgl.system.allocator=system"
        jvmArgs += "-Dfml.ignoreInvalidMinecraftCertificates=true"
        jvmArgs += "-Dfml.ignorePatchDiscrepancies=true"
        jvmArgs += listOf("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")

        val declaredJvm = resolved.meta.arguments?.jvm.orEmpty()
        var hasClassPathFlag = false
        declaredJvm.forEach { element ->
            when (element) {
                is JsonPrimitive -> {
                    val text = substitute(element.content, placeholders)
                    if (text.isBlank()) return@forEach
                    if (text == "-cp" || text == "-classpath") hasClassPathFlag = true
                    jvmArgs += text
                }
                else -> applyConditional(element, ctx)?.let { text ->
                    val expanded = substitute(text, placeholders)
                    if (expanded.isNotBlank()) jvmArgs += expanded
                }
            }
        }
        if (!hasClassPathFlag) {
            // 老版本清单没有 -cp 参数，这里补上，保证 classpath 一定生效
            jvmArgs += "-cp"
            jvmArgs += classpath.joinToString(File.pathSeparator)
        }

        val gameArgs = ArrayList<String>()
        val legacy = resolved.meta.legacyArguments
        if (!legacy.isNullOrBlank()) {
            legacy.split(" ").filter { it.isNotBlank() }.forEach { gameArgs += substitute(it, placeholders) }
        }
        resolved.meta.arguments?.game.orEmpty().forEach { element ->
            when (element) {
                is JsonPrimitive -> {
                    val text = substitute(element.content, placeholders)
                    if (text.isNotBlank()) gameArgs += text
                }
                else -> applyConditional(element, ctx)?.let { text ->
                    val expanded = substitute(text, placeholders)
                    if (expanded.isNotBlank()) gameArgs += expanded
                }
            }
        }
        if (settings.fullscreen) gameArgs += "--fullscreen"

        val mainClass = resolved.meta.mainClass ?: error("版本 $versionId 缺少 mainClass")
        return LaunchPlan(
            versionId = versionId,
            javaPath = javaPath,
            jvmArgs = jvmArgs,
            classpath = classpath,
            mainClass = mainClass,
            gameArgs = gameArgs,
            nativesDir = nativeDir.absolutePath,
            gameDir = effectiveGameDir(gameDir, settings, versionId).absolutePath,
            requiredJavaMajor = major,
        )
    }

    /** 版本隔离：每个版本独立 gameDir，存档与模组互不干扰（FCL 的默认行为）。 */
    fun effectiveGameDir(gameDir: File, settings: LauncherSettings, versionId: String): File =
        if (settings.isolatedGameDir) gameDir.child("versions", versionId) else gameDir

    private fun autoMemoryMb(): Int {
        val max = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return (max / 2).coerceIn(1024L, 4096L).toInt()
    }

    private fun substitute(text: String, values: Map<String, String>): String {
        var result = text
        values.forEach { (key, value) -> result = result.replace("\${$key}", value) }
        return result
    }

    /** 处理 {"rules": [...], "value": "..."} 这种条件参数。 */
    private fun applyConditional(element: JsonElement, ctx: RuleContext): String? {
        val obj = element as? kotlinx.serialization.json.JsonObject ?: return null
        val value = obj["value"] ?: return null
        val rules = obj["rules"]?.let { elementRules ->
            runCatching {
                com.echocraft.launcher.core.McJson.decodeFromString<
                    List<com.echocraft.launcher.domain.model.Rule>
                    >(elementRules.toString())
            }.getOrNull()
        }.orEmpty()
        val allowed = if (rules.isEmpty()) true else {
            var ok = false
            rules.forEach { rule -> if (ruleMatches(rule, ctx)) ok = rule.action == "allow" }
            ok
        }
        if (!allowed) return null
        return when (value) {
            is JsonPrimitive -> value.content
            is kotlinx.serialization.json.JsonArray -> value.joinToString(" ") {
                (it as? JsonPrimitive)?.content.orEmpty()
            }
            else -> null
        }
    }

    private fun ruleMatches(rule: com.echocraft.launcher.domain.model.Rule, ctx: RuleContext): Boolean {
        val os = rule.os
        if (os?.name != null && !os.name.equals(ctx.osName, true)) return false
        if (os?.arch != null) {
            val normalized = ctx.osArch.lowercase()
            val matched = when (os.arch) {
                "x86" -> normalized.contains("x86")
                "arm64" -> normalized.contains("aarch64") || normalized.contains("arm64")
                else -> normalized.contains(os.arch.lowercase())
            }
            if (!matched) return false
        }
        rule.features.forEach { (key, expected) ->
            if ((ctx.features[key] ?: false) != expected) return false
        }
        return true
    }
}
