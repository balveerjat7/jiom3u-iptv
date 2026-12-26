package com.jiom3u.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun parsesExtM3uHeaderAndChannelAttributes() {
        val m3u = """
            #EXTM3U x-tvg-url="https://example.com/epg.xml.gz"
            #EXTINF:-1 tvg-id="ch1.in" tvg-logo="https://example.com/logo.png" group-title="News" tvg-language="Hindi" catchup-days="7" catchup-source="https://example.com/c/{utc}",Aaj Tak HD
            https://example.com/live/aajtak.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse("pl_1", m3u)
        assertEquals("https://example.com/epg.xml.gz", parsed.epgUrl)
        assertEquals(1, parsed.channels.size)

        val ch = parsed.channels[0]
        assertEquals("pl_1", ch.playlistId)
        assertEquals("Aaj Tak HD", ch.name)
        assertEquals("ch1.in", ch.tvgId)
        assertEquals("https://example.com/logo.png", ch.logoUrl)
        assertEquals("News", ch.group)
        assertEquals("Hindi", ch.language)
        assertTrue(ch.isHd)
        assertTrue(ch.isCatchupAvailable)
        assertEquals(7, ch.catchupDays)
        assertEquals("https://example.com/c/{utc}", ch.catchupSource)
        assertEquals("https://example.com/live/aajtak.m3u8", ch.streamUrl)
        assertEquals(0, ch.sortOrder)
    }

    @Test
    fun supportsUrlTvgFallbackAndBomAndQuotedComma() {
        val m3u = "\uFEFF#EXTM3U url-tvg=\"https://example.com/alt-epg.xml\"\n" +
            "#EXTINF:-1 tvg-name=\"Fallback Name\" group-title=\"News, World\",Sony SAB\n" +
            "https://example.com/sab.m3u8\n"

        val parsed = M3uParser.parse("pl_bom", m3u, defaultLanguage = "Hindi")
        assertEquals("https://example.com/alt-epg.xml", parsed.epgUrl)
        assertEquals(1, parsed.channels.size)

        val ch = parsed.channels[0]
        assertEquals("Sony SAB", ch.name)
        assertEquals("News, World", ch.group)
        assertEquals("Hindi", ch.language)
        assertFalse(ch.isHd)
    }

    @Test
    fun appliesDefaultLanguageOnlyWhenMissingAndNormalizesUndefinedGroup() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 group-title="Undefined",Channel One
            https://example.com/1.m3u8
            #EXTINF:-1 group-title="" tvg-language="Tamil",Channel Two
            https://example.com/2.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse("pl_lang", m3u, defaultLanguage = "Hindi")
        assertEquals(2, parsed.channels.size)
        assertEquals("General", parsed.channels[0].group)
        assertEquals("Hindi", parsed.channels[0].language)
        assertEquals("General", parsed.channels[1].group)
        assertEquals("Tamil", parsed.channels[1].language)
    }

    @Test
    fun parsesKodiPropDrmAndVlcOptAndPipeHeaders() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="drm1",Star Sports HD
            #KODIPROP:inputstream.adaptive.manifest_type=mpd
            #KODIPROP:inputstream.adaptive.license_type=clearkey
            #KODIPROP:inputstream.adaptive.license_key=abc123:def456
            #KODIPROP:inputstream.adaptive.stream_headers=User-Agent=KodiUA&Referer=https://kodi.example/
            https://example.com/drm.mpd|User-Agent=PipeUA&Referer=https://pipe.example/
            #EXTINF:-1,Vlc Channel
            #EXTVLCOPT:http-user-agent=VlcAgent/1.0
            #EXTVLCOPT:http-referrer=https://vlc.example/
            https://example.com/vlc.m3u8
            #EXTINF:-1,Pipe Only
            https://example.com/pipe.m3u8|user-agent=OnlyPipeUA&referer=https://onlypipe.example/
        """.trimIndent()

        val parsed = M3uParser.parse("pl_hdr", m3u)
        assertEquals(3, parsed.channels.size)

        val drm = parsed.channels[0]
        assertEquals("mpd", drm.manifestType)
        assertEquals("clearkey", drm.drmLicenseType)
        assertEquals("abc123:def456", drm.drmLicenseKey)
        assertEquals("KodiUA", drm.userAgent)
        assertEquals("https://kodi.example/", drm.referer)
        assertEquals("https://example.com/drm.mpd", drm.streamUrl)

        val vlc = parsed.channels[1]
        assertEquals("VlcAgent/1.0", vlc.userAgent)
        assertEquals("https://vlc.example/", vlc.referer)

        val pipe = parsed.channels[2]
        assertEquals("OnlyPipeUA", pipe.userAgent)
        assertEquals("https://onlypipe.example/", pipe.referer)
        assertEquals("https://example.com/pipe.m3u8", pipe.streamUrl)
    }

    @Test
    fun filtersYouTubePageUrlsAndResetsPendingState() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 group-title="News",YT Channel 1
            #KODIPROP:inputstream.adaptive.manifest_type=mpd
            https://www.youtube.com/watch?v=dQw4w9WgXcQ
            #EXTINF:-1 group-title="Music",YT Short
            https://youtu.be/abc123xyz
            #EXTINF:-1 group-title="Movies",Real Channel
            https://example.com/movies.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse("pl_yt", m3u)
        assertEquals(1, parsed.channels.size)
        val ch = parsed.channels[0]
        assertEquals("Real Channel", ch.name)
        assertEquals("Movies", ch.group)
        assertEquals("", ch.manifestType)
    }

    @Test
    fun handlesEmptyContentCommentsAndBareUrls() {
        assertTrue(M3uParser.parse("pl_empty", "").channels.isEmpty())
        assertTrue(M3uParser.parse("pl_cmt", "#EXTM3U\n# random comment\n\n").channels.isEmpty())

        val bare = """
            https://example.com/live1.m3u8
            rtmp://example.com/live2
            rtsp://example.com/live3
            not-a-valid-line
        """.trimIndent()
        val parsed = M3uParser.parse("pl_bare", bare)
        assertEquals(3, parsed.channels.size)
        assertEquals("Channel 1", parsed.channels[0].name)
        assertEquals("rtmp://example.com/live2", parsed.channels[1].streamUrl)
        assertEquals("rtsp://example.com/live3", parsed.channels[2].streamUrl)
    }

    @Test
    fun stableChannelIdIsDeterministicAndDistinct() {
        val id1 = M3uParser.stableChannelId("pl1", "tvg1", "Name", "https://a.com/1.m3u8")
        val id2 = M3uParser.stableChannelId("pl1", "tvg1", "Name", "https://a.com/1.m3u8")
        val id3 = M3uParser.stableChannelId("pl2", "tvg1", "Name", "https://a.com/1.m3u8")
        val id4 = M3uParser.stableChannelId("pl1", "tvg1", "Name", "https://a.com/2.m3u8")

        assertEquals(16, id1.length)
        assertEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertNotEquals(id1, id4)
    }
}
