package nl.carsharing.app.ui.models

import contracts.models.VehicleType
import contracts.responses.FuelCostResponse
import contracts.responses.TcoResponse
import kotlinx.datetime.LocalTime

// TODO backend: the ViewModels load these from the server; then only the previews use them

internal val sampleCars = listOf(
    CarListItem(1, "Toyota Yaris", 45.0, 2.4),
    CarListItem(2, "Tesla Model 3", 79.0, 5.1),
    CarListItem(3, "Hyundai Nexo", 65.0, 8.7)
)

internal val sampleTerms = RentalTermsDetail(
    pricePerDay = 45.0,
    pickupAddress = "Hoofdstraat 1, Breda",
    pickupOpen = LocalTime(8, 0),
    pickupClose = LocalTime(20, 0),
    returnAddress = "Hoofdstraat 1, Breda",
    returnOpen = LocalTime(8, 0),
    returnClose = LocalTime(22, 0)
)

internal val sampleMyCars = listOf(
    MyCarItem(car = sampleCar, terms = sampleTerms),
    MyCarItem(
        car = CarDetail(2, "Tesla Model 3", 2022, EnergyType.Electric, false, 5, 4, "XY-456-Z", null, "Zwart", 14.5, 60.0, 2),
        terms = RentalTermsDetail(
            pricePerDay = 79.0,
            pickupAddress = "Stationsplein 5, Breda",
            pickupOpen = null,
            pickupClose = null,
            returnAddress = "Stationsplein 5, Breda",
            returnOpen = null,
            returnClose = null
        )
    ),
    MyCarItem(
        car = CarDetail(3, "Hyundai Nexo", 2020, EnergyType.Hydrogen, false, 5, 5, "GH-789-K", null, "Blauw", 0.95, 6.3, 1),
        terms = null
    )
)

internal fun sampleMyCar(carId: Int): MyCarItem = sampleMyCars.find { it.car.id == carId } ?: sampleMyCars.first()

internal val sampleDetailsForm = CarDetailsForm(
    licensePlate = "AB-123-C",
    brand = "Toyota",
    model = "Yaris",
    trim = "1.5 Hybrid",
    productionYear = "2021",
    color = "Wit",
    energyType = EnergyType.Petrol,
    capacity = "36",
    consumption = "3,8",
    automaticTransmission = true,
    vehicleType = VehicleType.PASSENGER_CAR,
    seats = "5",
    doors = "5",
    readyToDriveWeightKg = "1165",
    co2Emission = "86",
    roadTaxPerQuarter = "98",
    latitude = 51.5890,
    longitude = 4.7760,
    photoCount = 3
)

internal val sampleTco = TcoResponse(
    carId = 1,
    annualKm = 15000.0,
    annualFuelCost = 798.0,
    annualRoadTax = 392.0,
    annualTotal = 1190.0,
    monthlyTotal = 99.17
)

internal val sampleFuelCost = FuelCostResponse(
    carId = 1,
    category = "PETROL",
    distanceKm = 100.0,
    consumptionPer100Km = 3.8,
    unit = "l",
    pricePerUnit = 2.10,
    estimatedCost = 7.98
)
