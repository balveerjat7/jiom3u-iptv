package com.jiom3u.app.data

import com.jiom3u.app.model.EpgProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xmlpull.v1.XmlPullParserException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPOutputStream

class XmltvParserTest {

    private fun utcMs(iso: String): Long {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(iso)!!.time
    }

    private fun parseAll(
        xml: String,
        windowStartMs: Long = utcMs("2026-12-26T00:00:00Z"),
        windowEndMs: Long = utcMs("2026-12-28T00:00:00Z"),
        maxPrograms: Int = 150_000
    ): List<EpgProgram> {
        val result = mutableListOf<EpgProgram>()
        XmltvParser.parseStream(
            inputStream = ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)),
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            maxPrograms = maxPrograms
        ) { batch -> result.addAll(batch) }
        return result
    }

    @Test
    fun parsesProgrammeFieldsAndTimezoneOffsets() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <programme start="20261226180000 +0530" stop="20261226190000 +0530" channel="aajtak.in">
                <title lang="en">Prime Time News</title>
                <desc lang="en">Evening bulletin with headlines.</desc>
                <category lang="en">News</category>
                <icon src="https://example.com/poster.png" />
              </programme>
              <programme start="20261226080000 -0400" stop="20261226093000 -0400" channel="us.ch">
                <title>Morning Show</title>
              </programme>
              <programme start="20261226150000" stop="20261226160000" channel="utc.ch">
                <title>UTC Default</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = parseAll(xml)
        assertEquals(3, programs.size)

        val p1 = programs[0]
        assertEquals("aajtak.in", p1.channelKey)
        assertEquals("Prime Time News", p1.title)
        assertEquals("Evening bulletin with headlines.", p1.description)
        assertEquals("News", p1.category)
        assertEquals("https://example.com/poster.png", p1.posterUrl)
        assertEquals(utcMs("2026-12-26T12:30:00Z"), p1.startMs)
        assertEquals(utcMs("2026-12-26T13:30:00Z"), p1.endMs)

        val p2 = programs[1]
        assertEquals(utcMs("2026-12-26T12:00:00Z"), p2.startMs)
        assertEquals(utcMs("2026-12-26T13:30:00Z"), p2.endMs)

        val p3 = programs[2]
        assertEquals(utcMs("2026-12-26T15:00:00Z"), p3.startMs)
        assertEquals(utcMs("2026-12-26T16:00:00Z"), p3.endMs)
    }

    @Test
    fun filtersByWindowAndSkipsInvalidEntries() {
        val xml = """
            <tv>
              <programme start="20261225000000 +0000" stop="20261225010000 +0000" channel="ch1"><title>Too Old</title></programme>
              <programme start="20261225233000 +0000" stop="20261226003000 +0000" channel="ch1"><title>Overlaps Start</title></programme>
              <programme start="20261228010000 +0000" stop="20261228020000 +0000" channel="ch1"><title>Too Far</title></programme>
              <programme start="20261226100000 +0000" stop="20261226100000 +0000" channel="ch1"><title>Zero Length</title></programme>
              <programme start="20261226120000 +0000" stop="20261226110000 +0000" channel="ch1"><title>Negative Length</title></programme>
              <programme start="bad" stop="20261226110000 +0000" channel="ch1"><title>Bad Date</title></programme>
              <programme start="20261226100000 +0000" stop="20261226110000 +0000" channel=""><title>No Channel</title></programme>
              <programme start="20261226100000 +0000" stop="20261226110000 +0000" channel="ch1"><title>   </title></programme>
            </tv>
        """.trimIndent()

        val programs = parseAll(xml)
        assertEquals(1, programs.size)
        assertEquals("Overlaps Start", programs[0].title)
    }

    @Test
    fun autoDetectsGzipStreamAndRespectsGzipHint() {
        val xml = """
            <tv>
              <programme start="20261226100000 +0000" stop="20261226110000 +0000" channel="gz.ch">
                <title>Gzipped Show</title>
              </programme>
            </tv>
        """.trimIndent()
        val gzBytes = ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { it.write(xml.toByteArray(Charsets.UTF_8)) }
            out.toByteArray()
        }

        val autoResult = mutableListOf<EpgProgram>()
        XmltvParser.parseStream(
            inputStream = ByteArrayInputStream(gzBytes),
            isGzipHint = false,
            windowStartMs = utcMs("2026-12-26T00:00:00Z"),
            windowEndMs = utcMs("2026-12-27T00:00:00Z")
        ) { autoResult.addAll(it) }
        assertEquals(1, autoResult.size)
        assertEquals("Gzipped Show", autoResult[0].title)

        val hintedResult = mutableListOf<EpgProgram>()
        XmltvParser.parseStream(
            inputStream = ByteArrayInputStream(gzBytes),
            isGzipHint = true,
            windowStartMs = utcMs("2026-12-26T00:00:00Z"),
            windowEndMs = utcMs("2026-12-27T00:00:00Z")
        ) { hintedResult.addAll(it) }
        assertEquals(1, hintedResult.size)
    }

    @Test
    fun splitsLargeStreamsInto500ItemBatchesAndRespectsMaxPrograms() {
        val sb = StringBuilder("<tv>")
        for (i in 0 until 550) {
            sb.append("""<programme start="20261226100000 +0000" stop="20261226110000 +0000" channel="ch$i"><title>Show $i</title></programme>""")
        }
        sb.append("</tv>")
        val xml = sb.toString()

        val batchSizes = mutableListOf<Int>()
        XmltvParser.parseStream(
            inputStream = ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)),
            windowStartMs = utcMs("2026-12-26T00:00:00Z"),
            windowEndMs = utcMs("2026-12-27T00:00:00Z")
        ) { batchSizes.add(it.size) }
        assertEquals(listOf(500, 50), batchSizes)

        val capped = parseAll(xml, maxPrograms = 25)
        assertEquals(25, capped.size)
    }

    @Test
    fun emptyDocumentProducesNoPrograms() {
        assertTrue(parseAll("<tv></tv>").isEmpty())
    }

    @Test(expected = XmlPullParserException::class)
    fun malformedXmlThrowsXmlPullParserException() {
        parseAll("<tv><programme start=\"20261226100000 +0000\"><title>Broken</tv>")
    }

    @Test
    fun parsesChannelDisplayNamesAndNormalizesNames() {
        val xml = """
            <tv>
              <channel id="173"><display-name>Aaj Tak</display-name></channel>
              <channel id="191"><display-name>Colors HD</display-name></channel>
              <programme start="20261226100000 +0000" stop="20261226110000 +0000" channel="173">
                <title>Breaking News</title>
              </programme>
            </tv>
        """.trimIndent()

        val channelNames = mutableMapOf<String, String>()
        val programs = mutableListOf<EpgProgram>()
        XmltvParser.parseStream(
            inputStream = ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)),
            windowStartMs = utcMs("2026-12-26T00:00:00Z"),
            windowEndMs = utcMs("2026-12-27T00:00:00Z"),
            onChannelName = { id, dn -> channelNames[id] = dn }
        ) { programs.addAll(it) }

        assertEquals("Aaj Tak", channelNames["173"])
        assertEquals("Colors HD", channelNames["191"])
        assertEquals(1, programs.size)

        assertEquals(
            XmltvParser.normalizeChannelName("Aaj Tak (1080p)"),
            XmltvParser.normalizeChannelName("Aaj Tak")
        )
        assertEquals(
            XmltvParser.normalizeChannelName("Colors HD [Geo-blocked]"),
            XmltvParser.normalizeChannelName("Colors")
        )
        assertEquals(
            XmltvParser.normalizeChannelName("DD National Ⓨ"),
            XmltvParser.normalizeChannelName("DD National")
        )
    }
}
