package com.prodeeplinks.sdk

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Native Android SDK for ProDeepLinks — deferred deep linking, attribution, and MMP event tracking.
 *
 * Mirror of the [rn-prodeeplinks](https://github.com/2ndGenTech/rn-prodeeplinks) React Native package.
 */
object ProDeepLinksSDK {
    private val state = SdkState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // MARK: - Launch URL

    /** Call from Activity / deep link handler when the app opens via a deep link. */
    fun setLaunchUrl(url: String?) {
        scope.launch { storeDeepLinkUrl(url) }
    }

  /** Uri convenience for [setLaunchUrl]. */
    fun setLaunchUrl(uri: android.net.Uri?) {
        setLaunchUrl(uri?.toString())
    }

    // MARK: - Initialization

    /**
     * Initialize the SDK with your API key.
     * Parses deep link params on launch and runs deferred fingerprint match in parallel.
     * App launch `app_open` events are handled by the backend layer — not sent from this SDK.
     */
    suspend fun initialize(context: Context, config: InitConfig): InitResult {
        val apiKey = LicenseValidator.resolveApiKey(config)
        if (config.licenseKey != null && config.apiKey == null) {
            android.util.Log.w("ProDeepLink", "`licenseKey` is deprecated — use `apiKey` instead.")
        }

        val validation = LicenseValidator.validateApiKeyFormat(apiKey)
        if (!validation.isValid) {
            return InitResult(false, validation.message ?: "Invalid API key")
        }

        config.apiBaseUrl?.let {
            state.setBaseUrl(it)
            ApiClient.setBaseUrl(it)
        }

        val fingerprint = FingerprintCollector.generate(context)
        state.storeApiKey(apiKey)
        state.setCachedFingerprint(fingerprint)
        state.setInitialized(true)

        state.launchUrl?.let { storeDeepLinkUrl(it) }

        scope.launch { runDeferredFingerprintMatch() }

        return InitResult(true)
    }

    suspend fun initialize(context: Context, apiKey: String): InitResult {
        return initialize(context, InitConfig(apiKey = apiKey))
    }

    @Deprecated("Use initialize(context, InitConfig(apiKey = ...)) instead")
    suspend fun initializeWithLicenseKey(context: Context, licenseKey: String): InitResult {
        return initialize(context, InitConfig(licenseKey = licenseKey))
    }

    // MARK: - Session & identity

    suspend fun updateSessionId(sessionId: String?) {
        state.setSessionId(sessionId)
    }

    suspend fun setCustomerUserId(customerUserId: String?): InitResult {
        val ready = requireInitialized() ?: return InitResult(
            false,
            "Please call initialize() first with your API key",
        )

        state.setCustomerUserId(customerUserId)

        val userId = customerUserId ?: return InitResult(true)
        val fingerprint = state.cachedFingerprint
            ?: return InitResult(false, "Device fingerprint not ready")

        val loginEvent = EventPayload.buildEventPayload(
            fingerprint = fingerprint,
            eventType = "login",
            sessionId = state.sessionId,
            userId = userId,
            attribution = state.attributionParams,
        )

        val response = ApiClient.postMmpEvent(ready, loginEvent, state.baseUrl)
        applySessionFromResponse(response.sessionId)

        return if (response.success) InitResult(true) else InitResult(false, response.error)
    }

    // MARK: - Deep link resolution

    suspend fun getDeepLink(onUrl: ((String) -> Unit)? = null): DeepLinkResponse {
        if (requireInitialized() == null) {
            return DeepLinkResponse(false, error = "Please call initialize() first with your API key")
        }

        state.resolvedDeepLinkUrl?.let { cached ->
            onUrl?.invoke(cached)
            return DeepLinkResponse(true, url = cached)
        }

        state.launchUrl?.takeIf { it.isNotEmpty() }?.let { launchUrl ->
            storeDeepLinkUrl(launchUrl)
            onUrl?.invoke(launchUrl)
            return DeepLinkResponse(true, url = launchUrl)
        }

        val fingerprint = state.cachedFingerprint
            ?: return DeepLinkResponse(false, error = "Device fingerprint not ready")

        val match = ApiClient.matchFingerprint(
            FingerprintCollector.buildMatchPayload(fingerprint, state.customerUserId),
            state.baseUrl,
        )

        if (match.matched == true && !match.url.isNullOrEmpty()) {
            state.setResolvedDeepLinkUrl(match.url)
            if (match.clickId != null || match.pdlSessionId != null) {
                state.mergeAttributionParams(
                    DeepLinkAttributionParams(clickId = match.clickId, pdlSessionId = match.pdlSessionId),
                )
            }
            onUrl?.invoke(match.url!!)
            return DeepLinkResponse(true, url = match.url, message = match.message)
        }

        match.error?.let { return DeepLinkResponse(false, error = it) }
        return DeepLinkResponse(true, url = null, message = "No deep link available")
    }

    // MARK: - Analytics & MMP

    suspend fun trackAnalyticsEvent(event: CustomDeepLinkAnalyticsEvent): AnalyticsTrackResult {
        val apiKey = requireInitialized()
            ?: return AnalyticsTrackResult(false, error = "Please call initialize() first with your API key")

        val fingerprint = state.cachedFingerprint
            ?: return AnalyticsTrackResult(false, error = "Device fingerprint not ready")

        val eventType = EventPayload.mapLegacyEventType(event.eventType)
        val properties = event.properties?.toMutableMap() ?: mutableMapOf()
        event.eventName?.let { properties["name"] = it }

        val resolvedUserId = event.customerUserId ?: state.customerUserId ?: event.userId
        val payload = EventPayload.buildEventPayload(
            fingerprint = fingerprint,
            eventType = eventType,
            sessionId = event.sessionId ?: state.sessionId,
            userId = resolvedUserId,
            attribution = state.attributionParams,
            revenue = event.revenue,
            currency = event.currency,
            properties = properties.ifEmpty { null },
        )

        if (eventType == "login" || eventType == "purchase" || eventType == "app_open") {
            val response = ApiClient.postMmpEvent(apiKey, payload, state.baseUrl)
            applySessionFromResponse(response.sessionId)
            if (response.success && (payload.clickId != null || payload.pdlSessionId != null)) {
                state.clearAttributionParams()
            }
            return AnalyticsTrackResult(response.success, error = response.error)
        }

        ApiClient.enqueueMmpEvent(payload, apiKey)
        return AnalyticsTrackResult(true, queued = true)
    }

    suspend fun trackConversion(payload: MmpConversionPayload): MmpConversionResponse {
        val apiKey = requireInitialized()
            ?: return MmpConversionResponse(false, error = "Please call initialize() first with your API key")

        payload.orderId?.let { orderId ->
            if (state.hasSentOrderId(orderId)) return MmpConversionResponse(true)
        }

        val fingerprint = state.cachedFingerprint
            ?: return MmpConversionResponse(false, error = "Device fingerprint not ready")

        val fullPayload = payload.copy(
            deviceId = fingerprint.deviceId,
            platform = fingerprint.platform,
            sessionId = state.sessionId,
            userId = state.customerUserId,
        )

        val response = ApiClient.postConversion(apiKey, fullPayload, state.baseUrl)

        if (response.success) {
            payload.orderId?.let { state.markOrderIdSent(it) }
        }

        if (response.success && response.attribution == null && response.conversionId != null) {
            val attribution = ApiClient.fetchAttributionWithRetry(apiKey, response.conversionId, state.baseUrl)
            if (attribution.success && attribution.attributions != null) {
                return MmpConversionResponse(
                    success = true,
                    conversionId = response.conversionId,
                    attribution = attribution.attributions,
                )
            }
        }

        return response
    }

    suspend fun trackPurchase(payload: TrackPurchasePayload): TrackPurchaseResult = coroutineScope {
        val apiKey = requireInitialized()
            ?: return@coroutineScope TrackPurchaseResult(false, error = "Please call initialize() first with your API key")

        val fingerprint = state.cachedFingerprint
            ?: return@coroutineScope TrackPurchaseResult(false, error = "Device fingerprint not ready")

        val conversionType = payload.conversionType ?: "purchase"
        val purchaseEvent = EventPayload.buildEventPayload(
            fingerprint = fingerprint,
            eventType = "purchase",
            sessionId = state.sessionId,
            userId = state.customerUserId,
            attribution = state.attributionParams,
            revenue = payload.revenue,
            currency = payload.currency,
        )

        val conversionPayload = MmpConversionPayload(
            conversionType = conversionType,
            revenue = payload.revenue,
            currency = payload.currency,
            orderId = payload.orderId,
            productId = payload.productId,
            productName = payload.productName,
            category = payload.category,
            quantity = payload.quantity,
            properties = payload.properties,
        )

        val eventDeferred = async { ApiClient.postMmpEvent(apiKey, purchaseEvent, state.baseUrl) }
        val conversionDeferred = async { trackConversion(conversionPayload) }

        val event = eventDeferred.await()
        val conversion = conversionDeferred.await()
        applySessionFromResponse(event.sessionId)

        TrackPurchaseResult(
            success = event.success && conversion.success,
            event = event,
            conversion = conversion,
            error = event.error ?: conversion.error,
        )
    }

    suspend fun getAttribution(conversionId: String): MmpAttributionResponse {
        val apiKey = requireInitialized()
            ?: return MmpAttributionResponse(false, error = "Please call initialize() first with your API key")
        return ApiClient.fetchAttributionWithRetry(apiKey, conversionId, state.baseUrl)
    }

    suspend fun flush(): FlushResult {
        if (requireInitialized() == null) return FlushResult(false, count = 0)
        val result = ApiClient.flushMmpEvents(state.baseUrl)
        applySessionFromResponse(result.sessionId)
        return result
    }

    suspend fun isReady(): Boolean = state.isReady()

    suspend fun reset() {
        ApiClient.resetQueue()
        state.reset()
    }

    // MARK: - Internal

    private suspend fun requireInitialized(): String? {
        if (!state.isReady()) return null
        return state.apiKey
    }

    private suspend fun storeDeepLinkUrl(url: String?) {
        if (url.isNullOrEmpty()) return
        state.mergeAttributionParams(DeepLinkParams.parse(url))
        state.setResolvedDeepLinkUrl(url)
        state.setLaunchUrl(url)
    }

    private suspend fun applySessionFromResponse(sessionId: String?) {
        sessionId?.let { state.setSessionId(it) }
    }

    private suspend fun runDeferredFingerprintMatch() {
        if (state.resolvedDeepLinkUrl != null) return
        val fingerprint = state.cachedFingerprint ?: return

        val match = ApiClient.matchFingerprint(
            FingerprintCollector.buildMatchPayload(fingerprint, state.customerUserId),
            state.baseUrl,
        )

        if (match.matched != true) return

        match.url?.let { state.setResolvedDeepLinkUrl(it) }
        if (match.clickId != null || match.pdlSessionId != null) {
            state.mergeAttributionParams(
                DeepLinkAttributionParams(clickId = match.clickId, pdlSessionId = match.pdlSessionId),
            )
        }
    }
}

class ProDeepLink(config: InitConfig) {
    private val apiKey: String = LicenseValidator.resolveApiKey(config).also { key ->
        val validation = LicenseValidator.validateApiKeyFormat(key)
        if (!validation.isValid) {
            throw ProDeepLinkException(validation.message ?: "Invalid API key")
        }
    }
    private val apiBaseUrl: String? = config.apiBaseUrl

    suspend fun initialize(context: Context): InitResult {
        return ProDeepLinksSDK.initialize(
            context,
            InitConfig(apiKey = apiKey, apiBaseUrl = apiBaseUrl),
        )
    }

    suspend fun getDeepLinkUrl(): DeepLinkResponse {
        return ProDeepLinksSDK.getDeepLink()
    }
}
