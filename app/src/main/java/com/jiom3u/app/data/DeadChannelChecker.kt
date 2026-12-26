package com.jiom3u.app.data

import com.jiom3u.app.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class ChannelHealthStatus {
    ALIVE,
    DEAD,
    RETRY_GET,
    UNKNOWN
}

data class DeadChannelResult(
    val channel: Channel,
    val reason: String
)

data class DeadCheckProgress(
    val total: Int,
    val checked: Int,
    val aliveCount: Int,
    val skippedCount: Int,
    val deadResults: List<DeadChannelResult>,
    val isRunning: Boolean
)

class DeadChannelChecker(baseClient: OkHttpClient) {
    private val probeClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun checkChannels(
        channels: List<Channel>,
        concurrency: Int = 8,
        onProgress: (DeadCheckProgress) -> Unit
    ): DeadCheckProgress = withContext(Dispatchers.IO) {
        val total = channels.size
        if (total == 0) {
            return@withContext DeadCheckProgress(
                total = 0,
                checked = 0,
                aliveCount = 0,
                skippedCount = 0,
                deadResults = emptyList(),
                isRunning = false
            ).also(onProgress)
        }

        val semaphore = Semaphore(concurrency.coerceIn(1, 16))
        val mutex = Mutex()
        var checked = 0
        var aliveCount = 0
        var skippedCount = 0
        val deadResults = mutableListOf<DeadChannelResult>()

        onProgress(DeadCheckProgress(total, 0, 0, 0, emptyList(), isRunning = true))

        coroutineScope {
            channels.map { channel ->
                async {
                    semaphore.withPermit {
                        val (status, reason) = probeChannel(channel)
                        val snapshot = mutex.withLock {
                            checked++
                            when (status) {
                                ChannelHealthStatus.ALIVE -> aliveCount++
                                ChannelHealthStatus.DEAD -> deadResults.add(DeadChannelResult(channel, reason))
                                else -> skippedCount++
                            }
                            DeadCheckProgress(
                                total = total,
                                checked = checked,
                                aliveCount = aliveCount,
                                skippedCount = skippedCount,
                                deadResults = deadResults.toList(),
                                isRunning = checked < total
                            )
                        }
                        onProgress(snapshot)
                    }
                }
            }.awaitAll()
        }

        val finalState = DeadCheckProgress(
            total = total,
            checked = checked,
            aliveCount = aliveCount,
            skippedCount = skippedCount,
            deadResults = deadResults.toList(),
            isRunning = false
        )
        AppLogger.info(
            "DeadCheck",
            "Finished total=$total alive=$aliveCount dead=${deadResults.size} skipped=$skippedCount"
        )
        finalState
    }

    private fun probeChannel(channel: Channel): Pair<ChannelHealthStatus, String> {
        val url = channel.streamUrl.trim()
        if (!isCheckableHttpUrl(url)) {
            return ChannelHealthStatus.UNKNOWN to "Non-HTTP stream"
        }

        val ua = channel.userAgent.ifBlank { "JioM3U-IPTV/1.19 (Android; HealthCheck)" }

        // 1) Fast HEAD request first
        val headResult = runCatching {
            val reqBuilder = Request.Builder().url(url).head().header("User-Agent", ua)
            if (channel.referer.isNotBlank()) reqBuilder.header("Referer", channel.referer)
            probeClient.newCall(reqBuilder.build()).execute().use { resp ->
                classifyHttpStatus(resp.code) to "HTTP ${resp.code}"
            }
        }
        val headOutcome = headResult.getOrNull()
        if (headOutcome != null && headOutcome.first == ChannelHealthStatus.ALIVE) {
            return headOutcome
        }

        // 2) Fallback to lightweight ranged GET (some IPTV servers block HEAD or return 403/405)
        return runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", ua)
                .header("Range", "bytes=0-1024")
            if (channel.referer.isNotBlank()) reqBuilder.header("Referer", channel.referer)
            probeClient.newCall(reqBuilder.build()).execute().use { resp ->
                val status = when {
                    resp.code in 200..399 || resp.code == 416 -> ChannelHealthStatus.ALIVE
                    else -> ChannelHealthStatus.DEAD
                }
                status to "HTTP ${resp.code}"
            }
        }.getOrElse { err ->
            val reason = when (err) {
                is InterruptedIOException -> "Timeout"
                is UnknownHostException -> "Host not found"
                else -> (err.message?.take(32)?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName)
            }
            ChannelHealthStatus.DEAD to reason
        }
    }

    companion object {
        internal fun isCheckableHttpUrl(url: String): Boolean {
            return url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true)
        }

        internal fun classifyHttpStatus(code: Int): ChannelHealthStatus {
            return when {
                code in 200..399 || code == 416 -> ChannelHealthStatus.ALIVE
                code == 400 || code == 403 || code == 405 || code == 501 -> ChannelHealthStatus.RETRY_GET
                else -> ChannelHealthStatus.DEAD
            }
        }
    }
}
