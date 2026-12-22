package tables

import contracts.models.ProblemReportType
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.datetime.timestamp

val problemReportTables = listOf(ProblemReportTable)

object ProblemReportTable : Table("problem_report") {
    val id = integer("id").autoIncrement()
    val userId = integer("user_id") references UserTable.id
    val type = enumerationByName("type", 20, ProblemReportType::class)
    val summary = varchar("summary", 200)
    val steps = varchar("steps", 2000).nullable()
    val createdAt = timestamp("created_at")

    override val primaryKey = PrimaryKey(id)
}
