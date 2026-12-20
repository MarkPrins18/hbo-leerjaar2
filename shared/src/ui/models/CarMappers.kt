package nl.carsharing.app.ui.models

import contracts.models.BEVCar
import contracts.models.Car
import contracts.models.FCEVCar
import contracts.models.FuelType
import contracts.models.ICECar
import contracts.models.RentalTerms
import contracts.requests.CarChangeRequest
import contracts.requests.CarImportRequest
import contracts.requests.RentalTermsRequest
import contracts.responses.CarMapResponse
import contracts.responses.FuelCostResponse
import contracts.responses.MyCarResponse
import contracts.responses.TcoResponse
import nl.carsharing.app.ui.util.distanceKm
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.util.formatTrimmed
import nl.carsharing.app.ui.util.toDecimalOrNull

val Car.name: String get() = "$brand $model"

private val Car.capacity: Double
    get() = when (this) {
        is ICECar -> tankCapacityL
        is BEVCar -> batteryCapacityKWh
        is FCEVCar -> tankCapacityKgH2
    }

private val Car.energyType: EnergyType
    get() = when (this) {
        is ICECar -> when (fuelType) {
            FuelType.PETROL -> EnergyType.Petrol
            FuelType.DIESEL -> EnergyType.Diesel
            FuelType.LPG -> EnergyType.Lpg
        }
        is BEVCar -> EnergyType.Electric
        is FCEVCar -> EnergyType.Hydrogen
    }

private val EnergyType.fuelType: FuelType?
    get() = when (this) {
        EnergyType.Petrol -> FuelType.PETROL
        EnergyType.Diesel -> FuelType.DIESEL
        EnergyType.Lpg -> FuelType.LPG
        EnergyType.Electric, EnergyType.Hydrogen -> null
    }

fun Car.toCarDetail(): CarDetail = CarDetail(
    id = id,
    name = name,
    productionYear = productionYear,
    energyType = energyType,
    automaticTransmission = (this as? ICECar)?.automaticTransmission ?: false,
    seats = seats,
    doors = doors,
    licensePlate = licensePlate,
    trim = trim,
    color = color,
    consumption = consumptionCombined,
    capacity = capacity,
    // TODO backend: number of photos from GET /cars/{id}/photos; 0 shows the placeholder
    photoCount = 0
)

// No return location means returning at the pickup location.
fun RentalTerms.toRentalTermsDetail(): RentalTermsDetail = RentalTermsDetail(
    pricePerDay = pricePerDay,
    pickupAddress = pickupLocation,
    pickupOpen = pickupTimeStart,
    pickupClose = pickupTimeEnd,
    returnAddress = returnLocation ?: pickupLocation,
    returnOpen = returnTimeStart,
    returnClose = returnTimeEnd
)

fun MyCarResponse.toMyCarItem(): MyCarItem = MyCarItem(car.toCarDetail(), rentalTerms?.toRentalTermsDetail())

/** `null` without a price (no rental terms, so not rentable) or without a location (no distance). */
fun CarMapResponse.toCarListItem(fromLatitude: Double, fromLongitude: Double): CarListItem? {
    val price = pricePerDay ?: return null
    val latitude = latitude ?: return null
    val longitude = longitude ?: return null
    return CarListItem(car.id, car.name, price, distanceKm(fromLatitude, fromLongitude, latitude, longitude), latitude, longitude)
}

// The app only requests a TCO for more than 0 km (CarCostUiState.canCalculateTco), so annualKm is never 0.
fun TcoResponse.toTcoDetail(): TcoDetail = TcoDetail(
    annualTotal = annualTotal,
    perKm = annualTotal / annualKm,
    annualFuelCost = annualFuelCost,
    annualRoadTax = annualRoadTax,
    monthlyTotal = monthlyTotal
)

// The unit of the price follows from the car's EnergyType (DriveType.priceLabel), not from the unit text.
fun FuelCostResponse.toFuelCostDetail(): FuelCostDetail = FuelCostDetail(estimatedCost, pricePerUnit)

fun CarImportForm.toCarImportRequest(): CarImportRequest {
    val capacity = capacity.toDecimalOrNull()
    return CarImportRequest(
        licensePlate = licensePlate.trim(),
        tankCapacityL = capacity.takeIf { driveType == DriveType.Fuel },
        automaticTransmission = automaticTransmission.takeIf { driveType == DriveType.Fuel },
        batteryCapacityKWh = capacity.takeIf { driveType == DriveType.Electric },
        tankCapacityKgH2 = capacity.takeIf { driveType == DriveType.Hydrogen }
    )
}

