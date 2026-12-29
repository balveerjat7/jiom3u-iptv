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
}
