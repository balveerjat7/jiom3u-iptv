package com.jiom3u.app.data

import com.jiom3u.app.model.FreeTvSource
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

    @Volatile
    private var cachedFreeCodecs: List<OnlineIptvList>? = null

    @Volatile
    private var cachedIptvOrg: List<OnlineIptvList>? = null

    @Volatile
    private var cachedFreeTv: List<OnlineIptvList>? = null

    @Volatile
    private var cachedLanguages: List<OnlineIptvList>? = null

    /**
     * Fetches the live catalog for Free-Codecs IPTV Finder (verified working counts),
     * iptv-org live API (Countries, Categories, and 200+ Languages),
     * or Free-TV/IPTV curated country playlists.
     * Always falls back cleanly if the preferred source is unreachable.
     */
    suspend fun fetchLiveCatalog(
        source: FreeTvSource = FreeTvSource.FREE_CODECS,
        forceRefresh: Boolean = false
    ): Result<List<OnlineIptvList>> = withContext(Dispatchers.IO) {
        when (source) {
            FreeTvSource.FREE_CODECS -> {
                if (!forceRefresh) cachedFreeCodecs?.let { return@withContext Result.success(it) }
                val primary = runCatching { fetchFromFreeCodecs() }
                if (primary.isSuccess && !primary.getOrNull().isNullOrEmpty()) {
                    val list = primary.getOrThrow()
                    cachedFreeCodecs = list
                    return@withContext Result.success(list)
                }
                val fallback = runCatching { fetchFromIptvOrgApi() }
                if (fallback.isSuccess && !fallback.getOrNull().isNullOrEmpty()) {
                    cachedIptvOrg = fallback.getOrThrow()
                    return@withContext fallback
                }
                primary.exceptionOrNull()?.let { Result.failure(it) } ?: fallback
            }
            FreeTvSource.IPTV_ORG -> {
                if (!forceRefresh) cachedIptvOrg?.let { return@withContext Result.success(it) }
                val primary = runCatching { fetchFromIptvOrgApi() }
                if (primary.isSuccess && !primary.getOrNull().isNullOrEmpty()) {
                    val list = primary.getOrThrow()
                    cachedIptvOrg = list
                    return@withContext Result.success(list)
                }
                val fallback = runCatching { fetchFromFreeCodecs() }
                if (fallback.isSuccess && !fallback.getOrNull().isNullOrEmpty()) {
                    cachedFreeCodecs = fallback.getOrThrow()
                    return@withContext fallback
                }
                primary.exceptionOrNull()?.let { Result.failure(it) } ?: fallback
            }
            FreeTvSource.FREE_TV -> {
                if (!forceRefresh) cachedFreeTv?.let { return@withContext Result.success(it) }
                val primary = runCatching { fetchFromFreeTv() }
                if (primary.isSuccess && !primary.getOrNull().isNullOrEmpty()) {
                    val list = primary.getOrThrow()
                    cachedFreeTv = list
                    return@withContext Result.success(list)
                }
                val fallback = runCatching { fetchFromFreeCodecs() }
                if (fallback.isSuccess && !fallback.getOrNull().isNullOrEmpty()) {
                    cachedFreeCodecs = fallback.getOrThrow()
                    return@withContext fallback
                }
                primary.exceptionOrNull()?.let { Result.failure(it) } ?: fallback
            }
        }
    }

    /**
     * Fetches live language playlists from iptv-org (only languages that actually have .m3u files).
     */
    suspend fun fetchLiveLanguages(forceRefresh: Boolean = false): Result<List<OnlineIptvList>> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) cachedLanguages?.let { return@withContext Result.success(it) }
            val res = runCatching { fetchIptvOrgLanguages() }
            res.onSuccess { if (it.isNotEmpty()) cachedLanguages = it }
            res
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
                        result.add(
                            OnlineIptvList(
                                id = "fc_country_$code",
                                name = "$name TV",
                                kind = "country",
                                code = code,
                                url = "$FREE_CODECS_READY_BASE/country-$code.m3u",
                                fallbackUrl = "$IPTV_ORG_BASE/countries/$code.m3u",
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
        // Include live languages directory right inside iptv-org catalog
        runCatching {
            result.addAll(fetchIptvOrgLanguages())
        }.onSuccess {
            val langs = result.filter { it.kind == "language" }
            if (langs.isNotEmpty()) cachedLanguages = langs
        }
        return result.sortedWith(
            compareByDescending<OnlineIptvList> { it.kind == "country" && it.code == "in" }
                .thenByDescending { it.kind == "language" && it.code == "hin" }
                .thenByDescending { it.workingCount }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    private fun fetchIptvOrgLanguages(): List<OnlineIptvList> {
        // 1. Load code -> display name mapping from iptv-org languages.json
        val nameMap = HashMap<String, String>()
        runCatching {
            val req = Request.Builder()
                .url("$IPTV_ORG_API/languages.json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                    arr.forEach { el ->
                        val o = el.jsonObject
                        val code = o["code"]?.jsonPrimitive?.content?.lowercase(Locale.ROOT) ?: return@forEach
                        val name = o["name"]?.jsonPrimitive?.content?.trim().orEmpty()
                        if (name.isNotBlank()) nameMap[code] = name
                    }
                }
            }
        }

        // 2. Fetch ONLY languages that actually have a published .m3u file on iptv-org gh-pages
        val req = Request.Builder()
            .url(IPTV_ORG_GH_LANGUAGES_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        val entries = mutableListOf<Pair<String, Int>>()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("iptv-org languages list HTTP ${resp.code}")
            val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
            arr.forEach { el ->
                val o = el.jsonObject
                val fileName = o["name"]?.jsonPrimitive?.content ?: return@forEach
                if (!fileName.endsWith(".m3u", ignoreCase = true)) return@forEach
                val sizeBytes = o["size"]?.jsonPrimitive?.intOrNull ?: 0
                val code = fileName.removeSuffix(".m3u").lowercase(Locale.ROOT)
                if (sizeBytes > 100) entries.add(code to sizeBytes)
            }
        }

        val indianPriority = setOf("hin", "tam", "tel", "ben", "mar", "pan", "mal", "kan", "guj", "ori", "urd", "bho", "asm")
        return entries.map { (code, sizeBytes) ->
            val rawName = nameMap[code] ?: code.uppercase(Locale.ROOT)
            val displayName = if (code == "pan") "Punjabi" else rawName
            // Rough channel count estimate from M3U size (~260 bytes/entry) for sorting
            val estChannels = (sizeBytes / 260).coerceAtLeast(1)
            OnlineIptvList(
                id = "fc_lang_$code",
                name = "$displayName TV",
                kind = "language",
                code = code,
                url = "$IPTV_ORG_BASE/languages/$code.m3u",
                fallbackUrl = "",
                defaultLanguage = displayName,
                workingCount = estChannels,
                totalCount = 0,
                sourceLabel = "iptv-org language"
            )
        }.sortedWith(
            compareByDescending<OnlineIptvList> { it.code == "hin" }
                .thenByDescending { it.code in indianPriority }
                .thenByDescending { it.workingCount }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    private fun fetchFromFreeTv(): List<OnlineIptvList> {
        val req = Request.Builder()
            .url(FREE_TV_API_PLAYLISTS_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        val result = mutableListOf<OnlineIptvList>()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Free-TV HTTP ${resp.code}")
            val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
            arr.forEach { el ->
                val o = el.jsonObject
                val fileName = o["name"]?.jsonPrimitive?.content ?: return@forEach
                if (!fileName.startsWith("playlist_") || !fileName.endsWith(".m3u8")) return@forEach
                val slug = fileName.removePrefix("playlist_").removeSuffix(".m3u8")
                val sizeBytes = o["size"]?.jsonPrimitive?.intOrNull ?: 0
                if (sizeBytes < 80) return@forEach
                val pretty = slug.split("_")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.titlecase(Locale.ROOT) } }
                val estChannels = (sizeBytes / 240).coerceAtLeast(1)
                result.add(
                    OnlineIptvList(
                        id = "ftv_$slug",
                        name = "$pretty TV",
                        kind = "country",
                        code = slug,
                        url = "$FREE_TV_RAW_BASE/$fileName",
                        fallbackUrl = "",
                        workingCount = estChannels,
                        sourceLabel = "Free-TV curated"
                    )
                )
            }
        }
        return result.sortedWith(
            compareByDescending<OnlineIptvList> { it.code == "india" }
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
        const val IPTV_ORG_PAGE = "https://github.com/iptv-org/iptv"
        const val FREE_TV_PAGE = "https://github.com/Free-TV/IPTV"
        const val FREE_CODECS_SUMMARY_URL = "https://www.free-codecs.com/app/iptv-finder/data/summary.json"
        const val FREE_CODECS_READY_BASE = "https://www.free-codecs.com/app/iptv-finder/data/ready"
        const val IPTV_ORG_BASE = "https://iptv-org.github.io/iptv"
        const val IPTV_ORG_API = "https://iptv-org.github.io/api"
        private const val IPTV_ORG_GH_LANGUAGES_URL = "https://api.github.com/repos/iptv-org/iptv/contents/languages?ref=gh-pages"
        private const val FREE_TV_API_PLAYLISTS_URL = "https://api.github.com/repos/Free-TV/IPTV/contents/playlists"
        private const val FREE_TV_RAW_BASE = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists"
        const val DEFAULT_INDIA_VERIFIED_ID = "fc_country_in"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) JioM3U/1.21"
    }
}
