package com.prodeeplinks.sdk

data class InitConfig(
    val apiKey: String? = null,
    @Deprecated("Use apiKey instead")
    val licenseKey: String? = null,
    val apiBaseUrl: String? = null,
    val apiPrefix: String? = null,
    val domain: String? = null,
)
