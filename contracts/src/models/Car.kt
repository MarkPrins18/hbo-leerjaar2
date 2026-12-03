package contracts.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class FuelType {
    PETROL, DIESEL, LPG
}

@Serializable
enum class VehicleType {
    PASSENGER_CAR,
    LIGHT_COMMERCIAL_VEHICLE
}

@Serializable
sealed class Car {
    abstract val id: Int
    abstract val userId: Int
    abstract val licensePlate: String
    abstract val brand: String
    abstract val model: String
    abstract val productionYear: Int
    abstract val trim: String?
    abstract val color: String
    abstract val seats: Int?
    abstract val doors: Int?
    abstract val vehicleType: VehicleType

    abstract val readyToDriveWeightKg: Int

    /** Per 100 km: liters (ICE), kWh (BEV) or kg H2 (FCEV). */
    abstract val consumptionCombined: Double?

    abstract val co2EmissionCombined: Double?

    /** Per quarter in EUR, for a private owner in Noord-Brabant. */
    abstract val roadTaxPerQuarter: Double?
}

@Serializable
@SerialName("ICECar")
data class ICECar(
    override val id: Int,
    override val userId: Int,
    override val licensePlate: String,
    override val brand: String,
    override val model: String,
    override val productionYear: Int,
    override val trim: String?,
    override val color: String,
    override val seats: Int?,
    override val doors: Int?,
    override val vehicleType: VehicleType,
    override val readyToDriveWeightKg: Int,
    override val consumptionCombined: Double?,
    override val co2EmissionCombined: Double?,
    override val roadTaxPerQuarter: Double?,
    val fuelType: FuelType,
    val tankCapacityL: Double,
    val automaticTransmission: Boolean
) : Car()

@Serializable
@SerialName("BEVCar")
data class BEVCar(
    override val id: Int,
    override val userId: Int,
    override val licensePlate: String,
    override val brand: String,
    override val model: String,
    override val productionYear: Int,
    override val trim: String?,
    override val color: String,
    override val seats: Int?,
    override val doors: Int?,
    override val vehicleType: VehicleType,
    override val readyToDriveWeightKg: Int,
    override val consumptionCombined: Double?,
    override val co2EmissionCombined: Double?,
    override val roadTaxPerQuarter: Double?,
    val batteryCapacityKWh: Double
) : Car()

@Serializable
@SerialName("FCEVCar")
data class FCEVCar(
    override val id: Int,
    override val userId: Int,
    override val licensePlate: String,
    override val brand: String,
    override val model: String,
    override val productionYear: Int,
    override val trim: String?,
    override val color: String,
    override val seats: Int?,
    override val doors: Int?,
    override val vehicleType: VehicleType,
    override val readyToDriveWeightKg: Int,
    override val consumptionCombined: Double?,
    override val co2EmissionCombined: Double?,
    override val roadTaxPerQuarter: Double?,
    val tankCapacityKgH2: Double
) : Car()