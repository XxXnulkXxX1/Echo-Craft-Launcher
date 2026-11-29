package com.echocraft.launcher.domain

import com.echocraft.launcher.core.child
import com.echocraft.launcher.core.readTextSafe
import com.echocraft.launcher.domain.model.JavaRuntime
import java.io.File

/**
 * Java 运行时管理。
 *
 * 安卓上跑 Java 版必须自带 JRE（FCL 内置 Java 8/17/21/25）。EchoCraft 的做法是：
 * 扫描 <gameDir>/runtime/<名称>/ 下的 JRE，同时支持用户在设置里手动指定 java 路径。
 * 运行时的二进制由 Amethyst 后端的 JRE 包提供，本类只做发现与匹配，不做下载。
 */
class JavaManager(private val gameDirProvider: () -> File) {

    fun scan(): List<JavaRuntime> {
        val root = gameDirProvider().child("runtime")
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.filter { it.isDirectory }
            ?.mapNotNull { dir -> readRuntime(dir) }
            ?.sortedBy { it.version }
            .orEmpty()
    }

    /** 按版本要求的 major（8/17/21…）挑一个最接近的运行时，找不到返回 null。 */
    fun pickFor(requiredMajor: Int, runtimes: List<JavaRuntime>): JavaRuntime? {
        val parsed = runtimes.mapNotNull { runtime ->
            val major = runtime.version.substringBefore('.').toIntOrNull() ?: return@mapNotNull null
            runtime to major
        }
        return parsed.filter { it.second >= requiredMajor }.minByOrNull { it.second }?.first
            ?: parsed.maxByOrNull { it.second }?.first
    }

    fun javaExecutable(runtime: JavaRuntime): File = File(runtime.path, "bin/java")

    private fun readRuntime(dir: File): JavaRuntime? {
        val java = File(dir, "bin/java")
        if (!java.isFile) return null
        val release = File(dir, "release").readTextSafe()
        val version = release?.lineSequence()
            ?.firstOrNull { it.startsWith("JAVA_VERSION=") }
            ?.substringAfter('=')
            ?.trim('"')
            ?: "unknown"
        val arch = release?.lineSequence()
            ?.firstOrNull { it.startsWith("OS_ARCH=") }
            ?.substringAfter('=')
            ?.trim('"')
            ?: "aarch64"
        return JavaRuntime(path = dir.absolutePath, version = version, architecture = arch, isBundled = true)
    }
}
