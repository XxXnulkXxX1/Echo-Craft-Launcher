package com.echocraft.launcher.domain

import com.echocraft.launcher.domain.model.Artifact
import com.echocraft.launcher.domain.model.Library
import com.echocraft.launcher.domain.model.Rule

/**
 * 运行环境描述。手机端 JVM 由 Amethyst/Pojav 后端提供，
 * 对 Java 而言系统是 Linux（aarch64），所以默认用 linux 参与 rules 判定。
 */
data class RuleContext(
    val osName: String = "linux",
    val osArch: String = "aarch64",
    val features: Map<String, Boolean> = mapOf(
        "is_demo_user" to false,
        "has_custom_resolution" to false,
        "has_quick_plays_support" to false,
        "is_quick_play_singleplayer" to false,
        "is_quick_play_multiplayer" to false,
        "is_quick_play_realms" to false,
    ),
)

object LibraryRules {

    fun allows(library: Library, ctx: RuleContext): Boolean {
        if (library.rules.isEmpty()) return true
        var allowed = false
        for (rule in library.rules) {
            if (matches(rule, ctx)) allowed = rule.action == "allow"
        }
        return allowed
    }

    private fun matches(rule: Rule, ctx: RuleContext): Boolean {
        val os = rule.os
        if (os?.name != null && !os.name.equals(ctx.osName, ignoreCase = true)) return false
        if (os?.arch != null && !archMatches(os.arch, ctx.osArch)) return false
        rule.features.forEach { (key, expected) ->
            if ((ctx.features[key] ?: false) != expected) return false
        }
        return true
    }

    private fun archMatches(ruleArch: String?, actual: String): Boolean {
        if (ruleArch.isNullOrBlank()) return true
        val normalized = actual.lowercase()
        return when {
            ruleArch == "x86" -> normalized.contains("x86") || normalized.contains("i386") || normalized.contains("i686")
            ruleArch == "arm64" -> normalized.contains("aarch64") || normalized.contains("arm64")
            else -> normalized.contains(ruleArch.lowercase())
        }
    }

    /** 取库文件（含 natives 分类器）在本地 libraries 下的相对路径。 */
    fun artifactFor(library: Library, ctx: RuleContext): Artifact? {
        val downloads = library.downloads ?: return null
        val classifierKey = library.natives.entries
            .firstOrNull { it.key == ctx.osName }
            ?.value
            ?.replace("\${arch}", if (ctx.osArch.contains("64")) "64" else "32")
        if (classifierKey != null) {
            return downloads.classifiers[classifierKey] ?: downloads.artifact
        }
        return downloads.artifact
    }

    /** 纯 natives 库（只提供 .so/.dll）不参与 classpath。 */
    fun isNativeOnly(library: Library, ctx: RuleContext): Boolean {
        val key = library.natives.entries.firstOrNull { it.key == ctx.osName }?.value ?: return false
        return library.downloads?.classifiers?.containsKey(key) == true
    }

    /** group:artifact:version[:classifier] -> group/artifact/version/artifact-version[-classifier].jar */
    fun mavenPath(name: String): String? {
        val parts = name.split(":")
        if (parts.size < 3) return null
        val group = parts[0]
        val artifact = parts[1]
        val version = parts[2]
        val classifier = parts.getOrNull(3)
        val file = buildString {
            append(artifact).append('-').append(version)
            if (!classifier.isNullOrBlank()) append('-').append(classifier)
            append(".jar")
        }
        return "${group.replace('.', '/')}/$artifact/$version/$file"
    }
}
