package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object LocalAppLocale {
    private const val LANG_KEY = "AppleLanguages"
    private val default = NSLocale.preferredLanguages.first() as String
    // Static: a new value recomposes everything below it, so stringResource resolves again
    private val LocalAppLocale = staticCompositionLocalOf { default }

    @Composable
    actual infix fun provides(languageCode: String?): ProvidedValue<*> {
        // Removed for null, so after a restart the language of the device applies again
        if (languageCode == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LANG_KEY)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(listOf(languageCode), LANG_KEY)
        }
        return LocalAppLocale provides (languageCode ?: default)
    }
}
