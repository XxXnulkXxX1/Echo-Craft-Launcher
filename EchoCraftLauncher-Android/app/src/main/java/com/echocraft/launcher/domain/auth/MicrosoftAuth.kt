package com.echocraft.launcher.domain.auth

import com.echocraft.launcher.core.EchoLog
import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.AccountType
import com.echocraft.launcher.net.Http
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceCode(
    @SerialName("device_code") val deviceCode: String = "",
    @SerialName("user_code") val userCode: String = "",
    @SerialName("verification_uri") val verificationUri: String = "",
    @SerialName("expires_in") val expiresIn: Int = 900,
    val interval: Int = 5,
    val message: String = "",
)

@Serializable
data class MsToken(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Int = 0,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
)

@Serializable
private data class XblRequest(val Properties: XblProperties, val RelyingParty: String, val TokenType: String = "JWT")

@Serializable
private data class XblProperties(
    val AuthMethod: String = "RPS",
    val SiteName: String = "user.auth.xboxlive.com",
    val RpsTicket: String,
)

@Serializable
private data class XstsRequest(val Properties: XstsProperties, val RelyingParty: String, val TokenType: String = "JWT")

@Serializable
private data class XstsProperties(
    val SandboxId: String = "RETAIL",
    val UserTokens: List<String>,
)

@Serializable
private data class XboxResponse(
    val Token: String = "",
    val DisplayClaims: DisplayClaims = DisplayClaims(),
)

@Serializable
private data class DisplayClaims(val xui: List<Xui> = emptyList())

@Serializable
private data class Xui(val uhs: String = "")

@Serializable
private data class McLoginRequest(val identityToken: String)

@Serializable
private data class McLoginResponse(
    @SerialName("access_token") val accessToken: String = "",
    val username: String = "",
)

@Serializable
data class McProfile(
    val id: String = "",
    val name: String = "",
    val skins: List<McSkin> = emptyList(),
)

@Serializable
data class McSkin(val state: String = "ACTIVE", val url: String = "")

/**
 * 微软账户登录（设备码流程），完整走通四步：
 *
 * 1. Microsoft OAuth 设备码   → 用户在 microsoft.com/link 输入 code
 * 2. Xbox Live 认证 (XBL)     → 拿到 Xbox token
 * 3. XSTS 授权                → 拿到 userhash(uhs) + xsts token
 * 4. Minecraft 服务登录       → 拿 MC access_token，再取正版档案（id / name / 皮肤）
 *
 * 需要在 Azure 门户注册一个「移动和桌面应用」，把应用程序(客户端)ID 填到设置里。
 * 这是唯一不能由启动器替你完成的步骤（客户端 ID 属于应用身份）。
 */
class MicrosoftAuthService {

    suspend fun requestDeviceCode(clientId: String): DeviceCode {
        require(clientId.isNotBlank()) { "未配置微软应用 Client ID，请先在设置里填写" }
        val response = Http.postForm(
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode",
            form = mapOf(
                "client_id" to clientId,
                "scope" to "XboxLive.signin offline_access",
            ),
        )
        if (!response.ok) error("获取设备码失败（HTTP ${response.code}）：${response.body.take(160)}")
        return McJson.decodeFromString(response.body)
    }

