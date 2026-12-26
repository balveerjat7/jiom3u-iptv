package com.jiom3u.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLoggerTest {

    @Test
    fun redactsQuerySecretsHeadersBearerAndPhoneNumbers() {
        val raw = buildString {
            appendLine("Failed GET http://example.com/get.php?username=user1&password=MySecretPass123&token=abcXYZ&hdnea=sig999")
            appendLine("Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig")
            appendLine("Cookie: session=xyz")
            append("Verify otp=482910 phone=9876543210")
        }
        val safe = AppLogger.redactSecrets(raw)

        assertFalse(safe.contains("MySecretPass123"))
        assertFalse(safe.contains("abcXYZ"))
        assertFalse(safe.contains("sig999"))
        assertFalse(safe.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(safe.contains("session=xyz"))
        assertFalse(safe.contains("482910"))
        assertFalse(safe.contains("9876543210"))
        assertTrue(safe.contains("password=***"))
        assertTrue(safe.contains("token=***"))
        assertTrue(safe.contains("hdnea=***"))
        assertTrue(safe.contains("Authorization: ***"))
        assertTrue(safe.contains("Cookie: ***"))
        assertTrue(safe.contains("otp=***"))
        assertTrue(safe.contains("[PHONE]"))
    }

    @Test
    fun redactsXtreamCredentialsInPathQueryAndUserInfo() {
        val raw = buildString {
            appendLine("Player err http://iptv.example.com:8080/live/johnUser99/superPass42/12345.m3u8")
            appendLine("VOD err https://vod.example.com/movie/johnUser99/superPass42/999.mp4")
            appendLine("Series err https://vod.example.com/series/johnUser99/superPass42/555.mkv")
            appendLine("API err http://iptv.example.com/player_api.php?username=johnUser99&password=superPass42")
            appendLine("Basic err http://johnUser99:superPass42@iptv.example.com/playlist.m3u")
            append("Local JioTV http://127.0.0.1:5001/live/high/143")
        }
        val safe = AppLogger.redactSecrets(raw)

        assertFalse(safe.contains("johnUser99"))
        assertFalse(safe.contains("superPass42"))
        assertTrue(safe.contains("/live/***/***/12345.m3u8"))
        assertTrue(safe.contains("/movie/***/***/999.mp4"))
        assertTrue(safe.contains("/series/***/***/555.mkv"))
        assertTrue(safe.contains("username=***"))
        assertTrue(safe.contains("password=***"))
        assertTrue(safe.contains("http://***@iptv.example.com/playlist.m3u"))
        // Local JioTV URL (2 segments, no trailing slash) remains readable for diagnostics
        assertTrue(safe.contains("http://127.0.0.1:5001/live/high/143"))
    }
}
