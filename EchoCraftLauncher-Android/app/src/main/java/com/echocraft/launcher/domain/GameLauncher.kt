package com.echocraft.launcher.domain

import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.JavaRuntime
import com.echocraft.launcher.domain.model.LauncherSettings

/** 一次启动的结果，UI 据此决定是跳转游戏还是给出可执行的修复提示。 */
sealed interface LaunchResult {
    data class Started(val backend: String) : LaunchResult
    data class PlanReady(val plan: LaunchPlan, val reason: String) : LaunchResult
    data class Failed(val message: String) : LaunchResult
}

/**
 * 启动编排：构建命令 -> 选择 Java -> 交给运行后端。
 *
 * 关于后端：FCL 能跑 Java 版，是因为它带了 Amethyst-Android（PojavLauncher 后端的
 * JVM + OpenGL 转译层，包含 libjvm.so、LWJGL 的安卓移植等原生库）。这些不是普通
 * Kotlin 代码能替代的部分，所以 EchoCraft 把后端做成插件式接口：
 * 只要有一个实现了 [LaunchBridge] 契约的模块（类名见 [BackendProbe]）被引入，
 * 就能直接启动；没有后端时，启动器仍可完成安装、版本管理、命令构建，并把完整命令行
 * 输出到日志，方便排查或对接。
 */
class GameLauncher(
    private val gameDirProvider: () -> java.io.File,
    private val settingsProvider: () -> LauncherSettings,
    private val javaManager: JavaManager,
    private val commandBuilder: LaunchCommandBuilder,
) {

    fun buildPlan(
        versionId: String,
        account: Account,
        runtimes: List<JavaRuntime>,
        explicitJava: String?,
    ): Result<LaunchPlan> = runCatching {
        val settings = settingsProvider()
        val required = com.echocraft.launcher.domain.VersionResolver(gameDirProvider)
            .resolve(versionId)?.meta?.javaVersion?.majorVersion ?: 8
        val javaPath = when {
            !explicitJava.isNullOrBlank() -> explicitJava
            !settings.javaPath.isBlank() -> settings.javaPath
            settings.autoSelectJava -> javaManager.pickFor(required, runtimes)?.let {
                javaManager.javaExecutable(it).absolutePath
            } ?: "java"
            else -> "java"
        }
        commandBuilder.build(versionId, account, settings, javaPath)
    }

    suspend fun launch(versionId: String, account: Account, runtimes: List<JavaRuntime>): LaunchResult {
        val plan = buildPlan(versionId, account, runtimes, null).getOrElse { error ->
            return LaunchResult.Failed("构建启动命令失败：${error.message}")
        }
        EchoLog.i("Launcher", "启动命令:\n${plan.prettyCommand()}")
        val bridgeClass = BackendProbe.find()
            ?: return LaunchResult.PlanReady(
                plan = plan,
                reason = "未检测到游戏运行后端（Amethyst / Pojav 原生库）。启动命令已构建完成，可查看日志。",
            )
        return runCatching {
            val clazz = Class.forName(bridgeClass)
            val instance = runCatching { clazz.getDeclaredConstructor().newInstance() }.getOrNull()
            val method = clazz.methods.firstOrNull { it.name == "launch" && it.parameterCount == 1 }
                ?: return LaunchResult.Failed("后端 $bridgeClass 缺少 launch(command) 方法")
            val command = plan.commandLine()
            val receiver = instance ?: clazz.getField("INSTANCE").get(null)
            method.invoke(receiver, command)
            LaunchResult.Started(bridgeClass)
        }.getOrElse { error ->
            EchoLog.e("Launcher", "后端启动失败", error)
            LaunchResult.Failed("后端启动失败：${error.message}")
        }
    }
}

/**
 * 后端探测。约定任何后端模块只要提供下面任一全限定类名并提供
 * `launch(List<String>)` 静态或实例方法，就能被启动器接管。
 */
object BackendProbe {

    private val CANDIDATES = listOf(
        "com.echocraft.runtime.EchoLaunchBridge",
        "net.kdt.pojavlaunch.EchoCraftBridge",
    )

    fun find(): String? = CANDIDATES.firstOrNull { name ->
        runCatching { Class.forName(name) }.isSuccess
    }

    val displayName: String
        get() = when (find()) {
            "com.echocraft.runtime.EchoLaunchBridge" -> "Amethyst 后端"
            "net.kdt.pojavlaunch.EchoCraftBridge" -> "PojavLauncher 后端"
            else -> "未安装运行后端"
        }

    val available: Boolean get() = find() != null
}

/** 后端需要实现的契约（文档用，运行时通过反射调用同名方法）。 */
interface LaunchBridge {
    fun launch(command: List<String>)
}
