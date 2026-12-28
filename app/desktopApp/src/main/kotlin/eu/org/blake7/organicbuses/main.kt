package eu.org.blake7.organicbuses

import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.singleWindowApplication
import org.maplibre.compose.desktop.ProvideMapPresentationHost
import org.maplibre.compose.desktop.rememberAwtComposeMapPresentationHost

fun main() {
    val windowState = WindowState()
    singleWindowApplication(state = windowState) {
        val host = rememberAwtComposeMapPresentationHost(window)
        ProvideMapPresentationHost(host = host) {
            App()
        }
    }
}
