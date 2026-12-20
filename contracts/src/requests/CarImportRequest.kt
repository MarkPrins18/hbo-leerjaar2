package contracts.requests

import kotlinx.serialization.Serializable

@Serializable
data class CarImportRequest(
    val licensePlate: String,
    val trim: String? = null,
    val tankCapacityL: Double? = null,
    val automaticTransmission: Boolean? = null,
    val batteryCapacityKWh: Double? = null,
    val tankCapacityKgH2: Double? = null,
    val consumptionCombined: Double? = null,
    val roadTaxPerQuarter: Double? = null
)
