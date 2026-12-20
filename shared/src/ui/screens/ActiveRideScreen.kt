package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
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
    // The parking spot sent when finishing (the server parks the car there)
    val deviceLocation = rememberDeviceLocation()
    val uriHandler = LocalUriHandler.current
    val locationKnown = deviceLocation.position != null
    LaunchedEffect(locationKnown) {
        if (locationKnown) viewModel.onLocationKnown()
    }

    val routeUrl = (uiState as? ActiveRideUiState.Success)?.routeUrl
    LaunchedEffect(routeUrl) {
        if (routeUrl != null) {
            try {
                uriHandler.openUri(routeUrl)
            } catch (e: Exception) {
                // No app can open the link; the button stays usable
            }
            viewModel.onRouteOpened()
        }
    }

    ActiveRideContent(
        uiState = uiState,
        onRouteClick = viewModel::onRoute,
        onFinishClick = {
            deviceLocation.requestPermission()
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
            onDismiss = {
                viewModel.onNavigated()
                onFinished()
            }
        )
    } else if (confirming) {
        FinishDialog(
            distanceM = success.stats.distanceM,
            summary = success.summary,
            parkingSpot = deviceLocation.position,
            status = success.finishStatus,
            onConfirm = { viewModel.onConfirmFinish(deviceLocation.position) },
            onDismiss = {
                if (success.finishStatus != SubmitStatus.Loading) {
                    confirming = false
                    viewModel.onFinishDialogClosed()
                }
            }
        )
    }
}

@Composable
fun ActiveRideContent(
    uiState: ActiveRideUiState,
    onRouteClick: () -> Unit,
    onFinishClick: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.ride_in_progress), NavigationTab.Rides, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            ActiveRideUiState.Loading -> LoadingIndicator(bodyModifier)
            is ActiveRideUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            ActiveRideUiState.Empty -> EmptyText(stringResource(Res.string.active_ride_none), bodyModifier)
            is ActiveRideUiState.Success -> ActiveRideBody(uiState, onRouteClick, onFinishClick, bodyModifier)
        }
    }
}

@Composable
private fun ActiveRideBody(
    uiState: ActiveRideUiState.Success,
    onRouteClick: () -> Unit,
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
        SpeedCard(stats.speedKmh)
        StatRow(
            firstLabel = stringResource(Res.string.active_ride_stat_driving_time),
            firstValue = formatDuration(stats.drivingTime),
            secondLabel = stringResource(Res.string.active_ride_stat_total_time),
            secondValue = formatDuration(stats.totalTime)
        )
        StatRow(
            firstLabel = stringResource(Res.string.distance),
            firstValue = stringResource(Res.string.distance_km, formatDecimal(stats.distanceM / 1000.0, 1, separator)),
            secondLabel = stringResource(Res.string.active_ride_stat_avg_speed),
            secondValue = stringResource(Res.string.unit_km_per_hour, stats.avgSpeedKmh)
        )
        SectionHeader(stringResource(Res.string.active_ride_finish), Modifier.padding(top = 8.dp))
        RideCard(uiState.ride)
        SecondaryButton(
            text = stringResource(Res.string.route),
            onClick = onRouteClick,
            enabled = uiState.routeStatus != SubmitStatus.Loading,
            modifier = Modifier.fillMaxWidth()
        )
        SubmitFeedback(uiState.routeStatus)
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish),
            onClick = onFinishClick,
            modifier = Modifier.fillMaxWidth()
        )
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
private fun RideCard(ride: ActiveRideDetail, modifier: Modifier = Modifier) {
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
private fun FinishDialog(
    distanceM: Int,
    summary: ActiveRideSummary,
    parkingSpot: GeoPoint?,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onDismiss, modifier = modifier) {
        FinishDialogContent(distanceM, summary, parkingSpot, status, onConfirm, onDismiss)
    }
}

@Composable
private fun ColumnScope.FinishDialogContent(
    distanceM: Int,
    summary: ActiveRideSummary,
    parkingSpot: GeoPoint?,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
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
        label = stringResource(Res.string.distance),
        value = stringResource(Res.string.active_ride_distance_m, formatDecimal(distanceM.toDouble(), 0, decimal, grouping))
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_acceleration),
        value = stringResource(Res.string.unit_m_per_s2, formatDecimal(summary.avgAcceleration, 1, decimal))
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_deceleration),
        value = stringResource(Res.string.unit_m_per_s2, formatDecimal(summary.avgDeceleration, 1, decimal))
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_parking_spot),
        value = parkingSpot?.let {
            stringResource(Res.string.coordinates, formatDecimal(it.latitude, 4, "."), formatDecimal(it.longitude, 4, "."))
        } ?: stringResource(Res.string.active_ride_location_unknown)
    )
    SubmitFeedback(status)
    val idle = status != SubmitStatus.Loading
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.common_cancel),
            onClick = onDismiss,
            enabled = idle,
            modifier = Modifier.weight(1f)
        )
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish_confirm),
            onClick = onConfirm,
            enabled = idle,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ResultDialog(result: FinishedRideResult, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AppDialog(onDismissRequest = onDismiss, modifier = modifier) {
        ResultDialogContent(result, onDismiss)
    }
}

@Composable
private fun ColumnScope.ResultDialogContent(result: FinishedRideResult, onDismiss: () -> Unit) {
    val decimal = stringResource(Res.string.decimal_separator)

    DialogTitle(stringResource(Res.string.active_ride_finished))
    HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(stringResource(Res.string.car), result.carName, labelWidth = DialogLabelWidth)
    DetailRow(stringResource(Res.string.active_ride_ended_at), formatWeekdayDateTime(result.endTime), labelWidth = DialogLabelWidth)
    DetailRow(label = stringResource(Res.string.status), labelWidth = DialogLabelWidth) {
        Chip(stringResource(Res.string.status_completed), emphasized = true)
    }
    DetailRow(
        label = stringResource(Res.string.distance),
        value = stringResource(Res.string.distance_km, formatDecimal(result.distanceM / 1000.0, 1, decimal)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(label = stringResource(Res.string.bonus_points), labelWidth = DialogLabelWidth) {
        Text(
            text = stringResource(Res.string.bonus_points_amount, result.bonusPoints),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.common_close),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(0.5f)
        )
    }
}

@Composable
private fun ActiveRidePreview(uiState: ActiveRideUiState, modifier: Modifier = Modifier) {
    ActiveRideContent(
        uiState = uiState,
        onRouteClick = { },
        onFinishClick = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = ActiveRideUiState.Success(
    rideId = 1,
    carId = SampleCars.yaris.id,
    ride = SampleRides.details,
    stats = SampleRides.stats,
    summary = SampleRides.summary
)

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun ActiveRideScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            ActiveRidePreview(previewState, phone)
            ActiveRidePreview(ActiveRideUiState.Empty, phone)
            ActiveRidePreview(ActiveRideUiState.Loading, phone)
            ActiveRidePreview(ActiveRideUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun ActiveRideFinishDialogPreview() {
    val statuses = listOf(SubmitStatus.Idle, SubmitStatus.Loading, SubmitStatus.Error(Res.string.active_ride_error_conflict))

    CarSharingTheme {
        PhonePreviewRow { phone ->
            statuses.forEach { status ->
                DialogPreviewFrame(phone) {
                    FinishDialogContent(
                        SampleRides.stats.distanceM,
                        SampleRides.summary,
                        SampleRides.parkingSpot,
                        status,
                        onConfirm = { },
                        onDismiss = { }
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun ActiveRideResultDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame { ResultDialogContent(SampleRides.result, onDismiss = { }) }
    }
}
