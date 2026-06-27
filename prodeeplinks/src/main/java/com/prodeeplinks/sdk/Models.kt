package com.prodeeplinks.sdk

data class InitResult(
    val success: Boolean,
    val error: String? = null,
)

data class DeepLinkResponse(
    val success: Boolean,
    val url: String? = null,
    val message: String? = null,
    val error: String? = null,
)

data class LicenseValidationResult(
    val isValid: Boolean,
    val message: String? = null,
)

data class AnalyticsTrackResult(
    val success: Boolean,
    val queued: Boolean? = null,
    val error: String? = null,
)

data class FlushResult(
    val success: Boolean,
    val count: Int? = null,
    val sessionId: String? = null,
    val error: String? = null,
)

data class TrackPurchaseResult(
    val success: Boolean,
    val event: MmpEventResponse? = null,
    val conversion: MmpConversionResponse? = null,
    val error: String? = null,
)

data class DeviceFingerprint(
    val platform: String,
    val osVersion: String,
    val deviceId: String,
    val deviceModel: String,
    val manufacturer: String? = null,
    val screenResolution: String,
    val screenWidth: Double,
    val screenHeight: Double,
    val timezone: String? = null,
    val language: String? = null,
    val locale: String? = null,
    val appVersion: String,
    val carrier: String? = null,
    val connectionType: String? = null,
    val isSimulator: Boolean? = null,
    val isRooted: Boolean? = null,
    val ipAddress: String? = null,
)

data class DeepLinkAttributionParams(
    val clickId: String? = null,
    val pdlSessionId: String? = null,
    val shortCode: String? = null,
    val utmSource: String? = null,
    val utmMedium: String? = null,
    val utmCampaign: String? = null,
    val utmContent: String? = null,
    val utmTerm: String? = null,
)

internal data class FingerprintBasicPayload(
    val userAgent: String = "",
    val language: String,
    val platform: String,
    val screenResolution: String,
    val timezone: String,
    val timezoneOffset: Int,
)

internal data class FingerprintNetworkPayload(
    val ipAddress: String,
    val connectionType: String,
)

internal data class FingerprintDevicePayload(
    val deviceModel: String,
    val osVersion: String,
    val appVersion: String,
)

internal data class FingerprintMatchPayload(
    val basic: FingerprintBasicPayload,
    val network: FingerprintNetworkPayload,
    val device: FingerprintDevicePayload,
    val customerUserId: String? = null,
    val userId: String? = null,
)

data class MmpEventPayload(
    var eventType: String,
    var deviceId: String,
    var platform: String,
    var sessionId: String? = null,
    var userId: String? = null,
    var customerUserId: String? = null,
    var clickId: String? = null,
    var pdlSessionId: String? = null,
    var source: String? = null,
    var medium: String? = null,
    var campaign: String? = null,
    var utmSource: String? = null,
    var utmMedium: String? = null,
    var utmCampaign: String? = null,
    var utmContent: String? = null,
    var utmTerm: String? = null,
    var osVersion: String? = null,
    var deviceModel: String? = null,
    var screenSize: String? = null,
    var carrier: String? = null,
    var networkType: String? = null,
    var language: String? = null,
    var timezone: String? = null,
    var appVersion: String? = null,
    var sdkVersion: String? = null,
    var revenue: Double? = null,
    var currency: String? = null,
    var shortCode: String? = null,
    var properties: Map<String, Any?>? = null,
    var timestamp: String? = null,
)

data class MmpConversionPayload(
    var conversionType: String,
    var deviceId: String = "",
    var platform: String = "",
    var sessionId: String? = null,
    var userId: String? = null,
    var timestamp: String? = null,
    var revenue: Double? = null,
    var currency: String? = null,
    var orderId: String? = null,
    var productId: String? = null,
    var productName: String? = null,
    var category: String? = null,
    var quantity: Int? = null,
    var properties: Map<String, Any?>? = null,
)

data class TrackPurchasePayload(
    val revenue: Double,
    val currency: String? = null,
    val orderId: String? = null,
    val productId: String? = null,
    val productName: String? = null,
    val category: String? = null,
    val quantity: Int? = null,
    val conversionType: String? = null,
    val properties: Map<String, Any?>? = null,
)

data class CustomDeepLinkAnalyticsEvent(
    val eventType: String,
    val eventName: String? = null,
    val category: String? = null,
    val action: String? = null,
    val label: String? = null,
    val value: Double? = null,
    val properties: Map<String, Any?>? = null,
    val sessionId: String? = null,
    val customerUserId: String? = null,
    val userId: String? = null,
    val revenue: Double? = null,
    val currency: String? = null,
    val pageUrl: String? = null,
    val pageTitle: String? = null,
)

internal data class FingerprintMatchResponse(
    val matched: Boolean? = null,
    val matchConfidence: Double? = null,
    val clickId: String? = null,
    val pdlSessionId: String? = null,
    val url: String? = null,
    val message: String? = null,
    val error: String? = null,
)

data class MmpEventResponse(
    val success: Boolean,
    val eventId: String? = null,
    val sessionId: String? = null,
    val resolvedEventType: String? = null,
    val attributionType: String? = null,
    val source: String? = null,
    val campaign: String? = null,
    val error: String? = null,
)

internal data class MmpBatchResponse(
    val success: Boolean? = null,
    val count: Int? = null,
    val sessionId: String? = null,
    val resolvedEventType: String? = null,
    val attributionType: String? = null,
    val source: String? = null,
    val campaign: String? = null,
    val eventIds: List<String>? = null,
    val message: String? = null,
    val error: String? = null,
)

data class MmpAttributionTouchpoint(
    val source: String,
    val campaign: String? = null,
    val timestamp: String,
    val weight: Double,
)

data class MmpAttributionResult(
    val conversionId: String,
    val attributedSource: String? = null,
    val attributedCampaign: String? = null,
    val attributedRevenue: Double? = null,
    val model: String? = null,
    val touchpoints: List<MmpAttributionTouchpoint>? = null,
)

data class MmpConversionResponse(
    val success: Boolean,
    val conversionId: String? = null,
    val attribution: MmpAttributionResult? = null,
    val error: String? = null,
)

data class MmpAttributionResponse(
    val success: Boolean,
    val attributions: MmpAttributionResult? = null,
    val error: String? = null,
)

class ProDeepLinkException(message: String) : Exception(message)
