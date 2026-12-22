package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalUriHandler

/**
 * Opens [url] once in the maps app or browser of the platform, then calls [onOpened] (or [onFailed]) so the
 * ViewModel clears it (`uistate.md`, one-off result). LocalUriHandler is common Compose: no PlatformSettings needed.
 */
@Composable
fun OpenUrlEffect(url: String?, onOpened: () -> Unit, onFailed: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(url) {
        if (url == null) return@LaunchedEffect
        try {
            uriHandler.openUri(url)
            onOpened()
        } catch (e: IllegalArgumentException) {
            // Android: no app on the device can open the link
            onFailed()
        }
    }
}
