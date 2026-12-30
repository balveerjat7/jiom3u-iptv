package com.jiom3u.app.server

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.jiom3u.app.data.SettingsStore
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.ServerRunState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class JioTvServerManager(
    private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    private val _status = MutableStateFlow(
        JioTvServerStatus(
            isRemoteMode = settingsStore.current.jioUseRemoteServer,
            baseUrl = settingsStore.effectiveJioBaseUrl()
        )
    )
    val status: StateFlow<JioTvServerStatus> = _status.asStateFlow()

    private var process: Process? = null
    private var startJob: Job? = null
    private var logJob: Job? = null
    private var healthJob: Job? = null
    private var restartJob: Job? = null
    private val logBuffer = ArrayDeque<String>(MAX_LOG_LINES)

    val jioDataDir: File
        get() = File(context.filesDir, "jiotv_go").apply { mkdirs() }

    val binaryFile: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libjiotv_go.so")

    fun requestServiceStart() {
        val s = settingsStore.current
        if (s.jioUseRemoteServer) {
            checkRemoteHealth()
            return
        }
        val intent = Intent(context, JioTvServerService::class.java).apply {
            action = JioTvServerService.ACTION_START
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }.onFailure {
            appendLog("Service start fallback: ${it.message}")
            startEmbeddedProcess()
        }
    }

    fun requestServiceStop() {
        restartJob?.cancel()
        restartJob = null
        val intent = Intent(context, JioTvServerService::class.java).apply {
            action = JioTvServerService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        stopEmbeddedProcess()
    }

    fun restart() {
        restartJob?.cancel()
        com.jiom3u.app.data.AppLogger.info("JioGo", "Restarting JioTV Go server (user/settings request)")
        stopEmbeddedProcess()
        restartJob = scope.launch {
            // Give the old process time to release the port before binding again.
            waitForPortRelease(settingsStore.effectiveJioBaseUrl(), attempts = 10, delayMs = 250)
            if (settingsStore.current.jioUseRemoteServer) {
                checkRemoteHealth()
            } else {
                startEmbeddedProcess()
            }
        }
    }

    @Synchronized
    fun startEmbeddedProcess() {
        val s = settingsStore.current
        val baseUrl = "http://127.0.0.1:${s.jioPort}"
        if (s.jioUseRemoteServer) {
            checkRemoteHealth()
            return
        }
        // Keep an already-alive process OR an in-flight start coroutine running so we never spawn duplicates.
        if (startJob?.isActive == true) {
            return
        }
        val ownProcessAlive = process?.isAlive == true
        if (ownProcessAlive &&
            (_status.value.state == ServerRunState.STARTING || _status.value.state == ServerRunState.RUNNING)
        ) {
            return
        }

        stopEmbeddedProcess()
        updateStatus {
            it.copy(
                state = ServerRunState.STARTING,
                isRemoteMode = false,
                baseUrl = baseUrl,
                errorMessage = null
            )
        }

        val bin = binaryFile
        if (!bin.exists()) {
            val msg = "Embedded JioTV Go binary not found at ${bin.absolutePath}"
            appendLog(msg)
            updateStatus {
                it.copy(state = ServerRunState.ERROR, errorMessage = msg)
            }
            return
        }

        startJob = scope.launch {
            try {
                // Port is serving something but we don't own a live process for it.
                // Don't claim it's "ready" and don't start a duplicate that will fail to bind.
                val portReachable = probeServer(baseUrl)
                if (process?.isAlive != true && portReachable) {
                    val msg = "Port ${s.jioPort} is already in use by another JioTV Go process. Stop the old server/app process and try again."
                    appendLog(msg)
                    updateStatus {
                        it.copy(
                            state = ServerRunState.ERROR,
                            isRemoteMode = false,
                            baseUrl = baseUrl,
                            isLoggedIn = checkLocalCredentialsFile(),
                            errorMessage = msg
                        )
                    }
                    return@launch
                }
                // Ensure binary is executable on devices where permissions might vary
                if (!bin.canExecute()) {
                    bin.setExecutable(true, false)
                }

                val dataDir = jioDataDir
                val pathPrefix = dataDir.absolutePath.trimEnd('/') + "/"
                val host = if (s.jioPublicLan) "0.0.0.0" else "127.0.0.1"

                val command = listOf(
                    bin.absolutePath,
                    "--skip-update-check",
                    "serve",
                    "--host",
                    host,
                    "--port",
                    s.jioPort.toString()
                )

                appendLog("Starting: $command")
                val pb = ProcessBuilder(command).apply {
                    directory(dataDir)
                    redirectErrorStream(true)
                    environment().apply {
                        put("HOME", context.filesDir.absolutePath)
                        put("JIOTV_PATH_PREFIX", pathPrefix)
                        put("JIOTV_EPG", s.jioEnableEpg.toString())
                        put("JIOTV_DRM", s.jioEnableDrm.toString())
                        put("JIOTV_DISABLE_TS_HANDLER", s.jioDisableTsHandler.toString())
                        put("JIOTV_LOG_TO_STDOUT", "true")
                        put("JIOTV_LOG_PATH", dataDir.absolutePath)
                        put("TZ", "Asia/Kolkata")
                    }
                }

                val proc = pb.start()
                process = proc
                val sawBindConflictThisLaunch = java.util.concurrent.atomic.AtomicBoolean(false)

                logJob = scope.launch {
                    try {
                        BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                            while (isActive) {
                                val line = reader.readLine() ?: break
                                val lower = line.lowercase()
                                if (lower.contains("address already in use") || lower.contains("failed to listen")) {
                                    sawBindConflictThisLaunch.set(true)
                                }
                                appendLog(line)
                            }
                        }
                    } catch (_: Exception) {
                    }
                    val exitCode = runCatching { proc.exitValue() }.getOrNull()
                    if (process === proc) {
                        appendLog("JioTV Go exited with code: $exitCode")
                        // If the port is still reachable, another server owns it (orphan/foreign) — don't mark ready.
                        val stillReachable = probeServer(baseUrl)
                        if (_status.value.state != ServerRunState.STOPPED) {
                            val msg = when {
                                stillReachable ->
                                    "JioTV Go could not bind to port ${s.jioPort} (already in use). Another server is responding on that port."
                                exitCode == 0 ->
                                    "JioTV Go stopped before becoming ready."
                                else ->
                                    "JioTV Go stopped before becoming ready (exit code $exitCode)."
                            }
                            updateStatus {
                                it.copy(
                                    state = ServerRunState.ERROR,
                                    isRemoteMode = false,
                                    baseUrl = baseUrl,
                                    isLoggedIn = checkLocalCredentialsFile(),
                                    errorMessage = msg
                                )
                            }
                        }
                    }
                }

                // Wait for the process WE started to serve on localhost.
                var ready = false
                repeat(40) {
                    if (proc.isAlive.not()) return@repeat
                    if (probeServer(baseUrl)) {
                        ready = true
                        return@repeat
                    }
                    delay(350)
                }

                if (ready) {
                    val loggedIn = checkLocalCredentialsFile()
                    appendLog("JioTV Go server ready at $baseUrl (loggedIn=$loggedIn)")
                    updateStatus {
                        it.copy(
                            state = ServerRunState.RUNNING,
                            isRemoteMode = false,
                            baseUrl = baseUrl,
                            isLoggedIn = loggedIn,
                            errorMessage = null
                        )
                    }
                    startHealthLoop()
                } else {
                    val exitCode = runCatching { proc.exitValue() }.getOrNull()
                    val bindConflict = sawBindConflictThisLaunch.get()
                    val msg = when {
                        bindConflict && probeServer(baseUrl) ->
                            "Port ${s.jioPort} is already in use by another JioTV Go process. Stop the old server/app process and try again."
                        bindConflict ->
                            "JioTV Go could not bind to port ${s.jioPort} (address already in use)."
                        proc.isAlive ->
                            "JioTV Go started but is not responding on $baseUrl yet."
                        exitCode != null ->
                            "JioTV Go stopped before becoming ready (exit code $exitCode)."
                        else ->
                            "JioTV Go stopped before becoming ready."
                    }
                    appendLog(msg)
                    // Don't mark RUNNING when we never confirmed readiness.
                    if (proc.isAlive && !bindConflict) {
                        // Process is alive but not answering yet; keep STARTING with a clear message and let health loop decide.
                        updateStatus {
                            it.copy(
                                state = ServerRunState.STARTING,
                                isRemoteMode = false,
                                baseUrl = baseUrl,
                                isLoggedIn = checkLocalCredentialsFile(),
                                errorMessage = msg
                            )
                        }
                        startHealthLoop()
                    } else {
                        if (proc.isAlive && bindConflict) {
                            runCatching { proc.destroy() }
                        }
                        updateStatus {
                            it.copy(
                                state = ServerRunState.ERROR,
                                isRemoteMode = false,
                                baseUrl = baseUrl,
                                isLoggedIn = checkLocalCredentialsFile(),
                                errorMessage = msg
                            )
                        }
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                appendLog("Failed to start JioTV Go: ${e.message}")
                updateStatus {
                    it.copy(
                        state = ServerRunState.ERROR,
                        errorMessage = e.message ?: "Failed to start server"
                    )
                }
            }
        }
    }

    @Synchronized
    fun stopEmbeddedProcess() {
        startJob?.cancel()
        startJob = null
        healthJob?.cancel()
        healthJob = null
        logJob?.cancel()
        logJob = null
        val old = process
        process = null
        if (old != null) {
            com.jiom3u.app.data.AppLogger.info("JioGo", "Stopping embedded JioTV Go process")
            runCatching { old.destroy() }
            runCatching {
                if (old.isAlive) old.destroyForcibly()
            }
        }
        if (!settingsStore.current.jioUseRemoteServer) {
            updateStatus {
                it.copy(
                    state = ServerRunState.STOPPED,
                    isRemoteMode = false,
                    baseUrl = settingsStore.effectiveJioBaseUrl(),
                    errorMessage = null
                )
            }
        }
    }

    fun checkRemoteHealth() {
        val baseUrl = settingsStore.effectiveJioBaseUrl()
        val isRemote = settingsStore.current.jioUseRemoteServer
        updateStatus {
            it.copy(
                state = ServerRunState.STARTING,
                isRemoteMode = isRemote,
                baseUrl = baseUrl,
                errorMessage = null
            )
        }
        scope.launch {
            val reachable = probeServer(baseUrl)
            val loggedIn = if (reachable) {
                if (isRemote) probeRemoteLogin(baseUrl) else checkLocalCredentialsFile()
            } else {
                false
            }
            updateStatus {
                it.copy(
                    state = if (reachable) ServerRunState.RUNNING else ServerRunState.ERROR,
                    isRemoteMode = isRemote,
                    baseUrl = baseUrl,
                    isLoggedIn = loggedIn,
                    errorMessage = if (reachable) null else "Cannot reach $baseUrl"
                )
            }
        }
    }

    fun refreshLoginState() {
        val s = settingsStore.current
        val baseUrl = settingsStore.effectiveJioBaseUrl(s)
        scope.launch {
            val loggedIn = if (s.jioUseRemoteServer) {
                probeRemoteLogin(baseUrl)
            } else {
                checkLocalCredentialsFile() || probeRemoteLogin(baseUrl)
            }
            updateStatus { it.copy(isLoggedIn = loggedIn, baseUrl = baseUrl) }
        }
    }

    fun setLoggedIn(loggedIn: Boolean) {
        updateStatus { it.copy(isLoggedIn = loggedIn) }
    }

    private fun startHealthLoop() {
        healthJob?.cancel()
        healthJob = scope.launch {
            while (isActive) {
                delay(15_000)
                if (settingsStore.current.jioUseRemoteServer) break
                if (_status.value.state == ServerRunState.STOPPED) break
                val baseUrl = settingsStore.effectiveJioBaseUrl()
                val reachable = probeServer(baseUrl)
                val ownAlive = process?.isAlive == true
                val loggedIn = checkLocalCredentialsFile()
                updateStatus {
                    when {
                        ownAlive && reachable -> it.copy(
                            state = ServerRunState.RUNNING,
                            isLoggedIn = loggedIn,
                            baseUrl = baseUrl,
                            errorMessage = null
                        )
                        ownAlive && !reachable -> it.copy(
                            state = ServerRunState.STARTING,
                            isLoggedIn = loggedIn,
                            baseUrl = baseUrl,
                            errorMessage = "JioTV Go is running but not responding on $baseUrl yet."
                        )
                        !ownAlive && reachable -> it.copy(
                            state = ServerRunState.ERROR,
                            isLoggedIn = loggedIn,
                            baseUrl = baseUrl,
                            errorMessage = "Port is in use by another JioTV Go process. Stop the old server/app process and try again."
                        )
                        else -> it.copy(
                            state = ServerRunState.ERROR,
                            isLoggedIn = loggedIn,
                            baseUrl = baseUrl,
                            errorMessage = it.errorMessage ?: "JioTV Go server is not responding."
                        )
                    }
                }
            }
        }
    }

    private fun probeServer(baseUrl: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url("$baseUrl/favicon.ico")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                resp.code in 200..499
            }
        }.getOrDefault(false)
    }

    private suspend fun waitForPortRelease(baseUrl: String, attempts: Int, delayMs: Long) {
        repeat(attempts) {
            if (!probeServer(baseUrl)) return
            delay(delayMs)
        }
    }

    private fun probeRemoteLogin(baseUrl: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url("$baseUrl/channels")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                resp.isSuccessful && body.contains("\"channel_id\"")
            }
        }.getOrDefault(false)
    }

    private fun checkLocalCredentialsFile(): Boolean {
        // jiotv_go v3.22.0 stores tokens in store_v4.toml (older builds used credentials.json)
        val tomlCandidates = listOf(
            File(jioDataDir, "store_v4.toml"),
            File(context.filesDir, ".jiotv_go/store_v4.toml")
        )
        for (toml in tomlCandidates) {
            if (toml.exists() && toml.length() > 10) {
                val content = runCatching { toml.readText() }.getOrDefault("")
                val hasAccess = Regex("""accessToken\s*=\s*"([^"]+)"""").find(content)
                    ?.groupValues?.getOrNull(1)?.isNotBlank() == true
                val hasSso = Regex("""ssoToken\s*=\s*"([^"]+)"""").find(content)
                    ?.groupValues?.getOrNull(1)?.isNotBlank() == true
                if (hasAccess || hasSso) return true
            }
        }
        val legacyCandidates = listOf(
            File(jioDataDir, "credentials.json"),
            File(context.filesDir, ".jiotv_go/credentials.json")
        )
        return legacyCandidates.any { it.exists() && it.length() > 10 }
    }

    @Synchronized
    private fun appendLog(line: String) {
        if (logBuffer.size >= MAX_LOG_LINES) logBuffer.removeFirst()
        logBuffer.addLast(line)
        val snapshot = logBuffer.toList()
        _status.value = _status.value.copy(lastLogs = snapshot)
        val lower = line.lowercase()
        when {
            "error" in lower || "fail" in lower || "panic" in lower || "not found" in lower ->
                com.jiom3u.app.data.AppLogger.error("JioGo", line)
            "exited" in lower || "fallback" in lower ->
                com.jiom3u.app.data.AppLogger.warn("JioGo", line)
            line.startsWith("Starting:") || line.startsWith("JioTV Go server ready") ->
                com.jiom3u.app.data.AppLogger.info("JioGo", line)
        }
    }

    private fun updateStatus(transform: (JioTvServerStatus) -> JioTvServerStatus) {
        _status.value = transform(_status.value)
    }

    companion object {
        private const val MAX_LOG_LINES = 80
    }
}
