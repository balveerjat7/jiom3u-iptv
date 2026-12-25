package com.jiom3u.app.data

import android.content.Context
import com.jiom3u.app.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("jiom3u_settings", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings get() = _settings.value

    private fun load(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(updated)).apply()
    }

    fun effectiveJioBaseUrl(s: AppSettings = current): String {
        return if (s.jioUseRemoteServer && s.jioRemoteServerUrl.isNotBlank()) {
            s.jioRemoteServerUrl.trim().trimEnd('/')
        } else {
            "http://127.0.0.1:${s.jioPort}"
        }
    }

    fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("jiom3u:$pin".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String): Boolean {
        val s = current
        if (!s.pinLockEnabled || s.pinHash.isBlank()) return true
        return hashPin(pin) == s.pinHash
    }

    companion object {
        private const val KEY_SETTINGS = "app_settings_json"
    }
}
