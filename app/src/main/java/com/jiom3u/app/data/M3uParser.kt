package com.jiom3u.app.data

import com.jiom3u.app.model.Channel
import java.security.MessageDigest

data class ParsedM3uPlaylist(
    val epgUrl: String,
    val channels: List<Channel>
)

object M3uParser {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*"([^"]*)"""")

    fun parse(playlistId: String, content: String, defaultLanguage: String = ""): ParsedM3uPlaylist {
        val channels = ArrayList<Channel>(256)
        var epgUrl = ""

        var pendingName = ""
        var pendingTvgId = ""
        var pendingLogo = ""
        var pendingGroup = "General"
        var pendingLanguage = defaultLanguage
        var pendingCatchupSource = ""
        var pendingCatchupDays = 0
        var pendingManifestType = ""
        var pendingDrmType = ""
        var pendingDrmKey = ""
        var pendingUserAgent = ""
        var pendingReferer = ""
        var hasExtInf = false

        fun resetPending() {
            pendingName = ""
            pendingTvgId = ""
            pendingLogo = ""
            pendingGroup = "General"
            pendingLanguage = defaultLanguage
            pendingCatchupSource = ""
            pendingCatchupDays = 0
            pendingManifestType = ""
            pendingDrmType = ""
            pendingDrmKey = ""
            pendingUserAgent = ""
            pendingReferer = ""
            hasExtInf = false
        }

        content.lineSequence().forEachIndexed { idx, rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEachIndexed

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    val attrs = parseAttrs(line)
                    epgUrl = attrs["x-tvg-url"]
                        ?: attrs["url-tvg"]
                        ?: epgUrl
                }

                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val attrs = parseAttrs(line)
                    val commaIdx = findDisplayNameComma(line)
                    val displayName = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""
                    pendingTvgId = attrs["tvg-id"].orEmpty()
                    pendingLogo = attrs["tvg-logo"].orEmpty()
                    val rawGroup = attrs["group-title"].orEmpty().trim()
                    pendingGroup = if (rawGroup.isBlank() || rawGroup.equals("Undefined", ignoreCase = true)) {
                        "General"
                    } else {
                        rawGroup
                    }
                    pendingLanguage = attrs["tvg-language"].orEmpty().trim().ifBlank { defaultLanguage }
                    pendingCatchupSource = attrs["catchup-source"].orEmpty()
                    pendingCatchupDays = attrs["catchup-days"]?.toIntOrNull() ?: 0
                    pendingName = displayName.ifBlank { attrs["tvg-name"].orEmpty() }.ifBlank { "Channel ${idx + 1}" }
                    hasExtInf = true
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val kv = line.substringAfter(":").trim()
                    val eqIdx = kv.indexOf('=')
                    if (eqIdx > 0) {
                        val key = kv.substring(0, eqIdx).trim().lowercase()
                        val value = kv.substring(eqIdx + 1).trim()
                        when (key) {
                            "inputstream.adaptive.manifest_type" -> pendingManifestType = value
                            "inputstream.adaptive.license_type" -> pendingDrmType = value
                            "inputstream.adaptive.license_key" -> pendingDrmKey = value
                            "inputstream.adaptive.stream_headers" -> {
                                value.split("&").forEach { pair ->
                                    val pk = pair.substringBefore("=").trim().lowercase()
                                    val pv = pair.substringAfter("=", "").trim()
                                    if (pk == "user-agent") pendingUserAgent = pv
                                    if (pk == "referer" || pk == "referrer") pendingReferer = pv
                                }
                            }
                        }
                    }
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val kv = line.substringAfter(":").trim()
                    val eqIdx = kv.indexOf('=')
                    if (eqIdx > 0) {
                        val key = kv.substring(0, eqIdx).trim().lowercase()
                        val value = kv.substring(eqIdx + 1).trim()
                        when (key) {
                            "http-user-agent" -> pendingUserAgent = value
                            "http-referrer", "http-referer" -> pendingReferer = value
                        }
                    }
                }

                line.startsWith("#") -> {
                    // ignore other directives
                }

                else -> {
                    if (hasExtInf || line.startsWith("http://", true) || line.startsWith("https://", true) ||
                        line.startsWith("rtmp://", true) || line.startsWith("rtsp://", true)
                    ) {
                        val url = line.substringBefore("|").trim()
                        val pipeExtras = line.substringAfter("|", "")
                        if (pipeExtras.isNotBlank()) {
                            pipeExtras.split("&").forEach { pair ->
                                val pk = pair.substringBefore("=").trim().lowercase()
                                val pv = pair.substringAfter("=", "").trim()
                                if (pk == "user-agent" && pendingUserAgent.isBlank()) pendingUserAgent = pv
                                if ((pk == "referer" || pk == "referrer") && pendingReferer.isBlank()) pendingReferer = pv
                            }
                        }
                        val isYouTubePage = url.contains("youtube.com/", ignoreCase = true) ||
                            url.contains("youtu.be/", ignoreCase = true)
                        if (url.isNotBlank() && !isYouTubePage) {
                            val name = pendingName.ifBlank { "Channel ${channels.size + 1}" }
                            val isHd = name.contains(" HD", ignoreCase = true) || name.endsWith("HD")
                            val stableId = stableChannelId(playlistId, pendingTvgId, name, url)
                            channels.add(
                                Channel(
                                    id = stableId,
                                    playlistId = playlistId,
                                    name = name,
                                    originalName = name,
                                    streamUrl = url,
                                    logoUrl = pendingLogo,
                                    group = pendingGroup,
                                    originalGroup = pendingGroup,
                                    tvgId = pendingTvgId,
                                    language = pendingLanguage,
                                    isHd = isHd,
                                    isCatchupAvailable = pendingCatchupSource.isNotBlank() || pendingCatchupDays > 0,
                                    catchupSource = pendingCatchupSource,
                                    catchupDays = pendingCatchupDays,
                                    manifestType = pendingManifestType,
                                    drmLicenseType = pendingDrmType,
                                    drmLicenseKey = pendingDrmKey,
                                    userAgent = pendingUserAgent,
                                    referer = pendingReferer,
                                    sortOrder = channels.size
                                )
                            )
                        }
                    }
                    resetPending()
                }
            }
        }

        return ParsedM3uPlaylist(epgUrl = epgUrl, channels = channels)
    }

    private fun parseAttrs(line: String): Map<String, String> {
        val map = HashMap<String, String>()
        attrRegex.findAll(line).forEach { match ->
            map[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return map
    }

    private fun findDisplayNameComma(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return line.lastIndexOf(',')
    }

    fun stableChannelId(playlistId: String, tvgId: String, name: String, url: String): String {
        val raw = "$playlistId|${tvgId.ifBlank { name }}|$url"
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
