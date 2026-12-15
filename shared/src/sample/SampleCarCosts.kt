package nl.carsharing.app.sample

import contracts.responses.FuelCostResponse
import contracts.responses.TcoResponse
import nl.carsharing.app.ui.models.toFuelCostDetail
import nl.carsharing.app.ui.models.toTcoDetail

internal object SampleCarCosts {
    val tco = TcoResponse(
        carId = SampleCars.yaris.id,
        annualKm = 15000.0,
        annualFuelCost = 798.0,
        annualRoadTax = 392.0,
        annualTotal = 1190.0,
        monthlyTotal = 99.17
    ).toTcoDetail()

    val fuelCost = FuelCostResponse(
        carId = SampleCars.yaris.id,
        category = "ICE",
        distanceKm = 100.0,
        consumptionPer100Km = SampleCars.yaris.consumption ?: 0.0,
        unit = "L",
        pricePerUnit = 2.10,
        estimatedCost = 7.98
    ).toFuelCostDetail()
}
