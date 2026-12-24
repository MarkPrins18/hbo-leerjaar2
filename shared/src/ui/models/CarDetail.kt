package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class EnergyType(
    val label: StringResource,
    val consumptionUnit: StringResource,
    val capacityLabel: StringResource,
    val capacityUnit: StringResource,
    val drive: DriveType
) {
    Petrol(Res.string.fuel_petrol, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, DriveType.Fuel),
    Diesel(Res.string.fuel_diesel, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, DriveType.Fuel),
    Lpg(Res.string.fuel_lpg, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, DriveType.Fuel),
    Electric(Res.string.fuel_electric, Res.string.unit_kwh_per_100km, Res.string.detail_battery_capacity, Res.string.unit_kwh, DriveType.Electric),
    Hydrogen(Res.string.fuel_hydrogen, Res.string.unit_kg_per_100km, Res.string.detail_tank_capacity, Res.string.unit_kg_h2, DriveType.Hydrogen);

    val isFuel: Boolean get() = drive == DriveType.Fuel
}

data class CarDetail(
    val id: Int,
    val name: String,
    val productionYear: Int,
    val energyType: EnergyType,
    val automaticTransmission: Boolean,
    val seats: Int?,
    val doors: Int?,
    val licensePlate: String,
    val trim: String?,
    val color: String,
    val consumption: Double?,
    val capacity: Double,
    val photoUrls: List<String>
)

data class RentalTermsDetail(
    val pricePerDay: Double,
    val pickupAddress: String,
    val pickupOpen: LocalTime?,
    val pickupClose: LocalTime?,
    val returnAddress: String,
    val returnOpen: LocalTime?,
    val returnClose: LocalTime?
)
