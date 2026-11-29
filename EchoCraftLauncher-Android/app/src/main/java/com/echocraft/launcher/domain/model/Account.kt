package com.echocraft.launcher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class AccountType { OFFLINE, MICROSOFT }

@Serializable
data class Account(
    val username: String = "",
    val uuid: String = "",
    val type: AccountType = AccountType.OFFLINE,
    /** 微软账户的 accessToken，离线账户为空。 */
    val accessToken: String? = null,
    /** 微软账户刷新令牌，用于 accessToken 过期后静默续期。 */
    val refreshToken: String? = null,
    val skinModel: String = "classic",
    /** 正版皮肤贴图地址（登录时从正版档案里取），离线账户为空。 */
    val skinUrl: String? = null,
) {
    val isOffline: Boolean get() = type == AccountType.OFFLINE
    val displayType: String get() = if (isOffline) "离线账户" else "微软账户"
}

@Serializable
data class AccountStore(
    val accounts: List<Account> = emptyList(),
    val selectedUuid: String? = null,
) {
    val selected: Account?
        get() = accounts.firstOrNull { it.uuid == selectedUuid } ?: accounts.firstOrNull()
}

enum class GameRenderer(val label: String, val description: String) {
    VIRGL("VirGL", "通用 GL 转译，兼容性最好"),
    ZINK("Zink", "Vulkan 上的 OpenGL，性能更好"),
    MG("MG", "适用于部分 Mali GPU"),
    VULKAN("Vulkan Mod", "需要安装 Vulkan 模组"),
}

@Serializable
data class LauncherSettings(
    /** 游戏根目录；留空则使用默认目录。 */
    val gameDir: String = "",
    /** 指定 Java 可执行文件；为空表示按版本自动选择。 */
    val javaPath: String = "",
    val autoSelectJava: Boolean = true,
    val globalMemoryMb: Int = 2048,
    val autoMemory: Boolean = true,
    /** 每个版本使用独立目录（版本隔离）。 */
    val isolatedGameDir: Boolean = true,
    val renderer: GameRenderer = GameRenderer.VIRGL,
    /** 自定义分辨率，0 表示跟随屏幕。 */
    val resolutionWidth: Int = 0,
    val resolutionHeight: Int = 0,
    val downloadSource: DownloadSourceSetting = DownloadSourceSetting.BMCLAPI,
    val maxConcurrentDownloads: Int = 8,
    /** 下载完整资源文件（声音、语言等）。关闭时只安装必须的索引与库。 */
    val downloadAssets: Boolean = true,
    val fullscreen: Boolean = false,
    /** 微软登录用的 Azure 应用(客户端)ID，需自行注册后填入。 */
    val msClientId: String = "",
    val lastVersionId: String? = null,
    val firstLaunchDone: Boolean = false,
)

@Serializable
enum class DownloadSourceSetting {
    BMCLAPI,
    OFFICIAL,
}

data class JavaRuntime(
    val path: String,
    val version: String,
    val architecture: String,
    val isBundled: Boolean,
) {
    val displayName: String get() = "Java $version · $architecture"
}
