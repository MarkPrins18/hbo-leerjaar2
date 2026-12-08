package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import nl.carsharing.app.data.ThemeMode

/** Makes the status bar icons readable on the app theme when it differs from the device theme. */
@Composable
expect fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean)
