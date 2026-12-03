package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

enum class EnergyType(
    val label: StringResource,
    val consumptionUnit: StringResource,
    val capacityLabel: StringResource,
    val capacityUnit: StringResource,
    val isFuel: Boolean
) {
    Petrol(Res.string.fuel_petrol, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, true),
    Diesel(Res.string.fuel_diesel, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, true),
    Lpg(Res.string.fuel_lpg, Res.string.unit_litres_per_100km, Res.string.detail_tank_capacity, Res.string.unit_litres, true),
    Electric(Res.string.fuel_electric, Res.string.unit_kwh_per_100km, Res.string.detail_battery_capacity, Res.string.unit_kwh, false),
    Hydrogen(Res.string.fuel_hydrogen, Res.string.unit_kg_per_100km, Res.string.detail_tank_capacity, Res.string.unit_kg_h2, false)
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
    val photoCount: Int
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

internal val sampleCar = CarDetail(
    id = 1,
    name = "Toyota Yaris",
    productionYear = 2021,
    energyType = EnergyType.Petrol,
    automaticTransmission = true,
    seats = 5,
    doors = 5,
    licensePlate = "AB-123-C",
    trim = "1.5 Hybrid",
    color = "Wit",
    consumption = 3.8,
    capacity = 36.0,
    photoCount = 3
)
