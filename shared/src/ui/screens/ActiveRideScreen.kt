package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleRides
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.ActiveRideUiState
import nl.carsharing.app.ui.viewmodels.ActiveRideViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.maplibre.compose.location.rememberLocationState
import org.maplibre.compose.location.rememberSystemSettingsLauncher
import org.maplibre.spatialk.units.extensions.inMeters

private val DialogLabelWidth = 96.dp

private const val MIN_SPEED_KMH = 0
private const val MAX_SPEED_KMH = 130
private const val SPEED_SEGMENTS = 12

@Composable
fun ActiveRideScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onFinished: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ActiveRideViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Only the visual state of S07a; the status of the request is in the ViewModel
    var confirming by rememberSaveable { mutableStateOf(false) }

    OpenUrlEffect((uiState as? ActiveRideUiState.Success)?.routeUrl, viewModel::onRouteOpened, viewModel::onRouteFailed)

    // GPS as on Home: MapLibre collects only with permission and while the screen is started
    val locationState = rememberLocationState()
    val settingsLauncher = rememberSystemSettingsLauncher()
    val permission = locationState.permission.toPermissionState()
    val locationIssue = locationState.permission.toRideLocationIssue()
    var awaitingPermission by rememberSaveable { mutableStateOf(false) }
    var showLocationSettings by rememberSaveable { mutableStateOf(false) }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    val riding = uiState.let { it is ActiveRideUiState.Success && it.result == null }
    // Distance and driving behaviour need the GPS, so the ride asks once per visit; never when the system no longer asks
    LaunchedEffect(riding, permission) {
        val canAsk = permission != LocationPermissionState.Granted && permission != LocationPermissionState.Blocked
        if (riding && !permissionAsked && canAsk) {
            permissionAsked = true
            locationState.requestPermission()
        }
    }
    // As on Home: whether the system still asks is only known after a request
    LaunchedEffect(permission) {
        if (permission == LocationPermissionState.CanAsk) return@LaunchedEffect
        if (permission == LocationPermissionState.Blocked && awaitingPermission) showLocationSettings = true
        awaitingPermission = false
    }
    LaunchedEffect(locationIssue) {
        if (locationIssue == null) showLocationSettings = false
    }
    fun onAllowLocation() {
        // MapLibre does not ask again when an approximate location is granted
        if (permission == LocationPermissionState.Granted || permission == LocationPermissionState.Blocked) {
            showLocationSettings = true
        } else {
            awaitingPermission = true
            locationState.requestPermission()
        }
    }
    // Also on riding: a fix that arrives while the ride is still loading is ignored, and a parked car may not get a new one
    LaunchedEffect(locationState.lastLocation, riding) {
        locationState.lastLocation?.let {
            viewModel.onLocation(it.position.latitude, it.position.longitude, it.horizontalAccuracy?.inMeters, it.distancePerSecond?.inMeters, it.measuredAt)
        }
    }

    ActiveRideContent(
        uiState = uiState,
        locationIssue = locationIssue,
        onAllowLocation = ::onAllowLocation,
        onRoute = viewModel::onRoute,
        onFinishClick = {
            viewModel.onFinishDialogOpened()
            confirming = true
        },
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )

    val success = uiState as? ActiveRideUiState.Success ?: return
    val result = success.result
    if (result != null) {
        ResultDialog(
            result = result,
            onClose = {
                viewModel.onNavigated()
                onFinished()
            }
        )
    } else if (confirming) {
        FinishDialog(
            distanceM = success.stats.distanceM,
            summary = success.summary,
            locationIssue = locationIssue,
            onAllowLocation = ::onAllowLocation,
            status = success.finishStatus,
            onConfirm = viewModel::onConfirmFinish,
            onCancel = {
                if (success.finishStatus != SubmitStatus.Loading) {
                    confirming = false
                    viewModel.onFinishDialogClosed()
                }
            }
        )
    }
    // After the finish dialog, so it opens on top of it
    if (showLocationSettings && locationIssue != null) {
        AppDialog(onDismissRequest = { showLocationSettings = false }) {
            PermissionOffContent(
                title = stringResource(locationIssue.settingsTitle),
                text = stringResource(locationIssue.settingsText),
                canOpenSettings = settingsLauncher.canOpenApplicationSettings,
                onClose = { showLocationSettings = false },
                onOpenSettings = {
                    showLocationSettings = false
                    settingsLauncher.openApplicationSettings()
                }
            )
        }
    }
}

