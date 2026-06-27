package com.prodeeplinks.sdk

import com.google.gson.Gson
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal object ApiClient {
    const val DEFAULT_BASE_URL = "https://api.prodeeplinks.com"
    private const val MAX_QUEUE_SIZE = 1000
    private const val MAX_BATCH_SIZE = 50
    private const val FLUSH_INTERVAL_MS = 30_000L

    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentBaseUrl = DEFAULT_BASE_URL
    private val queuedMmpEvents = ArrayDeque<QueuedEvent>()
    private var flushJob: Job? = null

    private data class QueuedEvent(val apiKey: String, val event: MmpEventPayload)

    private data class BatchBody(val events: List<MmpEventPayload>)

  private data class ConversionApiResponse(
        val success: Boolean? = null,
        val conversionId: String? = null,
        val attribution: MmpAttributionResult? = null,
        val message: String? = null,
        val error: String? = null,
    )

    private data class AttributionApiResponse(
        val success: Boolean? = null,
        val attributions: MmpAttributionResult? = null,
        val message: String? = null,
        val error: String? = null,
    )

    private data class MmpEventApiResponse(
        val success: Boolean? = null,
        val eventId: String? = null,
        val sessionId: String? = null,
        val resolvedEventType: String? = null,
        val attributionType: String? = null,
        val source: String? = null,
        val campaign: String? = null,
        val message: String? = null,
        val error: String? = null,
    )

    fun setBaseUrl(url: String) {
        currentBaseUrl = baseUrl(url)
    }

    fun baseUrl(override: String? = null): String {
        val trimmed = (override ?: DEFAULT_BASE_URL).trim().trimEnd('/')
        return trimmed.ifEmpty { DEFAULT_BASE_URL }
    }

    private fun endpoint(path: String, baseUrl: String): String = "${baseUrl(path)}$path"

    private fun buildMmpHeaders(apiKey: String): Map<String, String> {
        return mapOf(
            "Accept" to "application/json",
            "Content-Type" to "application/json",
            "Accept-Encoding" to "gzip",
            "x-api-key" to apiKey,
            "X-SDK-Version" to EventPayload.SDK_VERSION,
            "X-SDK-Platform" to "android",
        )
    }

    private fun logDeprecationHeaders(response: okhttp3.Response) {
        if (response.header("X-Api-Key-Deprecation") != "true") return
        val message = response.header("X-Api-Key-Deprecation-Message")
            ?: "You are using a legacy API key. Migrate to a publishable key from the ProDeepLinks portal."
        android.util.Log.w("ProDeepLink", message)
    }

    private suspend fun mmpFetch(
        request: Request,
        maxRetries: Int = 3,
    ): okhttp3.Response? = withContext(Dispatchers.IO) {
        var delayMs = 1000L
        repeat(maxRetries) { attempt ->
            try {
                client.newCall(request).execute().use { response ->
                    logDeprecationHeaders(response)
                    if (response.code != 429 || attempt == maxRetries - 1) {
                        return@withContext response
                    }
                }
            } catch (_: Exception) {
                if (attempt == maxRetries - 1) return@withContext null
            }
            delay(minOf(delayMs, 30_000L))
            delayMs *= 2
        }
        null
    }

    suspend fun matchFingerprint(
        payload: FingerprintMatchPayload,
        baseUrl: String,
    ): FingerprintMatchResponse = withContext(Dispatchers.IO) {
        val body = gson.toJson(payload).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(endpoint("/custom-deep-link/fingerprint/match", baseUrl))
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (text.isNotEmpty()) {
                    return@withContext gson.fromJson(text, FingerprintMatchResponse::class.java)
                }
                FingerprintMatchResponse(
                    matched = false,
                    matchConfidence = 0.0,
                    error = "Fingerprint match failed: ${response.code}",
                )
            }
        } catch (e: Exception) {
            FingerprintMatchResponse(
                matched = false,
                matchConfidence = 0.0,
                error = e.message ?: "Fingerprint match failed",
            )
        }
    }

    suspend fun postMmpEvent(
        apiKey: String,
        event: MmpEventPayload,
        baseUrl: String,
    ): MmpEventResponse {
        val body = gson.toJson(event).toRequestBody(jsonMediaType)
        val builder = Request.Builder()
            .url(endpoint("/v1/mmp/events", baseUrl))
            .post(body)
        buildMmpHeaders(apiKey).forEach { (key, value) -> builder.header(key, value) }

        val response = mmpFetch(builder.build()) ?: return MmpEventResponse(false, error = "MMP event request failed")
        val text = response.body?.string().orEmpty()
        val decoded = if (text.isNotEmpty()) gson.fromJson(text, MmpEventApiResponse::class.java) else null

        if (!response.isSuccessful) {
            return MmpEventResponse(
                success = false,
                error = decoded?.message ?: decoded?.error ?: "MMP event failed: ${response.code}",
            )
        }

        return MmpEventResponse(
            success = decoded?.success ?: true,
            eventId = decoded?.eventId,
            sessionId = decoded?.sessionId,
            resolvedEventType = decoded?.resolvedEventType,
            attributionType = decoded?.attributionType,
            source = decoded?.source,
            campaign = decoded?.campaign,
        )
    }

    suspend fun postMmpEventBatch(
        apiKey: String,
        events: List<MmpEventPayload>,
        baseUrl: String,
    ): MmpBatchResponse {
        if (events.isEmpty()) return MmpBatchResponse(success = true, count = 0)

        val body = gson.toJson(BatchBody(events)).toRequestBody(jsonMediaType)
        val builder = Request.Builder()
            .url(endpoint("/v1/mmp/events/batch", baseUrl))
            .post(body)
        buildMmpHeaders(apiKey).forEach { (key, value) -> builder.header(key, value) }

        val response = mmpFetch(builder.build()) ?: return MmpBatchResponse(success = false, error = "MMP batch request failed")
        val text = response.body?.string().orEmpty()
        val decoded = if (text.isNotEmpty()) gson.fromJson(text, MmpBatchResponse::class.java) else null

        if (!response.isSuccessful) {
            return MmpBatchResponse(
                success = false,
                error = decoded?.message ?: decoded?.error ?: "MMP batch failed: ${response.code}",
            )
        }

        return decoded ?: MmpBatchResponse(success = true, count = events.size)
    }

    suspend fun postConversion(
        apiKey: String,
        payload: MmpConversionPayload,
        baseUrl: String,
    ): MmpConversionResponse {
        val body = gson.toJson(payload).toRequestBody(jsonMediaType)
        val builder = Request.Builder()
            .url(endpoint("/v1/mmp/conversions", baseUrl))
            .post(body)
        buildMmpHeaders(apiKey).forEach { (key, value) -> builder.header(key, value) }

        val response = mmpFetch(builder.build()) ?: return MmpConversionResponse(false, error = "Conversion request failed")
        val text = response.body?.string().orEmpty()
        val decoded = if (text.isNotEmpty()) gson.fromJson(text, ConversionApiResponse::class.java) else null

        if (!response.isSuccessful) {
            return MmpConversionResponse(
                success = false,
                error = decoded?.message ?: decoded?.error ?: "Conversion failed: ${response.code}",
            )
        }

        return MmpConversionResponse(
            success = decoded?.success ?: true,
            conversionId = decoded?.conversionId,
            attribution = decoded?.attribution,
        )
    }

    suspend fun fetchAttribution(
        apiKey: String,
        conversionId: String,
        baseUrl: String,
    ): MmpAttributionResponse {
        val builder = Request.Builder()
            .url(endpoint("/v1/mmp/attribution/$conversionId", baseUrl))
            .get()
        buildMmpHeaders(apiKey).forEach { (key, value) -> builder.header(key, value) }

        val response = mmpFetch(builder.build()) ?: return MmpAttributionResponse(false, error = "Attribution request failed")
        val text = response.body?.string().orEmpty()
        val decoded = if (text.isNotEmpty()) gson.fromJson(text, AttributionApiResponse::class.java) else null

        if (!response.isSuccessful) {
            return MmpAttributionResponse(
                success = false,
                error = decoded?.message ?: decoded?.error ?: "Attribution fetch failed: ${response.code}",
            )
        }

        return MmpAttributionResponse(
            success = decoded?.success ?: true,
            attributions = decoded?.attributions,
        )
    }

    suspend fun fetchAttributionWithRetry(
        apiKey: String,
        conversionId: String,
        baseUrl: String,
        maxRetries: Int = 3,
    ): MmpAttributionResponse {
        var last = MmpAttributionResponse(false, error = "Unknown error")
        repeat(maxRetries) { attempt ->
            last = fetchAttribution(apiKey, conversionId, baseUrl)
            if (last.success && last.attributions != null) return last
            if (attempt < maxRetries - 1) delay(2000)
        }
        return last
    }

    fun enqueueMmpEvent(event: MmpEventPayload, apiKey: String) {
        synchronized(queuedMmpEvents) {
            if (queuedMmpEvents.size >= MAX_QUEUE_SIZE) {
                queuedMmpEvents.removeFirst()
            }
            queuedMmpEvents.addLast(QueuedEvent(apiKey, event))
        }
        ensureFlushTimer()
        if (queuedMmpEvents.size >= MAX_BATCH_SIZE) {
            scope.launch { flushMmpEvents(currentBaseUrl) }
        }
    }

    private fun ensureFlushTimer() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            while (isActive) {
                delay(FLUSH_INTERVAL_MS)
                flushMmpEvents(currentBaseUrl)
            }
        }
    }

    suspend fun flushMmpEvents(baseUrl: String): FlushResult {
        val batchItems = synchronized(queuedMmpEvents) {
            if (queuedMmpEvents.isEmpty()) return FlushResult(true, count = 0)
            val firstKey = queuedMmpEvents.first().apiKey
            val items = mutableListOf<QueuedEvent>()
            val remaining = ArrayDeque<QueuedEvent>()
            for (item in queuedMmpEvents) {
                if (items.size < MAX_BATCH_SIZE && item.apiKey == firstKey) {
                    items.add(item)
                } else {
                    remaining.add(item)
                }
            }
            queuedMmpEvents.clear()
            queuedMmpEvents.addAll(remaining)
            items
        }

        if (batchItems.isEmpty()) return FlushResult(true, count = 0)

        val result = postMmpEventBatch(
            apiKey = batchItems.first().apiKey,
            events = batchItems.map { it.event },
            baseUrl = baseUrl,
        )

        if (result.success != true) {
            synchronized(queuedMmpEvents) {
                batchItems.forEach { queuedMmpEvents.addFirst(it) }
            }
            return FlushResult(false, error = result.error)
        }

        return FlushResult(
            success = true,
            count = result.count ?: batchItems.size,
            sessionId = result.sessionId,
        )
    }

    fun resetQueue() {
        flushJob?.cancel()
        flushJob = null
        synchronized(queuedMmpEvents) { queuedMmpEvents.clear() }
        currentBaseUrl = DEFAULT_BASE_URL
    }
}
