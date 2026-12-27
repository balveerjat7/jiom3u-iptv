package com.jiom3u.app.data

import com.jiom3u.app.model.AppSettings
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.PlaylistType
import com.jiom3u.app.model.ProgramReminder
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupChannelEdit(
    val channelId: String,
    val customName: String? = null,
    val customGroup: String? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isProtected: Boolean = false,
    val customSortOrder: Int? = null,
    val lastPlayedAt: Long = 0L
) {
    fun toChannelEdit(): ChannelEdit = ChannelEdit(
        channelId = channelId,
        customName = customName,
        customGroup = customGroup,
        isFavorite = isFavorite,
        isHidden = isHidden,
        isProtected = isProtected,
        customSortOrder = customSortOrder,
        lastPlayedAt = lastPlayedAt
    )

    companion object {
        fun fromChannelEdit(edit: ChannelEdit): BackupChannelEdit = BackupChannelEdit(
            channelId = edit.channelId,
            customName = edit.customName,
            customGroup = edit.customGroup,
            isFavorite = edit.isFavorite,
            isHidden = edit.isHidden,
            isProtected = edit.isProtected,
            customSortOrder = edit.customSortOrder,
            lastPlayedAt = edit.lastPlayedAt
        )
    }
}

@Serializable
data class BackupPayload(
    val formatVersion: Int = BackupManager.CURRENT_FORMAT_VERSION,
    val appVersion: String = "",
    val exportedAtMs: Long = 0L,
    val hasXtreamPasswords: Boolean = false,
    val playlists: List<Playlist> = emptyList(),
    val channelEdits: List<BackupChannelEdit> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val reminders: List<ProgramReminder> = emptyList()
)

@Serializable
data class BackupEnvelope(
    val encrypted: Boolean = true,
    val formatVersion: Int = BackupManager.CURRENT_FORMAT_VERSION,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = BackupManager.PBKDF2_ITERATIONS,
    val saltHex: String,
    val ivHex: String,
    val ciphertextHex: String
)

data class BackupSummary(
    val playlistCount: Int,
    val favoriteCount: Int,
    val editCount: Int,
    val reminderCount: Int,
    val jioEditCount: Int,
    val xtreamWithoutPasswordCount: Int,
    val hasXtreamPasswords: Boolean,
    val exportedAtMs: Long,
    val appVersion: String
)

/**
 * Pure-JVM backup serializer with optional AES-256-GCM password encryption.
 * Uses hex encoding instead of java.util.Base64 so it works cleanly on Android API 24+ and JVM tests.
 */
object BackupManager {
    const val CURRENT_FORMAT_VERSION = 1
    internal const val PBKDF2_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun buildPayload(
        appVersion: String,
        playlists: List<Playlist>,
        edits: List<ChannelEdit>,
        settings: AppSettings,
        reminders: List<ProgramReminder>,
        includeXtreamPasswords: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): BackupPayload {
        val sanitizedPlaylists = playlists.map { pl ->
            val keepPassword = includeXtreamPasswords && pl.type == PlaylistType.XTREAM
            pl.copy(
                xtreamPassword = if (keepPassword) pl.xtreamPassword else ""
            )
        }
        val hasSavedXtreamPassword = sanitizedPlaylists.any {
            it.type == PlaylistType.XTREAM && it.xtreamPassword.isNotBlank()
        }
        // Never carry PIN lock hash across devices so a restore cannot lock the user out.
        val sanitizedSettings = settings.copy(
            pinLockEnabled = false,
            pinHash = "",
            hasCompletedSetup = true
        )
        val activeReminders = reminders.filter { it.endMs > nowMs }
        return BackupPayload(
            formatVersion = CURRENT_FORMAT_VERSION,
            appVersion = appVersion,
            exportedAtMs = nowMs,
            hasXtreamPasswords = hasSavedXtreamPassword,
            playlists = sanitizedPlaylists,
            channelEdits = edits.map { BackupChannelEdit.fromChannelEdit(it) },
            settings = sanitizedSettings,
            reminders = activeReminders
        )
    }

    fun exportToText(payload: BackupPayload, encryptionPassword: String? = null): String {
        val rawJson = compactJson.encodeToString(payload)
        if (encryptionPassword.isNullOrEmpty()) {
            // Safety guard: never accidentally write Xtream passwords into a plaintext backup.
            val stripped = if (payload.playlists.any { it.xtreamPassword.isNotBlank() }) {
                payload.copy(
                    hasXtreamPasswords = false,
                    playlists = payload.playlists.map { it.copy(xtreamPassword = "") }
                )
            } else {
                payload
            }
            return json.encodeToString(stripped)
        }
        require(encryptionPassword.length >= 4) { "Backup password must be at least 4 characters" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val key = deriveKey(encryptionPassword, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(rawJson.toByteArray(Charsets.UTF_8))
        val envelope = BackupEnvelope(
            encrypted = true,
            formatVersion = CURRENT_FORMAT_VERSION,
            iterations = PBKDF2_ITERATIONS,
            saltHex = salt.toHex(),
            ivHex = iv.toHex(),
            ciphertextHex = ciphertext.toHex()
        )
        return json.encodeToString(envelope)
    }

    fun isEncrypted(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            val obj = compactJson.parseToJsonElement(trimmed).jsonObject
            obj["encrypted"]?.jsonPrimitive?.booleanOrNull == true
        }.getOrDefault(false)
    }

    fun decodeBackup(rawText: String, password: String? = null): Result<BackupPayload> = runCatching {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) error("Backup file is empty")
        val payloadJson = if (isEncrypted(trimmed)) {
            if (password.isNullOrEmpty()) error("This backup is encrypted. Please enter your backup password.")
            val env = compactJson.decodeFromString<BackupEnvelope>(trimmed)
            val iterations = env.iterations.coerceIn(10_000, 500_000)
            val salt = env.saltHex.hexToBytes()
            val iv = env.ivHex.hexToBytes()
            val ciphertext = env.ciphertextHex.hexToBytes()
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = try {
                cipher.doFinal(ciphertext)
            } catch (_: AEADBadTagException) {
                error("Wrong backup password or corrupted backup file.")
            }
            String(plainBytes, Charsets.UTF_8)
        } else {
            trimmed
        }

        val payload = compactJson.decodeFromString<BackupPayload>(payloadJson)
        if (payload.formatVersion > CURRENT_FORMAT_VERSION) {
            error("This backup requires a newer version of JioM3U IPTV.")
        }
        payload
    }

    fun summarize(payload: BackupPayload): BackupSummary {
        val favorites = payload.channelEdits.count { it.isFavorite }
        val jioEdits = payload.channelEdits.count { it.channelId.startsWith("jio_") }
        val xtreamNoPass = payload.playlists.count {
            it.type == PlaylistType.XTREAM && it.xtreamPassword.isBlank()
        }
        return BackupSummary(
            playlistCount = payload.playlists.size,
            favoriteCount = favorites,
            editCount = payload.channelEdits.size,
            reminderCount = payload.reminders.size,
            jioEditCount = jioEdits,
            xtreamWithoutPasswordCount = xtreamNoPass,
            hasXtreamPasswords = payload.hasXtreamPasswords,
            exportedAtMs = payload.exportedAtMs,
            appVersion = payload.appVersion
        )
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    private fun ByteArray.toHex(): String {
        val chars = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = digits[v ushr 4]
            chars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(chars)
    }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Invalid hex length" }
        return ByteArray(length / 2) { i ->
            val hi = this[i * 2].digitToInt(16)
            val lo = this[i * 2 + 1].digitToInt(16)
            ((hi shl 4) or lo).toByte()
        }
    }
}
