package com.jiom3u.app.data

import com.jiom3u.app.model.OnlineIptvList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

class FreeIptvCatalogClient(
    private val httpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Fetches the live catalog of verified free public IPTV playlists directly from
     * https://www.free-codecs.com/app/iptv-finder/data/summary.json
     * Falls back to iptv-org's live public API if free-codecs is unreachable.
     */
    suspend fun fetchLiveCatalog(): Result<List<OnlineIptvList>> = withContext(Dispatchers.IO) {
        val primary = runCatching { fetchFromFreeCodecs() }
        if (primary.isSuccess && !primary.getOrNull().isNullOrEmpty()) {
            return@withContext primary
        }
        val fallback = runCatching { fetchFromIptvOrgApi() }
        if (fallback.isSuccess && !fallback.getOrNull().isNullOrEmpty()) {
            return@withContext fallback
        }
        primary.exceptionOrNull()?.let { Result.failure(it) }
            ?: fallback
    }

    private fun fetchFromFreeCodecs(): List<OnlineIptvList> {
        val req = Request.Builder()
            .url(FREE_CODECS_SUMMARY_URL)
            .header("User-Agent", USER_AGENT)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("free-codecs HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(body).jsonObject
            val listsObj = root["lists"]?.jsonObject ?: error("Empty catalog response")
            val result = mutableListOf<OnlineIptvList>()
            listsObj.forEach { (key, value) ->
                val o = value.jsonObject
                val working = o["working"]?.jsonPrimitive?.intOrNull ?: 0
                val total = o["total"]?.jsonPrimitive?.intOrNull ?: working
                val checkedAt = o["checked_at"]?.jsonPrimitive?.longOrNull ?: 0L
                if (working <= 0) return@forEach

                when {
                    key.startsWith("country:") -> {
                        val code = key.removePrefix("country:").lowercase(Locale.ROOT)
                        val name = countryDisplayName(code)
                        val iptvOrgCode = code
                        result.add(
                            OnlineIptvList(
                                id = "fc_country_$code",
                                name = "$name TV",
                                kind = "country",
                                code = code,
                                url = "$FREE_CODECS_READY_BASE/country-$code.m3u",
                                fallbackUrl = "$IPTV_ORG_BASE/countries/$iptvOrgCode.m3u",
                                workingCount = working,
                                totalCount = total,
                                checkedAt = checkedAt,
                                sourceLabel = "free-codecs verified"
                            )
                        )
                    }
                    key.startsWith("cat:") -> {
                        val slug = key.removePrefix("cat:").lowercase(Locale.ROOT)
                        val label = slug.replace("-", " ").replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                        }
                        result.add(
                            OnlineIptvList(
                                id = "fc_cat_$slug",
                                name = label,
                                kind = "category",
                                code = slug,
                                url = "$FREE_CODECS_READY_BASE/$slug.m3u",
                                fallbackUrl = "$IPTV_ORG_BASE/categories/$slug.m3u",
                                workingCount = working,
                                totalCount = total,
                                checkedAt = checkedAt,
                                sourceLabel = "free-codecs verified"
                            )
                        )
                    }
                }
            }
            return result.sortedWith(
                compareByDescending<OnlineIptvList> { it.kind == "country" && it.code == "in" }
                    .thenByDescending { it.workingCount }
            )
        }
    }

    private fun fetchFromIptvOrgApi(): List<OnlineIptvList> {
        val result = mutableListOf<OnlineIptvList>()
        runCatching {
            val req = Request.Builder()
                .url("$IPTV_ORG_API/categories.json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                    arr.forEach { el ->
                        val o = el.jsonObject
                        val id = o["id"]?.jsonPrimitive?.content?.lowercase(Locale.ROOT) ?: return@forEach
                        val name = o["name"]?.jsonPrimitive?.content ?: id
                        if (id == "xxx") return@forEach
                        result.add(
                            OnlineIptvList(
                                id = "fc_cat_$id",
                                name = name,
                                kind = "category",
                                code = id,
                                url = "$IPTV_ORG_BASE/categories/$id.m3u",
                                fallbackUrl = "$FREE_CODECS_READY_BASE/$id.m3u",
                                sourceLabel = "iptv-org live"
                            )
                        )
                    }
                }
            }
        }
        runCatching {
            val req = Request.Builder()
                .url("$IPTV_ORG_API/countries.json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                    arr.forEach { el ->
                        val o = el.jsonObject
                        val code = o["code"]?.jsonPrimitive?.content?.lowercase(Locale.ROOT) ?: return@forEach
                        val name = o["name"]?.jsonPrimitive?.content ?: countryDisplayName(code)
                        result.add(
                            OnlineIptvList(
                                id = "fc_country_$code",
                                name = "$name TV",
                                kind = "country",
                                code = code,
                                url = "$IPTV_ORG_BASE/countries/$code.m3u",
                                fallbackUrl = "$FREE_CODECS_READY_BASE/country-$code.m3u",
                                sourceLabel = "iptv-org live"
                            )
                        )
                    }
                }
            }
        }
        return result.sortedWith(
            compareByDescending<OnlineIptvList> { it.kind == "country" && it.code == "in" }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    private fun countryDisplayName(code: String): String {
        val iso = if (code.equals("uk", ignoreCase = true)) "GB" else code.uppercase(Locale.ROOT)
        val display = Locale.Builder().setRegion(iso).build().getDisplayCountry(Locale.ENGLISH)
        return display.ifBlank { iso }
    }

    companion object {
        const val FREE_CODECS_FINDER_PAGE = "https://www.free-codecs.com/app/iptv-finder/"
        const val FREE_CODECS_SUMMARY_URL = "https://www.free-codecs.com/app/iptv-finder/data/summary.json"
        const val FREE_CODECS_READY_BASE = "https://www.free-codecs.com/app/iptv-finder/data/ready"
        const val IPTV_ORG_BASE = "https://iptv-org.github.io/iptv"
        const val IPTV_ORG_API = "https://iptv-org.github.io/api"
        const val DEFAULT_INDIA_VERIFIED_ID = "fc_country_in"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) JioM3U/1.10"
    }
}
