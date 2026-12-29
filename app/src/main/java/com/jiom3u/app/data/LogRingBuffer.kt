package com.jiom3u.app.data

/**
 * Pure in-memory log ring buffer with:
 * - A separate capped budget for noisy tags (e.g. "JioGo") so server stdout spam
 *   can NEVER evict App / Player / CRASH diagnostic lines.
 * - Consecutive duplicate collapsing ("... (x12)") so repeated retries don't flood.
 *
 * Thread safety is handled by the caller (AppLogger synchronizes on its lock).
 */
class LogRingBuffer(
    private val totalCapacity: Int = 1200,
    private val noisyTagCapacity: Int = 120,
    private val noisyTags: Set<String> = setOf("JioGo")
) {
    private class Entry(
        val rawLine: String,
        val key: String,
        val tag: String,
        var count: Int = 1,
        val seq: Long
    ) {
        fun render(): String = if (count > 1) "$rawLine (x$count)" else rawLine
    }

    private val mainBuffer = ArrayDeque<Entry>()
    private val noisyBuffer = ArrayDeque<Entry>()
    private var seqCounter: Long = 0L

    val size: Int
        get() = mainBuffer.size + noisyBuffer.size

    private fun isNoisy(tag: String): Boolean = tag in noisyTags

    fun addFormatted(line: String, tag: String) {
        // Extract bracket key so same message with different timestamps still collapses:
        // format is "yyyy-MM-dd HH:mm:ss [L/Tag] message" (19 chars timestamp + space).
        val stableKey = if (line.length > 21 && line[4] == '-' && line[10] == ' ') {
            line.substring(20) + "|" + tag
        } else {
            line + "|" + tag
        }
        insert(rawLine = line, key = stableKey, tag = tag)
    }

    fun addRawLoadedLine(line: String) {
        val tag = extractTag(line)
        val stableKey = "raw|" + line
        insert(rawLine = line, key = stableKey, tag = tag, dedupe = false)
    }

    private fun insert(rawLine: String, key: String, tag: String, dedupe: Boolean = true) {
        val target = if (isNoisy(tag)) noisyBuffer else mainBuffer
        val mainCap = (totalCapacity - noisyTagCapacity).coerceAtLeast(1)
        val cap = if (isNoisy(tag)) noisyTagCapacity.coerceAtMost(totalCapacity) else mainCap

        if (dedupe) {
            // Check overall most recent entry across both buffers by seq.
            val lastMain = mainBuffer.lastOrNull()
            val lastNoisy = noisyBuffer.lastOrNull()
            val mostRecent = when {
                lastMain == null -> lastNoisy
                lastNoisy == null -> lastMain
                lastMain.seq > lastNoisy.seq -> lastMain
                else -> lastNoisy
            }
            if (mostRecent != null && mostRecent.key == key && target.contains(mostRecent)) {
                mostRecent.count++
                return
            }
        }

        while (target.size >= cap) {
            target.removeFirst()
        }
        target.addLast(Entry(rawLine = rawLine, key = key, tag = tag, seq = seqCounter++))
    }

    fun clear() {
        mainBuffer.clear()
        noisyBuffer.clear()
    }

    fun snapshot(): List<String> {
        if (noisyBuffer.isEmpty()) return mainBuffer.map { it.render() }
        val merged = ArrayList<Entry>(mainBuffer.size + noisyBuffer.size)
        merged.addAll(mainBuffer)
        merged.addAll(noisyBuffer)
        merged.sortBy { it.seq }
        return merged.map { it.render() }
    }

    private fun extractTag(line: String): String {
        val start = line.indexOf('[')
        if (start < 0) return ""
        val slash = line.indexOf('/', start)
        val close = line.indexOf(']', slash)
        if (slash < 0 || close < 0 || close <= slash + 1) return ""
        return line.substring(slash + 1, close)
    }
}
