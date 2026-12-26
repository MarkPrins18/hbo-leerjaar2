import contracts.requests.CarChangeDto
import io.ktor.serialization.kotlinx.json.DefaultJson
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import models.*
import contracts.models.*
import mappers.toResponse
import contracts.requests.LocationRequest
import contracts.requests.RideFinishRequest
import contracts.responses.CarMapResponse
import contracts.responses.ErrorResponse
import contracts.responses.LocationResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

// ==================== Test data ====================

private val iceCar = ICECar(
    id = 1,
    userId = 1,
    licensePlate = "KS711F",
    brand = "Volkswagen",
    model = "Golf",
    productionYear = 2018,
    trim = null,
    color = "Grijs",
    seats = 5,
    doors = 5,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1300,
    consumptionCombined = 5.2,
    co2EmissionCombined = 120.0,
    roadTaxPerQuarter = 150.0,
    fuelType = FuelType.PETROL,
    tankCapacityL = 50.0,
    automaticTransmission = false
)

private val bevCar = BEVCar(
    id = 2,
    userId = 2,
    licensePlate = "R003BJ",
    brand = "Tesla",
    model = "Model 3",
    productionYear = 2022,
    trim = "Long Range",
    color = "Wit",
    seats = 5,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1850,
    consumptionCombined = 15.0,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = null,
    batteryCapacityKWh = 75.0
)

private val fcevCar = FCEVCar(
    id = 3,
    userId = 3,
    licensePlate = "XY-123-Z",
    brand = "Toyota",
    model = "Mirai",
    productionYear = 2021,
    trim = null,
    color = "Blauw",
    seats = 5,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1900,
    consumptionCombined = 0.8,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = 0.0,
    tankCapacityKgH2 = 5.6
)

private fun encodeCar(car: Car): JsonObject = DefaultJson.parseToJsonElement(DefaultJson.encodeToString<Car>(car)).jsonObject

private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content

// ==================== 1. Serialization: contract ====================

class ContractSerializationTest {

    @Test
    fun `ICECar has type ICECar in the JSON`() {
        val json = DefaultJson.encodeToString<Car>(iceCar)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals("ICECar", obj.string("type"))
        assertEquals(iceCar, DefaultJson.decodeFromString<Car>(json))
    }

    @Test
    fun `BEVCar and FCEVCar have their own type`() {
        val bevJson = DefaultJson.encodeToString<Car>(bevCar)
        val fcevJson = DefaultJson.encodeToString<Car>(fcevCar)

        assertEquals("BEVCar", encodeCar(bevCar).string("type"))
        assertEquals("FCEVCar", encodeCar(fcevCar).string("type"))
        assertEquals(bevCar, DefaultJson.decodeFromString<Car>(bevJson))
        assertEquals(fcevCar, DefaultJson.decodeFromString<Car>(fcevJson))
    }

    @Test
    fun `Reservation writes Instant as ISO string, status as name and totalPrice as number`() {
        val reservation = Reservation(
            id = 1,
            carId = 1,
            userId = 2,
            startTime = Instant.parse("2026-01-01T10:00:00Z"),
            endTime = Instant.parse("2026-01-02T10:00:00Z"),
            status = ReservationStatus.PENDING,
            totalPrice = 125.5
        )

        val json = DefaultJson.encodeToString(reservation)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals("2026-01-01T10:00:00Z", obj.string("startTime"))
        assertEquals("PENDING", obj.string("status"))
        assertEquals("125.5", obj.string("totalPrice"))
        assertEquals(reservation, DefaultJson.decodeFromString<Reservation>(json))
    }

    @Test
    fun `CarMapResponse contains the car with type, position and price`() {
        val response = CarMapResponse(bevCar, 51.5853, 4.7946, 89.0)

        val json = DefaultJson.encodeToString(response)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals(setOf("car", "latitude", "longitude", "pricePerDay"), obj.keys)
        assertEquals("BEVCar", obj.getValue("car").jsonObject.string("type"))
        assertEquals(response, DefaultJson.decodeFromString<CarMapResponse>(json))
    }

    @Test
    fun `CarMapResponse without position and price has null values`() {
        val response = CarMapResponse(iceCar, null, null, null)

        val json = DefaultJson.encodeToString(response)

        assertEquals(response, DefaultJson.decodeFromString<CarMapResponse>(json))
    }

