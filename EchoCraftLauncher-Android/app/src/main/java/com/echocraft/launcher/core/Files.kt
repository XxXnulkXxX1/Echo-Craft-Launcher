package com.echocraft.launcher.core

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

fun File.child(vararg parts: String): File = parts.fold(this) { acc, part -> File(acc, part) }

fun File.ensureDir(): File {
    if (!exists()) mkdirs()
    return this
}

fun File.ensureParent(): File {
    parentFile?.ensureDir()
    return this
}

fun File.sizeSafe(): Long = if (exists()) length() else 0L

fun File.readTextSafe(): String? = runCatching { readText() }.getOrNull()

fun Long.readableSize(): String {
    if (this < 1024) return "$this B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = this.toDouble()
    var index = -1
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

fun sha1Of(file: File): String = file.inputStream().use { it.sha1Hex() }

fun InputStream.sha1Hex(): String {
    val digest = MessageDigest.getInstance("SHA-1")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = read(buffer)
        if (read <= 0) break
        digest.update(buffer, 0, read)
    }
    return digest.digest().toHex()
}

/** 我的世界离线模式 UUID：由用户名做 MD5 得到，和原版离线登录算法一致。 */
fun offlineUuid(name: String): String {
    val digest = MessageDigest.getInstance("MD5").digest("OfflinePlayer:$name".toByteArray())
    val hex = digest.toHex()
    return buildString {
        append(hex.substring(0, 8)).append('-')
        append(hex.substring(8, 12)).append('-')
        append('3').append(hex.substring(13, 16)).append('-')
        append(hex[16]).append(hex.substring(17, 20)).append('-')
        append(hex.substring(20, 32))
    }
}

fun ByteArray.toHex(): String {
    val out = StringBuilder(size * 2)
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        if (value < 0x10) out.append('0')
        out.append(Integer.toHexString(value))
    }
    return out.toString()
}

fun String.md5(): String =
    MessageDigest.getInstance("MD5").digest(toByteArray()).toHex()

fun File.deleteQuietly() {
    runCatching { delete() }
}

fun File.copyInto(file: File, overwrite: Boolean = true) {
    file.ensureParent()
    if (file.exists() && !overwrite) return
    inputStream().use { input -> file.outputStream().use { output -> input.copyTo(output) } }
}
