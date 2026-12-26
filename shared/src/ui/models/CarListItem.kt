package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import nl.carsharing.app.db.LastSearchEntity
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

fun LastSearchEntity.toSearchFilters() = SearchFilters(
    maxPrice = maxPrice,
    maxDistanceKm = maxDistanceKm,
    startTime = startTime?.let { LocalDateTime.parse(it) },
    endTime = endTime?.let { LocalDateTime.parse(it) }
)

fun SearchFilters.toLastSearchEntity() = LastSearchEntity(
    maxPrice = maxPrice,
    maxDistanceKm = maxDistanceKm,
    startTime = startTime?.toString(),
    endTime = endTime?.toString()
)

// The server refuses a reservation that starts in the past, so such a period is not worth restoring.
fun SearchFilters.withoutExpiredPeriod(now: LocalDateTime): SearchFilters =
    if (startTime != null && startTime <= now) copy(startTime = null, endTime = null) else this

data class CarListItem(
    val id: Int,
    val name: String,
    val pricePerDay: Double,
    val distanceKm: Double,
    val latitude: Double,
    val longitude: Double
)

//check: prices are compared without thousands separator, while formatMoney shows "€ 1.250,00" (search "1.250" fails)
// Comma and dot both mean the decimal separator, so the app language does not matter.
fun matchesQuery(car: CarListItem, query: String): Boolean {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return true
    val numberNeedle = needle.replace(',', '.')
    return car.name.lowercase().contains(needle) ||
        formatDecimal(car.pricePerDay, 2, ".").contains(numberNeedle) ||
        formatDecimal(car.distanceKm, 1, ".").contains(numberNeedle)
}
