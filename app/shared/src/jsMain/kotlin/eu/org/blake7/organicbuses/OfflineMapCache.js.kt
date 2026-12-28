package eu.org.blake7.organicbuses

actual class OfflineMapCache {
    actual suspend fun prepareRegion(
        regionId: String,
        styleUrl: String,
        bounds: OfflineMapBounds,
        pixelRatio: Float,
        minZoom: Double,
        maxZoom: Double,
        onStatus: (OfflineMapStatus) -> Unit,
    ) = Unit

    actual fun close() = Unit
}
