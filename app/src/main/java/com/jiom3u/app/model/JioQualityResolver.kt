package com.jiom3u.app.model

/**
 * Pure URL/quality helpers for JioTV live streams (both non-DRM and DRM).
 */
object JioQualityResolver {
    fun resolveJioLiveStreamUrl(
        channel: Channel,
        baseUrl: String,
        effectiveQuality: JioTvQuality,
        preferMax: Boolean
    ): String {
        if (!channel.isJioChannel) return channel.streamUrl
        val qForUrl = if (preferMax) JioTvQuality.AUTO else effectiveQuality
        return if (channel.drmLicenseKey.isNotBlank()) {
            val base = channel.streamUrl.substringBefore("?q=")
            if (qForUrl == JioTvQuality.AUTO) base else "$base?q=${qForUrl.apiValue}"
        } else {
            val trimmed = baseUrl.trimEnd('/')
            if (qForUrl == JioTvQuality.AUTO) {
                "$trimmed/live/${channel.jioChannelId}"
            } else {
                "$trimmed/live/${qForUrl.apiValue}/${channel.jioChannelId}"
            }
        }
    }

    /**
     * Picks the quality to request on a channel switch: explicit call arg >
     * current session choice > Settings default.
     */
    fun pickEffectivePreferredQuality(
        explicitQuality: JioTvQuality?,
        sessionPreferredQuality: JioTvQuality?,
        settingsDefaultQuality: JioTvQuality
    ): JioTvQuality = explicitQuality ?: sessionPreferredQuality ?: settingsDefaultQuality
}
