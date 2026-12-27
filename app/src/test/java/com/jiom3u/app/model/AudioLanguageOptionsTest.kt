package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLanguageOptionsTest {

    @Test
    fun autoReturnsEmptyPreferredCodesAndNeverMatches() {
        assertEquals(emptyList<String>(), AudioLanguageOptions.preferredExoCodes("auto"))
        assertEquals(emptyList<String>(), AudioLanguageOptions.preferredExoCodes(""))
        assertFalse(AudioLanguageOptions.matchesTrack("auto", "hi", "Hindi Stereo"))
    }

    @Test
    fun hindiAndEnglishReturnIso1AndIso2Codes() {
        assertEquals(listOf("hi", "hin"), AudioLanguageOptions.preferredExoCodes("hi"))
        assertEquals(listOf("en", "eng"), AudioLanguageOptions.preferredExoCodes("en"))
        assertEquals(listOf("ta", "tam"), AudioLanguageOptions.preferredExoCodes("ta"))
    }

    @Test
    fun matchesTrackByLanguageTagOrLabelFallback() {
        assertTrue(AudioLanguageOptions.matchesTrack("hi", "hin", "Audio 1"))
        assertTrue(AudioLanguageOptions.matchesTrack("hi", "hi-IN", null))
        assertTrue(AudioLanguageOptions.matchesTrack("hi", null, "Hindi • Stereo • 128 kbps"))
        assertTrue(AudioLanguageOptions.matchesTrack("bn", null, "Bangla HD"))
        assertFalse(AudioLanguageOptions.matchesTrack("hi", "eng", "English • Stereo"))
        assertFalse(AudioLanguageOptions.matchesTrack("ta", "tel", "Telugu"))
    }
}
