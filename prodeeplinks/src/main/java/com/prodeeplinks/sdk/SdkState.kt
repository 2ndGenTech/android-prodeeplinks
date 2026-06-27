package com.prodeeplinks.sdk

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SdkState {
    private val mutex = Mutex()

    var apiKey: String? = null
        private set
    var baseUrl: String = ApiClient.DEFAULT_BASE_URL
        private set
    var isInitialized: Boolean = false
        private set
    var sessionId: String? = null
        private set
    var customerUserId: String? = null
        private set
    var cachedFingerprint: DeviceFingerprint? = null
        private set
    var attributionParams: DeepLinkAttributionParams = DeepLinkAttributionParams()
        private set
    var resolvedDeepLinkUrl: String? = null
        private set
    var launchUrl: String? = null
        private set

    private val sentOrderIds = mutableSetOf<String>()

    suspend fun storeApiKey(key: String) = mutex.withLock { apiKey = key }

    suspend fun setBaseUrl(url: String) = mutex.withLock { baseUrl = ApiClient.baseUrl(url) }

    suspend fun setInitialized(value: Boolean) = mutex.withLock { isInitialized = value }

    suspend fun setSessionId(value: String?) = mutex.withLock { sessionId = value }

    suspend fun setCustomerUserId(value: String?) = mutex.withLock { customerUserId = value }

    suspend fun setCachedFingerprint(value: DeviceFingerprint?) = mutex.withLock { cachedFingerprint = value }

    suspend fun mergeAttributionParams(params: DeepLinkAttributionParams) = mutex.withLock {
        attributionParams = DeepLinkParams.merge(attributionParams, params)
    }

    suspend fun clearAttributionParams() = mutex.withLock {
        attributionParams = DeepLinkAttributionParams()
    }

    suspend fun setResolvedDeepLinkUrl(url: String?) = mutex.withLock { resolvedDeepLinkUrl = url }

    suspend fun setLaunchUrl(url: String?) = mutex.withLock { launchUrl = url }

    suspend fun hasSentOrderId(orderId: String): Boolean = mutex.withLock { sentOrderIds.contains(orderId) }

    suspend fun markOrderIdSent(orderId: String) = mutex.withLock { sentOrderIds.add(orderId) }

    suspend fun isReady(): Boolean = mutex.withLock { isInitialized && apiKey != null }

    suspend fun reset() = mutex.withLock {
        apiKey = null
        baseUrl = ApiClient.DEFAULT_BASE_URL
        isInitialized = false
        sessionId = null
        customerUserId = null
        cachedFingerprint = null
        attributionParams = DeepLinkAttributionParams()
        resolvedDeepLinkUrl = null
        launchUrl = null
        sentOrderIds.clear()
    }
}
