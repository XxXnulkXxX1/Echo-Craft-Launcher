package com.echocraft.launcher.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** 统一响应包装：需要读取错误体（如 OAuth 的 authorization_pending）时用 Raw 系列方法。 */
data class EchoResponse(val code: Int, val body: String) {
    val ok: Boolean get() = code in 200..299
}

private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

/**
 * 统一的 HTTP 入口。启动器所有网络请求都走这里，便于统一 UA、超时与重试策略。
 */
object Http {

    const val USER_AGENT = "EchoCraftLauncher/1.0.0 (Android)"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} @ $url")
                response.body?.string() ?: throw IOException("空响应 @ $url")
            }
        } catch (t: Throwable) {
            throw IOException("请求失败: $url (${t.message})", t)
        }
    }

    suspend fun getRaw(url: String, headers: Map<String, String> = emptyMap()): EchoResponse =
        execute(
            Request.Builder().url(url).apply {
                header("User-Agent", USER_AGENT)
                headers.forEach { (k, v) -> header(k, v) }
            }.build(),
        )

    suspend fun postForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
    ): EchoResponse {
        val body = FormBody.Builder().apply {
            form.forEach { (k, v) -> add(k, v) }
        }.build()
        return execute(
            Request.Builder().url(url).apply {
                header("User-Agent", USER_AGENT)
                headers.forEach { (k, v) -> header(k, v) }
            }.post(body).build(),
        )
    }

    suspend fun postJson(
        url: String,
        json: String,
        headers: Map<String, String> = emptyMap(),
    ): EchoResponse = execute(
        Request.Builder().url(url).apply {
            header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> header(k, v) }
        }.post(json.toRequestBody(JSON_MEDIA)).build(),
    )

    private suspend fun execute(request: Request): EchoResponse = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                EchoResponse(response.code, response.body?.string().orEmpty())
            }
        } catch (t: Throwable) {
            throw IOException("请求失败: ${request.url} (${t.message})", t)
        }
    }
}
