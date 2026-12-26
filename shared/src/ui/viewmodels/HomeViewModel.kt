package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.data.AppSettingsRepository
import nl.carsharing.app.db.LastSearchRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarListItem
import nl.carsharing.app.ui.models.FieldError
import nl.carsharing.app.ui.models.SearchFilters
import nl.carsharing.app.ui.models.matchesQuery
import nl.carsharing.app.ui.models.toCarListItem
import nl.carsharing.app.ui.models.withoutExpiredPeriod
import nl.carsharing.app.ui.util.distanceKm
import nl.carsharing.app.ui.util.toDecimalOrNull
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// cars: the search result filtered on query. The search runs in init, so Empty always means
// "no cars match", never "not searched yet".
// lastSearch is the stored row (Room), searchedFilters the filters of the shown cars: a search
// without filters is not stored, so the two can differ.
data class HomeUiState(
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val lastSearch: SearchFilters? = null,
    val searchedFilters: SearchFilters = SearchFilters(),
    val cars: LoadState<List<CarListItem>> = LoadState.Loading,
    // The distances of the shown cars are measured from Breda instead of a GPS position
    val distancesFromFallback: Boolean = true,
    val locationRationaleHandled: Boolean = false
) {
    // Same rules as CarFilter.validate() on the server, so its 400 is never the feedback.
    val maxPriceError: FieldError? get() = filters.maxPrice.notNegativeError()
    val maxDistanceError: FieldError? get() = filters.maxDistanceKm.notNegativeError()
    val periodError: StringResource?
        get() = with(filters) {
            when {
                startTime == null && endTime == null -> null
                startTime == null || endTime == null -> Res.string.home_error_period_incomplete
                endTime <= startTime -> Res.string.home_error_period_order
                else -> null
            }
        }
    val canSearch: Boolean
        get() = maxPriceError == null && maxDistanceError == null && periodError == null
}

private fun String.notNegativeError(): FieldError? {
    if (isBlank()) return null
    val number = toDecimalOrNull() ?: return FieldError.NotANumber
    return if (number < 0) FieldError.Negative else null
}

// Used until the screen reports a GPS position (no permission, GPS off, or not measured yet).
private const val FALLBACK_LATITUDE = 51.5890
private const val FALLBACK_LONGITUDE = 4.7760

// Smaller moves keep the same results; with maxDistanceKm the server filters on the sent position, so a smaller step,
// but not every GPS update (about one per second, and each new search cancels the previous one).
private const val RESEARCH_DISTANCE_KM = 0.2
private const val FILTERED_RESEARCH_DISTANCE_KM = 0.05
// While the list still shows distances from Breda a position asks again, but not every second when the server is down
private val FALLBACK_RETRY_INTERVAL = 10.seconds

