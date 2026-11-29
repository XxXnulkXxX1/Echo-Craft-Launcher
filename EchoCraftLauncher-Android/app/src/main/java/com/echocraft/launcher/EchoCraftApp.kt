package com.echocraft.launcher

import android.app.Application
import com.echocraft.launcher.core.EchoLog

class EchoCraftApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.prepareLogFile()
        EchoLog.i("EchoCraft", "启动器初始化完成，游戏目录: ${container.gameDir().absolutePath}")
    }
}
