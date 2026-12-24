package contracts.requests

import contracts.models.ProblemReportType
import kotlinx.serialization.Serializable

@Serializable
data class ProblemReportRequest(
    val type: ProblemReportType,
    val summary: String,
    val steps: String? = null
)
