package com.jiom3u.app.data

import android.content.Context
import android.os.Build
import com.jiom3u.app.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object AppLogger {
    private const val MAX_LINE_LEN = 420
    private const val MAX_CRASH_BYTES = 16_000
    private const val LOG_DIR = "logs"
    private const val LOG_FILE = "app_log.txt"
    private const val CRASH_FILE = "last_crash.txt"
    private const val WRITE_DEBOUNCE_MS = 400L

    private val lock = Any()
    private val ring = LogRingBuffer(totalCapacity = 1200, noisyTagCapacity = 120)
    private var logFile: File? = null
    private var crashFile: File? = null
    private var crashHandlerInstalled = false

    // Serial single-thread executor so disk writes NEVER run on caller/main thread,
    // bursts coalesce via debounce, and clear()/flush order is strictly serialized.
    private val ioExecutor: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "AppLogger-IO").apply { isDaemon = true }
        }
    }
    @Volatile private var flushPending = false

    private val querySecretRegex = Regex(
        """(?i)\b(token|access_?token|sso_?token|auth|username|user|password|pass|pwd|otp|key|api_?key|hdnea|jct|st|exp|hmac|secret)=([^&\s"']+)"""
    )
    private val xtreamPathRegex = Regex(
        """(?i)/(live|movie|series)/[^/\s]+/[^/\s]+/"""
    )
    private val urlUserInfoRegex = Regex(
        """(?i)(https?://)[^/\s@]+@"""
    )
    private val headerSecretRegex = Regex(
        """(?i)\b(authorization|cookie|set-cookie|x-auth-token)\s*:\s*[^\r\n]+"""
    )
    private val bearerRegex = Regex("""(?i)\bBearer\s+[A-Za-z0-9._\-]+""")
    private val indianPhoneRegex = Regex("""\b(\+91[-\s]?)?[6-9]\d{9}\b""")

    fun init(context: Context) {
        synchronized(lock) {
            if (logFile != null) return
            val dir = File(context.applicationContext.filesDir, LOG_DIR).apply { mkdirs() }
            val lf = File(dir, LOG_FILE)
            logFile = lf
            crashFile = File(dir, CRASH_FILE)
            runCatching {
                if (lf.exists()) {
                    // Stream lines instead of readLines() so a large file never spikes heap.
                    val loaded = ArrayList<String>()
                    lf.bufferedReader().useLines { seq ->
                        seq.forEach { line ->
                            loaded.add(line)
                            if (loaded.size > 1400) loaded.removeAt(0)
                        }
                    }
                    loaded.forEach { ring.addRawLoadedLine(it) }
                }
            }
        }
        info(
            "App",
            "Started v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) on Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
        )
    }

    fun installCrashHandler(context: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val ts = timestamp()
                val header = buildDeviceHeader(appCtx)
                val stack = redactSecrets(throwable.stackTraceToString()).take(MAX_CRASH_BYTES)
                val report = "$header\nCrash Time: $ts\nThread: ${thread.name}\n\n$stack\n"
                synchronized(lock) {
                    val dir = File(appCtx.filesDir, LOG_DIR).apply { mkdirs() }
                    val cf = crashFile ?: File(dir, CRASH_FILE).also { crashFile = it }
                    cf.writeText(report)
                }
            }
            runCatching {
                error("CRASH", "Uncaught exception on ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}")
                flushBlocking()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun info(tag: String, message: String) = append("I", tag, message)

    fun warn(tag: String, message: String) = append("W", tag, message)

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        val detail = if (throwable != null) {
            val extra = throwable.message?.takeIf { it.isNotBlank() } ?: throwable.javaClass.simpleName
            "$message ($extra)"
        } else {
            message
        }
        append("E", tag, detail)
    }

    private fun append(level: String, tag: String, rawMessage: String) {
        val safeMsg = redactSecrets(rawMessage).replace('\n', ' ').replace('\r', ' ').take(MAX_LINE_LEN)
        val line = "${timestamp()} [$level/$tag] $safeMsg"
        synchronized(lock) {
            ring.addFormatted(line, tag)
        }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        val file = synchronized(lock) { logFile } ?: return
        synchronized(lock) {
            if (flushPending) return
            flushPending = true
        }
        runCatching {
            ioExecutor.execute {
                try {
                    Thread.sleep(WRITE_DEBOUNCE_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                writeSnapshotToDisk(file)
                synchronized(lock) { flushPending = false }
            }
        }.onFailure {
            synchronized(lock) { flushPending = false }
        }
    }

    private fun flushBlocking() {
        val file = synchronized(lock) { logFile } ?: return
        runCatching {
            ioExecutor.submit {
                writeSnapshotToDisk(file)
                synchronized(lock) { flushPending = false }
            }.get(2, TimeUnit.SECONDS)
        }
    }

    /** Runs only on the single-thread IO executor, so writes are strictly ordered. */
    private fun writeSnapshotToDisk(file: File) {
        val snapshot = synchronized(lock) { ring.snapshot() }
        runCatching {
            if (snapshot.isEmpty()) {
                if (file.exists()) file.delete()
                return
            }
            val parent = file.parentFile
            if (parent != null && !parent.exists()) parent.mkdirs()
            val tmp = File(parent, "${file.name}.tmp")
            tmp.writeText(snapshot.joinToString("\n") + "\n")
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(snapshot.joinToString("\n") + "\n")
                tmp.delete()
            }
        }
    }

    fun hasCrashReport(): Boolean = synchronized(lock) {
        crashFile?.exists() == true && (crashFile?.length() ?: 0L) > 0L
    }

    fun getLastCrash(): String = synchronized(lock) {
        runCatching { crashFile?.takeIf { it.exists() }?.readText().orEmpty() }.getOrDefault("")
    }

    fun getLogCount(): Int = synchronized(lock) { ring.size }

    fun getFormattedReport(context: Context): String {
        val header = buildDeviceHeader(context)
        val crash = getLastCrash()
        val lines = synchronized(lock) { ring.snapshot() }
        return buildString {
            appendLine(header)
            appendLine("Generated: ${timestamp()}")
            appendLine()
            if (crash.isNotBlank()) {
                appendLine("=== LAST CRASH ===")
                appendLine(crash.trim())
                appendLine()
            } else {
                appendLine("=== LAST CRASH ===")
                appendLine("None recorded")
                appendLine()
            }
            appendLine("=== RECENT EVENTS (${lines.size}) ===")
            if (lines.isEmpty()) {
                appendLine("(No events yet)")
            } else {
                lines.forEach { appendLine(it) }
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            ring.clear()
        }
        runCatching {
            ioExecutor.execute {
                runCatching {
                    synchronized(lock) { logFile }?.delete()
                    synchronized(lock) { crashFile }?.delete()
                }
            }
        }
        // Also delete crash report immediately so Settings UI reflects Clear right away.
        synchronized(lock) {
            runCatching { crashFile?.delete() }
        }
    }

    private fun buildDeviceHeader(context: Context): String {
        val abis = runCatching { Build.SUPPORTED_ABIS.joinToString(",") }.getOrDefault("unknown")
        return buildString {
            appendLine("JioM3U IPTV Diagnostic Report")
            appendLine("App: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            append("ABIs: $abis")
        }
    }

    private fun timestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    }

    internal fun redactSecrets(input: String): String {
        var out = input
        out = querySecretRegex.replace(out) { "${it.groupValues[1]}=***" }
        out = xtreamPathRegex.replace(out) { "/${it.groupValues[1]}/***/***/" }
        out = urlUserInfoRegex.replace(out) { "${it.groupValues[1]}***@" }
        out = headerSecretRegex.replace(out) { "${it.groupValues[1]}: ***" }
        out = bearerRegex.replace(out, "Bearer ***")
        out = indianPhoneRegex.replace(out, "[PHONE]")
        return out
    }
}
