package com.jiom3u.app.data

import com.jiom3u.app.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

data class XtreamFetchResult(
    val channels: List<Channel>,
    val epgUrl: String
)

class XtreamClient(private val httpClient: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLiveStreams(
        playlistId: String,
        host: String,
        username: String,
        password: String
    ): Result<XtreamFetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeHost(host)
            val encUser = URLEncoder.encode(username.trim(), "UTF-8")
            val encPass = URLEncoder.encode(password.trim(), "UTF-8")

            // 1. Validate account
            val authUrl = "$base/player_api.php?username=$encUser&password=$encPass"
            val authBody = fetchText(authUrl)
            val authRoot = json.parseToJsonElement(authBody).jsonObject
            val userInfo = authRoot["user_info"]?.jsonObject
                ?: error("Invalid Xtream response")
            val authFlag = userInfo["auth"]?.jsonPrimitive?.intOrNull ?: 0
            val status = userInfo["status"]?.jsonPrimitive?.content.orEmpty()
            if (authFlag == 0 && !status.equals("Active", ignoreCase = true)) {
                error("Xtream login failed (status: ${status.ifBlank { "unauthorized" }})")
            }

            // 2. Fetch live categories
            val categories = HashMap<String, String>()
            runCatching {
                val catText = fetchText("$base/player_api.php?username=$encUser&password=$encPass&action=get_live_categories")
                json.parseToJsonElement(catText).jsonArray.forEach { elem ->
                    val o = elem.jsonObject
                    val cid = o["category_id"]?.jsonPrimitive?.content ?: return@forEach
                    val cname = o["category_name"]?.jsonPrimitive?.content ?: return@forEach
                    categories[cid] = cname
                }
            }

            // 3. Fetch live streams
            val streamsText = fetchText("$base/player_api.php?username=$encUser&password=$encPass&action=get_live_streams")
            val arr = json.parseToJsonElement(streamsText).jsonArray
            val channels = arr.mapIndexedNotNull { idx, elem ->
                val o = elem.jsonObject
                val streamId = o["stream_id"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
                val name = o["name"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
                val icon = o["stream_icon"]?.jsonPrimitive?.content.orEmpty()
                val catId = o["category_id"]?.jsonPrimitive?.content.orEmpty()
                val group = categories[catId] ?: "Live TV"
                val epgId = o["epg_channel_id"]?.jsonPrimitive?.content.orEmpty()
                val tvArchive = (o["tv_archive"]?.jsonPrimitive?.intOrNull ?: 0) > 0
                val tvArchiveDuration = o["tv_archive_duration"]?.jsonPrimitive?.intOrNull ?: 0
                val streamUrl = "$base/live/$encUser/$encPass/$streamId.m3u8"
                Channel(
                    id = M3uParser.stableChannelId(playlistId, epgId.ifBlank { streamId }, name, streamUrl),
                    playlistId = playlistId,
                    name = name,
                    originalName = name,
                    streamUrl = streamUrl,
                    logoUrl = icon,
                    group = group,
                    originalGroup = group,
                    tvgId = epgId,
                    isHd = name.contains("HD", ignoreCase = true) || name.contains("FHD", ignoreCase = true),
                    isCatchupAvailable = tvArchive,
                    catchupDays = tvArchiveDuration,
                    sortOrder = idx
                )
            }

            val epgUrl = "$base/xmltv.php?username=$encUser&password=$encPass"
            XtreamFetchResult(channels = channels, epgUrl = epgUrl)
        }
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code} from Xtream server")
            return body
        }
    }

    private fun normalizeHost(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }
}
