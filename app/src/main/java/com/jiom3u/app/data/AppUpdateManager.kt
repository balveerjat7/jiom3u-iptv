package com.jiom3u.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.jiom3u.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val releaseUrl: String,
    val notes: String = "",
    val sizeBytes: Long = 0L
)

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float
    ) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
    data class Error(val message: String) : UpdateDownloadState()
}

class AppUpdateManager(
    private val context: Context,
    private val httpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val noRedirectClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val downloadClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Checks for newer releases across rate-limit-free GitHub sources:
     * 1. raw release/latest.json (exact metadata, ABI splits, versionCode, but 5-min CDN cache)
     * 2. github.com/.../releases/latest 302 redirect (instant, no 5-min CDN staleness)
     * 3. api.github.com/.../releases/latest (rich notes + exact ABI asset when redirect is newer or both fail)
     *
     * Returns Result.success(UpdateInfo) when a newer version exists, or Result.success(null) when up-to-date.
     */
    suspend fun checkForUpdate(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        val fromJson = runCatching { fetchFromLatestJson() }
            .onFailure { AppLogger.warn("Update", "latest.json fetch failed: ${it.message}") }
            .getOrNull()
        val fromRedirect = runCatching { fetchFromReleasesRedirect() }
            .onFailure { AppLogger.warn("Update", "releases/latest redirect failed: ${it.message}") }
            .getOrNull()

        val redirectIsNewer = fromRedirect != null && (
            fromJson == null || compareVersions(fromRedirect.versionName, fromJson.versionName) > 0
            )

        val candidate = when {
            redirectIsNewer -> {
                val fromApi = runCatching { fetchFromGitHubApi() }
                    .onFailure { AppLogger.warn("Update", "GitHub API enrichment failed: ${it.message}") }
                    .getOrNull()
                if (fromApi != null && compareVersions(fromApi.versionName, fromRedirect!!.versionName) >= 0) {
                    fromApi
                } else {
                    fromRedirect
                }
            }
            fromJson != null -> fromJson
            fromRedirect != null -> fromRedirect
            else -> runCatching { fetchFromGitHubApi() }
                .onFailure { AppLogger.warn("Update", "GitHub API fallback failed: ${it.message}") }
                .getOrNull()
        } ?: return@withContext Result.failure(IllegalStateException("Could not reach update server. Check internet connection."))

        val isNewer = when {
            candidate.versionCode > 0 && candidate.versionCode > BuildConfig.VERSION_CODE -> true
            compareVersions(candidate.versionName, BuildConfig.VERSION_NAME) > 0 -> true
            else -> false
        }
        AppLogger.info(
            "Update",
            "Current=v${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) Latest=v${candidate.versionName}(${candidate.versionCode}) updateAvailable=$isNewer"
        )
        Result.success(if (isNewer) candidate else null)
    }

    private fun fetchFromLatestJson(): UpdateInfo? {
        val req = Request.Builder()
            .url("$LATEST_JSON_URL?t=${System.currentTimeMillis()}")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val versionName = root["versionName"]?.jsonPrimitive?.content?.removePrefix("v")?.trim().orEmpty()
            if (versionName.isBlank()) return null
            val versionCode = root["versionCode"]?.jsonPrimitive?.intOrNull ?: 0
            val universalApkUrl = root["apkUrl"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: "$RELEASES_DOWNLOAD_BASE/v$versionName/JioM3U-IPTV-v$versionName.apk"
            val universalSizeBytes = root["sizeBytes"]?.jsonPrimitive?.longOrNull ?: 0L
            val releaseUrl = root["releaseUrl"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: "$RELEASES_TAG_BASE/v$versionName"
            val notes = root["notes"]?.jsonPrimitive?.content?.trim().orEmpty()

            var selectedApkUrl = universalApkUrl
            var selectedSizeBytes = universalSizeBytes
            val abiApksObj = runCatching { root["abiApks"]?.jsonObject }.getOrNull()
            if (abiApksObj != null) {
                for (abi in Build.SUPPORTED_ABIS) {
                    val entry = runCatching { abiApksObj[abi]?.jsonObject }.getOrNull() ?: continue
                    val url = (entry["apkUrl"] ?: entry["url"])?.jsonPrimitive?.content?.trim()
                        ?.takeIf { it.startsWith("http", ignoreCase = true) }
                        ?: continue
                    selectedApkUrl = url
                    selectedSizeBytes = entry["sizeBytes"]?.jsonPrimitive?.longOrNull ?: universalSizeBytes
                    break
                }
            }
            return UpdateInfo(
                versionName = versionName,
                versionCode = versionCode,
                apkUrl = selectedApkUrl,
                releaseUrl = releaseUrl,
                notes = notes,
                sizeBytes = selectedSizeBytes
            )
        }
    }

    private fun fetchFromReleasesRedirect(): UpdateInfo? {
        val req = Request.Builder()
            .url(RELEASES_LATEST_URL)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        noRedirectClient.newCall(req).execute().use { resp ->
            val location = resp.header("Location").orEmpty()
            if (!location.contains("/releases/tag/")) return null
            val tag = location.substringAfter("/releases/tag/").substringBefore("?").trim()
            val versionName = tag.removePrefix("v").trim()
            if (versionName.isBlank()) return null
            val apkUrl = "$RELEASES_DOWNLOAD_BASE/$tag/JioM3U-IPTV-$tag.apk"
            return UpdateInfo(
                versionName = versionName,
                versionCode = 0,
                apkUrl = apkUrl,
                releaseUrl = "$RELEASES_TAG_BASE/$tag",
                notes = "A new version (v$versionName) of JioM3U IPTV is available on GitHub.",
                sizeBytes = 0L
            )
        }
    }

    private fun fetchFromGitHubApi(): UpdateInfo? {
        val req = Request.Builder()
            .url(GITHUB_API_LATEST_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val tag = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            val versionName = tag.removePrefix("v").trim()
            if (versionName.isBlank()) return null
            val body = root["body"]?.jsonPrimitive?.content.orEmpty()
            val htmlUrl = root["html_url"]?.jsonPrimitive?.content ?: "$RELEASES_TAG_BASE/$tag"

            val apkAssets = mutableListOf<Pair<String, Long>>()
            root["assets"]?.jsonArray?.forEach { elem ->
                val asset = elem.jsonObject
                val dl = asset["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
                if (dl.endsWith(".apk", ignoreCase = true)) {
                    apkAssets.add(dl to (asset["size"]?.jsonPrimitive?.longOrNull ?: 0L))
                }
            }

            // Prefer exact matching ABI split, then universal APK, then any APK asset
            var chosen: Pair<String, Long>? = null
            for (abi in Build.SUPPORTED_ABIS) {
                chosen = apkAssets.firstOrNull { (url, _) -> url.contains(abi, ignoreCase = true) }
                if (chosen != null) break
            }
            if (chosen == null) {
                chosen = apkAssets.firstOrNull { (url, _) -> url.contains("universal", ignoreCase = true) }
                    ?: apkAssets.firstOrNull { (url, _) ->
                        !url.contains("arm64-v8a", ignoreCase = true) && !url.contains("armeabi-v7a", ignoreCase = true)
                    }
                    ?: apkAssets.firstOrNull()
            }

            val apkUrl = chosen?.first
                ?: APK_URL_REGEX.find(body)?.value
                ?: "$RELEASES_DOWNLOAD_BASE/$tag/JioM3U-IPTV-$tag.apk"
            val sizeBytes = chosen?.second ?: 0L
            return UpdateInfo(
                versionName = versionName,
                versionCode = 0,
                apkUrl = apkUrl,
                releaseUrl = htmlUrl,
                notes = body.trim().take(1200),
                sizeBytes = sizeBytes
            )
        }
    }

    suspend fun downloadApk(
        info: UpdateInfo,
        onProgress: (UpdateDownloadState) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean older cached APKs so storage doesn't grow
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && !old.name.contains(info.versionName)) {
                runCatching { old.delete() }
            }
        }
        val targetFile = File(updatesDir, "JioM3U-IPTV-v${info.versionName}.apk")
        val tempFile = File(updatesDir, "JioM3U-IPTV-v${info.versionName}.apk.part")

        try {
            onProgress(UpdateDownloadState.Downloading(0L, info.sizeBytes, 0f))
            val req = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Download failed (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("Empty download response")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.sizeBytes
                var downloaded = 0L
                var lastEmitMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitMs = now
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(UpdateDownloadState.Downloading(downloaded, totalBytes, progress))
                            }
                        }
                        output.flush()
                    }
                }
                if (downloaded < 100_000L) {
                    tempFile.delete()
                    error("Downloaded file looks invalid (${downloaded} bytes)")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                verifyApkMatchesInstalledApp(targetFile).getOrThrow()
                onProgress(UpdateDownloadState.ReadyToInstall(targetFile))
                Result.success(targetFile)
            }
        } catch (ce: CancellationException) {
            runCatching { tempFile.delete() }
            onProgress(UpdateDownloadState.Idle)
            throw ce
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            val msg = t.message ?: "Download failed"
            AppLogger.error("Update", "APK download failed: $msg", t)
            onProgress(UpdateDownloadState.Error(msg))
            Result.failure(t)
        }
    }

    fun canInstallPackages(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    /**
     * Verifies that the downloaded APK has the same package name and signing
     * certificate(s) as the installed app. Deletes the APK on any mismatch or
     * parse failure so it can never be handed to the system installer.
     */
    private fun verifyApkMatchesInstalledApp(apkFile: File): Result<Unit> = runCatching {
        @Suppress("DEPRECATION")
        val legacyFlags = PackageManager.GET_SIGNATURES
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            legacyFlags
        }
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val candidate = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: error("Downloaded APK could not be parsed")
        if (candidate.packageName != installed.packageName) {
            error("APK package name does not match the installed app")
        }
        if (!signingCertificateDigestsMatch(installed.signingCertificates(), candidate.signingCertificates())) {
            error("APK signing certificate does not match the installed app")
        }
    }.onFailure {
        runCatching { apkFile.delete() }
        AppLogger.error("Update", "APK verification failed: ${it.message}", it)
    }

    private fun PackageInfo.signingCertificates(): List<ByteArray> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            val legacySignatures = signatures
            legacySignatures?.map { it.toByteArray() }.orEmpty()
        }
    }

    suspend fun launchInstaller(apkFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!apkFile.exists()) error("APK file not found")
            verifyApkMatchesInstalledApp(apkFile).getOrThrow()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }
    }

    companion object {
        private const val REPO = "balveerjat7/jiom3u-iptv"
        private const val LATEST_JSON_URL = "https://raw.githubusercontent.com/$REPO/main/release/latest.json"
        private const val RELEASES_LATEST_URL = "https://github.com/$REPO/releases/latest"
        private const val RELEASES_TAG_BASE = "https://github.com/$REPO/releases/tag"
        private const val RELEASES_DOWNLOAD_BASE = "https://github.com/$REPO/releases/download"
        private const val GITHUB_API_LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
        private const val USER_AGENT = "JioM3U-Updater/${BuildConfig.VERSION_NAME}"
        private val APK_URL_REGEX = Regex("""https://[^\s\)"'>]+\.apk""")

        internal fun signingCertificateDigestsMatch(
            installed: List<ByteArray>,
            candidate: List<ByteArray>
        ): Boolean {
            if (installed.isEmpty() || installed.size != candidate.size) return false
            val unmatched = candidate.map { sha256(it) }.toMutableList()
            for (digest in installed.map { sha256(it) }) {
                val index = unmatched.indexOfFirst { MessageDigest.isEqual(it, digest) }
                if (index < 0) return false
                unmatched.removeAt(index)
            }
            return true
        }

        private fun sha256(bytes: ByteArray): ByteArray =
            MessageDigest.getInstance("SHA-256").digest(bytes)

        fun compareVersions(a: String, b: String): Int {
            val pa = a.removePrefix("v").split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
            val pb = b.removePrefix("v").split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
            val max = maxOf(pa.size, pb.size)
            for (i in 0 until max) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
