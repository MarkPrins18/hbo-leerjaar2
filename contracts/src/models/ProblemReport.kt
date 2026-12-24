package contracts.models

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class ProblemReport(
    val id: Int,
    val type: ProblemReportType,
    val summary: String,
    val steps: String?,
    val createdAt: Instant
)

@Serializable
enum class ProblemReportType {
    BUG, CRASH, SUGGESTION, OTHER
}
