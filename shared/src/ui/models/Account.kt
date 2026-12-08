package nl.carsharing.app.ui.models

import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

data class AccountSummary(
    val email: String,
    val bonusPoints: Int,
    val completedRides: Int,
    val carCount: Int
)

enum class AppLanguage(val label: StringResource) {
    Dutch(Res.string.language_dutch),
    English(Res.string.language_english)
}

enum class ProblemType(val label: StringResource) {
    Bug(Res.string.report_type_bug),
    Crash(Res.string.report_type_crash),
    Suggestion(Res.string.report_type_suggestion),
    Other(Res.string.report_type_other)
}
