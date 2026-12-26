package nl.carsharing.app.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclassesOfSealed

@Serializable
sealed interface Route : NavKey {
    // Login and register go on top of the current stack; after login the app continues to [redirect].
    // [expired]: opened because the session expired, on top of the screen the user was on
    @Serializable data class Login(val redirect: Route, val expired: Boolean = false) : Route
    @Serializable data object Register : Route

    // Tab roots
    @Serializable data object Search : Route
    @Serializable data object Rides : Route
    @Serializable data object Account : Route

    // Screens on the Search stack
    @Serializable data class CarDetail(val carId: Int) : Route
    @Serializable data class Reservation(val carId: Int) : Route

    // Screens on the Rides stack
    // TODO check whether ActiveRide needs a reservationId/rideId instead of loading GET /rides/active
    @Serializable data object ActiveRide : Route

    // Screens on the Account stack
    @Serializable data object RideHistory : Route
    @Serializable data object MyCars : Route
    @Serializable data object AddCar : Route
    @Serializable data class EditCar(val carId: Int) : Route
    @Serializable data class CarCost(val carId: Int) : Route
    @Serializable data class RentalTerms(val carId: Int) : Route
}

@OptIn(ExperimentalSerializationApi::class)
val carSharingSavedStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclassesOfSealed<Route>()
        }
    }
}
