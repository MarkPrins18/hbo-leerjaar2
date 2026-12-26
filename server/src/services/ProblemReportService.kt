package services

import contracts.models.ProblemReport
import contracts.requests.ProblemReportRequest
import repositories.ProblemReportRepository

class ProblemReportService(private val problemReportRepository: ProblemReportRepository) {

    suspend fun createProblemReport(userId: Int, request: ProblemReportRequest): ProblemReport {
        request.validate()
        val steps = request.steps?.trim()?.ifEmpty { null }
        return problemReportRepository.createProblemReport(userId, request.type, request.summary.trim(), steps)
    }
}
