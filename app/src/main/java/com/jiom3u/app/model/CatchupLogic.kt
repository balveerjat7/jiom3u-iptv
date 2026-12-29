package com.jiom3u.app.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin catch-up helpers (no Android framework classes) so they can be
 * verified directly by JVM unit tests.
 */
object CatchupLogic {
    val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private const val DAY_MS = 24L * 60 * 60 * 1000L

    /** Normalizes Jio srno values such as "261228143000.0" -> "261228143000". */
    fun normalizeSrno(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith(".0") && trimmed.dropLast(2).all { it.isDigit() }) {
            trimmed.dropLast(2)
        } else {
            trimmed
        }
    }

    /** Start of the IST calendar day containing [epochMs] (00:00:00.000 IST). */
    fun istDayStartMs(epochMs: Long, tz: TimeZone = IST): Long {
        val cal = Calendar.getInstance(tz, Locale.US)
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Exact IST calendar-day offset of [dayMs] relative to the IST calendar day of [nowMs].
     * Unlike (dayMs - nowMs) / DAY_MS truncation, this is correct for any time of day and
     * matches Jio's getepg offset semantics (offset 0 = today IST, -1 = yesterday IST).
     */
    fun istDayOffset(dayMs: Long, nowMs: Long, tz: TimeZone = IST): Int {
        val diff = istDayStartMs(dayMs, tz) - istDayStartMs(nowMs, tz)
        return kotlin.math.round(diff.toDouble() / DAY_MS.toDouble()).toInt()
    }

    /** [fromMs, toMsExclusive) covering the IST calendar day `now + dayOffset` days. */
    fun istDayBounds(nowMs: Long, dayOffset: Int, tz: TimeZone = IST): Pair<Long, Long> {
        val baseCal = Calendar.getInstance(tz, Locale.US)
        baseCal.timeInMillis = istDayStartMs(nowMs, tz)
        baseCal.add(Calendar.DAY_OF_MONTH, dayOffset)
        val start = baseCal.timeInMillis
        baseCal.add(Calendar.DAY_OF_MONTH, 1)
        val end = baseCal.timeInMillis
        return start to end
    }

    /**
     * Candidate getepg day offsets to query for a program that should have aired on the
     * IST day of [programStartMs]. Ordered most-likely first; includes neighbours to
     * tolerate programs straddling IST midnight, but callers must still match by actual
     * startMs + title rather than trusting offset position.
     */
    fun candidateDayOffsets(programStartMs: Long, nowMs: Long, maxDaysBack: Int = 7): List<Int> {
        val exact = istDayOffset(programStartMs, nowMs)
        val raw = listOf(exact, exact - 1, exact + 1)
        return raw.distinct().filter { it in -maxDaysBack..0 }
    }

    /** Expand M3U catchup-source templates for non-Jio channels. */
    object CatchupTemplate {
        /**
         * Supports standard M3U catchup-source placeholders:
         * - {Y} {M} {D} {H} {m} {s} (program start time formatted in [tz])
         * - ${start} ${end} (epoch seconds, legacy format used by this app)
         * - {start} {end} (epoch seconds), {startMs} {endMs} (epoch millis), {duration} (seconds)
         */
        fun expand(template: String, startMs: Long, endMs: Long, tz: TimeZone = TimeZone.getTimeZone("UTC")): String {
            val cal = Calendar.getInstance(tz, Locale.US)
            cal.timeInMillis = startMs
            fun two(n: Int) = n.toString().padStart(2, '0')
            val y = cal.get(Calendar.YEAR).toString()
            val m = two(cal.get(Calendar.MONTH) + 1)
            val d = two(cal.get(Calendar.DAY_OF_MONTH))
            val h = two(cal.get(Calendar.HOUR_OF_DAY))
            val min = two(cal.get(Calendar.MINUTE))
            val s = two(cal.get(Calendar.SECOND))

            var out = template
            // Replace longer/exact tokens first so nothing partially clobbers another.
            out = out.replace("\${startMs}", startMs.toString())
                .replace("\${endMs}", endMs.toString())
                .replace("{startMs}", startMs.toString())
                .replace("{endMs}", endMs.toString())
                .replace("\${start}", (startMs / 1000L).toString())
                .replace("\${end}", (endMs / 1000L).toString())
                .replace("{start}", (startMs / 1000L).toString())
                .replace("{end}", (endMs / 1000L).toString())
                .replace("{duration}", ((endMs - startMs).coerceAtLeast(0L) / 1000L).toString())
            out = out.replace("{Y}", y)
                .replace("{M}", m)
                .replace("{D}", d)
                .replace("{H}", h)
                .replace("{m}", min)
                .replace("{s}", s)
            return out
        }
    }

    /** Title + start-time matching policy for resolving srno safely. */
    object CatchupMatchPolicy {
        private val nonAlnum = Regex("[^\\p{L}\\p{N}]+")
        private const val MAX_START_DELTA_MS = 5L * 60_000L

        fun normalizeTitle(title: String): String {
            return nonAlnum.replace(title.lowercase(Locale.ROOT), " ").trim().replace(Regex("\\s+"), " ")
        }

        fun titlesMatch(a: String, b: String): Boolean {
            val na = normalizeTitle(a)
            val nb = normalizeTitle(b)
            if (na.isEmpty() || nb.isEmpty()) return false
            if (na == nb) return true
            val shorter = if (na.length < nb.length) na else nb
            val longer = if (na.length < nb.length) nb else na
            return shorter.length >= 4 && longer.contains(shorter)
        }

        /**
         * Picks the closest candidate with a non-blank srno whose start time is within
         * 5 minutes of [target] and whose title matches. Never blindly picks by offset index.
         */
        fun findBestMatch(candidates: List<EpgProgram>, target: EpgProgram): EpgProgram? {
            val close = candidates.filter { c ->
                CatchupLogic.normalizeSrno(c.srno).isNotBlank() &&
                    kotlin.math.abs(c.startMs - target.startMs) <= MAX_START_DELTA_MS
            }
            // Pass 1: very close start (<= 2 min) + title match.
            val closeTitle = close
                .filter { kotlin.math.abs(it.startMs - target.startMs) <= 2L * 60_000L && titlesMatch(it.title, target.title) }
                .minByOrNull { kotlin.math.abs(it.startMs - target.startMs) }
            if (closeTitle != null) return closeTitle

            // Pass 2: title match anywhere in the 5 min window.
            val titleOnly = close
                .filter { titlesMatch(it.title, target.title) }
                .minByOrNull { kotlin.math.abs(it.startMs - target.startMs) }
            if (titleOnly != null) return titleOnly

            // Pass 3: exact same start (<= 60s) when titles are just formatted differently.
            return close
                .filter { kotlin.math.abs(it.startMs - target.startMs) <= 60_000L }
                .minByOrNull { kotlin.math.abs(it.startMs - target.startMs) }
        }

        /** Build a copy of [target] updated with srno/timing from a verified [match]. */
        fun mergeTargetWithMatch(target: EpgProgram, match: EpgProgram): EpgProgram {
            return target.copy(
                srno = CatchupLogic.normalizeSrno(match.srno),
                startMs = match.startMs,
                endMs = match.endMs,
                posterUrl = target.posterUrl.ifBlank { match.posterUrl }
            )
        }
    }

    /** Bounded auto-reconnect policy (never loops forever). */
    object RetryBackoffPolicy {
        const val MAX_AUTO_RETRIES = 3
        private val DELAYS_MS = longArrayOf(5_000L, 15_000L, 30_000L)

        /** 1-based attempt -> backoff delay. */
        fun delayMsForAttempt(attemptNumber: Int): Long {
            val idx = (attemptNumber - 1).coerceIn(0, DELAYS_MS.lastIndex)
            return DELAYS_MS[idx]
        }

        fun shouldRetry(
            autoReconnectEnabled: Boolean,
            errorCodeName: String?,
            isCatchup: Boolean,
            attemptsAlreadyDone: Int
        ): Boolean {
            if (!autoReconnectEnabled) return false
            val code = errorCodeName ?: return false
            if (attemptsAlreadyDone >= MAX_AUTO_RETRIES) return false
            return StreamFormatResolver.shouldAutoReconnect(code, isCatchup)
        }
    }
}