class HomeViewModel(
    private val carRepository: CarRepository,
    private val reservationRepository: ReservationRepository,
    private val rideRepository: RideRepository,
    private val lastSearchRepository: LastSearchRepository,
    private val settingsRepository: AppSettingsRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<HomeUiState>
        field = MutableStateFlow(
            HomeUiState(
                query = savedStateHandle[QUERY] ?: "",
                filters = savedStateHandle.getJson<SearchFilters>(FILTERS)?.withoutExpiredPeriod(currentDateTime()) ?: SearchFilters(),
                searchedFilters = savedStateHandle.getJson<SearchFilters>(SEARCHED_FILTERS)?.withoutExpiredPeriod(currentDateTime())
                    ?: SearchFilters(),
                locationRationaleHandled = settingsRepository.locationRationaleHandled
            )
        )

    // The server has no text search, so the query filters this result in the app.
    private var foundCars: LoadState<List<CarListItem>> = LoadState.Loading
    private val searchLoader = Loader(viewModelScope)
    private var latitude = FALLBACK_LATITUDE
    private var longitude = FALLBACK_LONGITUDE
    private var hasGpsLocation = false
    private var searchStarted = false
    private var lastSearchAt = TimeSource.Monotonic.markNow()

    init {
        viewModelScope.launch {
            val last = lastSearchRepository.getLastSearchStream().first()
            uiState.update { it.copy(lastSearch = last?.restorable()) }
            // Not the last search: after a new start no filters are active until the user restores them
            search(uiState.value.searchedFilters)
        }
        viewModelScope.launch { carRepository.carChanges.collect { refresh() } }
        // Availability changed; without Loading, so the list stays until the new one arrives
        viewModelScope.launch { reservationRepository.reservationChanges.collect { reload() } }
        viewModelScope.launch { rideRepository.rideChanges.collect { reload() } }
    }

    fun refresh() {
        search(uiState.value.searchedFilters)
    }

    private fun reload() {
        search(uiState.value.searchedFilters, showLoading = false)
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
        savedStateHandle.setJson(SEARCHED_FILTERS, filters)
        uiState.update { it.copy(searchedFilters = filters, lastSearch = if (filters.hasValues) filters else it.lastSearch) }
        if (filters.hasValues) viewModelScope.launch { lastSearchRepository.insertLastSearch(filters) }
        search(filters)
    }

    fun onLocationChange(latitude: Double, longitude: Double) {
        val hasDistanceFilter = uiState.value.searchedFilters.maxDistanceKm.toDecimalOrNull() != null
        val threshold = if (hasDistanceFilter) FILTERED_RESEARCH_DISTANCE_KM else RESEARCH_DISTANCE_KM
        val retry = uiState.value.distancesFromFallback && lastSearchAt.elapsedNow() >= FALLBACK_RETRY_INTERVAL
        if (hasGpsLocation && !retry && distanceKm(this.latitude, this.longitude, latitude, longitude) < threshold) return
        // Let the running search finish (slow network, GPS jitter); the next position compares against the old one again.
        if (hasGpsLocation && searchLoader.isActive) return
        hasGpsLocation = true
        this.latitude = latitude
        this.longitude = longitude
        // Before the first search (init still reads Room) that search picks up this location itself.
        // Without Loading: the list or map stays until the new distances arrive.
        if (searchStarted) reload()
    }

    // The screen asks the system itself (MapLibre); this only remembers the answer across app starts.
    fun onLocationRationaleAnswered() {
        settingsRepository.locationRationaleHandled = true
        uiState.update { it.copy(locationRationaleHandled = true) }
    }

    fun onRestoreLastSearch() {
        // Checked again: the period may have expired while the screen was open
        val restored = uiState.value.lastSearch?.restorable()
        uiState.update { it.copy(lastSearch = restored) }
        if (restored == null) return
        onFiltersChange(restored)
        onSearch()
    }

    /** `null` when nothing is left to restore, so the screen does not offer it. */
    private fun SearchFilters.restorable(): SearchFilters? =
        withoutExpiredPeriod(currentDateTime()).takeIf { it.hasValues }

    private fun currentDateTime(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    private fun search(filters: SearchFilters, showLoading: Boolean = true) {
        searchStarted = true
        lastSearchAt = TimeSource.Monotonic.markNow()
        if (showLoading) showFoundCars(LoadState.Loading)
        searchLoader.load({ message -> if (showLoading || foundCars !is LoadState.Success) showFoundCars(LoadState.Error(message)) }) {
            val timeZone = TimeZone.currentSystemDefault()
            val latitude = latitude
            val longitude = longitude
            val fromFallback = !hasGpsLocation
            val cars = carRepository.searchCars(
                latitude = latitude,
                longitude = longitude,
                maxPrice = filters.maxPrice.toDecimalOrNull(),
                maxDistanceKm = filters.maxDistanceKm.toDecimalOrNull(),
                startTime = filters.startTime?.toInstant(timeZone),
                endTime = filters.endTime?.toInstant(timeZone)
            ).mapNotNull { it.toCarListItem(latitude, longitude) }
            uiState.update { it.copy(distancesFromFallback = fromFallback) }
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
        const val SEARCHED_FILTERS = "searchedFilters"
    }
}
