package nl.carsharing.app.ui.models

import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class RentalStatus(val label: StringResource) {
    ForRent(Res.string.my_cars_for_rent),
    NoTerms(Res.string.my_cars_no_terms),
    // Search leaves out a car without a location (toCarListItem)
    NoLocation(Res.string.my_cars_no_location)
}

data class MyCarItem(val car: CarDetail, val terms: RentalTermsDetail?, val hasLocation: Boolean) {
    val rentalStatus: RentalStatus
        get() = when {
            terms == null -> RentalStatus.NoTerms
            !hasLocation -> RentalStatus.NoLocation
            else -> RentalStatus.ForRent
        }
}
