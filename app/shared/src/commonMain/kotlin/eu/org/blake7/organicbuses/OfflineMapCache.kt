package eu.org.blake7.organicbuses

data class OfflineMapBounds(val south: Double, val west: Double, val north: Double, val east: Double)

data class OfflineMapStatus(
    val available: Boolean = false,
    val regionId: String = "",
    val downloading: Boolean = false,
    val complete: Boolean = false,
    val completedResources: Long = 0,
    val requiredResources: Long = 0,
    val downloadedBytes: Long = 0,
    val error: String? = null,
) {
    val percent: Int?
        get() = if (requiredResources > 0) {
            ((completedResources * 100) / requiredResources).toInt().coerceIn(0, 100)
        } else null
}

/** Native MapLibre offline pack cache (Android, JVM desktop, iOS). JS uses the service worker instead. */
expect class OfflineMapCache() {
    suspend fun prepareRegion(
        regionId: String,
        styleUrl: String,
        bounds: OfflineMapBounds,
        pixelRatio: Float,
        minZoom: Double,
        maxZoom: Double,
        onStatus: (OfflineMapStatus) -> Unit,
    )

    fun close()
}
