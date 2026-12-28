package eu.org.blake7.organicbuses

import android.app.Application
import app.organicmaps.sdk.OrganicMaps
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Owns the Organic Maps SDK instance and readiness so activities can come and go.
 * The engine may be unavailable (wrong ABI, unsupported device, failed storage setup):
 * failures are reported through [omError] instead of crashing the app.
 */
class OrganicBusesApp : Application() {
    private val _omReady = MutableStateFlow(false)
    val omReady: StateFlow<Boolean> = _omReady

    private val _omError = MutableStateFlow<String?>(null)
    val omError: StateFlow<String?> = _omError

    var organicMaps: OrganicMaps? = null
        private set

    override fun onCreate() {
        super.onCreate()
        initAndroidWidget(this)
        try {
            organicMaps = OrganicMaps(
                this,
                "organicbuses",
                BuildConfig.APPLICATION_ID,
                BuildConfig.VERSION_CODE,
                BuildConfig.VERSION_NAME,
            )
        } catch (t: Throwable) {
            _omError.value = "Organic Maps engine unavailable: ${t.message}"
            organicMaps = null
        }
    }

    /** Call from an activity on the main thread; throws IOException when storage setup fails. */
    @Throws(IOException::class)
    fun initializeOm() {
        val om = organicMaps ?: throw IOException("engine unavailable")
        om.init { _omReady.value = true }
    }
}
