package nl.carsharing.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import nl.carsharing.app.data.ThemeMode
import nl.carsharing.app.ui.util.PlatformSettings
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle

object IosPlatformSettings : PlatformSettings {
    private const val LANG_KEY = "AppleLanguages"
    private val default = NSLocale.preferredLanguages.first() as String
    // Static: a new value recomposes everything below it, so stringResource resolves again
    private val LocalAppLocale = staticCompositionLocalOf { default }

    // Compose Multiplatform docs "Manage local resource environment" (compose-resource-environment), without their
    // key(locale) { content() }: that rebuilds the whole tree and resets the tabs and back stacks
    @Composable
    override fun ProvideLanguage(languageCode: String?, content: @Composable () -> Unit) {
        // Removed for null, so after a restart the language of the device applies again
        if (languageCode == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LANG_KEY)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(listOf(languageCode), LANG_KEY)
        }
        CompositionLocalProvider(LocalAppLocale provides (languageCode ?: default), content = content)
    }

    // Unspecified for System: a fixed style would also make isSystemInDarkTheme() return it
    @Composable
    override fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean) {
        LaunchedEffect(themeMode) {
            UIApplication.sharedApplication.keyWindow?.overrideUserInterfaceStyle = when (themeMode) {
                ThemeMode.System -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
                ThemeMode.Light -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
                ThemeMode.Dark -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
            }
        }
    }

    // TODO iOS: UIImagePickerController (sourceType camera) + jpegData(compressionQuality:), NSCameraUsageDescription;
    //  AVCaptureDevice.authorizationStatus/requestAccess for the permission, onPermissionDenied when refused
    @Composable
    override fun rememberTakePhoto(onPhoto: (ByteArray) -> Unit, onPermissionDenied: () -> Unit): () -> Unit = { }
}
