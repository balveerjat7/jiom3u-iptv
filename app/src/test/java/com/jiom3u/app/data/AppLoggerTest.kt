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
}