    /**
     * 轮询换取 token。authorization_pending 属正常状态，内部消化；
     * slow_down 会按规范延长轮询间隔。
     */
    suspend fun awaitToken(
        clientId: String,
        deviceCode: DeviceCode,
        onStatus: (String) -> Unit = {},
    ): MsToken {
        var interval = deviceCode.interval.coerceAtLeast(3)
        val deadline = System.currentTimeMillis() + deviceCode.expiresIn * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            val response = Http.postForm(
                "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
                form = mapOf(
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                    "client_id" to clientId,
                    "device_code" to deviceCode.deviceCode,
                ),
            )
            val token = runCatching { McJson.decodeFromString<MsToken>(response.body) }.getOrNull()
            if (token?.accessToken != null) {
                onStatus("微软授权完成，正在验证 Xbox 账户…")
                return token
            }
            when (token?.error) {
                "authorization_pending" -> onStatus("等待你在浏览器中确认…")
                "slow_down" -> interval += 5
                "expired_token" -> error("设备码已过期，请重新发起登录")
                "authorization_declined" -> error("你取消了微软授权")
                null -> error("登录失败（HTTP ${response.code}）：${response.body.take(160)}")
                else -> error("登录失败：${token.errorDescription ?: token.error}")
            }
        }
        error("等待授权超时，请重新发起登录")
    }

    /** XBL → XSTS → Minecraft，返回可直接用于启动的账户。 */
    suspend fun loginWithXbox(msAccessToken: String, refreshToken: String?): Account {
        val xblBody = McJson.encodeToString(
            XblRequest.serializer(),
            XblRequest(
                Properties = XblProperties(RpsTicket = "d=$msAccessToken"),
                RelyingParty = "http://auth.xboxlive.com",
            ),
        )
        val xblResponse = Http.postJson(
            "https://user.auth.xboxlive.com/user/authenticate",
            xblBody,
            headers = mapOf("Accept" to "application/json", "x-xbl-contract-version" to "1"),
        )
        if (!xblResponse.ok) error("Xbox Live 认证失败（HTTP ${xblResponse.code}）")
        val xbl = McJson.decodeFromString<XboxResponse>(xblResponse.body)

        val xstsBody = McJson.encodeToString(
            XstsRequest.serializer(),
            XstsRequest(
                Properties = XstsProperties(UserTokens = listOf(xbl.Token)),
                RelyingParty = "rp://api.minecraftservices.com/",
            ),
        )
        val xstsResponse = Http.postJson(
            "https://xsts.auth.xboxlive.com/xsts/authorize",
            xstsBody,
            headers = mapOf("Accept" to "application/json", "x-xbl-contract-version" to "1"),
        )
        if (!xstsResponse.ok) {
            error(
                when {
                    xstsResponse.body.contains("2148916233") -> "该微软账户还没有 Xbox 账户，请先在 xbox.com 创建"
                    xstsResponse.body.contains("2148916238") -> "该账户是未成年账户，需要家长账户授权"
                    else -> "XSTS 授权失败（HTTP ${xstsResponse.code}）"
                },
            )
        }
        val xsts = McJson.decodeFromString<XboxResponse>(xstsResponse.body)
        val uhs = xsts.DisplayClaims.xui.firstOrNull()?.uhs.orEmpty()

        val mcBody = McJson.encodeToString(
            McLoginRequest.serializer(),
            McLoginRequest(identityToken = "XBL3.0 x=$uhs;${xsts.Token}"),
        )
        val mcResponse = Http.postJson(
            "https://api.minecraftservices.com/authentication/login_with_xbox",
            mcBody,
            headers = mapOf("Accept" to "application/json"),
        )
        if (!mcResponse.ok) error("Minecraft 登录失败（HTTP ${mcResponse.code}）")
        val mc = McJson.decodeFromString<McLoginResponse>(mcResponse.body)

        val profileResponse = Http.getRaw(
            "https://api.minecraftservices.com/minecraft/profile",
            headers = mapOf("Authorization" to "Bearer ${mc.accessToken}"),
        )
        if (profileResponse.code == 404) error("该账户没有购买 Minecraft: Java 版")
        if (!profileResponse.ok) error("获取正版档案失败（HTTP ${profileResponse.code}）")
        val profile = McJson.decodeFromString<McProfile>(profileResponse.body)

        EchoLog.i("Microsoft", "微软登录成功: ${profile.name}")
        val activeSkin = profile.skins.firstOrNull { it.state.equals("ACTIVE", ignoreCase = true) }
            ?: profile.skins.firstOrNull()
        return Account(
            username = profile.name,
            uuid = formatUuid(profile.id),
            type = AccountType.MICROSOFT,
            accessToken = mc.accessToken,
            skinModel = "classic",
            refreshToken = refreshToken,
            skinUrl = activeSkin?.url?.ifBlank { null },
        )
    }

    private fun formatUuid(raw: String): String {
        val clean = raw.replace("-", "")
        if (clean.length != 32) return raw
        return buildString {
            append(clean, 0, 8).append('-')
            append(clean, 8, 12).append('-')
            append(clean, 12, 16).append('-')
            append(clean, 16, 20).append('-')
            append(clean, 20, 32)
        }
    }
}
