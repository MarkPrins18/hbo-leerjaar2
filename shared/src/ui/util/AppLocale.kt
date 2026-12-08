package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue

// Compose Multiplatform docs "Manage local resource environment" (compose-resource-environment), without their
// key(locale) { content() }: that rebuilds the whole tree and resets the tabs and back stacks
expect object LocalAppLocale {
    /** [languageCode] null = the language of the device. */
    @Composable
    infix fun provides(languageCode: String?): ProvidedValue<*>
}

@Composable
fun AppEnvironment(languageCode: String?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppLocale provides languageCode, content = content)
}
