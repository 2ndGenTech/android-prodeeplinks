package com.prodeeplinks.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseValidatorTest {
    @Test
    fun rejectsEmptyApiKey() {
        val result = LicenseValidator.validateApiKeyFormat("")
        assertFalse(result.isValid)
        assertEquals("API key is required", result.message)
    }

    @Test
    fun acceptsCanonicalPublishableKey() {
        val result = LicenseValidator.validateApiKeyFormat("pdl_live_pk_abc123")
        assertTrue(result.isValid)
    }

    @Test
    fun rejectsSecretKey() {
        val result = LicenseValidator.validateApiKeyFormat("pdl_live_sk_secret")
        assertFalse(result.isValid)
        assertTrue(result.message?.contains("Secret keys") == true)
    }

    @Test
    fun resolvesApiKeyFromConfig() {
        val config = InitConfig(apiKey = "pdl_test_pk_xyz")
        assertEquals("pdl_test_pk_xyz", LicenseValidator.resolveApiKey(config))
    }
}
