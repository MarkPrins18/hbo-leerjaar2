package nl.carsharing.app.ui.util

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import nl.carsharing.app.data.ThemeMode

@Composable
actual fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean) {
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
