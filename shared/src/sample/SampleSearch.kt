package nl.carsharing.app.sample

import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.ui.models.SearchFilters

internal object SampleSearch {
    val lastSearch = SearchFilters(
        maxPrice = "50",
        maxDistanceKm = "10",
        startTime = LocalDateTime(2026, 11, 20, 10, 0),
        endTime = LocalDateTime(2026, 11, 20, 18, 0)
    )
}
