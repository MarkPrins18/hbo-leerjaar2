package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import nl.carsharing.app.data.ThemeMode
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle

// Unspecified for System: a fixed style would also make isSystemInDarkTheme() return it
@Composable
actual fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean) {
    LaunchedEffect(themeMode) {
        UIApplication.sharedApplication.keyWindow?.overrideUserInterfaceStyle = when (themeMode) {
            ThemeMode.System -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            ThemeMode.Light -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            ThemeMode.Dark -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }
    }
}
