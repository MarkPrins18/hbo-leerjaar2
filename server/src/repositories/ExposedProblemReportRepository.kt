package repositories

import contracts.models.ProblemReport
import contracts.models.ProblemReportType
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import tables.ProblemReportTable
import kotlin.time.Clock

class ExposedProblemReportRepository : ProblemReportRepository {

    override suspend fun createProblemReport(
        userId: Int, type: ProblemReportType, summary: String, steps: String?
    ): ProblemReport = suspendTransaction {
        val createdAt = Clock.System.now()
        val inserted = ProblemReportTable.insert {
            it[ProblemReportTable.userId] = userId
            it[ProblemReportTable.type] = type
            it[ProblemReportTable.summary] = summary
            it[ProblemReportTable.steps] = steps
            it[ProblemReportTable.createdAt] = createdAt
        }
        ProblemReport(inserted[ProblemReportTable.id], type, summary, steps, createdAt)
    }
}
