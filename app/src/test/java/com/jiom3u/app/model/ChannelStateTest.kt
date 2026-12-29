package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelStateTest {
    private fun channel(id: String, favorite: Boolean = false) = Channel(
        id = id,
        playlistId = "p1",
        name = "Channel $id",
        streamUrl = "https://example.com/$id.m3u8",
        isFavorite = favorite
    )

    @Test
    fun withFavorite_updatesOnlyMatchingChannelImmediately() {
        val list = listOf(channel("a"), channel("b", favorite = true), channel("c"))
        val updated = ChannelState.withFavorite(list, "a", true)
        assertTrue(updated[0].isFavorite)
        assertTrue(updated[1].isFavorite)
        assertFalse(updated[2].isFavorite)
        assertFalse(list[0].isFavorite)
    }

    @Test
    fun withFavorite_canClearFavorite() {
        val list = listOf(channel("a", favorite = true), channel("b", favorite = true))
        val updated = ChannelState.withFavorite(list, "b", false)
        assertTrue(updated[0].isFavorite)
        assertFalse(updated[1].isFavorite)
    }

    @Test
    fun withFavorite_missingChannelReturnsSameList() {
        val list = listOf(channel("a"))
        assertSame(list, ChannelState.withFavorite(list, "missing", true))
    }
}
