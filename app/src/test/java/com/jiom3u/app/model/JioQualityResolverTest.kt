package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class JioQualityResolverTest {

    private fun jioChannel(
        id: String = "jio_1",
        jioId: String = "144",
        streamUrl: String = "http://127.0.0.1:5001/live/144",
        drmLicenseKey: String = ""
    ) = Channel(
        id = id,
        playlistId = "builtin_jiotv_go",
        name = "Colors HD",
        streamUrl = streamUrl,
        isJioChannel = true,
        jioChannelId = jioId,
        drmLicenseKey = drmLicenseKey
    )

    @Test
    fun drmChannelAppliesLowAndMediumQualityParam() {
        val drm = jioChannel(
            streamUrl = "http://127.0.0.1:5001/drm/144/index.mpd",
            drmLicenseKey = "http://127.0.0.1:5001/drm/license/144"
        )
        assertEquals(
            "http://127.0.0.1:5001/drm/144/index.mpd?q=low",
            JioQualityResolver.resolveJioLiveStreamUrl(drm, "http://127.0.0.1:5001", JioTvQuality.LOW, preferMax = false)
        )
        assertEquals(
            "http://127.0.0.1:5001/drm/144/index.mpd?q=medium",
            JioQualityResolver.resolveJioLiveStreamUrl(drm, "http://127.0.0.1:5001", JioTvQuality.MEDIUM, preferMax = false)
        )
    }

    @Test
    fun drmChannelStripsOldQueryParamForAutoOrMax() {
        val drmWithQ = jioChannel(
            streamUrl = "http://127.0.0.1:5001/drm/144/index.mpd?q=low",
            drmLicenseKey = "http://127.0.0.1:5001/drm/license/144"
        )
        assertEquals(
            "http://127.0.0.1:5001/drm/144/index.mpd",
            JioQualityResolver.resolveJioLiveStreamUrl(drmWithQ, "http://127.0.0.1:5001", JioTvQuality.HIGH, preferMax = true)
        )
        assertEquals(
            "http://127.0.0.1:5001/drm/144/index.mpd",
            JioQualityResolver.resolveJioLiveStreamUrl(drmWithQ, "http://127.0.0.1:5001", JioTvQuality.AUTO, preferMax = false)
        )
    }

    @Test
    fun nonDrmJioChannelUsesLiveQualityPath() {
        val live = jioChannel()
        assertEquals(
            "http://127.0.0.1:5001/live/low/144",
            JioQualityResolver.resolveJioLiveStreamUrl(live, "http://127.0.0.1:5001/", JioTvQuality.LOW, preferMax = false)
        )
        assertEquals(
            "http://127.0.0.1:5001/live/144",
            JioQualityResolver.resolveJioLiveStreamUrl(live, "http://127.0.0.1:5001/", JioTvQuality.HIGH, preferMax = true)
        )
    }

    @Test
    fun nonJioChannelReturnsOriginalStreamUrl() {
        val m3u = Channel(
            id = "m3u_1",
            playlistId = "fc_in",
            name = "DD News",
            streamUrl = "https://example.com/ddnews.m3u8",
            isJioChannel = false
        )
        assertEquals(
            "https://example.com/ddnews.m3u8",
            JioQualityResolver.resolveJioLiveStreamUrl(m3u, "http://127.0.0.1:5001", JioTvQuality.LOW, preferMax = false)
        )
    }

    @Test
    fun pickEffectivePreferredQualityUsesExplicitThenSessionThenSettings() {
        assertEquals(
            JioTvQuality.LOW,
            JioQualityResolver.pickEffectivePreferredQuality(JioTvQuality.LOW, JioTvQuality.MEDIUM, JioTvQuality.HIGH)
        )
        assertEquals(
            JioTvQuality.MEDIUM,
            JioQualityResolver.pickEffectivePreferredQuality(null, JioTvQuality.MEDIUM, JioTvQuality.HIGH)
        )
        assertEquals(
            JioTvQuality.HIGH,
            JioQualityResolver.pickEffectivePreferredQuality(null, null, JioTvQuality.HIGH)
        )
    }

    @Test
    fun channelStateWithHiddenAndBulkIdsUpdateCorrectly() {
        val c1 = jioChannel(id = "c1")
        val c2 = jioChannel(id = "c2")
        val list = listOf(c1, c2)

        val single = ChannelState.withHidden(list, "c1", true)
        assertEquals(true, single[0].isHidden)
        assertEquals(false, single[1].isHidden)
        assertSame(single, ChannelState.withHidden(single, "c1", true))

        val bulk = ChannelState.withHiddenIds(single, setOf("c1", "c2"), true)
        assertEquals(true, bulk[0].isHidden)
        assertEquals(true, bulk[1].isHidden)

        val restored = ChannelState.withHiddenIds(bulk, setOf("c1", "c2"), false)
        assertEquals(false, restored[0].isHidden)
        assertEquals(false, restored[1].isHidden)
    }
}
