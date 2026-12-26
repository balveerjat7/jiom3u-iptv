package com.jiom3u.app.data

import android.content.Context
import android.os.Build
import com.jiom3u.app.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {
    private const val MAX_LINES = 250
    private const val MAX_LINE_LEN = 420
    private const val MAX_CRASH_BYTES = 16_000
    private const val LOG_DIR = "logs"
    private const val LOG_FILE = "app_log.txt"
    private const val CRASH_FILE = "last_crash.txt"

    private val lock = Any()
    private val ringBuffer = ArrayDeque<String>(MAX_LINES)
    private var logFile: File? = null
    private var crashFile: File? = null
    private var crashHandlerInstalled = false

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
            logFile = File(dir, LOG_FILE)
            crashFile = File(dir, CRASH_FILE)
            runCatching {
                val existing = logFile?.takeIf { it.exists() }?.readLines().orEmpty()
                ringBuffer.clear()
                existing.takeLast(MAX_LINES).forEach { ringBuffer.addLast(it) }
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
                error("CRASH", "Uncaught exception on ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}")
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
            if (ringBuffer.size >= MAX_LINES) ringBuffer.removeFirst()
            ringBuffer.addLast(line)
            runCatching {
                logFile?.writeText(ringBuffer.joinToString("\n") + "\n")
            }
        }
    }

    fun hasCrashReport(): Boolean = synchronized(lock) {
        crashFile?.exists() == true && (crashFile?.length() ?: 0L) > 0L
    }

    fun getLastCrash(): String = synchronized(lock) {
        runCatching { crashFile?.takeIf { it.exists() }?.readText().orEmpty() }.getOrDefault("")
    }

    fun getLogCount(): Int = synchronized(lock) { ringBuffer.size }

    fun getFormattedReport(context: Context): String {
        val header = buildDeviceHeader(context)
        val crash = getLastCrash()
        val lines = synchronized(lock) { ringBuffer.toList() }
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
            ringBuffer.clear()
            runCatching { logFile?.delete() }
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
