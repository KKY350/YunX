package com.yunx.app.data.license

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yunx.app.data.network.HttpClients
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * 卡密激活与校验仓库。
 *
 * 服务端协议见仓库根目录 `license-server/README.md`。客户端只保存服务端签发的 token，
 * 不把卡密校验规则写死在 APK 里；设备标识使用 ANDROID_ID 的 SHA-256，取不到时退化为
 * 应用私有 UUID。
 */
class LicenseRepository(private val context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(LicenseConfig.PREFS_NAME, Context.MODE_PRIVATE)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val deviceId: String = resolveDeviceId()

    var state: LicenseState? by mutableStateOf(loadState())
        private set

    var serverBaseUrl: String
        get() = prefs.getString(KEY_BASE_URL, LicenseConfig.DEFAULT_BASE_URL)
            .orEmpty()
            .trim()
            .trimEnd('/')
        set(value) {
            prefs.edit()
                .putString(KEY_BASE_URL, value.trim().trimEnd('/'))
                .apply()
        }

    /** 激活卡密；成功后 [state] 会更新，UI 自动从激活页切到主界面。 */
    suspend fun activate(cardKeyInput: String): LicenseResult = withContext(Dispatchers.IO) {
        val key = cardKeyInput.trim().uppercase().replace(Regex("\\s+"), "")
        if (key.isBlank()) return@withContext LicenseResult.Invalid("请输入卡密")

        val baseUrl = serverBaseUrl
        if (baseUrl.isBlank()) {
            return@withContext LicenseResult.Invalid("请先填写验证服务器地址")
        }

        val body = JSONObject()
            .put("cardKey", key)
            .put("deviceId", deviceId)
            .put("deviceName", deviceName())
            .put("appVersion", appVersion())
            .put("platform", "android")

        val request = Request.Builder()
            .url(baseUrl + LicenseConfig.ACTIVATE_PATH)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            HttpClients.apiClient().newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                if (json == null) {
                    return@withContext LicenseResult.NetworkError(
                        "验证服务器返回异常（HTTP ${response.code}）"
                    )
                }
                if (!response.isSuccessful || !json.optBoolean("ok", false)) {
                    return@withContext LicenseResult.Invalid(
                        json.optString("message").ifBlank { "卡密验证失败" }
                    )
                }

                val token = json.optString("token")
                if (token.isBlank()) {
                    return@withContext LicenseResult.Invalid("服务器未返回授权令牌")
                }

                val next = LicenseState(
                    cardKey = key,
                    token = token,
                    deviceId = deviceId,
                    plan = json.optString("plan", "standard").ifBlank { "standard" },
                    expiresAt = json.optLong("expiresAt", 0L),
                    lastVerifiedAt = System.currentTimeMillis(),
                    serverBaseUrl = baseUrl
                )
                saveState(next)
                LicenseResult.Success(next)
            }
        } catch (e: Exception) {
            LicenseResult.NetworkError(
                "无法连接验证服务器：${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    /** 启动时联网校验；服务端明确拒绝时清除本地授权，网络错误时保留离线宽限。 */
    suspend fun verify(): LicenseResult = withContext(Dispatchers.IO) {
        val current = state ?: return@withContext LicenseResult.Invalid("未激活")
        val baseUrl = current.serverBaseUrl.ifBlank { serverBaseUrl }
        if (baseUrl.isBlank()) {
            return@withContext LicenseResult.NetworkError("未配置验证服务器")
        }

        val body = JSONObject()
            .put("token", current.token)
            .put("deviceId", deviceId)

        val request = Request.Builder()
            .url(baseUrl + LicenseConfig.VERIFY_PATH)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            HttpClients.apiClient().newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                if (json == null) {
                    return@withContext LicenseResult.NetworkError(
                        "验证服务器返回异常（HTTP ${response.code}）"
                    )
                }
                if (!response.isSuccessful || !json.optBoolean("ok", false)) {
                    clear()
                    return@withContext LicenseResult.Invalid(
                        json.optString("message").ifBlank { "授权已失效" }
                    )
                }

                val next = current.copy(
                    plan = json.optString("plan", current.plan).ifBlank { current.plan },
                    expiresAt = json.optLong("expiresAt", current.expiresAt),
                    lastVerifiedAt = System.currentTimeMillis(),
                    serverBaseUrl = baseUrl
                )
                saveState(next)
                LicenseResult.Success(next)
            }
        } catch (e: Exception) {
            LicenseResult.NetworkError(
                "无法连接验证服务器：${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    fun verifyInBackground() {
        scope.launch { verify() }
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_CARD_KEY)
            .remove(KEY_TOKEN)
            .remove(KEY_DEVICE_ID)
            .remove(KEY_PLAN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_LAST_VERIFIED)
            .apply()
        state = null
    }

    private fun loadState(): LicenseState? {
        val token = prefs.getString(KEY_TOKEN, null).orEmpty()
        if (token.isBlank()) return null
        return LicenseState(
            cardKey = prefs.getString(KEY_CARD_KEY, "").orEmpty(),
            token = token,
            deviceId = prefs.getString(KEY_DEVICE_ID, deviceId).orEmpty(),
            plan = prefs.getString(KEY_PLAN, "standard").orEmpty(),
            expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L),
            lastVerifiedAt = prefs.getLong(KEY_LAST_VERIFIED, 0L),
            serverBaseUrl = prefs.getString(
                KEY_BASE_URL,
                LicenseConfig.DEFAULT_BASE_URL
            ).orEmpty().trimEnd('/')
        )
    }

    private fun saveState(next: LicenseState) {
        prefs.edit()
            .putString(KEY_CARD_KEY, next.cardKey)
            .putString(KEY_TOKEN, next.token)
            .putString(KEY_DEVICE_ID, next.deviceId)
            .putString(KEY_PLAN, next.plan)
            .putLong(KEY_EXPIRES_AT, next.expiresAt)
            .putLong(KEY_LAST_VERIFIED, next.lastVerifiedAt)
            .putString(KEY_BASE_URL, next.serverBaseUrl)
            .apply()
        state = next
    }

    private fun resolveDeviceId(): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty().trim()

        val raw = if (androidId.isNotEmpty()) {
            "android:$androidId"
        } else {
            val fallback = prefs.getString(KEY_FALLBACK_UUID, null)
                ?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also {
                    prefs.edit().putString(KEY_FALLBACK_UUID, it).apply()
                }
            "uuid:$fallback"
        }
        return sha256(raw)
    }

    private fun deviceName(): String = "${Build.BRAND} ${Build.MODEL}".trim()

    @Suppress("DEPRECATION")
    private fun appVersion(): String = runCatching {
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName
            .orEmpty()
    }.getOrDefault("")

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        const val KEY_BASE_URL = "server_base_url"
        const val KEY_CARD_KEY = "card_key"
        const val KEY_TOKEN = "token"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_PLAN = "plan"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_LAST_VERIFIED = "last_verified_at"
        const val KEY_FALLBACK_UUID = "fallback_uuid"
    }
}
