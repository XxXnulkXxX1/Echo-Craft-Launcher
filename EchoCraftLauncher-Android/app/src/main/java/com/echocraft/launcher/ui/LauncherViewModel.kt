package com.echocraft.launcher.ui

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.echocraft.launcher.AppContainer
import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.domain.BackendProbe
import com.echocraft.launcher.domain.ContentScanner
import com.echocraft.launcher.domain.LaunchResult
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.JavaRuntime
import com.echocraft.launcher.domain.model.LauncherSettings
import com.echocraft.launcher.domain.model.LocalVersion
import com.echocraft.launcher.domain.model.RemoteVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class InstallUiState(
    val versionId: String,
    val stage: String = "准备中",
    val fraction: Float = 0f,
    val detail: String = "",
    val running: Boolean = true,
    val finished: Boolean = false,
    val error: String? = null,
    val logs: List<String> = emptyList(),
)

data class LaunchUiState(
    val versionId: String,
    val running: Boolean = true,
    val lines: List<String> = emptyList(),
    val status: String = "正在准备启动…",
    val plan: String? = null,
    val success: Boolean = false,
)

/** 微软设备码登录的界面状态。 */
data class MsLoginUiState(
    val code: String = "",
    val uri: String = "https://microsoft.com/link",
    val message: String = "正在申请设备码…",
    val running: Boolean = true,
    val error: String? = null,
    val accountName: String? = null,
)

/** Modrinth 整合包浏览状态。 */
data class ModpackUiState(
    val query: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val hits: List<com.echocraft.launcher.domain.modpack.ModrinthHit> = emptyList(),
)

/**
 * 单一 ViewModel 覆盖所有页面：启动器的状态高度共享（版本、账户、设置、安装进度），
 * 拆多个 VM 只会增加同步成本。
 */
class LauncherViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<LauncherSettings> = container.settingsRepository.settings
    val accounts = container.accountRepository.store

    private val _versions = MutableStateFlow<List<LocalVersion>>(emptyList())
    val versions = _versions.asStateFlow()

    private val _runtimes = MutableStateFlow<List<JavaRuntime>>(emptyList())
    val runtimes = _runtimes.asStateFlow()

    private val _remoteVersions = MutableStateFlow<List<RemoteVersion>>(emptyList())
    val remoteVersions = _remoteVersions.asStateFlow()

    private val _remoteLoading = MutableStateFlow(false)
    val remoteLoading = _remoteLoading.asStateFlow()

    private val _remoteError = MutableStateFlow<String?>(null)
    val remoteError = _remoteError.asStateFlow()

    private val _installState = MutableStateFlow<InstallUiState?>(null)
    val installState = _installState.asStateFlow()

    private val _launchState = MutableStateFlow<LaunchUiState?>(null)
    val launchState = _launchState.asStateFlow()

    private val _selectedVersionId = MutableStateFlow<String?>(null)
    val selectedVersionId = _selectedVersionId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    /** 内容目录变更计数，用于让内容页在删除后重新扫描。 */
    private val _contentRefresh = MutableStateFlow(0)
    val contentRefresh = _contentRefresh.asStateFlow()

    private val _msLogin = MutableStateFlow<MsLoginUiState?>(null)
    val msLogin = _msLogin.asStateFlow()

    private val _modpacks = MutableStateFlow(ModpackUiState())
    val modpacks = _modpacks.asStateFlow()

    private var msJob: Job? = null

    /** 皮肤：当前选择 + 解码好的贴图。 */
    val skin = container.skinRepository.state
    private val _skinBitmap = MutableStateFlow<ImageBitmap?>(null)
    val skinBitmap = _skinBitmap.asStateFlow()

    private val _storagePath = MutableStateFlow(container.gameDir().absolutePath)
    val storagePath = _storagePath.asStateFlow()

    private var installJob: Job? = null
    private var launchJob: Job? = null

    init {
        refreshVersions()
        refreshRuntimes()
        _selectedVersionId.value = settings.value.lastVersionId
        reloadSkin()
    }

    // ---------------- 皮肤 ----------------

    fun reloadSkin() {
        viewModelScope.launch {
            _skinBitmap.value = container.skinRepository.loadBitmap()
        }
    }

    fun importSkin(uri: android.net.Uri) {
        viewModelScope.launch {
            container.skinRepository.importFrom(uri, container.appContext.contentResolver)
                .onSuccess { state ->
                    reloadSkin()
                    _message.value = "皮肤已导入（${if (state.slim) "纤细" else "经典"}模型）"
                }
                .onFailure { error ->
                    _message.value = error.message ?: "导入皮肤失败"
                }
        }
    }

    /** 切回当前账户的正版皮肤；账户是离线类型或没拉取到皮肤时给出提示。 */
    fun useAccountSkin() {
        val account = accounts.value.selected
        if (account == null) {
            _message.value = "先添加一个账户"
            return
        }
        val url = account.skinUrl
        if (url.isNullOrBlank()) {
            _message.value = if (account.type == com.echocraft.launcher.domain.model.AccountType.MICROSOFT) {
                "这个正版账户没有读到皮肤，重新登录试一次"
            } else {
                "离线账户没有正版皮肤，可以自己导入一张"
            }
            return
        }
        container.skinRepository.useAccountSkin(
            url = url,
            slim = account.skinModel.equals("slim", true),
            owner = account.username,
        )
        reloadSkin()
        _message.value = "已切换到 ${account.username} 的正版皮肤"
    }

    fun useDefaultSkin() {
        container.skinRepository.useDefault()
        reloadSkin()
    }

    fun setSkinSlim(slim: Boolean) {
        container.skinRepository.toggleSlim(slim)
        reloadSkin()
    }

    fun refreshVersions() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { container.versionScanner.scan() }
            _versions.value = list
            val current = _selectedVersionId.value
            if (current == null || list.none { it.id == current }) {
                _selectedVersionId.value = list.firstOrNull()?.id
            }
            _storagePath.value = container.gameDir().absolutePath
        }
    }

    fun refreshRuntimes() {
        viewModelScope.launch {
            _runtimes.value = withContext(Dispatchers.IO) { container.javaManager.scan() }
        }
    }

    fun refreshRemoteVersions() {
        if (_remoteLoading.value) return
        viewModelScope.launch {
            _remoteLoading.value = true
            _remoteError.value = null
            runCatching {
                withContext(Dispatchers.IO) {
                    container.installer.fetchManifest(settings.value.downloadSource.toSource())
                }
            }.onSuccess { manifest ->
                _remoteVersions.value = manifest.versions
            }.onFailure { error ->
                EchoLog.e("Remote", "拉取版本清单失败", error)
                _remoteError.value = error.message ?: "网络请求失败"
            }
            _remoteLoading.value = false
        }
    }

    fun selectVersion(id: String) {
        _selectedVersionId.value = id
        container.settingsRepository.update { it.copy(lastVersionId = id) }
    }

    fun install(versionId: String) {
        if (installJob?.isActive == true) {
            _message.value = "已有安装任务在进行中"
            return
        }
        installJob = viewModelScope.launch {
            _installState.value = InstallUiState(versionId = versionId)
            val logs = ArrayDeque<String>()
            runCatching {
                withContext(Dispatchers.IO) {
                    container.installer.install(
                        versionId = versionId,
                        settings = settings.value,
                        onProgress = { progress ->
                            val current = _installState.value
                            if (current != null) {
                                _installState.value = current.copy(
                                    stage = progress.stage,
                                    fraction = progress.fraction,
                                    detail = progress.detail,
                                )
                            }
                        },
                        log = { line ->
                            logs.addLast(line)
                            _installState.value = _installState.value?.copy(
                                logs = logs.takeLast(60),
                                detail = line,
                            )
                        },
                    )
                }
            }.onSuccess {
                _installState.value = _installState.value?.copy(
                    stage = "安装完成",
                    fraction = 1f,
                    running = false,
                    finished = true,
                )
                refreshVersions()
                selectVersion(versionId)
                _message.value = "$versionId 安装完成"
            }.onFailure { error ->
                EchoLog.e("Installer", "安装失败", error)
                _installState.value = _installState.value?.copy(
                    running = false,
                    finished = false,
                    error = error.message ?: "安装失败",
                )
            }
        }
    }

    fun cancelInstall() {
        installJob?.cancel()
        installJob = null
        _installState.value = _installState.value?.copy(running = false, error = "已取消安装")
    }

    fun dismissInstall() {
        if (installJob?.isActive != true) _installState.value = null
    }

    fun launch(versionId: String) {
        if (launchJob?.isActive == true) {
            _message.value = "游戏正在启动中"
            return
        }
        val account = accounts.value.selected
        if (account == null) {
            _message.value = "请先添加一个账户"
            return
        }
        launchJob = viewModelScope.launch {
            _launchState.value = LaunchUiState(versionId = versionId, status = "正在检查版本文件…")
            val local = _versions.value.firstOrNull { it.id == versionId }
            if (local == null || !local.installed) {
                _launchState.value = LaunchUiState(
                    versionId = versionId,
                    running = false,
                    status = "版本未安装完整，请先点击右上角下载核心文件",
                )
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                container.gameLauncher.launch(versionId, account, _runtimes.value)
            }
            val lines = EchoLog.snapshot()
            when (result) {
                is LaunchResult.Started -> _launchState.value = LaunchUiState(
                    versionId = versionId,
                    running = false,
                    lines = lines,
                    status = "已交给 ${result.backend} 启动",
                    success = true,
                )

                is LaunchResult.PlanReady -> _launchState.value = LaunchUiState(
                    versionId = versionId,
                    running = false,
                    lines = lines,
                    status = result.reason,
                    plan = result.plan.prettyCommand(),
                    success = false,
                )

                is LaunchResult.Failed -> _launchState.value = LaunchUiState(
                    versionId = versionId,
                    running = false,
                    lines = lines,
                    status = result.message,
                    success = false,
                )
            }
        }
    }

    fun dismissLaunch() {
        if (launchJob?.isActive != true) _launchState.value = null
    }

    fun addOfflineAccount(name: String) {
        container.accountRepository.addOffline(name)
            .onSuccess { _message.value = "已添加离线账户 ${it.username}" }
            .onFailure { _message.value = it.message ?: "添加失败" }
    }

    fun selectAccount(uuid: String) = container.accountRepository.select(uuid)

    fun removeAccount(uuid: String) = container.accountRepository.remove(uuid)

    // ---------------- 微软账户登录 ----------------

    fun startMicrosoftLogin() {
        val clientId = settings.value.msClientId.trim()
        if (clientId.isBlank()) {
            _message.value = "请先在 设置 → 微软账户 里填写 Azure 应用 Client ID"
            return
        }
        msJob?.cancel()
        msJob = viewModelScope.launch {
            _msLogin.value = MsLoginUiState()
            runCatching {
                val deviceCode = withContext(Dispatchers.IO) {
                    container.microsoftAuth.requestDeviceCode(clientId)
                }
                _msLogin.value = MsLoginUiState(
                    code = deviceCode.userCode,
                    uri = deviceCode.verificationUri.ifBlank { "https://microsoft.com/link" },
                    message = "请在浏览器打开链接并输入下方的验证码",
                    running = true,
                )
                val token = container.microsoftAuth.awaitToken(clientId, deviceCode) { status ->
                    _msLogin.value = _msLogin.value?.copy(message = status)
                }
                _msLogin.value = _msLogin.value?.copy(message = "正在验证 Xbox 与 Minecraft 账户…")
                val accessToken = token.accessToken ?: error("微软返回的令牌为空")
                container.microsoftAuth.loginWithXbox(accessToken, token.refreshToken)
            }.onSuccess { account ->
                container.accountRepository.upsert(account)
                // 正版档案里带皮肤地址时自动换上，省得再手动点一次
                account.skinUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    container.skinRepository.useAccountSkin(
                        url = url,
                        slim = account.skinModel.equals("slim", true),
                        owner = account.username,
                    )
                    reloadSkin()
                }
                _msLogin.value = _msLogin.value?.copy(
                    running = false,
                    message = "登录成功，已切换为 ${account.username}",
                    accountName = account.username,
                )
                _message.value = "微软账户 ${account.username} 已登录"
            }.onFailure { error ->
                EchoLog.e("Microsoft", "微软登录失败", error)
                _msLogin.value = _msLogin.value?.copy(
                    running = false,
                    error = error.message ?: "登录失败",
                )
            }
        }
    }

    fun dismissMsLogin() {
        if (msJob?.isActive != true) _msLogin.value = null
    }

    fun cancelMsLogin() {
        msJob?.cancel()
        msJob = null
        _msLogin.value = null
    }

    // ---------------- Modrinth 整合包 ----------------

    fun searchModpacks(query: String) {
        if (_modpacks.value.loading) return
        viewModelScope.launch {
            _modpacks.value = _modpacks.value.copy(query = query, loading = true, error = null)
            runCatching {
                withContext(Dispatchers.IO) { container.modrinth.searchModpacks(query) }
            }.onSuccess { result ->
                _modpacks.value = _modpacks.value.copy(loading = false, hits = result.hits)
            }.onFailure { error ->
                EchoLog.e("Modrinth", "搜索失败", error)
                _modpacks.value = _modpacks.value.copy(
                    loading = false,
                    error = error.message ?: "搜索失败",
                )
            }
        }
    }

    fun installModpack(hit: com.echocraft.launcher.domain.modpack.ModrinthHit) {
        if (installJob?.isActive == true) {
            _message.value = "已有安装任务在进行中"
            return
        }
        installJob = viewModelScope.launch {
            _installState.value = InstallUiState(versionId = hit.title)
            val logs = ArrayDeque<String>()
            runCatching {
                withContext(Dispatchers.IO) {
                    container.modpackInstaller.install(
                        project = hit,
                        client = container.modrinth,
                        settings = settings.value,
                        onProgress = { progress ->
                            _installState.value = _installState.value?.copy(
                                stage = progress.stage,
                                fraction = progress.fraction,
                                detail = progress.detail,
                            )
                        },
                        log = { line ->
                            logs.addLast(line)
                            _installState.value = _installState.value?.copy(
                                logs = logs.takeLast(60),
                                detail = line,
                            )
                        },
                    )
                }
            }.onSuccess { instance ->
                _installState.value = _installState.value?.copy(
                    stage = "安装完成",
                    fraction = 1f,
                    running = false,
                    finished = true,
                )
                refreshVersions()
                selectVersion(instance)
                _message.value = "整合包已安装：$instance"
            }.onFailure { error ->
                EchoLog.e("Modpack", "安装失败", error)
                _installState.value = _installState.value?.copy(
                    running = false,
                    finished = false,
                    error = error.message ?: "整合包安装失败",
                )
            }
        }
    }

    val currentAccount: Account?
        get() = accounts.value.selected

    fun updateSettings(block: (LauncherSettings) -> LauncherSettings) {
        container.settingsRepository.update(block)
        _storagePath.value = container.gameDir().absolutePath
        container.prepareLogFile()
        refreshRuntimes()
    }

    fun backendName(): String = BackendProbe.displayName

    fun backendAvailable(): Boolean = BackendProbe.available

    suspend fun contentEntries(
        category: ContentScanner.Category,
        versionId: String?,
    ): List<com.echocraft.launcher.domain.model.ContentEntry> = withContext(Dispatchers.IO) {
        container.contentScanner.list(category, versionId)
    }

    fun contentDir(category: ContentScanner.Category, versionId: String?): String =
        container.contentScanner.baseDir(versionId).resolve(category.folder).absolutePath

    fun deleteContent(entry: com.echocraft.launcher.domain.model.ContentEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching { entry.file.deleteRecursively() }.getOrDefault(false)
            _message.value = if (ok) "已删除 ${entry.name}" else "删除失败：${entry.name}"
            _contentRefresh.value = _contentRefresh.value + 1
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun setMessage(text: String) {
        _message.value = text
    }

    fun verifyGameDir(): Boolean {
        val dir: File = container.gameDir()
        val ok = dir.exists() || dir.mkdirs()
        if (!ok) _message.value = "无法创建游戏目录：${dir.absolutePath}"
        return ok
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LauncherViewModel::class.java)) {
                        "Unknown ViewModel $modelClass"
                    }
                    return LauncherViewModel(container) as T
                }
            }
    }
}

private fun com.echocraft.launcher.domain.model.DownloadSourceSetting.toSource(): com.echocraft.launcher.net.DownloadSource =
    when (this) {
        com.echocraft.launcher.domain.model.DownloadSourceSetting.BMCLAPI ->
            com.echocraft.launcher.net.DownloadSource.BMCLAPI

        com.echocraft.launcher.domain.model.DownloadSourceSetting.OFFICIAL ->
            com.echocraft.launcher.net.DownloadSource.OFFICIAL
    }
