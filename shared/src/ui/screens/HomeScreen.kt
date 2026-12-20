package nl.carsharing.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.sample.SampleSearch
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.HomeUiState
import nl.carsharing.app.ui.viewmodels.HomeViewModel
import nl.carsharing.app.ui.viewmodels.LoadState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.maplibre.compose.location.LocationBackendAvailability
import org.maplibre.compose.location.LocationPermission
import org.maplibre.compose.location.LocationTrackingStatus
import org.maplibre.compose.location.rememberLocationState
import org.maplibre.compose.location.rememberSystemSettingsLauncher
import org.maplibre.spatialk.geojson.Position

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onCarClick: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var showMap by rememberSaveable { mutableStateOf(false) }
    var showRationale by rememberSaveable { mutableStateOf(false) }
    var showLocationOff by rememberSaveable { mutableStateOf(false) }
    var awaitingPermission by rememberSaveable { mutableStateOf(false) }

    // Collects only with permission (and only while the screen is started); never asks by itself. MapLibre
    // re-reads the permission on resume, so a grant in the system settings shows up without extra code.
    val locationState = rememberLocationState()
    val settingsLauncher = rememberSystemSettingsLauncher()
    val permission = locationState.permission.toPermissionState()
    val userPosition = locationState.lastLocation?.position?.takeIf { permission == LocationPermissionState.Granted }
    val locationUnavailable = permission == LocationPermissionState.Granted &&
        (locationState.status is LocationTrackingStatus.Unavailable ||
            locationState.availability != LocationBackendAvailability.Available)
    LaunchedEffect(userPosition) {
        userPosition?.let { viewModel.onLocationChange(it.latitude, it.longitude) }
    }

    // Request first, then read the answer: whether the system will still ask is only known after a request
    // (Android reports "never asked" and "don't ask again" the same way until then).
    fun requestPermission() {
        awaitingPermission = true
        locationState.requestPermission()
    }
    LaunchedEffect(permission) {
        when (permission) {
            LocationPermissionState.Granted -> {
                showRationale = false
                showLocationOff = false
                awaitingPermission = false
            }
            LocationPermissionState.Blocked -> if (awaitingPermission) {
                awaitingPermission = false
                showLocationOff = true
            }
            // Denied once (Android now advises a rationale): no extra dialog right after the user said no.
            LocationPermissionState.ShouldShowRationale -> awaitingPermission = false
            // Unchanged, e.g. the system dialog was dismissed: wait for the next change.
            LocationPermissionState.CanAsk -> Unit
        }
    }

    fun handle(action: LocationAction) {
        when (action) {
            LocationAction.Explain -> showRationale = true
            LocationAction.Request -> requestPermission()
            LocationAction.OpenSettings -> showLocationOff = true
            // Only reached without a position or with a stale one while tracking is unavailable (GPS off).
            LocationAction.CenterOnUser -> locationState.retry()
            LocationAction.None -> Unit
        }
    }

    HomeContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        filtersExpanded = filtersExpanded,
        onToggleFiltersClick = { filtersExpanded = !filtersExpanded },
        showMap = showMap,
        onToggleMapClick = {
            showMap = !showMap
            if (showMap) handle(decideLocationAction(LocationTrigger.OpenMap, permission, uiState.locationRationaleHandled))
        },
        userPosition = userPosition,
        locationUnavailable = locationUnavailable,
        onMyLocationClick = { handle(decideLocationAction(LocationTrigger.MyLocation, permission, uiState.locationRationaleHandled)) },
        onFiltersChange = viewModel::onFiltersChange,
        onSearchClick = {
            viewModel.onSearch()
            // On the map the filters cover the results, so they close after a search.
            if (showMap) filtersExpanded = false
        },
        onRestoreLastSearchClick = viewModel::onRestoreLastSearch,
        onRetry = viewModel::refresh,
        onCarClick = onCarClick,
        onTabClick = onTabClick,
        modifier = modifier
    )

    if (showRationale) {
        // Every answer is remembered, so the explanation never opens by itself again; [Mijn locatie] can ask later.
        fun answer(request: Boolean) {
            showRationale = false
            viewModel.onLocationRationaleAnswered()
            if (request) requestPermission()
        }
        AppDialog(onDismissRequest = { answer(request = false) }) {
            LocationRationaleContent(onNotNowClick = { answer(request = false) }, onContinueClick = { answer(request = true) })
        }
    }
    if (showLocationOff) {
        AppDialog(onDismissRequest = { showLocationOff = false }) {
            LocationOffContent(
                canOpenSettings = settingsLauncher.canOpenApplicationSettings,
                onDismiss = { showLocationOff = false },
                onOpenSettingsClick = {
                    showLocationOff = false
                    settingsLauncher.openApplicationSettings()
                }
            )
        }
    }
}