    @Test
    fun `Ride writes RideStatus as name`() {
        val ride = Ride(
            id = 1,
            reservationId = 1,
            startTime = Instant.parse("2026-01-01T10:00:00Z"),
            endTime = null,
            status = RideStatus.IN_PROGRESS,
            distanceM = null,
            avgAcceleration = null,
            avgDeceleration = null,
            bonusPoints = null
        )

        val obj = DefaultJson.parseToJsonElement(DefaultJson.encodeToString(ride)).jsonObject

        assertEquals("IN_PROGRESS", obj.string("status"))
    }

    @Test
    fun `Ride contains all fields including bonusPoints`() {
        val ride = Ride(
            id = 1,
            reservationId = 2,
            startTime = Instant.parse("2026-01-01T10:00:00Z"),
            endTime = Instant.parse("2026-01-01T11:00:00Z"),
            status = RideStatus.COMPLETED,
            distanceM = 12500.0,
            avgAcceleration = 1.0,
            avgDeceleration = 1.5,
            bonusPoints = 12
        )

        val json = DefaultJson.encodeToString(ride)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals(
            setOf(
                "id", "reservationId", "startTime", "endTime", "status",
                "distanceM", "avgAcceleration", "avgDeceleration", "bonusPoints"
            ),
            obj.keys
        )
        assertEquals("12", obj.string("bonusPoints"))
        assertEquals(ride, DefaultJson.decodeFromString<Ride>(json))
    }

    @Test
    fun `RideFinishRequest reads distance, accelerations and parking location`() {
        val json = """{"distanceM":12500.0,"avgAcceleration":1.0,"avgDeceleration":1.5,"latitude":51.5853,"longitude":4.7946}"""

        val request = DefaultJson.decodeFromString<RideFinishRequest>(json)

        assertEquals(RideFinishRequest(12500.0, 1.0, 1.5, 51.5853, 4.7946), request)
        assertEquals(
            setOf("distanceM", "avgAcceleration", "avgDeceleration", "latitude", "longitude"),
            DefaultJson.parseToJsonElement(DefaultJson.encodeToString(request)).jsonObject.keys
        )
    }

    @Test
    fun `LocationRequest contains only latitude and longitude`() {
        val request = LocationRequest(51.5853, 4.7946)

        val json = DefaultJson.encodeToString(request)

        assertEquals(setOf("latitude", "longitude"), DefaultJson.parseToJsonElement(json).jsonObject.keys)
        assertEquals(request, DefaultJson.decodeFromString<LocationRequest>("""{"latitude":51.5853,"longitude":4.7946}"""))
    }

    @Test
    fun `LocationResponse writes timestamp as ISO string`() {
        val response = LocationResponse(1, 51.5853, 4.7946, Instant.parse("2026-01-01T10:00:00Z"))

        val json = DefaultJson.encodeToString(response)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals(setOf("carId", "latitude", "longitude", "timestamp"), obj.keys)
        assertEquals("2026-01-01T10:00:00Z", obj.string("timestamp"))
        assertEquals(response, DefaultJson.decodeFromString<LocationResponse>(json))
    }

    @Test
    fun `RentalTerms writes LocalTime as hour and minutes`() {
        val terms = RentalTerms(
            id = 1,
            carId = 1,
            pricePerDay = 50.0,
            pickupLocation = "Breda",
            pickupTimeStart = LocalTime(9, 0)
        )

        val obj = DefaultJson.parseToJsonElement(DefaultJson.encodeToString(terms)).jsonObject

        assertEquals("09:00", obj.string("pickupTimeStart"))
    }

    @Test
    fun `UserResponse contains only id, email and bonusPoints`() {
        val response = User(1, "a@b.nl", "hash", bonusPoints = 48).toResponse()

        val obj = DefaultJson.parseToJsonElement(DefaultJson.encodeToString(response)).jsonObject

        assertEquals(setOf("id", "email", "bonusPoints"), obj.keys)
    }

    @Test
    fun `ErrorResponse contains status and message`() {
        val error = ErrorResponse(404, "Auto 1 niet gevonden")

        val json = DefaultJson.encodeToString(error)

        val obj = DefaultJson.parseToJsonElement(json).jsonObject
        assertEquals(setOf("status", "message"), obj.keys)
        assertEquals("404", obj.string("status"))
        assertEquals(error, DefaultJson.decodeFromString<ErrorResponse>(json))
    }

    @Test
    fun `CarChangeDto reads enums from the JSON`() {
        val json = """{"fuelType":"DIESEL","vehicleType":"PASSENGER_CAR"}"""

        val dto = DefaultJson.decodeFromString<CarChangeDto>(json)

        assertEquals(FuelType.DIESEL, dto.fuelType)
        assertEquals(VehicleType.PASSENGER_CAR, dto.vehicleType)
    }
}
