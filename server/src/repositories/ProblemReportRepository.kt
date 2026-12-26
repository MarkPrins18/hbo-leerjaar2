package repositories

import contracts.models.ProblemReport
import contracts.models.ProblemReportType

interface ProblemReportRepository {
    suspend fun createProblemReport(userId: Int, type: ProblemReportType, summary: String, steps: String?): ProblemReport
}
