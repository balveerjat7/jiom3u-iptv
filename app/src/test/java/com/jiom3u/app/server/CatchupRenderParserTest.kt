package com.jiom3u.app.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatchupRenderParserTest {

    @Test
    fun parsesDrmTemplateWithGoJsUnicodeEscapes() {
        val html = """
            <!DOCTYPE html>
            <html><head><script src="/static/external/shaka-player.compiled.js"></script></head>
            <body>
            <script>
            async function initPlayer() {
              const licenseUrl = "\/drm?auth=EncKey123\u0026channel_id=143\u0026channel=EncMpd456";
              const isDRM = !!licenseUrl;
              await player.load("\/render.mpd?auth=EncMpd456\u0026q=high");
            }
            </script>
            </body></html>
        """.trimIndent()

        val info = CatchupRenderParser.parseHtml(html, "http://127.0.0.1:5001/")
        assertNotNull(info)
        info!!
        assertTrue(info.isDrm)
        assertEquals("http://127.0.0.1:5001/render.mpd?auth=EncMpd456&q=high", info.playUrl)
        assertEquals("http://127.0.0.1:5001/drm?auth=EncKey123&channel_id=143&channel=EncMpd456", info.licenseUrl)
    }

    @Test
    fun parsesNonDrmHlsTemplate() {
        val html = """
            <script>
            var player = flowplayer("#player", {
                src: "\/catchup/stream/143.m3u8?start=1700000000000\u0026end=1700001800000\u0026srno=261228143000"
            });
            </script>
        """.trimIndent()
        val info = CatchupRenderParser.parseHtml(html, "http://127.0.0.1:5001")
        assertNotNull(info)
        info!!
        assertFalse(info.isDrm)
        assertEquals(
            "http://127.0.0.1:5001/catchup/stream/143.m3u8?start=1700000000000&end=1700001800000&srno=261228143000",
            info.playUrl
        )
        assertEquals("", info.licenseUrl)
    }

    @Test
    fun resolvesRelativeUrlsAgainstRemoteServerBaseUrl() {
        val html = """<script>const licenseUrl = "/drm?auth=AAA\u0026channel_id=5&channel=BBB"; await player.load("/render.mpd?auth=BBB");</script>"""
        val info = CatchupRenderParser.parseHtml(html, "https://jio.example.com:5443")
        assertNotNull(info)
        info!!
        assertEquals("https://jio.example.com:5443/render.mpd?auth=BBB", info.playUrl)
        assertEquals("https://jio.example.com:5443/drm?auth=AAA&channel_id=5&channel=BBB", info.licenseUrl)
    }

    @Test
    fun handlesEscapedQuotesAndTimesplayAbsoluteMpd() {
        val html = """<script>const licenseUrl = "/drm?auth=K"; await player.load("https://cdn.jio.com/path/file.mpd?token=abc\u0026sig=x\"y");</script>"""
        val info = CatchupRenderParser.parseHtml(html, "http://127.0.0.1:5001")
        assertNotNull(info)
        info!!
        assertEquals("https://cdn.jio.com/path/file.mpd?token=abc&sig=x\"y", info.playUrl)
        assertEquals("http://127.0.0.1:5001/drm?auth=K", info.licenseUrl)
    }

    @Test
    fun returnsNullWhenNoPlayableUrlFound() {
        assertNull(CatchupRenderParser.parseHtml("<html><body>Error</body></html>", "http://127.0.0.1:5001"))
    }
}
