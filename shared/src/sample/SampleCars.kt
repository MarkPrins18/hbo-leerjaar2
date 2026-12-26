package nl.carsharing.app.sample

import contracts.models.FuelType
import contracts.models.ICECar
import contracts.models.VehicleType
import contracts.responses.LocationResponse
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import nl.carsharing.app.api.serverUrl
import nl.carsharing.app.ui.models.*

// Not reachable in previews and tests, so Coil shows the placeholder; only the number matters
private fun samplePhotoUrls(count: Int) = List(count) { serverUrl("photos/${it + 1}") }

internal object SampleCars {
    val yarisCar = ICECar(
        id = 1,
        userId = 1,
        licensePlate = "AB-123-C",
        brand = "Toyota",
        model = "Yaris",
        productionYear = 2021,
        trim = "1.5 Hybrid",
        color = "Wit",
        seats = 5,
        doors = 5,
        vehicleType = VehicleType.PASSENGER_CAR,
        readyToDriveWeightKg = 1165,
        consumptionCombined = 3.8,
        co2EmissionCombined = 86.0,
        roadTaxPerQuarter = 98.0,
        fuelType = FuelType.PETROL,
        tankCapacityL = 36.0,
        automaticTransmission = true
    )

    val yaris = yarisCar.toCarDetail().copy(photoUrls = samplePhotoUrls(3))

    val yarisLocation = LocationResponse(yaris.id, 51.5890, 4.7760, Instant.parse("2026-12-01T09:00:00Z"))

    val tesla = CarDetail(
        id = 2,
        name = "Tesla Model 3",
        productionYear = 2022,
        energyType = EnergyType.Electric,
        automaticTransmission = false,
        seats = 5,
        doors = 4,
        licensePlate = "XY-456-Z",
        trim = null,
        color = "Zwart",
        consumption = 14.5,
        capacity = 60.0,
        photoUrls = samplePhotoUrls(2)
    )

    val nexo = CarDetail(
        id = 3,
        name = "Hyundai Nexo",
        productionYear = 2020,
        energyType = EnergyType.Hydrogen,
        automaticTransmission = false,
        seats = 5,
        doors = 5,
        licensePlate = "GH-789-K",
        trim = null,
        color = "Blauw",
        consumption = 0.95,
        capacity = 6.3,
        photoUrls = samplePhotoUrls(1)
    )

    val terms = RentalTermsDetail(
        pricePerDay = 45.0,
        pickupAddress = "Hoofdstraat 1, Breda",
        pickupOpen = LocalTime(8, 0),
        pickupClose = LocalTime(20, 0),
        returnAddress = "Hoofdstraat 1, Breda",
        returnOpen = LocalTime(8, 0),
        returnClose = LocalTime(22, 0)
    )

    val teslaTerms = RentalTermsDetail(
        pricePerDay = 79.0,
        pickupAddress = "Stationsplein 5, Breda",
        pickupOpen = null,
        pickupClose = null,
        returnAddress = "Stationsplein 5, Breda",
        returnOpen = null,
        returnClose = null
    )

    val all = listOf(
        CarListItem(yaris.id, yaris.name, terms.pricePerDay, 2.4, 51.5713, 4.7530),
        CarListItem(tesla.id, tesla.name, teslaTerms.pricePerDay, 5.1, 51.5950, 4.7800),
        CarListItem(nexo.id, nexo.name, 65.0, 8.7, 51.6110, 4.6930)
    )

    val myCars = listOf(
        MyCarItem(yaris, terms, hasLocation = true),
        MyCarItem(tesla, teslaTerms, hasLocation = true),
        MyCarItem(nexo, null, hasLocation = false)
    )

    val detailsForm = yarisCar.toCarDetailsForm(",")

    val importForm = CarImportForm(
        licensePlate = yaris.licensePlate,
        driveType = yaris.energyType.drive,
        capacity = detailsForm.capacity,
        automaticTransmission = yaris.automaticTransmission
    )
}
