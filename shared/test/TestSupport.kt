import contracts.models.Car
import contracts.models.FuelType
import contracts.models.ICECar
import contracts.models.RentalTerms
import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
import contracts.models.RideStatus
import contracts.models.VehicleType
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.kotlinx.json.DefaultJson
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlin.time.Instant

// ==================== Test data ====================

val Start: Instant = Instant.parse("2027-01-10T10:00:00Z")
val End: Instant = Instant.parse("2027-01-11T10:00:00Z")

fun testCar(id: Int = 1, brand: String = "Toyota", model: String = "Yaris", licensePlate: String = "AB-123-C"): Car = ICECar(
    id = id, userId = 2, licensePlate = licensePlate, brand = brand, model = model, productionYear = 2021,
    trim = null, color = "Wit", seats = 5, doors = 5, vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1100, consumptionCombined = null, co2EmissionCombined = null, roadTaxPerQuarter = null,
    fuelType = FuelType.PETROL, tankCapacityL = 36.0, automaticTransmission = true
)

fun testTerms(carId: Int = 1, pricePerDay: Double = 45.0) =
    RentalTerms(id = 1, carId = carId, pricePerDay = pricePerDay, pickupLocation = "Breda")

fun testReservation(
    id: Int = 1,
    carId: Int = 1,
    status: ReservationStatus = ReservationStatus.CONFIRMED,
    start: Instant = Start,
    end: Instant = End,
    totalPrice: Double = 45.0
) = Reservation(id, carId, userId = 1, startTime = start, endTime = end, status = status, totalPrice = totalPrice)

fun testRide(
    id: Int = 1,
    reservationId: Int = 1,
    start: Instant = Start,
    end: Instant? = null,
    status: RideStatus = RideStatus.IN_PROGRESS,
    distanceM: Double? = null,
    bonusPoints: Int? = null
) = Ride(id, reservationId, start, end, status, distanceM, avgAcceleration = 1.2, avgDeceleration = 1.6, bonusPoints = bonusPoints)

// ==================== Fakes ====================

class Reply(val status: HttpStatusCode, val body: String = "")

/**
 * A fake API behind a MockEngine. Unknown routes answer 404; a route set with [fail] throws an [IOException].
 * [gate] holds every answer and [hold] one route until it is completed.
 * The engine runs on other threads than the test, so all state is an immutable snapshot behind a volatile
 * field; the engine's writes are serialized by [lock].
 */
class FakeServer {
    private val lock = Mutex()

    @Volatile
    private var routes = emptyMap<String, Reply>()

    @Volatile
    private var failing = emptySet<String>()

    @Volatile
    private var holds = emptyMap<String, CompletableDeferred<Unit>>()

    @Volatile
    private var recorded = emptyList<String>()

    @Volatile
    private var answered = emptyList<String>()

    @Volatile
    private var recordedBodies = emptyMap<String, String>()

    @Volatile
    var gate: CompletableDeferred<Unit>? = null

    /** Every request that reached the server. */
    val calls: List<String> get() = recorded

    /** Only the requests that were answered; a request cancelled while it was held is not in here. */
    val answers: List<String> get() = answered

    fun bodyOf(route: String): String? = recordedBodies[route]

    fun on(route: String, status: HttpStatusCode = HttpStatusCode.OK, body: String = "") {
        routes = routes + (route to Reply(status, body))
        failing = failing - route
    }

    inline fun <reified T> onJson(route: String, value: T, status: HttpStatusCode = HttpStatusCode.OK) =
        on(route, status, DefaultJson.encodeToString(value))

    /** The route fails like a lost connection. */
    fun fail(route: String) {
        failing = failing + route
    }

    fun hold(route: String): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { holds = holds + (route to it) }

    val client = HttpClient(MockEngine { request ->
        val route = "${request.method.value} ${request.url.encodedPath}"
        lock.withLock {
            recorded = recorded + route
            (request.body as? OutgoingContent.ByteArrayContent)?.let { recordedBodies = recordedBodies + (route to it.bytes().decodeToString()) }
        }
        gate?.await()
        holds[route]?.await()
        lock.withLock { answered = answered + route }
        if (route in failing) throw IOException("Geen verbinding")
        val reply = routes[route] ?: Reply(HttpStatusCode.NotFound)
        respond(reply.body, reply.status, headersOf(HttpHeaders.ContentType, "application/json"))
    }) {
        expectSuccess = true
        install(ContentNegotiation) { json(DefaultJson) }
        defaultRequest { url("http://localhost/") }
    }
}

/** The exception the real client (`expectSuccess = true`) throws for an answer with [status]. */
suspend fun statusException(status: Int): Exception {
    val server = FakeServer()
    server.on("GET /status", HttpStatusCode.fromValue(status))
    return try {
        server.client.get("status")
        error("expected a ResponseException")
    } catch (e: ResponseException) {
        e
    }
}
