package com.echocraft.launcher.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 极简日志器：同时写入内存环形缓冲（供 UI 展示）和 gameDir/logs/launcher.log。
 */
object EchoLog {

    private const val MAX_LINES = 400
    private val lines = ArrayDeque<String>()
    private val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)

    @Volatile
    var logFile: java.io.File? = null

    fun i(tag: String, message: String) = append("I", tag, message)

    fun w(tag: String, message: String) = append("W", tag, message)

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        append("E", tag, message + (throwable?.let { " | ${it.javaClass.simpleName}: ${it.message}" } ?: ""))
    }

    @Synchronized
    private fun append(level: String, tag: String, message: String) {
        val line = "${formatter.format(Date())} $level/$tag: $message"
        lines.addLast(line)
        while (lines.size > MAX_LINES) lines.removeFirst()
        runCatching {
            logFile?.let { file ->
                file.parentFile?.mkdirs()
                file.appendText(line + "\n")
            }
        }
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    @Synchronized
    fun clear() = lines.clear()
}
