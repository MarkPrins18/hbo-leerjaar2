package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.db.LastSearchRepository
import nl.carsharing.app.ui.models.CarListItem
import nl.carsharing.app.ui.models.SearchFilters
import nl.carsharing.app.ui.models.matchesQuery
import nl.carsharing.app.ui.models.toCarListItem
import nl.carsharing.app.ui.util.toDecimalOrNull

// cars: the search result filtered on query. The search runs in init, so Empty always means
// "no cars match", never "not searched yet".
data class HomeUiState(
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val lastSearch: SearchFilters? = null,
    val cars: LoadState<List<CarListItem>> = LoadState.Loading
) {
    // Same rules as CarFilter.validate() on the server, so its 400 is never the feedback.
    val canSearch: Boolean
        get() = with(filters) {
            maxPrice.isBlankOrNotNegative() && maxDistanceKm.isBlankOrNotNegative() &&
                (if (startTime == null || endTime == null) startTime == endTime else endTime > startTime)
        }
}

private fun String.isBlankOrNotNegative(): Boolean {
    if (isBlank()) return true
    val number = toDecimalOrNull() ?: return false
    return number >= 0
}

// TODO: replace fixed location with GPS (expect/actual)
private const val FIXED_LATITUDE = 51.5890
private const val FIXED_LONGITUDE = 4.7760

class HomeViewModel(
    private val carRepository: CarRepository,
    private val lastSearchRepository: LastSearchRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<HomeUiState>
        field = MutableStateFlow(
            HomeUiState(
                query = savedStateHandle[QUERY] ?: "",
                filters = savedStateHandle.getJson(FILTERS) ?: SearchFilters()
            )
        )

    // The server has no text search, so the query filters this result in the app.
    private var foundCars: LoadState<List<CarListItem>> = LoadState.Loading
    private val searchLoader = Loader(viewModelScope)

    init {
        viewModelScope.launch {
            val last = lastSearchRepository.getLastSearchStream().first()
            uiState.update { it.copy(lastSearch = last) }
            search(last ?: SearchFilters())
        }
        viewModelScope.launch { carRepository.carChanges.collect { refresh() } }
    }

    fun refresh() {
        search(uiState.value.lastSearch ?: SearchFilters())
    }

    fun onQueryChange(query: String) {
        savedStateHandle[QUERY] = query
        uiState.update { it.copy(query = query, cars = foundCars.matching(query)) }
    }

    fun onFiltersChange(filters: SearchFilters) {
        savedStateHandle.setJson(FILTERS, filters)
        uiState.update { it.copy(filters = filters) }
    }

    fun onSearch() {
        if (!uiState.value.canSearch) return
        val filters = uiState.value.filters
        uiState.update { it.copy(lastSearch = filters) }
        viewModelScope.launch { lastSearchRepository.insertLastSearch(filters) }
        search(filters)
    }

    fun onRestoreLastSearch() {
        uiState.value.lastSearch?.let { onFiltersChange(it) }
    }

    private fun search(filters: SearchFilters) {
        showFoundCars(LoadState.Loading)
        searchLoader.load({ message -> showFoundCars(LoadState.Error(message)) }) {
            val timeZone = TimeZone.currentSystemDefault()
            val cars = carRepository.searchCars(
                latitude = FIXED_LATITUDE,
                longitude = FIXED_LONGITUDE,
                maxPrice = filters.maxPrice.toDecimalOrNull(),
                maxDistanceKm = filters.maxDistanceKm.toDecimalOrNull(),
                startTime = filters.startTime?.toInstant(timeZone),
                endTime = filters.endTime?.toInstant(timeZone)
            ).mapNotNull { it.toCarListItem(FIXED_LATITUDE, FIXED_LONGITUDE) }
            showFoundCars(LoadState.Success(cars))
        }
    }

    private fun showFoundCars(cars: LoadState<List<CarListItem>>) {
        foundCars = cars
        uiState.update { it.copy(cars = cars.matching(it.query)) }
    }

    private fun LoadState<List<CarListItem>>.matching(query: String): LoadState<List<CarListItem>> {
        if (this !is LoadState.Success) return this
        val cars = value.filter { matchesQuery(it, query) }
        return if (cars.isEmpty()) LoadState.Empty else LoadState.Success(cars)
    }

    private companion object {
        const val QUERY = "query"
        const val FILTERS = "filters"
    }
}
