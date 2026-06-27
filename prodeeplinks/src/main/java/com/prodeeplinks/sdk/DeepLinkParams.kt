package com.prodeeplinks.sdk

import android.net.Uri

internal object DeepLinkParams {
    fun parse(url: String): DeepLinkAttributionParams {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return DeepLinkAttributionParams()

        fun pick(name: String): String? = uri.getQueryParameter(name)

        return DeepLinkAttributionParams(
            clickId = pick("clickId"),
            pdlSessionId = pick("pdlSessionId"),
            shortCode = pick("shortCode"),
            utmSource = pick("utm_source"),
            utmMedium = pick("utm_medium"),
            utmCampaign = pick("utm_campaign"),
            utmContent = pick("utm_content"),
            utmTerm = pick("utm_term"),
        )
    }

    fun merge(target: DeepLinkAttributionParams, source: DeepLinkAttributionParams): DeepLinkAttributionParams {
        return DeepLinkAttributionParams(
            clickId = source.clickId ?: target.clickId,
            pdlSessionId = source.pdlSessionId ?: target.pdlSessionId,
            shortCode = source.shortCode ?: target.shortCode,
            utmSource = source.utmSource ?: target.utmSource,
            utmMedium = source.utmMedium ?: target.utmMedium,
            utmCampaign = source.utmCampaign ?: target.utmCampaign,
            utmContent = source.utmContent ?: target.utmContent,
            utmTerm = source.utmTerm ?: target.utmTerm,
        )
    }
}
