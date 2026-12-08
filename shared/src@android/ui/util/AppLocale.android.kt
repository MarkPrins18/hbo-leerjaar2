package nl.carsharing.app.ui.util

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

actual object LocalAppLocale {
    @Composable
    actual infix fun provides(languageCode: String?): ProvidedValue<*> {
        val locales = if (languageCode == null) Resources.getSystem().configuration.locales else LocaleList.forLanguageTags(languageCode)
        LocaleList.setDefault(locales)
        // A new Configuration, so everything that reads it recomposes and stringResource resolves again without a rebuild
        val configuration = Configuration(LocalConfiguration.current).apply { setLocales(locales) }
        val resources = LocalContext.current.resources
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
        return LocalConfiguration provides configuration
    }
}
