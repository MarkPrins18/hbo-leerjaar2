package nl.carsharing.app.ui.models

import contracts.models.VehicleType
import kotlinx.serialization.Serializable
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class DriveType(val label: StringResource, val capacityLabel: StringResource) {
    Fuel(Res.string.drive_fuel, Res.string.form_tank_capacity_l),
    Electric(Res.string.fuel_electric, Res.string.form_battery_capacity_kwh),
    Hydrogen(Res.string.fuel_hydrogen, Res.string.form_tank_capacity_kg)
}

@Serializable
data class CarImportForm(
    val licensePlate: String = "",
    val driveType: DriveType = DriveType.Fuel,
    val capacity: String = "",
    val automaticTransmission: Boolean = false
)

@Serializable
sealed interface RdwCheckResult {
    @Serializable
    data class Approved(
        val carId: Int,
        val name: String,
        val productionYear: Int,
        val color: String,
        val energyType: EnergyType,
        val readyToDriveWeightKg: Int,
        val vehicleType: VehicleType
    ) : RdwCheckResult
}

@Serializable
data class CarDetailsForm(
    val licensePlate: String,
    val brand: String,
    val model: String,
    val trim: String,
    val productionYear: String,
    val color: String,
    val energyType: EnergyType,
    val capacity: String,
    val consumption: String,
    val automaticTransmission: Boolean,
    val vehicleType: VehicleType,
    val seats: String,
    val doors: String,
    val readyToDriveWeightKg: String,
    val co2Emission: String,
    val roadTaxPerQuarter: String,
    val latitude: Double?,
    val longitude: Double?,
    val photoCount: Int
)