// canRequest == false: iOS denied/restricted, or Android denied without rationale in this process.
// canRequest == null (no activity): treated as "can ask"; a request then simply does nothing.
private fun LocationPermission.toPermissionState(): LocationPermissionState = when (this) {
    is LocationPermission.Granted -> LocationPermissionState.Granted
    is LocationPermission.NotGranted -> when {
        canRequest == false -> LocationPermissionState.Blocked
        shouldShowRationale -> LocationPermissionState.ShouldShowRationale
        else -> LocationPermissionState.CanAsk
    }
    else -> LocationPermissionState.CanAsk
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onQueryChange: (String) -> Unit,
    filtersExpanded: Boolean,
    onToggleFiltersClick: () -> Unit,
    showMap: Boolean,
    onToggleMapClick: () -> Unit,
    userPosition: Position?,
    locationUnavailable: Boolean,
    onMyLocationClick: () -> Unit,
    onFiltersChange: (SearchFilters) -> Unit,
    onSearchClick: () -> Unit,
    onRestoreLastSearchClick: () -> Unit,
    onRetry: () -> Unit,
    onCarClick: (Int) -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.app_title), NavigationTab.Search, onTabClick, modifier) { bodyModifier ->
        val searchRow = @Composable {
            SearchRow(
                query = uiState.query,
                onQueryChange = onQueryChange,
                filtersExpanded = filtersExpanded,
                hasActiveFilters = uiState.searchedFilters.hasValues,
                onToggleFiltersClick = onToggleFiltersClick,
                showMap = showMap,
                onToggleMapClick = onToggleMapClick
            )
        }
        val filters = @Composable { filtersModifier: Modifier ->
            AnimatedVisibility(visible = filtersExpanded, modifier = filtersModifier) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterFields(uiState, onFiltersChange)
                    PrimaryButton(stringResource(Res.string.home_search), onSearchClick, Modifier.fillMaxWidth(), enabled = uiState.canSearch)
                }
            }
        }
        if (showMap) {
            // The map needs a bounded height, so no LazyColumn here.
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = bodyModifier.padding(ScreenContentPadding)
            ) {
                searchRow()
                // At most half of the height (scrollable), so the map stays visible in landscape.
                filters(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
                MapResults(uiState.cars, userPosition, locationUnavailable, onRetry, onCarClick, onMyLocationClick, Modifier.weight(1f))
            }
        } else LazyColumn(
            contentPadding = ScreenContentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = bodyModifier
        ) {
            item { searchRow() }
            item { filters(Modifier) }
            uiState.lastSearch?.let { lastSearch ->
                item { LastSearchRow(lastSearch, onRestoreLastSearchClick) }
            }
            item { HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant) }
            when (val cars = uiState.cars) {
                LoadState.Loading -> item { LoadingIndicator() }
                is LoadState.Error -> item { LoadError(cars.message, onRetry) }
                LoadState.Empty -> item { EmptyText(stringResource(Res.string.home_no_cars)) }
                is LoadState.Success -> {
                    item { SectionHeader(stringResource(Res.string.home_available_cars, cars.value.size)) }
                    items(cars.value, key = { car -> car.id }) { car ->
                        CarRow(car, onClick = { onCarClick(car.id) })
                    }
                }
            }
        }
    }
}

