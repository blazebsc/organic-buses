package eu.org.blake7.organicbuses

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContentResolverCompat
import app.organicmaps.sdk.Framework
import app.organicmaps.sdk.MapController
import app.organicmaps.sdk.MapRenderingListener
import app.organicmaps.sdk.MapStyle
import app.organicmaps.sdk.MapView
import app.organicmaps.sdk.Map as OMMap
import app.organicmaps.sdk.OrganicMaps
import app.organicmaps.sdk.PlacePageActivationListener
import app.organicmaps.sdk.bookmarks.data.MapObject
import app.organicmaps.sdk.bookmarks.data.BookmarkManager
import app.organicmaps.sdk.widget.placepage.PlacePageData
import eu.org.blake7.organicbuses.core.Departure
import eu.org.blake7.organicbuses.core.HorizonsApi
import eu.org.blake7.organicbuses.core.Stop
import eu.org.blake7.organicbuses.core.Vehicle
import eu.org.blake7.organicbuses.core.departuresFor
import java.util.Calendar
import eu.org.blake7.organicbuses.core.stopIds
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Live Connect network on the real Organic Maps renderer (local SDK build).
 *
 * Marker strategy: the SDK exposes the map URL API — build an om://map request with one point per
 * stop (blue) and per live vehicle (red), each tagged with an api id; the native side clears and
 * redraws the transient API-mark layer, auto-fits the viewport, and tapping a mark opens the place
 * page with that id, which we resolve into a departures board.
 */
