package com.jiom3u.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    private val certA = "certificate-A-der-bytes".toByteArray()
    private val certB = "certificate-B-der-bytes".toByteArray()
    private val certC = "certificate-C-der-bytes".toByteArray()

    @Test
    fun identicalSingleCertificateMatches() {
        assertTrue(
            AppUpdateManager.signingCertificateDigestsMatch(
                listOf(certA),
                listOf(certA.copyOf())
            )
        )
    }

    @Test
    fun differentCertificateDoesNotMatch() {
        assertFalse(AppUpdateManager.signingCertificateDigestsMatch(listOf(certA), listOf(certB)))
    }

    @Test
    fun emptyCertificatesDoNotMatch() {
        assertFalse(AppUpdateManager.signingCertificateDigestsMatch(emptyList(), emptyList()))
        assertFalse(AppUpdateManager.signingCertificateDigestsMatch(listOf(certA), emptyList()))
    }

    @Test
    fun multipleCertificatesMatchRegardlessOfOrder() {
        assertTrue(
            AppUpdateManager.signingCertificateDigestsMatch(
                listOf(certA, certB, certC),
                listOf(certC, certA, certB)
            )
        )
    }

    @Test
    fun differingSignerCountOrAnyDifferentCertificateDoesNotMatch() {
        assertFalse(
            AppUpdateManager.signingCertificateDigestsMatch(
                listOf(certA, certB),
                listOf(certA)
            )
        )
        assertFalse(
            AppUpdateManager.signingCertificateDigestsMatch(
                listOf(certA, certB),
                listOf(certA, certC)
            )
        )
    }
}
