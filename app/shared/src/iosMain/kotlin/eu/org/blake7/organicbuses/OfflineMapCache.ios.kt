package eu.org.blake7.organicbuses

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.maplibre.compose.map.DefaultMapRuntime
import org.maplibre.compose.offline.DownloadProgress
import org.maplibre.compose.offline.DownloadStatus
import org.maplibre.compose.offline.OfflinePackDefinition
import org.maplibre.compose.offline.OfflineStorageState
import org.maplibre.compose.offline.offlineStorage
import org.maplibre.spatialk.geojson.BoundingBox

actual class OfflineMapCache {
    private val storage by lazy { DefaultMapRuntime.instance.offlineStorage }

    actual suspend fun prepareRegion(
        regionId: String,
        styleUrl: String,
        bounds: OfflineMapBounds,
        pixelRatio: Float,
        minZoom: Double,
        maxZoom: Double,
        onStatus: (OfflineMapStatus) -> Unit,
    ) {
        try {
            val state = storage.state.first { it !is OfflineStorageState.Loading }
            val ready = state as? OfflineStorageState.Ready
            if (ready == null) {
                val cause = (state as? OfflineStorageState.Failed)?.cause
                onStatus(
                    OfflineMapStatus(
                        available = false,
                        regionId = regionId,
                        error = cause?.message ?: "Offline map storage unavailable",
                    ),
                )
                return
            }
            val tag = "organic-buses:$regionId:$styleUrl"
            val existing = ready.packs.firstOrNull { it.metadata.value?.decodeToString() == tag }
            val pack = if (existing != null) {
                existing
            } else {
                storage.create(
                    definition = OfflinePackDefinition.TilePyramid(
                        styleUrl = styleUrl,
                        bounds = BoundingBox(
                            west = bounds.west,
                            south = bounds.south,
                            east = bounds.east,
                            north = bounds.north,
                        ),
                        pixelRatio = pixelRatio,
                        minZoom = minZoom,
                        maxZoom = maxZoom,
                    ),
                    metadata = tag.encodeToByteArray(),
                )
            }
            if (existing == null) {
                storage.resume(pack)
            } else {
                val current = pack.downloadProgress.value
                val complete = current is DownloadProgress.Healthy && current.status == DownloadStatus.Complete
                if (!complete) storage.resume(pack)
            }
            onStatus(statusFrom(pack.downloadProgress.value, regionId, existing == null))
            pack.downloadProgress.collect { progress ->
                onStatus(statusFrom(progress, regionId, false))
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onStatus(
                OfflineMapStatus(
                    available = false,
                    regionId = regionId,
                    error = t.message ?: "Offline map download failed",
                ),
            )
        }
    }

    actual fun close() = Unit

    private fun statusFrom(progress: DownloadProgress, regionId: String, downloadingFallback: Boolean): OfflineMapStatus =
        when (progress) {
            is DownloadProgress.Healthy -> OfflineMapStatus(
                available = true,
                regionId = regionId,
                downloading = progress.status == DownloadStatus.Downloading ||
                    (downloadingFallback && progress.status != DownloadStatus.Complete),
                complete = progress.status == DownloadStatus.Complete,
                completedResources = progress.completedResourceCount,
                requiredResources = progress.requiredResourceCount,
                downloadedBytes = progress.completedResourceBytes,
            )
            is DownloadProgress.Error -> OfflineMapStatus(
                available = true,
                regionId = regionId,
                error = progress.message,
            )
            is DownloadProgress.TileLimitExceeded -> OfflineMapStatus(
                available = true,
                regionId = regionId,
                error = "Offline tile limit reached (${progress.limit})",
            )
            else -> OfflineMapStatus(available = true, regionId = regionId, downloading = true)
        }
}
