package repositories

import contracts.models.Ride
import contracts.requests.RideFinishRequest
import kotlin.time.Instant

interface RideRepository {
    /** Locks car, reservation and user in one transaction; null if the car or the user already has a ride in progress, or the reservation is no longer CONFIRMED. */
    suspend fun startRideIfNoneInProgress(reservationId: Int, startTime: Instant): Ride?
    suspend fun getRideById(rideId: Int): Ride?
    suspend fun getRideInProgressByUserId(userId: Int): Ride?

    suspend fun getRidesByUserId(userId: Int): List<Ride>

    suspend fun getTotalBonusPointsByUserId(userId: Int): Int

    /** One transaction that only finishes a ride still in progress; null if no such ride was updated. */
    suspend fun finishRide(id: Int, endTime: Instant, request: RideFinishRequest, bonusPoints: Int): Ride?
}
