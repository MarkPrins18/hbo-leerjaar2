package nl.carsharing.app.ui.models

data class TcoDetail(
    val annualTotal: Double,
    val perKm: Double,
    val annualFuelCost: Double,
    val annualRoadTax: Double,
    val monthlyTotal: Double
)

data class FuelCostDetail(
    val estimatedCost: Double,
    val pricePerUnit: Double,
    val costPerKm: Double?
)
