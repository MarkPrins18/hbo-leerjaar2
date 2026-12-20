package repositories

import mappers.toRide
import contracts.models.Ride
import contracts.models.ReservationStatus
import contracts.models.RideStatus
import contracts.requests.RideFinishRequest
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import tables.CarTable
import tables.ReservationTable
import tables.RideTable
import tables.UserTable
import kotlin.time.Instant

class ExposedRideRepository : RideRepository {

    override suspend fun startRideIfNoneInProgress(reservationId: Int, startTime: Instant): Ride? = suspendTransaction {
        val carId = ReservationTable.select(ReservationTable.carId)
            .where { ReservationTable.id eq reservationId }
            .singleOrNull()?.get(ReservationTable.carId)
            ?: return@suspendTransaction null
        // Car first, then reservation (the lock order of createReservationIfAvailable), then user
        val _ = CarTable.selectAll().where { CarTable.id eq carId }.forUpdate().toList()
        val reservation = ReservationTable.selectAll().where { ReservationTable.id eq reservationId }.forUpdate().single()
        // Checked again under the lock: a finish in between may have completed the reservation
        if (reservation[ReservationTable.status] != ReservationStatus.CONFIRMED) return@suspendTransaction null
        val userId = reservation[ReservationTable.userId]
        val _ = UserTable.selectAll().where { UserTable.id eq userId }.forUpdate().toList()

        if (hasRideInProgress(ReservationTable.carId eq carId)) return@suspendTransaction null
        if (hasRideInProgress(ReservationTable.userId eq userId)) return@suspendTransaction null

        val inserted = RideTable.insert {
            it[RideTable.reservationId] = reservationId
            it[RideTable.startTime] = startTime
            it[RideTable.status] = RideStatus.IN_PROGRESS
        }
        val id = inserted[RideTable.id]
        RideTable.selectAll().where { RideTable.id eq id }.single().toRide()
    }

    private fun hasRideInProgress(reservationFilter: Op<Boolean>): Boolean =
        !RideTable.innerJoin(ReservationTable, { RideTable.reservationId }, { ReservationTable.id })
            .selectAll()
            .where { reservationFilter and (RideTable.status eq RideStatus.IN_PROGRESS) }
            .empty()

    override suspend fun getRideById(rideId: Int): Ride? = suspendTransaction {
        RideTable.selectAll().where { RideTable.id eq rideId }.singleOrNull()?.toRide()
    }

    override suspend fun getRideInProgressByUserId(userId: Int): Ride? = suspendTransaction {
        RideTable.innerJoin(ReservationTable, { RideTable.reservationId }, { ReservationTable.id })
            .selectAll()
            .where { (ReservationTable.userId eq userId) and (RideTable.status eq RideStatus.IN_PROGRESS) }
            .orderBy(RideTable.startTime, SortOrder.DESC)
            .firstOrNull()
            ?.toRide()
    }

    override suspend fun getRidesByUserId(userId: Int): List<Ride> = suspendTransaction {
        RideTable.innerJoin(ReservationTable, { RideTable.reservationId }, { ReservationTable.id })
            .selectAll()
            .where { ReservationTable.userId eq userId }
            .orderBy(RideTable.startTime to SortOrder.DESC, RideTable.id to SortOrder.DESC)
            .map { it.toRide() }
    }

    override suspend fun finishRide(
        rideId: Int, endTime: Instant, request: RideFinishRequest, bonusPoints: Int
    ): Ride? = suspendTransaction {
        val updated = RideTable.update({ (RideTable.id eq rideId) and (RideTable.status eq RideStatus.IN_PROGRESS) }) {
            it[RideTable.endTime] = endTime
            it[RideTable.status] = RideStatus.COMPLETED
            it[RideTable.distanceM] = request.distanceM
            it[RideTable.avgAcceleration] = request.avgAcceleration
            it[RideTable.avgDeceleration] = request.avgDeceleration
            it[RideTable.bonusPoints] = bonusPoints
        }
        if (updated == 0) return@suspendTransaction null
        val ride = RideTable.selectAll().where { RideTable.id eq rideId }.single().toRide()

        val reservation = ReservationTable.select(ReservationTable.carId, ReservationTable.userId)
            .where { ReservationTable.id eq ride.reservationId }
            .single()
        val carId = reservation[ReservationTable.carId]
        ReservationTable.update({ ReservationTable.id eq ride.reservationId }) {
            it[ReservationTable.status] = ReservationStatus.COMPLETED
        }
        // Stored on the user, so the balance survives deleting the car together with its rides
        UserTable.update({ UserTable.id eq reservation[ReservationTable.userId] }) {
            it[UserTable.bonusPoints] = UserTable.bonusPoints + bonusPoints
        }
        insertParkedLocation(carId, request.latitude, request.longitude, endTime)
        ride
    }
}
