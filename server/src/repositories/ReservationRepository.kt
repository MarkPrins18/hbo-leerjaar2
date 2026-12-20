package repositories

import contracts.models.Reservation
import contracts.models.ReservationStatus
import kotlin.time.Instant

interface ReservationRepository {
    /** Locks the car, checks for an overlapping active reservation and inserts in one transaction. Returns null on overlap. */
    suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation?

    suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int>

    suspend fun getReservationById(reservationId: Int): Reservation?
    suspend fun updateStatus(reservationId: Int, status: ReservationStatus): Reservation?
    suspend fun getReservationsByUserId(userId: Int): List<Reservation>
}
