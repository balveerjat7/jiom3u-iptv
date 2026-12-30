package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSwipeLogicTest {
    private fun channel(id: String, language: String = "", group: String = "", fav: Boolean = false) = Channel(
        id = id,
        playlistId = "p",
        name = id,
        streamUrl = "http://x/$id",
        language = language,
        group = group,
        isFavorite = fav
    )

    @Test
    fun resolvesPoolByLanguageAndCategory() {
        val channels = listOf(
            channel("a", language = "Hindi", group = "News", fav = true),
            channel("b", language = "Hindi", group = "Sports"),
            channel("c", language = "Tamil", group = "News")
        )
        assertEquals(listOf("a", "b"), PlayerSwipeLogic.resolvePool(channels, "Hindi", "All").map { it.id })
        assertEquals(listOf("a"), PlayerSwipeLogic.resolvePool(channels, "Hindi", "Favorites").map { it.id })
        assertEquals(listOf("b"), PlayerSwipeLogic.resolvePool(channels, "Hindi", "Sports").map { it.id })
        assertEquals(listOf("a", "b", "c"), PlayerSwipeLogic.resolvePool(channels, "All", "All").map { it.id })
    }
}
