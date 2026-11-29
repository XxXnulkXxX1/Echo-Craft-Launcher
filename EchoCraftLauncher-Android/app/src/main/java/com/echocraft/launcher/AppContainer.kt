package com.echocraft.launcher

import android.content.Context
import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.domain.AccountRepository
import com.echocraft.launcher.domain.ContentScanner
import com.echocraft.launcher.domain.GameLauncher
import com.echocraft.launcher.domain.JavaManager
import com.echocraft.launcher.domain.LaunchCommandBuilder
import com.echocraft.launcher.domain.SettingsRepository
import com.echocraft.launcher.domain.VersionInstaller
import com.echocraft.launcher.domain.VersionResolver
import com.echocraft.launcher.domain.VersionScanner
import com.echocraft.launcher.domain.auth.MicrosoftAuthService
import com.echocraft.launcher.domain.modpack.ModpackInstaller
import com.echocraft.launcher.domain.modpack.ModrinthClient
import com.echocraft.launcher.domain.skin.SkinRepository
import com.echocraft.launcher.net.Downloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * 手写依赖容器。工程规模不大，用不到 Hilt，显式构造反而更容易追踪每个仓库依赖谁。
 */
class AppContainer(context: Context) {

    /** 应用上下文，供读文件选择器等场景使用。 */
    val appContext: Context = context.applicationContext

    val settingsRepository = SettingsRepository(appContext)
    val accountRepository = AccountRepository(appContext)
    val skinRepository = SkinRepository(appContext)

    val versionScanner = VersionScanner { gameDir() }
    val resolver = VersionResolver { gameDir() }
    val javaManager = JavaManager { gameDir() }
    val contentScanner = ContentScanner({ gameDir() }, { settingsRepository.settings.value })
    val installer = VersionInstaller({ gameDir() }) { source -> Downloader(source) }
    val microsoftAuth = MicrosoftAuthService()
    val modrinth = ModrinthClient()
    val modpackInstaller = ModpackInstaller(
        gameDirProvider = { gameDir() },
        versions = versionScanner,
        versionInstaller = installer,
        downloaderProvider = { source -> Downloader(source) },
    )
    val commandBuilder = LaunchCommandBuilder({ gameDir() }, resolver)
    val gameLauncher = GameLauncher(
        gameDirProvider = { gameDir() },
        settingsProvider = { settingsRepository.settings.value },
        javaManager = javaManager,
        commandBuilder = commandBuilder,
    )

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun gameDir(): File = settingsRepository.gameDir()

    fun prepareLogFile() {
        val dir = gameDir()
        dir.mkdirs()
        EchoLog.logFile = File(dir, "logs/launcher.log")
    }
}
