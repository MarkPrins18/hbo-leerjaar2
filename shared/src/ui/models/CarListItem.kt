package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import nl.carsharing.app.ui.util.formatDecimal

@Serializable
data class SearchFilters(
    val maxPrice: String = "",
    val maxDistanceKm: String = "",
    val startTime: LocalDateTime? = null,
    val endTime: LocalDateTime? = null
) {
    val hasValues: Boolean
        get() = maxPrice.isNotBlank() || maxDistanceKm.isNotBlank() || startTime != null || endTime != null
}

data class CarListItem(
    val id: Int,
    val name: String,
    val pricePerDay: Double,
    val distanceKm: Double
)

//check: prices are compared without thousands separator, while formatMoney shows "€ 1.250,00" (search "1.250" fails)
fun matchesQuery(car: CarListItem, query: String, decimalSeparator: String): Boolean {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return true
    val numberNeedle = needle.replace(",", decimalSeparator).replace(".", decimalSeparator)
    return car.name.lowercase().contains(needle) ||
        formatDecimal(car.pricePerDay, 2, decimalSeparator).contains(numberNeedle) ||
        formatDecimal(car.distanceKm, 1, decimalSeparator).contains(numberNeedle)
}
