package com.jiom3u.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeadChannelCheckerTest {

    @Test
    fun checksOnlyHttpAndHttpsUrls() {
        assertTrue(DeadChannelChecker.isCheckableHttpUrl("https://example.com/live.m3u8"))
        assertTrue(DeadChannelChecker.isCheckableHttpUrl("http://example.com/live.ts"))
        assertFalse(DeadChannelChecker.isCheckableHttpUrl("rtmp://example.com/live"))
        assertFalse(DeadChannelChecker.isCheckableHttpUrl("rtsp://example.com/live"))
        assertFalse(DeadChannelChecker.isCheckableHttpUrl(""))
    }

    @Test
    fun classifiesHttpStatusCodesProperly() {
        assertEquals(ChannelHealthStatus.ALIVE, DeadChannelChecker.classifyHttpStatus(200))
        assertEquals(ChannelHealthStatus.ALIVE, DeadChannelChecker.classifyHttpStatus(206))
        assertEquals(ChannelHealthStatus.ALIVE, DeadChannelChecker.classifyHttpStatus(302))
        assertEquals(ChannelHealthStatus.ALIVE, DeadChannelChecker.classifyHttpStatus(416))

        assertEquals(ChannelHealthStatus.RETRY_GET, DeadChannelChecker.classifyHttpStatus(400))
        assertEquals(ChannelHealthStatus.RETRY_GET, DeadChannelChecker.classifyHttpStatus(403))
        assertEquals(ChannelHealthStatus.RETRY_GET, DeadChannelChecker.classifyHttpStatus(405))
        assertEquals(ChannelHealthStatus.RETRY_GET, DeadChannelChecker.classifyHttpStatus(501))

        assertEquals(ChannelHealthStatus.DEAD, DeadChannelChecker.classifyHttpStatus(401))
        assertEquals(ChannelHealthStatus.DEAD, DeadChannelChecker.classifyHttpStatus(404))
        assertEquals(ChannelHealthStatus.DEAD, DeadChannelChecker.classifyHttpStatus(410))
        assertEquals(ChannelHealthStatus.DEAD, DeadChannelChecker.classifyHttpStatus(500))
        assertEquals(ChannelHealthStatus.DEAD, DeadChannelChecker.classifyHttpStatus(503))
    }
}
