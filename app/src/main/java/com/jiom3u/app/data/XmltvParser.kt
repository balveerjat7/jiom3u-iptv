package com.jiom3u.app.data

import com.jiom3u.app.model.EpgProgram
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

object XmltvParser {
    private val qualityTagRegex = Regex("""(?i)\s*[\[(][^\]\)]{1,24}[\])]""")
    private val suffixNoiseRegex = Regex("""(?i)\b(uhd|fhd|hd|sd|hevc|4k|1080p|720p|576p|480p|360p|24/7|tv)\b""")
    private val nonAlphaNumRegex = Regex("""[^a-z0-9]+""")

    /**
     * Normalizes a channel name for cross-source EPG matching (e.g.
     * "Aaj Tak (1080p)" -> "aajtak", "Colors HD [Geo-blocked]" -> "colors").
     */
    fun normalizeChannelName(raw: String): String {
        val stripped = qualityTagRegex.replace(raw, " ")
            .replace("Ⓨ", " ")
            .lowercase(Locale.ROOT)
        val noSuffix = suffixNoiseRegex.replace(stripped, " ")
        val compact = nonAlphaNumRegex.replace(noSuffix, "")
        return compact.ifBlank { nonAlphaNumRegex.replace(stripped, "") }
    }

    fun parseStream(
        inputStream: InputStream,
        isGzipHint: Boolean = false,
        windowStartMs: Long = System.currentTimeMillis() - 30L * 60_000L,
        windowEndMs: Long = System.currentTimeMillis() + 48L * 3600_000L,
        maxPrograms: Int = 150_000,
        onChannelName: ((id: String, displayName: String) -> Unit)? = null,
        onBatch: (List<EpgProgram>) -> Unit
    ) {
        val buffered = BufferedInputStream(inputStream, 16 * 1024)
        val stream = if (isGzipHint || isGzipStream(buffered)) {
            GZIPInputStream(buffered, 16 * 1024)
        } else {
            buffered
        }

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")

        val batch = ArrayList<EpgProgram>(500)
        var total = 0

        var inChannel = false
        var channelTagId = ""
        val displayNameBuf = StringBuilder()

        var inProgramme = false
        var chanId = ""
        var startMs = 0L
        var endMs = 0L
        val titleBuf = StringBuilder()
        val descBuf = StringBuilder()
        val categoryBuf = StringBuilder()
        var icon = ""
        var currentTag = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && total < maxPrograms) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    currentTag = tag
                    when {
                        tag == "channel" -> {
                            inChannel = true
                            channelTagId = parser.getAttributeValue(null, "id").orEmpty()
                            displayNameBuf.setLength(0)
                        }
                        inChannel && tag == "display-name" -> {
                            displayNameBuf.setLength(0)
                        }
                        tag == "programme" -> {
                            inProgramme = true
                            chanId = parser.getAttributeValue(null, "channel").orEmpty()
                            startMs = parseXmltvTime(parser.getAttributeValue(null, "start").orEmpty())
                            endMs = parseXmltvTime(parser.getAttributeValue(null, "stop").orEmpty())
                            titleBuf.setLength(0)
                            descBuf.setLength(0)
                            categoryBuf.setLength(0)
                            icon = ""
                        }
                        inProgramme && tag == "icon" -> {
                            icon = parser.getAttributeValue(null, "src").orEmpty()
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty()
                    if (txt.isNotEmpty()) {
                        when {
                            inChannel && currentTag == "display-name" -> displayNameBuf.append(txt)
                            inProgramme -> when (currentTag) {
                                "title" -> titleBuf.append(txt)
                                "desc" -> descBuf.append(txt)
                                "category" -> categoryBuf.append(txt)
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name
                    if (tag == "display-name" && inChannel) {
                        val dn = displayNameBuf.toString().trim()
                        if (channelTagId.isNotBlank() && dn.isNotBlank()) {
                            onChannelName?.invoke(channelTagId, dn)
                        }
                    } else if (tag == "channel" && inChannel) {
                        inChannel = false
                        channelTagId = ""
                    } else if (tag == "programme" && inProgramme) {
                        val title = titleBuf.toString().trim()
                        if (chanId.isNotBlank() && title.isNotBlank() && startMs > 0 && endMs > startMs &&
                            endMs >= windowStartMs && startMs <= windowEndMs
                        ) {
                            batch.add(
                                EpgProgram(
                                    channelKey = chanId,
                                    title = title,
                                    description = descBuf.toString().trim(),
                                    category = categoryBuf.toString().trim(),
                                    startMs = startMs,
                                    endMs = endMs,
                                    posterUrl = icon
                                )
                            )
                            total++
                            if (batch.size >= 500) {
                                onBatch(batch.toList())
                                batch.clear()
                            }
                        }
                        inProgramme = false
                    }
                    if (currentTag == tag) currentTag = ""
                }
            }
            event = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
        }
    }

    private fun isGzipStream(stream: BufferedInputStream): Boolean {
        stream.mark(2)
        val b1 = stream.read()
        val b2 = stream.read()
        stream.reset()
        return b1 == 0x1F && b2 == 0x8B
    }

    private fun parseXmltvTime(raw: String): Long {
        val cleaned = raw.trim()
        if (cleaned.length < 14) return 0L
        val datePart = cleaned.substring(0, 14)
        val tzPart = cleaned.substring(14).trim().replace(" ", "")
        return runCatching {
            val sdf = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
            sdf.timeZone = if (tzPart.length >= 5 && (tzPart[0] == '+' || tzPart[0] == '-')) {
                val sign = tzPart[0]
                val hh = tzPart.substring(1, 3)
                val mm = tzPart.substring(3, 5)
                TimeZone.getTimeZone("GMT$sign$hh:$mm")
            } else {
                TimeZone.getTimeZone("UTC")
            }
            sdf.parse(datePart)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
