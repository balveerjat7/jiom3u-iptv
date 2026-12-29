package com.jiom3u.app.model

import com.jiom3u.app.server.JioTvApiClient
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamFormatResolverTest {

    @Test
    fun catchupM3u8OverridesChannelMpdManifestAndDisablesDrm() {
        val url = "http://127.0.0.1:5001/catchup/stream/123.m3u8?start=1000&end=2000&srno=261227"
        val isCatchup = StreamFormatResolver.isCatchupStream(url, hasCatchupTitle = true)

        assertTrue(isCatchup)
        assertEquals(
            StreamFormatResolver.MIME_KEY_HLS,
            StreamFormatResolver.resolveMimeTypeKey(
                streamUrl = url,
                channelManifestType = "mpd",
                isCatchup = isCatchup
            )
        )
        assertFalse(
            StreamFormatResolver.shouldAttachChannelDrm(
                streamUrl = url,
                channelDrmLicenseKey = "https://license.example/key",
                isCatchup = isCatchup
            )
        )
    }

    @Test
    fun liveDrmChannelUsesMpdAndAttachesDrm() {
        val url = "http://127.0.0.1:5001/live/mpd/123"
        val isCatchup = StreamFormatResolver.isCatchupStream(url, hasCatchupTitle = false)

        assertFalse(isCatchup)
        assertEquals(
            StreamFormatResolver.MIME_KEY_DASH,
            StreamFormatResolver.resolveMimeTypeKey(
                streamUrl = url,
                channelManifestType = "mpd",
                isCatchup = isCatchup
            )
        )
        assertTrue(
            StreamFormatResolver.shouldAttachChannelDrm(
                streamUrl = url,
                channelDrmLicenseKey = "https://license.example/key",
                isCatchup = isCatchup
            )
        )
    }

    @Test
    fun autoReconnectStopsOnMalformedAndHttpStatusErrors() {
        assertFalse(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_PARSING_MANIFEST_MALFORMED", isCatchup = true))
        assertFalse(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_PARSING_MANIFEST_MALFORMED", isCatchup = false))
        assertFalse(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_IO_BAD_HTTP_STATUS", isCatchup = true))
        assertFalse(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_IO_BAD_HTTP_STATUS", isCatchup = false))
        assertFalse(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_PARSING_CONTAINER_MALFORMED", isCatchup = false))
        assertTrue(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", isCatchup = true))
        assertTrue(StreamFormatResolver.shouldAutoReconnect("ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT", isCatchup = false))
    }

    @Test
    fun catchupRenderMpdUrlResolvesAsDashEvenWithCatchupTitle() {
        val url = "http://127.0.0.1:5001/render.mpd?auth=AbCdEf-_123"
        val isCatchup = StreamFormatResolver.isCatchupStream(url, hasCatchupTitle = true)
        assertTrue(isCatchup)
        assertEquals(
            StreamFormatResolver.MIME_KEY_DASH,
            StreamFormatResolver.resolveMimeTypeKey(
                streamUrl = url,
                channelManifestType = "mpd",
                isCatchup = isCatchup
            )
        )
    }

    @Test
    fun buildCatchupRenderUrlFormatsParams() {
        val api = JioTvApiClient(OkHttpClient())
        val prog = EpgProgram(
            channelKey = "jio:143",
            title = "Show",
            startMs = 1700000000000L,
            endMs = 1700001800000L,
            srno = "261228143000.0"
        )
        assertEquals(
            "http://127.0.0.1:5001/catchup/render/143?start=1700000000000&end=1700001800000&srno=261228143000",
            api.buildCatchupRenderUrl("http://127.0.0.1:5001/", "143", prog, quality = "auto")
        )
        assertEquals(
            "http://127.0.0.1:5001/catchup/render/143?start=1700000000000&end=1700001800000&srno=261228143000&q=high",
            api.buildCatchupRenderUrl("http://127.0.0.1:5001", "143", prog, quality = "high")
        )
    }

    @Test
    fun buildCatchupUrlOmitsBlankSrnoAndEncodesPresentSrno() {
        val api = JioTvApiClient(OkHttpClient())
        val baseProg = EpgProgram(
            channelKey = "jio:472",
            title = "Show",
            startMs = 1700000000000L,
            endMs = 1700001800000L,
            srno = ""
        )
        assertEquals(
            "http://127.0.0.1:5001/catchup/stream/472.m3u8?start=1700000000000&end=1700001800000",
            api.buildCatchupUrl("http://127.0.0.1:5001/", "472", baseProg)
        )
        val withSrno = baseProg.copy(srno = "261227 001")
        assertEquals(
            "http://127.0.0.1:5001/catchup/stream/472.m3u8?start=1700000000000&end=1700001800000&srno=261227+001",
            api.buildCatchupUrl("http://127.0.0.1:5001", "472", withSrno)
        )
    }

    @Test
    fun friendlyPlaybackErrorExplainsUnavailableCatchup() {
        assertEquals(
            "Catch-up is not available for this show on JioTV.",
            StreamFormatResolver.friendlyPlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", "Source error", isCatchup = true)
        )
    }
}