/** [decimalSeparator] from `Res.string.decimal_separator`, so the numbers look like the ones the user types. */
fun Car.toCarDetailsForm(decimalSeparator: String): CarDetailsForm {
    fun Double?.text() = this?.let { formatTrimmed(it, 3, decimalSeparator) }.orEmpty()
    return CarDetailsForm(
        licensePlate = licensePlate,
        brand = brand,
        model = model,
        trim = trim.orEmpty(),
        productionYear = productionYear.toString(),
        color = color,
        energyType = energyType,
        capacity = capacity.text(),
        consumption = consumptionCombined.text(),
        automaticTransmission = (this as? ICECar)?.automaticTransmission ?: false,
        vehicleType = vehicleType,
        seats = seats?.toString().orEmpty(),
        doors = doors?.toString().orEmpty(),
        readyToDriveWeightKg = readyToDriveWeightKg.toString(),
        co2Emission = co2EmissionCombined.text(),
        roadTaxPerQuarter = roadTaxPerQuarter.text()
    )
}

/** Only the fields that differ from [original]; `null` means "unchanged" for the server. Check [errors] first. */
fun CarDetailsForm.toCarChangeRequest(original: Car): CarChangeRequest {
    fun <T> changed(new: T?, old: T?): T? = new.takeIf { it != old }
    val ice = original as? ICECar
    val capacity = capacity.toDecimalOrNull()
    return CarChangeRequest(
        licensePlate = changed(licensePlate.trim(), original.licensePlate),
        brand = changed(brand.trim(), original.brand),
        model = changed(model.trim(), original.model),
        productionYear = changed(productionYear.trim().toIntOrNull(), original.productionYear),
        trim = changed(trim.trim().ifEmpty { null }, original.trim),
        color = changed(color.trim(), original.color),
        seats = changed(seats.trim().toIntOrNull(), original.seats),
        doors = changed(doors.trim().toIntOrNull(), original.doors),
        vehicleType = changed(vehicleType, original.vehicleType),
        readyToDriveWeightKg = changed(readyToDriveWeightKg.trim().toIntOrNull(), original.readyToDriveWeightKg),
        consumptionCombined = changed(consumption.toDecimalOrNull(), original.consumptionCombined),
        co2EmissionCombined = changed(co2Emission.toDecimalOrNull(), original.co2EmissionCombined),
        roadTaxPerQuarter = changed(roadTaxPerQuarter.toDecimalOrNull(), original.roadTaxPerQuarter),
        fuelType = ice?.let { changed(energyType.fuelType, it.fuelType) },
        tankCapacityL = ice?.let { changed(capacity, it.tankCapacityL) },
        automaticTransmission = ice?.let { changed(automaticTransmission, it.automaticTransmission) },
        batteryCapacityKWh = (original as? BEVCar)?.let { changed(capacity, it.batteryCapacityKWh) },
        tankCapacityKgH2 = (original as? FCEVCar)?.let { changed(capacity, it.tankCapacityKgH2) }
    )
}

/** An empty [CarChangeRequest] would change nothing on the server. Check [errors] first. */
fun CarDetailsForm.hasChanges(original: Car): Boolean = toCarChangeRequest(original) != CarChangeRequest()

/** [decimalSeparator] from `Res.string.decimal_separator`, like [toCarDetailsForm]. */
fun RentalTerms.toRentalTermsForm(decimalSeparator: String): RentalTermsForm = RentalTermsForm(
    pricePerDay = formatDecimal(pricePerDay, 2, decimalSeparator),
    pickupLocation = pickupLocation,
    pickupTimeStart = pickupTimeStart,
    pickupTimeEnd = pickupTimeEnd,
    returnLocation = returnLocation.orEmpty(),
    returnTimeStart = returnTimeStart,
    returnTimeEnd = returnTimeEnd
)

/** Check [errors] and [isComplete] first: the price must be a number. */
fun RentalTermsForm.toRentalTermsRequest(): RentalTermsRequest = RentalTermsRequest(
    pricePerDay = requireNotNull(pricePerDay.toDecimalOrNull()),
    pickupLocation = pickupLocation.trim(),
    pickupTimeStart = pickupTimeStart,
    pickupTimeEnd = pickupTimeEnd,
    returnLocation = returnLocation.trim().ifEmpty { null },
    returnTimeStart = returnTimeStart,
    returnTimeEnd = returnTimeEnd
)