@Composable
fun ActiveRideContent(
    uiState: ActiveRideUiState,
    locationIssue: RideLocationIssue?,
    onAllowLocation: () -> Unit,
    onRoute: () -> Unit,
    onFinishClick: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.my_reservations_active_ride), NavigationTab.Rides, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            ActiveRideUiState.Loading -> LoadingIndicator(bodyModifier)
            is ActiveRideUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            ActiveRideUiState.NoActiveRide -> EmptyText(stringResource(Res.string.active_ride_none), bodyModifier)
            is ActiveRideUiState.Success -> ActiveRideBody(uiState, locationIssue, onAllowLocation, onRoute, onFinishClick, bodyModifier)
        }
    }
}

@Composable
private fun ActiveRideBody(
    uiState: ActiveRideUiState.Success,
    locationIssue: RideLocationIssue?,
    onAllowLocation: () -> Unit,
    onRoute: () -> Unit,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val stats = uiState.stats

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        locationIssue?.let { LocationIssueNotice(it, onAllowLocation) }
        Text(
            text = stringResource(Res.string.active_ride_keep_open),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SpeedCard(stats.speedKmh)
        StatRow(
            firstLabel = stringResource(Res.string.active_ride_stat_driving_time),
            firstValue = formatDuration(stats.drivingTime),
            secondLabel = stringResource(Res.string.active_ride_stat_total_time),
            secondValue = formatDuration(stats.totalTime)
        )
        StatRow(
            firstLabel = stringResource(Res.string.active_ride_stat_distance),
            firstValue = stringResource(Res.string.distance_km, formatDecimal(stats.distanceM / 1000.0, 1, separator)),
            secondLabel = stringResource(Res.string.active_ride_stat_avg_speed),
            secondValue = stringResource(Res.string.active_ride_speed_value, stats.avgSpeedKmh)
        )
        SectionHeader(stringResource(Res.string.active_ride_finish), Modifier.padding(top = 8.dp))
        RideCard(uiState.ride)
        SecondaryButton(
            text = stringResource(Res.string.my_reservations_route),
            onClick = onRoute,
            modifier = Modifier.fillMaxWidth(),
            enabled = uiState.routeStatus != SubmitStatus.Loading
        )
        SubmitFeedback(uiState.routeStatus, Modifier.align(Alignment.CenterHorizontally))
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish),
            onClick = onFinishClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LocationIssueNotice(issue: RideLocationIssue, onAllowLocation: () -> Unit, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text(
            text = stringResource(issue.message),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.errorText
        )
        SecondaryButton(stringResource(Res.string.active_ride_location_allow), onAllowLocation, Modifier.fillMaxWidth())
    }
}

