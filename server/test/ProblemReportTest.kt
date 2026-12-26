import contracts.models.ProblemReport
import contracts.models.ProblemReportType
import contracts.requests.ProblemReportRequest
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import repositories.ProblemReportRepository
import services.ProblemReportService
import services.ValidationException
import services.validate
import tables.ProblemReportTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant

// ==================== Test data ====================

private const val USER_ID = 2

private fun reportRequest(summary: String = "Kaart laadt niet", steps: String? = "Zoeken openen") =
    ProblemReportRequest(ProblemReportType.BUG, summary, steps)

// ==================== Fakes ====================

private class FakeProblemReportRepository : ProblemReportRepository {
    val reports = mutableListOf<Pair<Int, ProblemReport>>()

    override suspend fun createProblemReport(userId: Int, type: ProblemReportType, summary: String, steps: String?): ProblemReport =
        ProblemReport(reports.size + 1, type, summary, steps, Instant.fromEpochSeconds(0)).also { reports += userId to it }
}

// ==================== 1. Validation: ProblemReportRequest ====================

class ProblemReportValidationTest {

    @Test
    fun `report with description and without steps is accepted`() {
        reportRequest(steps = null).validate()
    }

    @Test
    fun `empty description throws ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(summary = "   ").validate() }
    }

    @Test
    fun `description of exactly 200 characters is allowed`() {
        reportRequest(summary = "a".repeat(200)).validate()
    }

    @Test
    fun `description of 201 characters throws ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(summary = "a".repeat(201)).validate() }
    }

    @Test
    fun `steps of exactly 2000 characters are allowed`() {
        reportRequest(steps = "a".repeat(2000)).validate()
    }

    @Test
    fun `steps of 2001 characters throw ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(steps = "a".repeat(2001)).validate() }
    }
}

// ==================== 2. Service: ProblemReportService ====================

class ProblemReportServiceTest {
    private val repository = FakeProblemReportRepository()
    private val service = ProblemReportService(repository)

    // ---------- createProblemReport ----------

    @Test
    fun `report is saved for the user with shortened text`() = runBlocking {
        val report = service.createProblemReport(USER_ID, reportRequest(summary = "  Kaart laadt niet ", steps = " Zoeken openen "))

        assertEquals("Kaart laadt niet", report.summary)
        assertEquals("Zoeken openen", report.steps)
        assertEquals(listOf(USER_ID to report), repository.reports)
    }

    @Test
    fun `empty steps are not saved`() = runBlocking {
        val report = service.createProblemReport(USER_ID, reportRequest(steps = "  "))

        assertNull(report.steps)
    }

    @Test
    fun `invalid report is not saved`() = runBlocking {
        assertFailsWith<ValidationException> { service.createProblemReport(USER_ID, reportRequest(summary = "")) }

        assertEquals(emptyList(), repository.reports)
    }
}

// ==================== 3. E2E: problem report routes ====================

class ProblemReportRoutesTest {

    // ---------- POST /problem-reports ----------

    @Test
    fun `sending report returns 201 and saves it for the logged-in user`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.post("/problem-reports") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(reportRequest())
        }

        assertEquals(HttpStatusCode.Created, response.status)
        val report = response.body<ProblemReport>()
        assertEquals(ProblemReportType.BUG to "Kaart laadt niet", report.type to report.summary)
        val storedUserId = suspendTransaction {
            ProblemReportTable.selectAll().where { ProblemReportTable.id eq report.id }.single()[ProblemReportTable.userId]
        }
        assertEquals(USER_ID, storedUserId)
    }

    @Test
    fun `report without description returns 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.post("/problem-reports") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(reportRequest(summary = ""))
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `report with unknown type returns 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.post("/problem-reports") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"type":"ONBEKEND","summary":"Kaart laadt niet"}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `sending report without token returns 401`() = e2eTest { client ->
        val response = client.post("/problem-reports") {
            contentType(ContentType.Application.Json)
            setBody(reportRequest())
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }
}
