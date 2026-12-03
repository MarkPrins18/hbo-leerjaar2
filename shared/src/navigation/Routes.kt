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
    // Before the tabs
    @Serializable data object Login : Route
    @Serializable data object Register : Route

    // Tab roots
    @Serializable data object Search : Route
    @Serializable data class CarDetail(val carId: Int) : Route
    @Serializable data object Rides : Route
    @Serializable data object Account : Route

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
