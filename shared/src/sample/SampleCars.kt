package nl.carsharing.app.sample

import contracts.models.VehicleType
import kotlinx.datetime.LocalTime
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.util.formatTrimmed

// TODO backend: the ViewModels load these from the server; then only the previews use them
internal object SampleCars {
    val yaris = CarDetail(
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

    val tesla = CarDetail(2, "Tesla Model 3", 2022, EnergyType.Electric, false, 5, 4, "XY-456-Z", null, "Zwart", 14.5, 60.0, 2)

    val nexo = CarDetail(3, "Hyundai Nexo", 2020, EnergyType.Hydrogen, false, 5, 5, "GH-789-K", null, "Blauw", 0.95, 6.3, 1)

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
        CarListItem(yaris.id, yaris.name, terms.pricePerDay, 2.4),
        CarListItem(tesla.id, tesla.name, teslaTerms.pricePerDay, 5.1),
        CarListItem(nexo.id, nexo.name, 65.0, 8.7)
    )

    val myCars = listOf(
        MyCarItem(yaris, terms),
        MyCarItem(tesla, teslaTerms),
        MyCarItem(nexo, null)
    )

    fun myCar(id: Int): MyCarItem = myCars.find { it.car.id == id } ?: myCars.first()

    val detailsForm = CarDetailsForm(
        licensePlate = yaris.licensePlate,
        brand = "Toyota",
        model = "Yaris",
        trim = yaris.trim.orEmpty(),
        productionYear = yaris.productionYear.toString(),
        color = yaris.color,
        energyType = yaris.energyType,
        capacity = formatTrimmed(yaris.capacity, 1, ","),
        consumption = formatTrimmed(yaris.consumption ?: 0.0, 1, ","),
        automaticTransmission = yaris.automaticTransmission,
        vehicleType = VehicleType.PASSENGER_CAR,
        seats = yaris.seats.toString(),
        doors = yaris.doors.toString(),
        readyToDriveWeightKg = "1165",
        co2Emission = "86",
        roadTaxPerQuarter = "98",
        latitude = 51.5890,
        longitude = 4.7760,
        photoCount = yaris.photoCount
    )

    val importForm = CarImportForm(
        licensePlate = yaris.licensePlate,
        driveType = DriveType.Fuel,
        capacity = detailsForm.capacity,
        automaticTransmission = yaris.automaticTransmission
    )
}
