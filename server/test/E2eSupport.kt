import config.PhotoStorage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.testing.testApplication
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import contracts.requests.LoginRequest
import contracts.responses.LoginResponse
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import tables.RideTable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.uuid.Uuid

const val SEED_PASSWORD = "Welkom123!"
const val TEST_JWT_SECRET = "test-secret-only-for-e2e-tests-0123456789"

/**
 * Own database file, photo directory and JWT secret in a temp dir, so tests never touch local data or need JWT_SECRET.
 * Not in-memory: an in-memory H2 database stays open after its first session, which breaks its check constraints.
 */
fun e2eTest(block: suspend (HttpClient) -> Unit) {
    val directory = Path(SystemTemporaryDirectory, "e2e-${Uuid.random()}")
    val photoDirectory = Path(directory, "photos")

    try {
        testApplication {
            environment {
                config = ApplicationConfig("application.yaml").mergeWith(
                    MapApplicationConfig(
                        "database.url" to "jdbc:h2:file:$directory/carshare;MODE=MySQL;DATABASE_TO_LOWER=TRUE;TRACE_LEVEL_FILE=0",
                        "photos.directory" to photoDirectory.toString(),
                        "jwt.secret" to TEST_JWT_SECRET
                    )
                )
            }
            block(createClient { install(ContentNegotiation) { json() } })
        }
    } finally {
        PhotoStorage(photoDirectory).clear()
        SystemFileSystem.delete(photoDirectory, mustExist = false)
        PhotoStorage(directory).clear()
        SystemFileSystem.delete(directory, mustExist = false)
    }
}

suspend fun HttpClient.login(userId: Int): String =
    post("/users/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest("eigenaar$userId@carshare.nl", SEED_PASSWORD))
    }.body<LoginResponse>().token

/** A ride started through the API starts now; finishing it with a real distance needs time to have passed. */
suspend fun startedAnHourAgo(rideId: Int) = suspendTransaction {
    RideTable.update({ RideTable.id eq rideId }) { it[RideTable.startTime] = Clock.System.now() - 1.hours }
}