class OmMapActivity :
    AppCompatActivity(),
    MapRenderingListener,
    PlacePageActivationListener {
    private var mapController: MapController? = null
    private var organicMaps: OrganicMaps? = null
    private val api = HorizonsApi()
    private val routeId: String by lazy { intent.getStringExtra(EXTRA_ROUTE) ?: "107" }
    private lateinit var root: LinearLayout
    private lateinit var statusText: TextView
    private var departuresPanel: LinearLayout? = null
    private var stopsById: Map<String, Stop> = emptyMap()
    private var routeStopIds: Set<String> = emptySet()
    private var trips: List<eu.org.blake7.organicbuses.core.Trip> = emptyList()
    private var routeName: String = ""
    private var routeLines: List<eu.org.blake7.organicbuses.core.Shape> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as OrganicBusesApp
        organicMaps = app.organicMaps
        if (organicMaps == null) {
            Toast.makeText(this, app.omError.value ?: "Organic Maps engine unavailable on this device", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        lifecycleScope.launch {
            app.omReady.collect { ready ->
                if (ready && mapController == null && !isFinishing && !isDestroyed) onCoreInitialized()
            }
            app.omError.collect { err ->
                if (err != null && !isFinishing) {
                    Toast.makeText(this@OmMapActivity, err, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
        try {
            app.initializeOm()
        } catch (e: IOException) {
            Toast.makeText(this, "Map init failed: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun onCoreInitialized() {
        if (isFinishing || isDestroyed) return
        val om = organicMaps ?: return
        if (OMMap.isEngineCreated()) MapStyle.set(MapStyle.Clear) else MapStyle.mark(MapStyle.Clear)

        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val map = MapView(this).apply { id = View.generateViewId() }
        root.addView(
            map,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
        )
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply { text = "+"; setOnClickListener { OMMap.zoomIn() } })
        row.addView(Button(this).apply { text = "-"; setOnClickListener { OMMap.zoomOut() } })
        val download = Button(this).apply { text = "Download map" }
        row.addView(download)
        root.addView(row)
        statusText = TextView(this).apply { text = "Organic Maps engine (local SDK build)" }
        root.addView(statusText)
        departuresPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        root.addView(departuresPanel)
        setContentView(root)

        val controller = MapController(map, om.locationHelper, this, { onUnsupportedGraphics() }, false)
        lifecycle.addObserver(controller)
        mapController = controller
        Framework.nativePlacePageActivationListener(this)

        download.setOnClickListener {
            statusText.text = "Opening the map downloader..."
            runCatching {
                startActivity(Intent(this, Class.forName("app.organicmaps.sdk.DownloadResourcesLegacyActivity")))
            }.onFailure { Toast.makeText(this, "Downloader unavailable: ${it.message}", Toast.LENGTH_LONG).show() }
        }

        lifecycleScope.launch {
            stopsById = withContext(Dispatchers.IO) { runCatching { api.stops() }.getOrDefault(emptyList()) }
                .associateBy { it.id }
            val routes = withContext(Dispatchers.IO) { runCatching { api.routes() }.getOrDefault(emptyList()) }
            val route = routes.firstOrNull { it.id == routeId }
            routeName = route?.let { "${it.shortName} ${it.longName}" } ?: routeId
            routeStopIds = route?.stopIds()?.toSet() ?: emptySet()
            trips = withContext(Dispatchers.IO) { runCatching { api.trips() }.getOrDefault(emptyList()) }
                .filter { it.routeId == routeId }
            routeLines = route?.directions.orEmpty().flatMap { it.shapes }.distinct()
                .mapNotNull { id -> withContext(Dispatchers.IO) { runCatching { api.shape(id) }.getOrNull() } }
            title = "Organic Buses - $routeName"
            refresh()
            while (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !isDestroyed) {
                delay(15_000)
                refresh()
            }
        }
    }

    /** One URL request redraws every stop (blue) and live vehicle (red), auto-fitting the viewport. */
    private fun refresh() {
        lifecycleScope.launch {
            val vehicles = withContext(Dispatchers.IO) { runCatching { api.vehicles(routeId) }.getOrDefault(emptyList()) }
            withContext(Dispatchers.Main) {
                val url = buildString {
                    append("om://map?v=1&appname=organicbuses")
                    routeStopIds.mapNotNull(stopsById::get).forEach { s ->
                        append("&ll=${s.lat},${s.lon}")
                        append("&n=${enc(s.name)}")
                        append("&id=${enc("stop_${s.code}")}")
                        append("&s=placemark-blue")
                    }
                    vehicles.forEach { v ->
                        append("&ll=${v.location.lat},${v.location.lon}")
                        append("&n=${enc("Bus to ${v.headsign}")}")
                        append("&id=${enc("veh_${v.id}")}")
                        append("&s=placemark-red")
                    }
                }
                val type = Framework.nativeParseAndSetApiUrl(url)
                if (type == 1 /* RequestType.Map */) {
                    OMMap.executeMapApiRequest()
                    withContext(Dispatchers.IO) { importRouteTracks() }
                    statusText.text = "Live: ${vehicles.size} buses on $routeName"
                } else {
                    statusText.text = "Map request rejected ($type)"
                }
            }
        }
    }

    private fun enc(v: String) = Uri.encode(v).replace("+", "%20")

    // Tapping an API mark activates the place page; resolve its api id into a departures board.
    override fun onPlacePageActivated(data: PlacePageData) {
        val mo = data as? MapObject ?: return
        val apiId = mo.apiId ?: return
        val stop = when {
            apiId.startsWith("stop_") -> stopsById.values.firstOrNull { "stop_${it.code}" == apiId }
            else -> null
        } ?: return
        showDepartures(stop)
    }

    override fun onPlacePageDeactivated() {
        departuresPanel?.visibility = View.GONE
    }

    private fun showDepartures(stop: Stop) {
        val panel = departuresPanel ?: return
        panel.removeAllViews()
        panel.orientation = LinearLayout.VERTICAL
        panel.addView(TextView(this).apply {
            text = "${stop.name} (${stop.code}) - next departures"
            setPadding(12, 12, 12, 4)
        })
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
        departuresFor(trips, routeId, stop.id, now).forEach { d: Departure ->
            val mins = (d.secondsFromNow - now) / 60
            val whenTxt = if (mins <= 0) "now" else "$mins min"
            panel.addView(TextView(this).apply {
                text = "  ${d.timeText}  ($whenTxt)  ${d.directionTitle ?: ""}"
                setPadding(12, 2, 12, 2)
            })
        }
        panel.addView(TextView(this).apply {
            text = "  Tap elsewhere on the map to close"
            setPadding(12, 4, 12, 8)
        })
        panel.visibility = View.VISIBLE
    }

    private fun onUnsupportedGraphics() {
        Toast.makeText(this, "This device's GPU is unsupported by the OM engine", Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        Framework.nativeRemovePlacePageActivationListener(this)
        super.onDestroy()
    }

    /** Route lines as KML tracks: written to cache, imported through the SDK's bookmark manager. */
    private fun importRouteTracks() {
        val bm = BookmarkManager.INSTANCE
        File(applicationInfo.dataDir, "files/bookmarks").mkdirs() // engine creates it lazily; import needs it now
        // drop the previous import so lines don't accumulate
        bm.getCategories().filter { it.name.startsWith("OB lines") }.forEach { bm.deleteCategory(it.id) }
        val kml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<kml xmlns=\"http://www.opengis.net/kml/2.2\" xmlns:gx=\"http://www.google.com/kml/ext/2.2\">\n<Document>\n")
            append("<name>OB lines $routeId</name>\n")
            routeLines.forEachIndexed { i, shape ->
                if (shape.points.size < 2) return@forEachIndexed
                append("<Placemark><name>$routeId-${i + 1}</name>")
                append("<Style><LineStyle><color>FF8C1A00</color><width>5</width></LineStyle></Style>")
                append("<gx:Track>")
                shape.points.forEachIndexed { j, pt ->
                    append("<when>2026-11-09T${(j % 24).toString().padStart(2, '0')}:00:00Z</when>")
                    append("<gx:coord>" + java.lang.String.format(java.util.Locale.US, "%.6f %.6f", pt.lon, pt.lat) + "</gx:coord>")
                }
                append("</gx:Track></Placemark>\n")
            }
            append("</Document>\n</kml>\n")
        }
        val f = File(cacheDir, "ob-lines-$routeId.kml")
        f.writeText(kml)
        android.util.Log.d("OBkml", "import result pending; file bytes=${f.length()}; first 300: ${kml.take(300)}")
        val ok = bm.importBookmarksFile(contentResolver, android.net.Uri.fromFile(f), cacheDir)
        android.util.Log.d("OBkml", "importBookmarksFile returned $ok")
        if (ok) bm.getCategories().filter { it.name.startsWith("OB lines") }.forEach { bm.showBookmarkCategoryOnMap(it.id) }
    }

    companion object {
        const val EXTRA_ROUTE = "routeId"
    }
}