@Composable
private fun SpeedCard(speedKmh: Int, modifier: Modifier = Modifier) {
    val filled = ceil(speedKmh.coerceIn(MIN_SPEED_KMH, MAX_SPEED_KMH) * SPEED_SEGMENTS / MAX_SPEED_KMH.toDouble()).toInt()

    DetailCard(title = null, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = AppIcons.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(64.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = speedKmh.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = stringResource(Res.string.active_ride_speed_unit),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.alignByBaseline()
                )
            }
            SpeedBar(filled)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = MIN_SPEED_KMH.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MAX_SPEED_KMH.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpeedBar(filledSegments: Int, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { }
    ) {
        repeat(SPEED_SEGMENTS) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(16.dp)
                    .background(
                        if (index < filledSegments) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
private fun RideCard(ride: ActiveRideDetails, modifier: Modifier = Modifier) {
    val end = ride.reservationEnd

    DetailCard(title = null, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = ride.carName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = ride.licensePlate,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = stringResource(
                Res.string.active_ride_started_until,
                formatTime(ride.startedAt),
                end.date.day,
                monthName(end.date),
                formatTime(end.time)
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(Res.string.active_ride_park_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FinishDialog(
    distanceM: Int,
    summary: ActiveRideSummary,
    locationIssue: RideLocationIssue?,
    onAllowLocation: () -> Unit,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onCancel, modifier = modifier) {
        FinishDialogContent(distanceM, summary, locationIssue, onAllowLocation, status, onConfirm, onCancel)
    }
}

@Composable
private fun ColumnScope.FinishDialogContent(
    distanceM: Int,
    summary: ActiveRideSummary,
    locationIssue: RideLocationIssue?,
    onAllowLocation: () -> Unit,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val decimal = stringResource(Res.string.decimal_separator)
    val grouping = stringResource(Res.string.grouping_separator)

    DialogTitle(stringResource(Res.string.active_ride_finish))
    Text(
        text = stringResource(Res.string.active_ride_measured),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(
        label = stringResource(Res.string.active_ride_stat_distance),
        value = stringResource(Res.string.active_ride_distance_m, formatDecimal(distanceM.toDouble(), 0, decimal, grouping))
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_acceleration),
        value = stringResource(Res.string.active_ride_acceleration_value, formatDecimal(summary.avgAcceleration, 1, decimal))
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_deceleration),
        value = stringResource(Res.string.active_ride_acceleration_value, formatDecimal(summary.avgDeceleration, 1, decimal))
    )
    val latitude = summary.latitude
    val longitude = summary.longitude
    val hasLocation = latitude != null && longitude != null
    if (latitude != null && longitude != null) {
        DetailRow(
            label = stringResource(Res.string.active_ride_parking_spot),
            value = stringResource(Res.string.active_ride_coordinates, formatDecimal(latitude, 4, "."), formatDecimal(longitude, 4, "."))
        )
    } else if (locationIssue != null) {
        LocationIssueNotice(locationIssue, onAllowLocation)
    } else {
        Text(
            text = stringResource(Res.string.active_ride_no_location),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    SubmitFeedback(status)
    val idle = status != SubmitStatus.Loading
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.dialog_cancel),
            onClick = onCancel,
            enabled = idle,
            modifier = Modifier.weight(1f)
        )
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish_confirm),
            onClick = onConfirm,
            enabled = idle && hasLocation,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun ResultDialog(result: FinishedRideResult, onClose: () -> Unit, modifier: Modifier = Modifier) {
    AppDialog(onDismissRequest = onClose, modifier = modifier) {
        ResultDialogContent(result, onClose)
    }
}

@Composable
private fun ColumnScope.ResultDialogContent(result: FinishedRideResult, onClose: () -> Unit) {
    val decimal = stringResource(Res.string.decimal_separator)

    DialogTitle(stringResource(Res.string.active_ride_finished))
    HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(stringResource(Res.string.reservation_car), result.carName, labelWidth = DialogLabelWidth)
    DetailRow(stringResource(Res.string.active_ride_ended_at), formatWeekdayDateTime(result.endTime), labelWidth = DialogLabelWidth)
    DetailRow(label = stringResource(Res.string.reservation_status), labelWidth = DialogLabelWidth) {
        Chip(stringResource(Res.string.my_reservations_status_completed), emphasized = true)
    }
    DetailRow(
        label = stringResource(Res.string.active_ride_stat_distance),
        value = stringResource(Res.string.distance_km, formatDecimal(result.distanceM / 1000.0, 1, decimal)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(label = stringResource(Res.string.active_ride_bonus_points), labelWidth = DialogLabelWidth) {
        Text(
            text = stringResource(Res.string.active_ride_bonus_value, result.bonusPoints),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.common_close),
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(0.5f)
        )
    }
}

@Composable
private fun ActiveRidePreview(uiState: ActiveRideUiState, modifier: Modifier = Modifier, locationIssue: RideLocationIssue? = null) {
    ActiveRideContent(
        uiState = uiState,
        locationIssue = locationIssue,
        onAllowLocation = { },
        onRoute = { },
        onFinishClick = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = ActiveRideUiState.Success(
    rideId = 1,
    carId = 1,
    ride = SampleRides.details,
    stats = SampleRides.stats,
    summary = SampleRides.summary
)

@Preview(widthDp = 1920, heightDp = 824)
@Composable
private fun ActiveRideScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            ActiveRidePreview(previewState, phone)
            ActiveRidePreview(previewState, phone, RideLocationIssue.NoAccess)
            ActiveRidePreview(ActiveRideUiState.NoActiveRide, phone)
            ActiveRidePreview(ActiveRideUiState.Loading, phone)
            ActiveRidePreview(ActiveRideUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun ActiveRideFinishDialogPreview() {
    val statuses = listOf(SubmitStatus.Idle, SubmitStatus.Loading, SubmitStatus.Error(Res.string.active_ride_error_finish))

    CarSharingTheme {
        PhonePreviewRow { phone ->
            statuses.forEach { status ->
                DialogPreviewFrame(phone) {
                    FinishDialogContent(SampleRides.stats.distanceM, SampleRides.summary, locationIssue = null, onAllowLocation = { }, status, onConfirm = { }, onCancel = { })
                }
            }
        }
    }
}

@Preview
@Composable
private fun ActiveRideResultDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame { ResultDialogContent(SampleRides.result, onClose = { }) }
    }
}
