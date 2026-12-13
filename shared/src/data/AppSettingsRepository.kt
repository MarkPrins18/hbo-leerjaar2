package nl.carsharing.app.data

import com.russhwolf.settings.Settings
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

private const val KEY_THEME_MODE = "THEME_MODE"
private const val KEY_LANGUAGE = "LANGUAGE"

class AppSettingsRepository {
    private val settings: Settings = Settings()

    val themeMode: StateFlow<ThemeMode>
        field = MutableStateFlow(
            ThemeMode.entries.find { it.name == settings.getStringOrNull(KEY_THEME_MODE) } ?: ThemeMode.System
        )

    // null = the language of the device
    val language: StateFlow<AppLanguage?>
        field = MutableStateFlow(AppLanguage.entries.find { it.name == settings.getStringOrNull(KEY_LANGUAGE) })

    fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
        settings.putString(KEY_THEME_MODE, mode.name)
    }

    fun setLanguage(language: AppLanguage) {
        this.language.value = language
        settings.putString(KEY_LANGUAGE, language.name)
    }
}