// The map stays while searching again or when nothing is found: rebuilding it reloads the tiles and resets the camera.
@Composable
private fun MapResults(
    cars: LoadState<List<CarListItem>>,
    userPosition: Position?,
    locationUnavailable: Boolean,
    onRetry: () -> Unit,
    onCarClick: (Int) -> Unit,
    onMyLocationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (cars is LoadState.Error) {
        LoadError(cars.message, onRetry, modifier)
        return
    }
    var shownCars by remember { mutableStateOf((cars as? LoadState.Success)?.value.orEmpty()) }
    LaunchedEffect(cars) {
        when (cars) {
            is LoadState.Success -> shownCars = cars.value
            LoadState.Empty -> shownCars = emptyList()
            else -> Unit
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        if (cars == LoadState.Empty) {
            EmptyText(stringResource(Res.string.home_no_cars))
        } else {
            SectionHeader(stringResource(Res.string.home_available_cars, shownCars.size))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CarMap(shownCars, userPosition, locationUnavailable, onCarClick, onMyLocationClick, Modifier.fillMaxSize())
            if (cars == LoadState.Loading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.LocationOffContent(canOpenSettings: Boolean, onDismiss: () -> Unit, onOpenSettingsClick: () -> Unit) {
    DialogTitle(stringResource(Res.string.home_location_off_title))
    Text(
        text = stringResource(Res.string.home_location_off_text),
        style = MaterialTheme.typography.bodyMedium
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        if (canOpenSettings) {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss, Modifier.weight(1f))
            PrimaryButton(stringResource(Res.string.home_location_settings), onOpenSettingsClick, Modifier.weight(1f))
        } else {
            PrimaryButton(stringResource(Res.string.dialog_ok), onDismiss, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ColumnScope.LocationRationaleContent(onNotNowClick: () -> Unit, onContinueClick: () -> Unit) {
    DialogTitle(stringResource(Res.string.home_location_title))
    Text(
        text = stringResource(Res.string.home_location_text),
        style = MaterialTheme.typography.bodyMedium
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(stringResource(Res.string.home_location_not_now), onNotNowClick, Modifier.weight(1f))
        PrimaryButton(stringResource(Res.string.home_location_continue), onContinueClick, Modifier.weight(1f))
    }
}

@Composable
private fun SearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    filtersExpanded: Boolean,
    hasActiveFilters: Boolean,
    onToggleFiltersClick: () -> Unit,
    showMap: Boolean,
    onToggleMapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val appColors = LocalAppColors.current
    val shape = MaterialTheme.shapes.extraSmall

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        CompactTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(Res.string.home_search_placeholder),
            leadingIcon = {
                Icon(
                    imageVector = AppIcons.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp).size(18.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .block(
                    fill = if (filtersExpanded) colors.primary else appColors.fieldFill,
                    borderWidth = BorderField,
                    shape = shape,
                    bordered = appColors.blockBorders && !filtersExpanded
                )
                .clickable(role = Role.Button, onClick = onToggleFiltersClick)
        ) {
            Icon(
                imageVector = AppIcons.Tune,
                contentDescription = stringResource(Res.string.home_filters_toggle),
                tint = if (filtersExpanded) colors.onPrimary else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            if (hasActiveFilters && !filtersExpanded) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(8.dp)
                        .background(colors.primary, CircleShape)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(36.dp)
                .block(fill = appColors.fieldFill, borderWidth = BorderField, shape = shape)
                .clickable(role = Role.Button, onClick = onToggleMapClick)
                .padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = if (showMap) AppIcons.List else AppIcons.Map,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(if (showMap) Res.string.home_show_list else Res.string.home_show_map),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun FilterFields(
    uiState: HomeUiState,
    onFiltersChange: (SearchFilters) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters = uiState.filters
    val periodError = uiState.periodError
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        TextFormRow(
            stringResource(Res.string.home_max_price),
            filters.maxPrice,
            number = true,
            placeholder = stringResource(Res.string.home_max_price_placeholder),
            error = uiState.maxPriceError?.text()
        ) {
            onFiltersChange(filters.copy(maxPrice = it))
        }
        TextFormRow(
            stringResource(Res.string.home_max_distance),
            filters.maxDistanceKm,
            number = true,
            placeholder = stringResource(Res.string.home_max_distance_placeholder),
            error = uiState.maxDistanceError?.text()
        ) {
            onFiltersChange(filters.copy(maxDistanceKm = it))
        }
        FormRow(stringResource(Res.string.home_period_start)) { fieldModifier ->
            DateTimeField(
                value = filters.startTime,
                onValueChange = { onFiltersChange(filters.copy(startTime = it)) },
                modifier = fieldModifier,
                isError = periodError != null && filters.startTime == null,
                onClearClick = { onFiltersChange(filters.copy(startTime = null)) }
            )
        }
        FormRow(stringResource(Res.string.home_period_end), error = periodError?.let { stringResource(it) }) { fieldModifier ->
            DateTimeField(
                value = filters.endTime,
                onValueChange = { onFiltersChange(filters.copy(endTime = it)) },
                modifier = fieldModifier,
                isError = periodError != null && filters.startTime != null,
                onClearClick = { onFiltersChange(filters.copy(endTime = null)) }
            )
        }
    }
}

@Composable
private fun LastSearchRow(
    lastSearch: SearchFilters,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = listOfNotNull(
        lastSearch.maxPrice.ifBlank { null }
            ?.let { stringResource(Res.string.home_last_search_max_price, it) },
        lastSearch.maxDistanceKm.ifBlank { null }
            ?.let { stringResource(Res.string.distance_km, it) },
        lastSearch.startTime?.let { start ->
            lastSearch.endTime?.let { end ->
                stringResource(Res.string.home_last_search_period, ShortDateTimeFormat.format(start), ShortDateTimeFormat.format(end))
            }
        }
    ).joinToString(", ").ifEmpty { stringResource(Res.string.home_last_search_no_filters) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp)
    ) {
        Icon(AppIcons.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(Res.string.home_last_search),
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = TextDecoration.Underline
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CarRow(car: CarListItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val separator = stringResource(Res.string.decimal_separator)

    PhotoListRow(onClick = onClick, modifier = modifier) {
        Text(
            text = car.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        PriceRow(car.pricePerDay)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AppIcons.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(Res.string.distance_km, formatDecimal(car.distanceKm, 1, separator)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HomePreview(
    uiState: HomeUiState,
    filtersExpanded: Boolean = false,
    showMap: Boolean = false,
    modifier: Modifier = Modifier
) {
    HomeContent(
        uiState = uiState,
        onQueryChange = { },
        filtersExpanded = filtersExpanded,
        onToggleFiltersClick = { },
        showMap = showMap,
        onToggleMapClick = { },
        userPosition = null,
        locationUnavailable = false,
        onMyLocationClick = { },
        onFiltersChange = { },
        onSearchClick = { },
        onRestoreLastSearchClick = { },
        onRetry = { },
        onCarClick = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = HomeUiState(
    lastSearch = SampleSearch.lastSearch,
    searchedFilters = SampleSearch.lastSearch,
    cars = LoadState.Success(SampleCars.all)
)

@Composable
internal fun HomePreviewSingle(modifier: Modifier = Modifier) {
    HomePreview(previewState, modifier = modifier)
}

@Preview
@Composable
private fun HomeScreenPreview() {
    CarSharingTheme {
        HomePreviewSingle()
    }
}

@Preview
@Composable
private fun HomeScreenFiltersExpandedPreview() {
    CarSharingTheme {
        HomePreview(previewState.copy(filters = SampleSearch.lastSearch), filtersExpanded = true)
    }
}

@Preview
@Composable
private fun HomeScreenMapPreview() {
    CarSharingTheme {
        HomePreview(previewState, showMap = true)
    }
}

@Preview
@Composable
private fun HomeScreenLocationRationalePreview() {
    CarSharingTheme {
        Box {
            HomePreview(previewState)
            DialogPreviewFrame { LocationRationaleContent(onNotNowClick = { }, onContinueClick = { }) }
        }
    }
}

@Preview
@Composable
private fun HomeScreenLocationOffPreview() {
    CarSharingTheme {
        Box {
            HomePreview(previewState, showMap = true)
            DialogPreviewFrame { LocationOffContent(canOpenSettings = true, onDismiss = { }, onOpenSettingsClick = { }) }
        }
    }
}

@Preview
@Composable
private fun HomeScreenEmptyPreview() {
    CarSharingTheme {
        HomePreview(HomeUiState(cars = LoadState.Empty))
    }
}

@Preview
@Composable
private fun HomeScreenLoadingPreview() {
    CarSharingTheme {
        HomePreview(HomeUiState())
    }
}

@Preview
@Composable
private fun HomeScreenErrorPreview() {
    CarSharingTheme {
        HomePreview(HomeUiState(cars = LoadState.Error(Res.string.error_network)))
    }
}
