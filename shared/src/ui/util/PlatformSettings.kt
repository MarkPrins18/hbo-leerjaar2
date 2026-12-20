package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import nl.carsharing.app.data.ThemeMode

/** What `shared` cannot do in common code; implemented in androidApp and iosApp and passed to App(). */
interface PlatformSettings {
    /** Shows [content] in [languageCode] (null = the language of the device). */
    @Composable
    fun ProvideLanguage(languageCode: String?, content: @Composable () -> Unit)

    /** Makes the status bar icons readable on the app theme when it differs from the device theme. */
    @Composable
    fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean)

    /**
     * Returns a launcher that opens the camera app; [onPhoto] gets the photo as a JPEG under 5 MB (the server limit).
     * Call the launcher only from a user action such as onClick: it asks for the camera permission first when needed
     * and calls [onPermissionDenied] when the user refuses (or the system no longer asks).
     */
    @Composable
    fun rememberTakePhoto(onPhoto: (ByteArray) -> Unit, onPermissionDenied: () -> Unit): () -> Unit
}
