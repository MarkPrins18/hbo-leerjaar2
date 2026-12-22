package repositories

import mappers.normalizeLicensePlate
import mappers.toCar
import models.ACTIVE_RESERVATION_STATUSES
import contracts.models.BEVCar
import contracts.models.Car
import contracts.models.FCEVCar
import contracts.models.ICECar
import contracts.models.RideStatus
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.core.leftJoin
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import contracts.requests.CarChangeDto
import tables.BevCarTable
import tables.CarTable
import tables.FcevCarTable
import tables.IceCarTable
import tables.LocationTable
import tables.PhotoTable
import tables.RentalTermsTable
import tables.ReservationTable
import tables.RideTable
import kotlin.time.Clock

class ExposedCarRepository : CarRepository {

    private val carWithSubtypes
        get() = CarTable
            .leftJoin(IceCarTable, { CarTable.id }, { IceCarTable.carId })
            .leftJoin(BevCarTable, { CarTable.id }, { BevCarTable.carId })
            .leftJoin(FcevCarTable, { CarTable.id }, { FcevCarTable.carId })

    private fun JdbcTransaction.findCarById(carId: Int): Car? =
        carWithSubtypes
            .selectAll()
            .where { CarTable.id eq carId }
            .singleOrNull()
            ?.toCar()

    override suspend fun getAllCars(): List<Car> = suspendTransaction {
        carWithSubtypes
            .selectAll()
            .orderBy(CarTable.id)
            .map { row -> row.toCar() }
    }

    override suspend fun getCarById(carId: Int): Car? = suspendTransaction {
        findCarById(carId)
    }

    override suspend fun getCarsByUserId(userId: Int): List<Car> = suspendTransaction {
        carWithSubtypes
            .selectAll()
            .where { CarTable.userId eq userId }
            .orderBy(CarTable.id)
            .map { row -> row.toCar() }
    }

    override suspend fun getCarByLicensePlate(licensePlate: String): Car? = suspendTransaction {
        carWithSubtypes
            .selectAll()
            .where { CarTable.licensePlate eq normalizeLicensePlate(licensePlate) }
            .singleOrNull()
            ?.toCar()
    }

    override suspend fun createCar(car: Car): Car = suspendTransaction {
        val insertedCar = CarTable.insert {
            it[userId] = car.userId
            it[licensePlate] = normalizeLicensePlate(car.licensePlate)
            it[brand] = car.brand
            it[model] = car.model
            it[productionYear] = car.productionYear.toShort()
            it[trim] = car.trim
            it[color] = car.color
            it[seats] = car.seats?.toUByte()
            it[doors] = car.doors?.toUByte()
            it[vehicleType] = car.vehicleType
            it[readyToDriveWeightKg] = car.readyToDriveWeightKg
            it[consumptionCombined] = car.consumptionCombined?.toBigDecimal()
            it[co2EmissionCombined] = car.co2EmissionCombined?.toBigDecimal()
            it[roadTaxPerQuarter] = car.roadTaxPerQuarter?.toBigDecimal()
        }

        val carId = insertedCar[CarTable.id]

        when (car) {
            is ICECar -> {
                IceCarTable.insert {
                    it[IceCarTable.carId] = carId
                    it[IceCarTable.fuelType] = car.fuelType
                    it[IceCarTable.tankCapacityL] = car.tankCapacityL.toBigDecimal()
                    it[IceCarTable.automaticTransmission] = car.automaticTransmission
                }
            }

            is BEVCar -> {
                BevCarTable.insert {
                    it[BevCarTable.carId] = carId
                    it[BevCarTable.batteryCapacityKwh] = car.batteryCapacityKWh.toBigDecimal()
                }
            }

            is FCEVCar -> {
                FcevCarTable.insert {
                    it[FcevCarTable.carId] = carId
                    it[FcevCarTable.tankCapacityKgH2] = car.tankCapacityKgH2.toBigDecimal()
                }
            }
        }

        findCarById(carId) ?: error("Car $carId not found right after insert")
    }

    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? = suspendTransaction {
        val existingCar = findCarById(carId) ?: return@suspendTransaction null

        // An update without any columns would produce invalid SQL
        val carChanged = listOf(
            change.licensePlate, change.brand, change.model,
            change.productionYear, change.trim, change.color, change.seats,
            change.doors, change.vehicleType, change.readyToDriveWeightKg,
            change.consumptionCombined, change.co2EmissionCombined, change.roadTaxPerQuarter
        ).any { it != null }

        if (carChanged) {
            CarTable.update({ CarTable.id eq carId }) {
                change.licensePlate?.let { value -> it[licensePlate] = normalizeLicensePlate(value) }
                change.brand?.let { value -> it[brand] = value }
                change.model?.let { value -> it[model] = value }
                change.productionYear?.let { value -> it[productionYear] = value.toShort() }
                change.trim?.let { value -> it[trim] = value }
                change.color?.let { value -> it[color] = value }
                change.seats?.let { value -> it[seats] = value.toUByte() }
                change.doors?.let { value -> it[doors] = value.toUByte() }
                change.vehicleType?.let { value -> it[vehicleType] = value }
                change.readyToDriveWeightKg?.let { value -> it[readyToDriveWeightKg] = value }
                change.consumptionCombined?.let { value -> it[consumptionCombined] = value.toBigDecimal() }
                change.co2EmissionCombined?.let { value -> it[co2EmissionCombined] = value.toBigDecimal() }
                change.roadTaxPerQuarter?.let { value -> it[roadTaxPerQuarter] = value.toBigDecimal() }
            }
        }

        when (existingCar) {
            is ICECar -> {
                val iceChanged = change.fuelType != null ||
                        change.tankCapacityL != null ||
                        change.automaticTransmission != null

                if (iceChanged) {
                    IceCarTable.update({ IceCarTable.carId eq carId }) {
                        change.fuelType?.let { value -> it[fuelType] = value }
                        change.tankCapacityL?.let { value -> it[tankCapacityL] = value.toBigDecimal() }
                        change.automaticTransmission?.let { value -> it[automaticTransmission] = value }
                    }
                }
            }

            is BEVCar -> {
                change.batteryCapacityKWh?.let { value ->
                    BevCarTable.update({ BevCarTable.carId eq carId }) {
                        it[batteryCapacityKwh] = value.toBigDecimal()
                    }
                }
            }

            is FCEVCar -> {
                change.tankCapacityKgH2?.let { value ->
                    FcevCarTable.update({ FcevCarTable.carId eq carId }) {
                        it[tankCapacityKgH2] = value.toBigDecimal()
                    }
                }
            }
        }

        findCarById(carId)
    }

