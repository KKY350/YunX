package com.yunx.app.data.license

/**
 * 本地保存的授权状态。
 *
 * @param expiresAt 服务端返回的到期时间（epoch 毫秒）；0 表示永久卡。
 * @param lastVerifiedAt 最近一次成功联网校验时间，用于离线宽限。
 */
data class LicenseState(
    val cardKey: String,
    val token: String,
    val deviceId: String,
    val plan: String,
    val expiresAt: Long,
    val lastVerifiedAt: Long,
    val serverBaseUrl: String
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAt > 0L && expiresAt <= now

    /** 本地是否还能进入应用：有令牌、未到期、且最近联网校验仍在宽限期内。 */
    fun isLocallyUsable(now: Long = System.currentTimeMillis()): Boolean {
        if (token.isBlank() || isExpired(now)) return false
        if (lastVerifiedAt <= 0L) return false
        return now - lastVerifiedAt <= LicenseConfig.OFFLINE_GRACE_MILLIS
    }
}

sealed interface LicenseResult {
    data class Success(val state: LicenseState) : LicenseResult
    data class Invalid(val message: String) : LicenseResult
    data class NetworkError(val message: String) : LicenseResult
}
