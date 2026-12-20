package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.db.LastSearchEntity

fun LastSearchEntity.toSearchFilters(): SearchFilters = SearchFilters(
    maxPrice = maxPrice,
    maxDistanceKm = maxDistanceKm,
    startTime = startTime?.let { LocalDateTime.parse(it) },
    endTime = endTime?.let { LocalDateTime.parse(it) }
)

fun SearchFilters.toLastSearchEntity(): LastSearchEntity = LastSearchEntity(
    maxPrice = maxPrice,
    maxDistanceKm = maxDistanceKm,
    startTime = startTime?.toString(),
    endTime = endTime?.toString()
)
