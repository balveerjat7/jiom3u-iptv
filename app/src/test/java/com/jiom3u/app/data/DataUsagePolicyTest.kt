package com.jiom3u.app.data

import com.jiom3u.app.model.JioTvQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DataUsagePolicyTest {

    @Test
    fun wifiIgnoresMobileDataCaps() {
        assertEquals(
            DataUsagePolicy.UNLIMITED_HEIGHT,
            DataUsagePolicy.computeMaxVideoHeight(NetworkKind.WIFI, mobileDataMaxHeight = 360, hdOnlyOnWifi = true)
        )
        assertNull(DataUsagePolicy.describeActiveLimit(NetworkKind.WIFI, 480, true))
        assertEquals(
            JioTvQuality.HIGH,
            DataUsagePolicy.computeEffectiveJioQuality(JioTvQuality.HIGH, NetworkKind.WIFI, 360, true)
        )
    }

    @Test
    fun mobileDataEnforcesStricterOfMaxHeightAndHdOnlyOnWifi() {
        // No limit
        assertEquals(
            DataUsagePolicy.UNLIMITED_HEIGHT,
            DataUsagePolicy.computeMaxVideoHeight(NetworkKind.MOBILE, 0, false)
        )
        // HD only on Wi-Fi alone -> 480p cap
        assertEquals(480, DataUsagePolicy.computeMaxVideoHeight(NetworkKind.MOBILE, 0, true))
        assertEquals(
            "Data Saver: 480p (Wi-Fi only HD)",
            DataUsagePolicy.describeActiveLimit(NetworkKind.MOBILE, 720, true)
        )
        // Stricter explicit 360p limit beats HD-only 480p
        assertEquals(360, DataUsagePolicy.computeMaxVideoHeight(NetworkKind.MOBILE, 360, true))
        assertEquals(
            "Data Saver: 360p (Mobile Data)",
            DataUsagePolicy.describeActiveLimit(NetworkKind.MOBILE, 360, true)
        )
        // Explicit 720p without HD-only toggle -> 720p cap
        assertEquals(720, DataUsagePolicy.computeMaxVideoHeight(NetworkKind.MOBILE, 720, false))
    }

    @Test
    fun mapsJioQualityUnderMobileCaps() {
        assertEquals(
            JioTvQuality.LOW,
            DataUsagePolicy.computeEffectiveJioQuality(JioTvQuality.HIGH, NetworkKind.MOBILE, 360, false)
        )
        assertEquals(
            JioTvQuality.MEDIUM,
            DataUsagePolicy.computeEffectiveJioQuality(JioTvQuality.HIGH, NetworkKind.MOBILE, 480, false)
        )
        assertEquals(
            JioTvQuality.LOW,
            DataUsagePolicy.computeEffectiveJioQuality(JioTvQuality.LOW, NetworkKind.MOBILE, 480, true)
        )
        assertEquals(
            JioTvQuality.HIGH,
            DataUsagePolicy.computeEffectiveJioQuality(JioTvQuality.HIGH, NetworkKind.MOBILE, 720, false)
        )
    }

}
