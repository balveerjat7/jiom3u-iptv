package com.jiom3u.app.model

/**
 * Pure helper so the player's channel-swipe pool matches the channel list shown
 * in the player's category/language drawer.
 */
object PlayerSwipeLogic {

    fun resolvePool(
        channels: List<Channel>,
        language: String = "All",
        category: String = "All"
    ): List<Channel> {
        val lang = language.trim()
        val langFiltered = if (lang.isEmpty() || lang.equals("All", ignoreCase = true)) {
            channels
        } else {
            channels.filter { it.language.equals(lang, ignoreCase = true) }
        }
        return when (category) {
            "All" -> langFiltered
            "Favorites" -> langFiltered.filter { it.isFavorite }
            else -> langFiltered.filter { it.group == category }
        }
    }
}
