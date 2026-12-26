package contracts.responses

import contracts.models.Car
import contracts.models.RentalTerms
import kotlinx.serialization.Serializable

@Serializable
data class MyCarResponse(
    val car: Car,
    val rentalTerms: RentalTerms?,
    val hasLocation: Boolean
)
