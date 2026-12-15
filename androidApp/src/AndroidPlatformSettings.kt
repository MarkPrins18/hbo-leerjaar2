package nl.carsharing.app

import android.app.Activity
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import nl.carsharing.app.data.ThemeMode
import nl.carsharing.app.ui.util.PlatformSettings

object AndroidPlatformSettings : PlatformSettings {
    // Compose Multiplatform docs "Manage local resource environment" (compose-resource-environment), without their
    // key(locale) { content() }: that rebuilds the whole tree and resets the tabs and back stacks
    @Composable
    override fun ProvideLanguage(languageCode: String?, content: @Composable () -> Unit) {
        val locales = if (languageCode == null) Resources.getSystem().configuration.locales else LocaleList.forLanguageTags(languageCode)
        LocaleList.setDefault(locales)
        // A new Configuration, so everything that reads it recomposes and stringResource resolves again without a rebuild
        val configuration = Configuration(LocalConfiguration.current).apply { setLocales(locales) }
        val resources = LocalContext.current.resources
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
        CompositionLocalProvider(LocalConfiguration provides configuration, content = content)
    }

    @Composable
    override fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean) {
        val view = LocalView.current
        LaunchedEffect(view, dark) {
            var context = view.context
            while (context !is Activity && context is ContextWrapper) context = context.baseContext
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
}
