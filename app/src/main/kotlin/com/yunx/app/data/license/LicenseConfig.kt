package com.yunx.app.data.license

/**
 * 卡密验证配置。
 *
 * [DEFAULT_BASE_URL] 是默认自建后端地址；激活页也允许临时填写/修改服务器地址，
 * 这样后端域名变更时不必重新发版。正式分发前建议把这里改成你的真实 HTTPS 域名。
 */
object LicenseConfig {
    const val PREFS_NAME = "yunx_license"

    const val DEFAULT_BASE_URL = "https://license.yunx.example.com"

    const val ACTIVATE_PATH = "/api/license/activate"
    const val VERIFY_PATH = "/api/license/verify"

    /** 已激活但暂时连不上服务器时，允许离线宽限 7 天；超过后必须重新联网校验。 */
    const val OFFLINE_GRACE_MILLIS = 7L * 24 * 60 * 60 * 1000
}
