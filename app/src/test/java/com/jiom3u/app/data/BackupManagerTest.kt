package com.jiom3u.app.data

import com.jiom3u.app.model.AppSettings
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.PlaylistType
import com.jiom3u.app.model.ProgramReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    private fun samplePlaylists() = listOf(
        Playlist(
            id = "builtin_jiotv_go",
            name = "JioTV Go (Built-in)",
            type = PlaylistType.JIOTV_GO,
            enabled = true,
            channelCount = 1052
        ),
        Playlist(
            id = "xtream_1",
            name = "My Xtream",
            type = PlaylistType.XTREAM,
            xtreamHost = "http://iptv.example.com:8080",
            xtreamUsername = "demo_user",
            xtreamPassword = "super_secret_password",
            enabled = true,
            channelCount = 500
        )
    )

    private fun sampleEdits() = listOf(
        ChannelEdit(channelId = "jio_143", customName = "Colors HD", isFavorite = true, isProtected = true),
        ChannelEdit(channelId = "ext_99", isHidden = true, customSortOrder = -1)
    )

    private fun sampleSettings() = AppSettings(
        pinLockEnabled = true,
        pinHash = "deadbeef1234",
        hdOnlyOnWifi = true,
        mobileDataMaxHeight = 480,
        hasCompletedSetup = false
    )

    private fun sampleReminders(nowMs: Long) = listOf(
        ProgramReminder("r_past", "jio_143", "Colors HD", "Old Show", nowMs - 7200_000L, nowMs - 3600_000L, 5),
        ProgramReminder("r_future", "jio_143", "Colors HD", "Live Match", nowMs + 3600_000L, nowMs + 7200_000L, 15)
    )

    @Test
    fun plainBackup_stripsXtreamPasswordAndPin_andPreservesJioEdits() {
        val now = 1_700_000_000_000L
        val payload = BackupManager.buildPayload(
            appVersion = "1.23.0",
            playlists = samplePlaylists(),
            edits = sampleEdits(),
            settings = sampleSettings(),
            reminders = sampleReminders(now),
            includeXtreamPasswords = false,
            nowMs = now
        )
        val raw = BackupManager.exportToText(payload, encryptionPassword = null)
        assertFalse(BackupManager.isEncrypted(raw))
        assertFalse(raw.contains("super_secret_password"))
        assertFalse(raw.contains("deadbeef1234"))

        val restored = BackupManager.decodeBackup(raw).getOrThrow()
        assertEquals(2, restored.playlists.size)
        assertEquals("", restored.playlists.first { it.id == "xtream_1" }.xtreamPassword)
        assertFalse(restored.settings.pinLockEnabled)
        assertEquals("", restored.settings.pinHash)
        assertTrue(restored.settings.hasCompletedSetup)
        assertEquals(480, restored.settings.mobileDataMaxHeight)
        assertEquals(1, restored.reminders.size)
        assertEquals("r_future", restored.reminders.first().id)

        val summary = BackupManager.summarize(restored)
        assertEquals(1, summary.favoriteCount)
        assertEquals(1, summary.jioEditCount)
        assertEquals(1, summary.xtreamWithoutPasswordCount)
        assertFalse(summary.hasXtreamPasswords)
    }

    @Test
    fun encryptedBackup_roundTripsXtreamPassword_andRejectsWrongPassword() {
        val now = 1_700_000_000_000L
        val payload = BackupManager.buildPayload(
            appVersion = "1.23.0",
            playlists = samplePlaylists(),
            edits = sampleEdits(),
            settings = sampleSettings(),
            reminders = sampleReminders(now),
            includeXtreamPasswords = true,
            nowMs = now
        )
        val raw = BackupManager.exportToText(payload, encryptionPassword = "myBackupPassword!")
        assertTrue(BackupManager.isEncrypted(raw))
        assertFalse(raw.contains("super_secret_password"))
        assertFalse(raw.contains("demo_user"))

        val wrongPassResult = BackupManager.decodeBackup(raw, password = "wrongPassword")
        assertTrue(wrongPassResult.isFailure)

        val restored = BackupManager.decodeBackup(raw, password = "myBackupPassword!").getOrThrow()
        assertTrue(restored.hasXtreamPasswords)
        assertEquals("super_secret_password", restored.playlists.first { it.id == "xtream_1" }.xtreamPassword)
        assertEquals(0, BackupManager.summarize(restored).xtreamWithoutPasswordCount)
    }

    @Test
    fun exportToText_withoutPassword_stripsEvenIfPayloadHadXtreamPassword() {
        val payload = BackupManager.buildPayload(
            appVersion = "1.23.0",
            playlists = samplePlaylists(),
            edits = emptyList(),
            settings = AppSettings(),
            reminders = emptyList(),
            includeXtreamPasswords = true
        )
        val raw = BackupManager.exportToText(payload, encryptionPassword = null)
        assertFalse(raw.contains("super_secret_password"))
    }
}