    override suspend fun deleteCar(carId: Int): Boolean = suspendTransaction {
        // Same locks as reserving (car row) and starting a ride (reservation rows), so check and delete are atomic
        val carExists = CarTable.selectAll().where { CarTable.id eq carId }.forUpdate().toList().isNotEmpty()
        if (!carExists) return@suspendTransaction false
        val _ = ReservationTable.selectAll().where { ReservationTable.carId eq carId }.forUpdate().toList()
        if (isCarInUse(carId)) return@suspendTransaction false

        deleteCarRows(carId)
    }
}

/** Also used by deleting an account. Call it inside a transaction that has locked the car and its reservations. */
internal fun JdbcTransaction.isCarInUse(carId: Int): Boolean =
    isInUse(ReservationTable.carId eq carId)

/** Active reservation (not yet over) or ride in progress among the reservations that match [reservationFilter]. */
internal fun JdbcTransaction.isInUse(reservationFilter: Op<Boolean>): Boolean {
    val hasActiveReservation = !ReservationTable.selectAll().where {
        reservationFilter and
                (ReservationTable.status inList ACTIVE_RESERVATION_STATUSES) and
                (ReservationTable.endTime greater Clock.System.now())
    }.empty()

    val hasRideInProgress = !RideTable.innerJoin(ReservationTable, { RideTable.reservationId }, { ReservationTable.id })
        .selectAll()
        .where { reservationFilter and (RideTable.status eq RideStatus.IN_PROGRESS) }
        .empty()

    return hasActiveReservation || hasRideInProgress
}

/** Deletes the car with everything that references it. Returns false if the car did not exist. */
internal fun JdbcTransaction.deleteCarRows(carId: Int): Boolean {
    // Important! Delete subtype and references first, they reference car.
    RideTable.deleteWhere {
        RideTable.reservationId inSubQuery ReservationTable.select(ReservationTable.id).where { ReservationTable.carId eq carId }
    }
    ReservationTable.deleteWhere { ReservationTable.carId eq carId }
    LocationTable.deleteWhere { LocationTable.carId eq carId }
    PhotoTable.deleteWhere { PhotoTable.carId eq carId }
    RentalTermsTable.deleteWhere { RentalTermsTable.carId eq carId }
    IceCarTable.deleteWhere { IceCarTable.carId eq carId }
    BevCarTable.deleteWhere { BevCarTable.carId eq carId }
    FcevCarTable.deleteWhere { FcevCarTable.carId eq carId }

    return CarTable.deleteWhere { CarTable.id eq carId } > 0
}
