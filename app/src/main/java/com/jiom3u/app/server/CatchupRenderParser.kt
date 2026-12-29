package com.jiom3u.app.server

/**
 * Pure parser for JioTV Go's `/catchup/render/:id` HTML response.
 *
 * JioTV Go renders two possible templates via Go `html/template`:
 * - views/player_drm.html: `const licenseUrl = "...";` and `await player.load("...")`
 * - views/player_hls.html: `src: "..."` (non-DRM HLS catch-up stream)
 *
 * Strings embedded inside JS string literals are JS-escaped by Go (e.g. `&` -> `&`,
 * `"` -> `\"`, `\` -> `\\`), so we unescape them before use. Relative URLs are
 * resolved against the effective JioTV Go base URL (local 127.0.0.1 or remote server).
 */
data class CatchupRenderInfo(
    val playUrl: String,
    val licenseUrl: String,
    val isDrm: Boolean
)

object CatchupRenderParser {

    private val licenseRegex = Regex("""const\s+licenseUrl\s*=\s*"((?:\\.|[^"\\])*)"""")
    private val playerLoadRegex = Regex("""player\.load\(\s*"((?:\\.|[^"\\])*)"""")
    private val srcRegex = Regex("""src:\s*"((?:\\.|[^"\\])*)"""")

    fun parseHtml(html: String, baseUrl: String): CatchupRenderInfo? {
        val trimmedBase = baseUrl.trimEnd('/')
        val rawPlay = matchFirst(playerLoadRegex, html)
            ?: matchFirst(srcRegex, html)
            ?: findLiteralUrl(html, "/render.mpd?auth=")
            ?: findLiteralUrl(html, "/catchup/stream/")
            ?: return null

        val playUrl = toAbsoluteUrl(unescapeJsString(rawPlay), trimmedBase)
        val rawLicense = matchFirst(licenseRegex, html).orEmpty()
        val licenseUrl = if (rawLicense.isBlank()) {
            ""
        } else {
            toAbsoluteUrl(unescapeJsString(rawLicense), trimmedBase)
        }

        if (playUrl.isBlank()) return null
        val isDrm = licenseUrl.isNotBlank()
        return CatchupRenderInfo(playUrl = playUrl, licenseUrl = licenseUrl, isDrm = isDrm)
    }

    private fun matchFirst(regex: Regex, text: String): String? {
        return regex.find(text)?.groupValues?.getOrNull(1)
    }

    private fun findLiteralUrl(html: String, marker: String): String? {
        val idx = html.indexOf(marker)
        if (idx < 0) return null
        // Rewind to opening quote if present immediately before marker.
        val start = if (idx > 0 && (html[idx - 1] == '"' || html[idx - 1] == '\'')) idx - 1 else idx
        val quote = html[start].takeIf { it == '"' || it == '\'' }
        val end = if (quote != null) {
            html.indexOf(quote, idx).takeIf { it > idx } ?: minOf(html.length, idx + 600)
        } else {
            var e = idx
            while (e < html.length && !html[e].isWhitespace() && html[e] != '"' && html[e] != '\'') e++
            e
        }
        return html.substring(idx, end)
    }

    private fun toAbsoluteUrl(url: String, trimmedBase: String): String {
        val u = url.trim().replace("&amp;", "&")
        return when {
            u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true) -> u
            u.startsWith("/") -> "$trimmedBase$u"
            else -> u
        }
    }

    /** Unescape JavaScript string literal escapes emitted by Go html/template. */
    internal fun unescapeJsString(input: String): String {
        if (!input.contains('\\')) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c != '\\' || i + 1 >= input.length) {
                out.append(c)
                i++
                continue
            }
            val next = input[i + 1]
            when (next) {
                'u' -> {
                    if (i + 5 < input.length) {
                        val hex = input.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 6
                            continue
                        }
                    }
                    out.append('u')
                    i += 2
                }
                'n' -> { out.append('\n'); i += 2 }
                'r' -> { out.append('\r'); i += 2 }
                't' -> { out.append('\t'); i += 2 }
                'b' -> { out.append('\b'); i += 2 }
                'f' -> { out.append('\u000C'); i += 2 }
                '"' -> { out.append('"'); i += 2 }
                '\'' -> { out.append('\''); i += 2 }
                '\\' -> { out.append('\\'); i += 2 }
                '/' -> { out.append('/'); i += 2 }
                else -> { out.append(next); i += 2 }
            }
        }
        return out.toString()
    }
}
