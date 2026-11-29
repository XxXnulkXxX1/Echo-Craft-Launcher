package com.echocraft.launcher.domain

import android.content.Context
import android.os.Environment
import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.domain.model.LauncherSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * 全局设置仓库。用 SharedPreferences + JSON 持久化，读写都是同步小对象，
 * 不需要引入数据库；设置项与 FCL 的“启动器设置/全局游戏设置”一一对应。
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("echo_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    val defaultGameDir: File
        get() = File(Environment.getExternalStorageDirectory(), "games/EchoCraft")

    fun gameDir(): File {
        val custom = _settings.value.gameDir
        return if (custom.isBlank()) defaultGameDir else File(custom)
    }

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY, McJson.encodeToString(LauncherSettings.serializer(), next)).apply()
    }

    private fun load(): LauncherSettings {
        val text = prefs.getString(KEY, null) ?: return LauncherSettings()
        return runCatching { McJson.decodeFromString(LauncherSettings.serializer(), text) }
            .getOrElse { LauncherSettings() }
    }

    private companion object {
        const val KEY = "settings_json"
    }
}
