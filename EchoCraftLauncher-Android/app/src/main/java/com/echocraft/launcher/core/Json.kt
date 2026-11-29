package com.echocraft.launcher.core

import kotlinx.serialization.json.Json

/**
 * 全局 JSON 配置。
 *
 * 我的世界版本清单里有大量随版本变化的可选字段（natives、rules、arguments 等），
 * 因此统一开启 ignoreUnknownKeys，避免旧版清单解析直接抛异常。
 */
val McJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    coerceInputValues = true
    explicitNulls = false
}

inline fun <reified T> decodeOrNull(text: String): T? =
    runCatching { McJson.decodeFromString<T>(text) }.getOrNull()

fun String?.orDash(): String = if (this.isNullOrBlank()) "—" else this
