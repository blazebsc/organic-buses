package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoritesTest {
    @Test
    fun stopFavoritesStaySeparateFromRoutes() {
        var favorites: Set<String> = emptySet()
        favorites = toggleFavorite(favorites, "C123-33")
        favorites = toggleFavorite(favorites, stopFavoriteKey("750489"))
        assertEquals(setOf("C123-33"), routeFavoriteIds(favorites))
        assertEquals(setOf("750489"), stopFavoriteIds(favorites))
        assertTrue(stopFavoriteKey("750489") in favorites)

        favorites = toggleFavorite(favorites, stopFavoriteKey("750489"))
        assertTrue(stopFavoriteIds(favorites).isEmpty())
        assertEquals(setOf("C123-33"), routeFavoriteIds(favorites))
    }
}
