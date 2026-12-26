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
    fun `melding met omschrijving en zonder stappen wordt geaccepteerd`() {
        reportRequest(steps = null).validate()
    }

    @Test
    fun `lege omschrijving geeft ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(summary = "   ").validate() }
    }

    @Test
    fun `omschrijving van precies 200 tekens is toegestaan`() {
        reportRequest(summary = "a".repeat(200)).validate()
    }

    @Test
    fun `omschrijving van 201 tekens geeft ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(summary = "a".repeat(201)).validate() }
    }

    @Test
    fun `stappen van precies 2000 tekens zijn toegestaan`() {
        reportRequest(steps = "a".repeat(2000)).validate()
    }

    @Test
    fun `stappen van 2001 tekens geven ValidationException`() {
        assertFailsWith<ValidationException> { reportRequest(steps = "a".repeat(2001)).validate() }
    }
}

// ==================== 2. Service: ProblemReportService ====================

class ProblemReportServiceTest {
    private val repository = FakeProblemReportRepository()
    private val service = ProblemReportService(repository)

    // ---------- createProblemReport ----------

    @Test
    fun `melding wordt opgeslagen bij de gebruiker met ingekorte tekst`() = runBlocking {
        val report = service.createProblemReport(USER_ID, reportRequest(summary = "  Kaart laadt niet ", steps = " Zoeken openen "))

        assertEquals("Kaart laadt niet", report.summary)
        assertEquals("Zoeken openen", report.steps)
        assertEquals(listOf(USER_ID to report), repository.reports)
    }

    @Test
    fun `lege stappen worden niet opgeslagen`() = runBlocking {
        val report = service.createProblemReport(USER_ID, reportRequest(steps = "  "))

        assertNull(report.steps)
    }

    @Test
    fun `ongeldige melding wordt niet opgeslagen`() = runBlocking {
        assertFailsWith<ValidationException> { service.createProblemReport(USER_ID, reportRequest(summary = "")) }

        assertEquals(emptyList(), repository.reports)
    }
}

// ==================== 3. E2E: problem report routes ====================

class ProblemReportRoutesTest {

    // ---------- POST /problem-reports ----------

    @Test
    fun `melding versturen geeft 201 en slaat hem op bij de ingelogde gebruiker`() = e2eTest { client ->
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
    fun `melding zonder omschrijving geeft 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.post("/problem-reports") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(reportRequest(summary = ""))
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `melding met onbekend soort geeft 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.post("/problem-reports") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"type":"ONBEKEND","summary":"Kaart laadt niet"}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `melding versturen zonder token geeft 401`() = e2eTest { client ->
        val response = client.post("/problem-reports") {
            contentType(ContentType.Application.Json)
            setBody(reportRequest())
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }
}
