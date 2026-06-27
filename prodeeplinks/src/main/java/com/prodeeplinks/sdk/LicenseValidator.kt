package com.prodeeplinks.sdk

internal object LicenseValidator {
    fun resolveApiKey(config: InitConfig): String {
        return (config.apiKey ?: config.licenseKey ?: "").trim()
    }

    fun validateApiKeyFormat(apiKey: String): LicenseValidationResult {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return LicenseValidationResult(false, "API key is required")
        }

        val isCanonicalPk = key.startsWith("pdl_live_pk_") || key.startsWith("pdl_test_pk_")
        val isLegacyPub = key.startsWith("cdl_pub_live_") || key.startsWith("cdl_pub_test_")
        val isLegacy = key.startsWith("pdl_live_") ||
            key.startsWith("pdl_test_") ||
            key.startsWith("ak_app_") ||
            key.startsWith("CDL-V1-") ||
            key.contains("live") ||
            key.contains("test")

        if (!isCanonicalPk && !isLegacyPub && !isLegacy) {
            return LicenseValidationResult(
                false,
                "Invalid API key format. Expected pdl_live_pk_* or pdl_test_pk_*",
            )
        }

        if (key.startsWith("pdl_live_sk_") || key.startsWith("pdl_test_sk_")) {
            return LicenseValidationResult(
                false,
                "Secret keys (sk) must not be embedded in mobile apps. Use publishable keys (pk).",
            )
        }

        return LicenseValidationResult(true)
    }
}
