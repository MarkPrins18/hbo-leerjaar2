package nl.carsharing.app.ui.models

import contracts.models.VehicleType
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class DriveType(
    val label: StringResource,
    val capacityLabel: StringResource,
    val capacityPlaceholder: StringResource,
    val consumptionLabel: StringResource,
    val consumptionPlaceholder: StringResource,
    val priceLabel: StringResource
) {
    Fuel(
        Res.string.drive_fuel,
        Res.string.form_tank_capacity_l, Res.string.form_tank_capacity_l_placeholder,
        Res.string.form_consumption_l, Res.string.form_consumption_l_placeholder,
        Res.string.cost_price_per_litre
    ),
    Electric(
        Res.string.fuel_electric,
        Res.string.form_battery_capacity_kwh, Res.string.form_battery_capacity_kwh_placeholder,
        Res.string.form_consumption_kwh, Res.string.form_consumption_kwh_placeholder,
        Res.string.cost_price_per_kwh
    ),
    Hydrogen(
        Res.string.fuel_hydrogen,
        Res.string.form_tank_capacity_kg, Res.string.form_tank_capacity_kg_placeholder,
        Res.string.form_consumption_kg, Res.string.form_consumption_kg_placeholder,
        Res.string.cost_price_per_kg
    )
}

// VehicleType comes from contracts (no Compose resources there), so its label is an extension here
val VehicleType.label: StringResource
    get() = when (this) {
        VehicleType.PASSENGER_CAR -> Res.string.vehicle_passenger_car
        VehicleType.LIGHT_COMMERCIAL_VEHICLE -> Res.string.vehicle_light_commercial
    }

@Serializable
data class CarImportForm(
    val licensePlate: String = "",
    val driveType: DriveType = DriveType.Fuel,
    val capacity: String = "",
    val automaticTransmission: Boolean = false
)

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
    val roadTaxPerQuarter: String
)

@Serializable
data class RentalTermsForm(
    val pricePerDay: String = "",
    val pickupLocation: String = "",
    val pickupTimeStart: LocalTime? = null,
    val pickupTimeEnd: LocalTime? = null,
    val returnLocation: String = "",
    val returnTimeStart: LocalTime? = null,
    val returnTimeEnd: LocalTime? = null
)
