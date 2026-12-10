package nl.carsharing.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class ThemeMode(val label: StringResource) {
    System(Res.string.theme_system),
    Light(Res.string.theme_light),
    Dark(Res.string.theme_dark)
}

enum class AppLanguage(val code: String, val label: StringResource) {
    Dutch("nl", Res.string.language_dutch),
    English("en", Res.string.language_english);

    companion object {
        // values/ (Dutch) is the default, so only an English device language shows English
        fun fromLanguageTag(tag: String): AppLanguage = if (tag.startsWith(English.code)) English else Dutch
    }
}

class AppSettingsRepository {
    // TODO: load the saved choice from local storage
    val themeMode: StateFlow<ThemeMode>
        field = MutableStateFlow(ThemeMode.System)

    // null = the language of the device
    // TODO: load the saved choice from local storage
    val language: StateFlow<AppLanguage?>
        field = MutableStateFlow(null)

    fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
        // TODO: persist the choice in local storage
    }

    fun setLanguage(language: AppLanguage) {
        this.language.value = language
        // TODO: persist the choice in local storage
    }
}
