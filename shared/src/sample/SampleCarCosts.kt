package nl.carsharing.app.sample

import contracts.responses.FuelCostResponse
import contracts.responses.TcoResponse

// TODO backend: the ViewModels load these from the server; then only the previews use them
internal object SampleCarCosts {
    val tco = TcoResponse(
        carId = SampleCars.yaris.id,
        annualKm = 15000.0,
        annualFuelCost = 798.0,
        annualRoadTax = 392.0,
        annualTotal = 1190.0,
        monthlyTotal = 99.17
    )

    val fuelCost = FuelCostResponse(
        carId = SampleCars.yaris.id,
        category = "PETROL",
        distanceKm = 100.0,
        consumptionPer100Km = SampleCars.yaris.consumption ?: 0.0,
        unit = "l",
        pricePerUnit = 2.10,
        estimatedCost = 7.98
    )
}
