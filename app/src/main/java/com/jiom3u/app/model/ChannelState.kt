package com.jiom3u.app.model

/** Pure helpers for instant in-memory UI state updates before SQLite persistence finishes. */
object ChannelState {
    fun withFavorite(
        channels: List<Channel>,
        channelId: String,
        isFavorite: Boolean
    ): List<Channel> {
        val idx = channels.indexOfFirst { it.id == channelId }
        if (idx < 0) return channels
        return channels.toMutableList().apply {
            this[idx] = this[idx].copy(isFavorite = isFavorite)
        }
    }

    fun withHidden(
        channels: List<Channel>,
        channelId: String,
        isHidden: Boolean
    ): List<Channel> {
        val idx = channels.indexOfFirst { it.id == channelId }
        if (idx < 0) return channels
        if (channels[idx].isHidden == isHidden) return channels
        return channels.toMutableList().apply {
            this[idx] = this[idx].copy(isHidden = isHidden)
        }
    }

    fun withHiddenIds(
        channels: List<Channel>,
        channelIds: Set<String>,
        isHidden: Boolean
    ): List<Channel> {
        if (channelIds.isEmpty()) return channels
        var changed = false
        val updated = channels.map { ch ->
            if (ch.id in channelIds && ch.isHidden != isHidden) {
                changed = true
                ch.copy(isHidden = isHidden)
            } else {
                ch
            }
        }
        return if (changed) updated else channels
    }
}
