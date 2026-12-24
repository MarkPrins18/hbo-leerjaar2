package nl.carsharing.app.ui.models

import contracts.models.ProblemReportType
import contracts.requests.ProblemReportRequest
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.viewmodels.ProblemReportForm
import org.jetbrains.compose.resources.StringResource

data class AccountSummary(
    val email: String,
    val bonusPoints: Int,
    val completedRides: Int,
    val carCount: Int
)

enum class ProblemType(val label: StringResource, val reportType: ProblemReportType) {
    Bug(Res.string.report_type_bug, ProblemReportType.BUG),
    Crash(Res.string.report_type_crash, ProblemReportType.CRASH),
    Suggestion(Res.string.report_type_suggestion, ProblemReportType.SUGGESTION),
    Other(Res.string.report_type_other, ProblemReportType.OTHER)
}

fun ProblemReportForm.toProblemReportRequest() = ProblemReportRequest(
    type = type.reportType,
    summary = summary.trim(),
    steps = steps.trim().ifEmpty { null }
)
