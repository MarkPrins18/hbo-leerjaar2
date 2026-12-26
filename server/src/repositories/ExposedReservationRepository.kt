package repositories

import mappers.toReservation
import models.ACTIVE_RESERVATION_STATUSES
import contracts.models.Reservation
import contracts.models.ReservationStatus
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import tables.CarTable
import tables.ReservationTable
import kotlin.time.Clock
import kotlin.time.Instant

class ExposedReservationRepository : ReservationRepository {

    override suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation? = suspendTransaction {
        val _ = CarTable.selectAll().where { CarTable.id eq carId }.forUpdate().toList()

        val hasOverlap = !ReservationTable.selectAll().where {
            (ReservationTable.carId eq carId) and overlapsActiveReservation(startTime, endTime)
        }.empty()
        if (hasOverlap) return@suspendTransaction null

        val inserted = ReservationTable.insert {
            it[ReservationTable.carId] = carId
            it[ReservationTable.userId] = userId
            it[ReservationTable.startTime] = startTime
            it[ReservationTable.endTime] = endTime
            it[ReservationTable.status] = status
            it[ReservationTable.totalPrice] = totalPrice.toBigDecimal()
        }
        val id = inserted[ReservationTable.id]
        ReservationTable.selectAll().where { ReservationTable.id eq id }.single().toReservation()
    }


    override suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int> = suspendTransaction {
        ReservationTable.select(ReservationTable.carId)
            .where { overlapsActiveReservation(startTime, endTime) }
            .map { it[ReservationTable.carId] }
            .toSet()
    }

    override suspend fun getReservationById(id: Int): Reservation? = suspendTransaction {
        ReservationTable.selectAll().where { ReservationTable.id eq id }.singleOrNull()?.toReservation()
    }

    override suspend fun getReservationsByUserId(userId: Int): List<Reservation> = suspendTransaction {
        ReservationTable.selectAll()
            .where { ReservationTable.userId eq userId }
            .map { it.toReservation() }
    }

    override suspend fun cancelReservationIfNotStarted(id: Int): Reservation? = suspendTransaction {
        val reservation = ReservationTable.selectAll().where { ReservationTable.id eq id }.forUpdate()
            .singleOrNull()?.toReservation()
            ?: return@suspendTransaction null
        // The clock is read under the lock: a ride that started just before cannot end up on a cancelled reservation
        if (reservation.status !in ACTIVE_RESERVATION_STATUSES || reservation.startTime <= Clock.System.now()) {
            return@suspendTransaction null
        }

        ReservationTable.update({ ReservationTable.id eq id }) {
            it[ReservationTable.status] = ReservationStatus.CANCELLED
        }
        reservation.copy(status = ReservationStatus.CANCELLED)
    }

    private fun overlapsActiveReservation(startTime: Instant, endTime: Instant): Op<Boolean> =
        (ReservationTable.status inList ACTIVE_RESERVATION_STATUSES) and
                (ReservationTable.startTime less endTime) and
                (ReservationTable.endTime greater startTime)
}