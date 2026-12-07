package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarListItem
import nl.carsharing.app.ui.models.SearchFilters

data class HomeUiState(
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val lastSearch: SearchFilters? = null,
    val cars: List<CarListItem> = emptyList()
)

// TODO: replace fixed location with GPS (expect/actual)
private const val FixedLatitude = 51.5890
private const val FixedLongitude = 4.7760

/** State and events of the search screen (S01). */
class HomeViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {

    val uiState: StateFlow<HomeUiState>
        field = MutableStateFlow(
            HomeUiState(
                query = savedStateHandle[QUERY] ?: "",
                filters = savedStateHandle.getJson(FILTERS) ?: SearchFilters(),
                lastSearch = savedStateHandle.getJson(LAST_SEARCH)
            )
        )

    init {
        uiState.update { it.copy(cars = searchCars(it.lastSearch ?: SearchFilters(), FixedLatitude, FixedLongitude)) }
    }

    fun onQueryChange(query: String) {
        savedStateHandle[QUERY] = query
        uiState.update { it.copy(query = query) }
    }

    fun onFiltersChange(filters: SearchFilters) {
        savedStateHandle.setJson(FILTERS, filters)
        uiState.update { it.copy(filters = filters) }
    }

    fun onSearch() {
        val filters = uiState.value.filters
        savedStateHandle.setJson(LAST_SEARCH, filters)
        uiState.update { it.copy(lastSearch = filters, cars = searchCars(filters, FixedLatitude, FixedLongitude)) }
    }

    fun onRestoreLastSearch() {
        uiState.value.lastSearch?.let { onFiltersChange(it) }
    }

    private companion object {
        const val QUERY = "query"
        const val FILTERS = "filters"
        const val LAST_SEARCH = "lastSearch"
    }
}

// TODO backend: GET /cars with the location and filters as query parameters instead of filtering SampleCars.all
@Suppress("UNUSED_PARAMETER")
private fun searchCars(filters: SearchFilters, latitude: Double, longitude: Double): List<CarListItem> {
    val maxPrice = filters.maxPrice.toDecimalOrNull()
    val maxDistance = filters.maxDistanceKm.toDecimalOrNull()
    return SampleCars.all.filter { car ->
        (maxPrice == null || car.pricePerDay <= maxPrice) && (maxDistance == null || car.distanceKm <= maxDistance)
    }
}

private fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()
