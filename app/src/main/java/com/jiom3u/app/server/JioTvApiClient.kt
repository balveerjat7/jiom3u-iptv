package com.jiom3u.app.server

import com.jiom3u.app.model.EpgProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class JioChannelMeta(
    val id: String,
    val name: String,
    val url: String,
    val logoUrl: String,
    val categoryId: Int,
    val languageId: Int,
    val isHd: Boolean,
    val isCatchupAvailable: Boolean,
    val requiresSubscription: Boolean
)

class JioTvApiClient(private val httpClient: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun sendOtp(baseUrl: String, tenDigitNumber: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = normalizeIndianNumber(tenDigitNumber)
                val body = """{"number":"$clean"}""".toRequestBody(jsonMedia)
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/login/sendOTP")
                    .post(body)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val txt = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("OTP request failed (${resp.code}): ${extractError(txt)}")
                    }
                    val obj = runCatching { json.parseToJsonElement(txt).jsonObject }.getOrNull()
                    if (obj?.get("status")?.jsonPrimitive?.booleanOrNull == false) {
                        error("Could not send OTP. Check your Jio number.")
                    }
                }
            }
        }

    suspend fun verifyOtp(baseUrl: String, tenDigitNumber: String, otp: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = normalizeIndianNumber(tenDigitNumber)
                val body = """{"number":"$clean","otp":"${otp.trim()}"}""".toRequestBody(jsonMedia)
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/login/verifyOTP")
                    .post(body)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val txt = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("OTP verification failed (${resp.code}): ${extractError(txt)}")
                    }
                    val obj = runCatching { json.parseToJsonElement(txt).jsonObject }.getOrNull()
                    val status = obj?.get("status")?.jsonPrimitive?.content
                    if (status != null && status != "success") {
                        error(obj["message"]?.jsonPrimitive?.content ?: "Invalid OTP")
                    }
                }
            }
        }

    suspend fun logout(baseUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/logout")
                .get()
                .build()
            httpClient.newCall(req).execute().use { }
        }
    }

    suspend fun fetchChannelsJson(baseUrl: String): Result<List<JioChannelMeta>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = baseUrl.trimEnd('/')
                val req = Request.Builder().url("$trimmed/channels").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Failed to fetch JioTV channels (${resp.code})")
                    }
                    val root = json.parseToJsonElement(body).jsonObject
                    val arr = root["result"]?.jsonArray ?: error("Empty channel list from JioTV Go")
                    arr.mapNotNull { elem ->
                        val o = elem.jsonObject
                        val id = o["channel_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val name = o["channel_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val rawLogo = o["logoUrl"]?.jsonPrimitive?.content.orEmpty()
                        val logo = when {
                            rawLogo.startsWith("http://") || rawLogo.startsWith("https://") -> rawLogo
                            rawLogo.isNotBlank() -> "$trimmed/jtvimage/$rawLogo"
                            else -> ""
                        }
                        JioChannelMeta(
                            id = id,
                            name = name,
                            url = o["channel_url"]?.jsonPrimitive?.content ?: "$trimmed/live/$id",
                            logoUrl = logo,
                            categoryId = o["channelCategoryId"]?.jsonPrimitive?.intOrNull ?: 0,
                            languageId = o["channelLanguageId"]?.jsonPrimitive?.intOrNull ?: 0,
                            isHd = o["isHD"]?.jsonPrimitive?.booleanOrNull ?: false,
                            isCatchupAvailable = o["isCatchupAvailable"]?.jsonPrimitive?.booleanOrNull ?: false,
                            requiresSubscription = o["requiresSubscription"]?.jsonPrimitive?.booleanOrNull ?: false
                        )
                    }
                }
            }
        }

    suspend fun fetchChannelsM3u(baseUrl: String, quality: String = ""): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = baseUrl.trimEnd('/')
                val qParam = if (quality.isNotBlank() && quality != "auto") "&q=$quality" else ""
                val req = Request.Builder().url("$trimmed/channels?type=m3u$qParam").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Failed to fetch M3U (${resp.code})")
                    body
                }
            }
        }

    suspend fun fetchChannelEpg(
        baseUrl: String,
        channelId: String,
        offset: Int = 0
    ): Result<List<EpgProgram>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = baseUrl.trimEnd('/')
            val req = Request.Builder().url("$trimmed/epg/$channelId/$offset").get().build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("EPG request failed (${resp.code})")
                val root = json.parseToJsonElement(body).jsonObject
                val arr = root["epg"]?.jsonArray ?: return@use emptyList()
                arr.mapNotNull { elem ->
                    val o = elem.jsonObject
                    val title = o["showname"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val startMs = o["startEpoch"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                    val endMs = o["endEpoch"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                    val desc = o["description"]?.jsonPrimitive?.content.orEmpty()
                    val cat = o["showCategory"]?.jsonPrimitive?.content.orEmpty()
                    val poster = o["episodePoster"]?.jsonPrimitive?.content.orEmpty()
                    val posterUrl = when {
                        poster.startsWith("http") -> poster
                        poster.isNotBlank() -> "$trimmed/jtvposter/$poster"
                        else -> ""
                    }
                    val srno = o["srno"]?.jsonPrimitive?.content.orEmpty()
                    EpgProgram(
                        channelKey = "jio:$channelId",
                        title = title,
                        description = desc,
                        category = cat,
                        startMs = if (startMs < 100_000_000_000L) startMs * 1000 else startMs,
                        endMs = if (endMs < 100_000_000_000L) endMs * 1000 else endMs,
                        posterUrl = posterUrl,
                        srno = srno
                    )
                }
            }
        }
    }

    fun buildCatchupUrl(baseUrl: String, channelId: String, program: EpgProgram): String {
        val trimmed = baseUrl.trimEnd('/')
        val params = buildList {
            add("start=${program.startMs}")
            add("end=${program.endMs}")
            if (program.srno.isNotBlank()) {
                add("srno=${java.net.URLEncoder.encode(program.srno, "UTF-8")}")
            }
        }.joinToString("&")
        return "$trimmed/catchup/stream/$channelId.m3u8?$params"
    }

    private fun normalizeIndianNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        val ten = if (digits.length > 10 && digits.startsWith("91")) digits.substring(2) else digits
        return "+91$ten"
    }

    private fun extractError(body: String): String {
        val obj: JsonObject? = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        return obj?.get("message")?.jsonPrimitive?.content
            ?: obj?.get("error")?.jsonPrimitive?.content
            ?: body.take(120)
    }

    companion object {
        val CATEGORY_MAP = mapOf(
            0 to "General",
            5 to "Entertainment",
            6 to "Movies",
            7 to "Kids",
            8 to "Sports",
            9 to "Lifestyle",
            10 to "Infotainment",
            12 to "News",
            13 to "Music",
            15 to "Devotional",
            16 to "Business",
            17 to "Educational",
            18 to "Shopping",
            19 to "JioDarshan"
        )

        val LANGUAGE_MAP = mapOf(
            1 to "Hindi",
            2 to "Marathi",
            3 to "Punjabi",
            4 to "Urdu",
            5 to "Bengali",
            6 to "English",
            7 to "Malayalam",
            8 to "Tamil",
            9 to "Gujarati",
            10 to "Odia",
            11 to "Telugu",
            12 to "Bhojpuri",
            13 to "Kannada",
            14 to "Assamese",
            15 to "Nepali",
            16 to "French",
            18 to "Other"
        )
    }
}
