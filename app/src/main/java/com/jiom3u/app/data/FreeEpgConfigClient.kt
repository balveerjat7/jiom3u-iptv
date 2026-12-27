package com.jiom3u.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class RemoteSourcesConfig(
    val version: Int = 1,
    val indiaEpgUrls: List<String> = DEFAULT_INDIA_EPG_URLS
) {
    companion object {
        val DEFAULT_INDIA_EPG_URLS = listOf(
            "https://raw.githubusercontent.com/mitthu786/tvepg/main/epg.xml.gz",
            "https://epgshare01.online/epgshare01/epg_ripper_IN1.xml.gz",
            "https://epgshare01.online/epgshare01/epg_ripper_IN2.xml.gz"
        )
    }
}

class FreeEpgConfigClient(private val httpClient: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: RemoteSourcesConfig? = null

    suspend fun fetchIndiaEpgUrls(forceRefresh: Boolean = false): List<String> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) cached?.indiaEpgUrls?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
            val fetched = runCatching {
                val req = Request.Builder()
                    .url("$SOURCES_CONFIG_URL?t=${System.currentTimeMillis()}")
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("sources.json HTTP ${resp.code}")
                    json.decodeFromString<RemoteSourcesConfig>(resp.body?.string().orEmpty())
                }
            }.getOrNull()
            if (fetched != null && fetched.indiaEpgUrls.isNotEmpty()) {
                cached = fetched
                fetched.indiaEpgUrls
            } else {
                RemoteSourcesConfig.DEFAULT_INDIA_EPG_URLS
            }
        }

    companion object {
        private const val SOURCES_CONFIG_URL =
            "https://raw.githubusercontent.com/balveerjat7/jiom3u-iptv/main/config/sources.json"
    }
}
