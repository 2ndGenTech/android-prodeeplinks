package com.prodeeplinks.sdk

internal object EventPayload {
    const val SDK_VERSION = "0.2.0"

    fun mapLegacyEventType(eventType: String): String {
        return when (eventType) {
            "identify" -> "login"
            "pro_track" -> "custom"
            "deeplink" -> "app_open"
            else -> eventType
        }
    }

    fun buildEventPayload(
        fingerprint: DeviceFingerprint,
        eventType: String,
        sessionId: String?,
        userId: String?,
        attribution: DeepLinkAttributionParams,
        revenue: Double? = null,
        currency: String? = null,
        properties: Map<String, Any?>? = null,
    ): MmpEventPayload {
        return MmpEventPayload(
            eventType = eventType,
            deviceId = fingerprint.deviceId,
            platform = fingerprint.platform,
            sessionId = sessionId,
            userId = userId,
            customerUserId = userId,
            clickId = attribution.clickId,
            pdlSessionId = attribution.pdlSessionId,
            shortCode = attribution.shortCode,
            utmSource = attribution.utmSource,
            utmMedium = attribution.utmMedium,
            utmCampaign = attribution.utmCampaign,
            utmContent = attribution.utmContent,
            utmTerm = attribution.utmTerm,
            osVersion = fingerprint.osVersion,
            deviceModel = fingerprint.deviceModel,
            screenSize = fingerprint.screenResolution,
            carrier = fingerprint.carrier,
            networkType = fingerprint.connectionType,
            language = fingerprint.language,
            timezone = fingerprint.timezone,
            appVersion = fingerprint.appVersion,
            sdkVersion = SDK_VERSION,
            revenue = revenue,
            currency = currency,
            properties = properties,
        )
    }
}
