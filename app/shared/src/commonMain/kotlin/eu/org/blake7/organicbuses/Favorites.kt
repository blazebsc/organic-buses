package eu.org.blake7.organicbuses

internal const val STOP_FAVORITE_PREFIX = "stop:"

internal fun stopFavoriteKey(stopId: String): String = "$STOP_FAVORITE_PREFIX$stopId"

internal fun routeFavoriteIds(favorites: Set<String>): Set<String> =
    favorites.filterTo(HashSet()) { !it.startsWith(STOP_FAVORITE_PREFIX) }

internal fun stopFavoriteIds(favorites: Set<String>): Set<String> =
    favorites.asSequence()
        .filter { it.startsWith(STOP_FAVORITE_PREFIX) }
        .mapTo(HashSet()) { it.removePrefix(STOP_FAVORITE_PREFIX) }

internal fun toggleFavorite(favorites: Set<String>, key: String): Set<String> =
    if (key in favorites) favorites - key else favorites + key
