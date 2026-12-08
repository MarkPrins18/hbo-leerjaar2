package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.ActiveRideUiState
import nl.carsharing.app.ui.viewmodels.ActiveRideViewModel
import nl.carsharing.app.ui.viewmodels.FinishState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel


private val sampleActiveRideDetails = ActiveRideDetails(
    carName = "Toyota Yaris",
    licensePlate = "AB-123-C",
    startedAt = LocalTime(14, 5),
    reservationEnd = LocalDateTime(2026, 11, 21, 10, 0)
)

//remove placeholders until the sensors are connected (GPS/accelerometer); the server only gets the summary when finishing
private val sampleActiveRideStats = ActiveRideStats(
    speedKmh = 48,
    drivingTime = 52.minutes,
    totalTime = 75.minutes,
    distanceM = 42_300,
    avgSpeedKmh = 34
)

private val sampleActiveRideSummary = ActiveRideSummary(
    avgAcceleration = 1.4,
    avgDeceleration = 1.9,
    latitude = 51.5890,
    longitude = 4.7760
)

private val sampleActiveRideSuccess =ActiveRideUiState.Success(
    rideId = 1,
    ride = sampleActiveRideDetails,
    stats = sampleActiveRideStats,
    summary = sampleActiveRideSummary
)

private val sampleActiveRideResult = FinishedRideResult(
    carName = "Toyota Yaris",
    endTime = LocalDateTime(2026, 11, 20, 15, 20),
    distanceM = 42_300,
    bonusPoints = 12
)

private const val MIN_SPEED_KMH = 0
private const val MAX_SPEED_KMH = 130
private const val SPEED_SEGMENTS = 12

@Composable
fun ActiveRideScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onRoute: (() -> Unit)? = null,
    onFinished: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ActiveRideViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ActiveRideContent(
        uiState = uiState,
        onRoute = onRoute,
        onFinishClick = viewModel::onFinishClick,
        onConfirmFinish = viewModel::onConfirmFinish,
        onDismissFinish = viewModel::onDismissFinish,
        onCloseResult = {
            viewModel.onCloseResult()
            onFinished()
        },
        onRetry = viewModel::retry,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun ActiveRideContent(
    uiState: ActiveRideUiState,
    onRoute: (() -> Unit)?,
    onFinishClick: () -> Unit,
    onConfirmFinish: () -> Unit,
    onDismissFinish: () -> Unit,
    onCloseResult: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.my_reservations_active_ride), NavigationTab.Rides, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            ActiveRideUiState.Loading -> LoadingIndicator(bodyModifier)
            ActiveRideUiState.NoActiveRide -> EmptyText(stringResource(Res.string.active_ride_none), bodyModifier)
            is ActiveRideUiState.Error -> ErrorView(stringResource(uiState.message), onRetry, bodyModifier)
            is ActiveRideUiState.Success -> ActiveRideBody(
                state = uiState,
                onRoute = onRoute,
                onFinishClick = onFinishClick,
                onConfirmFinish = onConfirmFinish,
                onDismissFinish = onDismissFinish,
                onCloseResult = onCloseResult,
                modifier = bodyModifier
            )
        }
    }
}

@Composable
private fun ActiveRideBody(
    state: ActiveRideUiState.Success,
    onRoute: (() -> Unit)?,
    onFinishClick: () -> Unit,
    onConfirmFinish: () -> Unit,
    onDismissFinish: () -> Unit,
    onCloseResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val stats = state.stats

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
            firstLabel = stringResource(Res.string.active_ride_stat_distance),
            firstValue = stringResource(Res.string.distance_km, formatDecimal(stats.distanceM / 1000.0, 1, separator)),
            secondLabel = stringResource(Res.string.active_ride_stat_avg_speed),
            secondValue = stringResource(Res.string.active_ride_speed_value, stats.avgSpeedKmh)
        )
        SectionHeader(stringResource(Res.string.active_ride_finish), Modifier.padding(top = 8.dp))
        RideCard(state.ride)
        if (onRoute != null) {
            SecondaryButton(
                text = stringResource(Res.string.my_reservations_route),
                onClick = onRoute,
                modifier = Modifier.fillMaxWidth()
            )
        }
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish),
            onClick = onFinishClick,
            modifier = Modifier.fillMaxWidth()
        )
    }

    when (val finish = state.finish) {
        FinishState.Idle -> { }
        FinishState.Confirming, FinishState.Submitting, is FinishState.Failed -> AppDialog(onDismissRequest = onDismissFinish) {
            FinishDialogContent(
                distanceM = stats.distanceM,
                summary = state.summary,
                onCancel = onDismissFinish,
                onConfirm = onConfirmFinish,
                error = (finish as? FinishState.Failed)?.message,
                submitting = finish == FinishState.Submitting
            )
        }
        is FinishState.Done -> AppDialog(onDismissRequest = onCloseResult) {
            ResultDialogContent(finish.result, onClose = onCloseResult)
        }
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
                fontWeight = FontWeight.Bold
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
private fun ColumnScope.FinishDialogContent(
    distanceM: Int,
    summary: ActiveRideSummary,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    error: StringResource? = null,
    submitting: Boolean = false
) {
    val decimal = stringResource(Res.string.decimal_separator)
    val grouping = stringResource(Res.string.grouping_separator)

    DialogTitle(stringResource(Res.string.active_ride_finish))
    Text(
        text = stringResource(Res.string.active_ride_measured),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
    DetailRow(
        label = stringResource(Res.string.active_ride_parking_spot),
        value = stringResource(
            Res.string.active_ride_coordinates,
            formatDecimal(summary.latitude, 4, "."),
            formatDecimal(summary.longitude, 4, ".")
        )
    )
    error?.let { ErrorText(stringResource(it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.my_reservations_cancel),
            onClick = onCancel,
            enabled = !submitting,
            modifier = Modifier.weight(1f)
        )
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish_confirm),
            onClick = onConfirm,
            enabled = !submitting,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ColumnScope.ResultDialogContent(result: FinishedRideResult, onClose: () -> Unit) {
    val decimal = stringResource(Res.string.decimal_separator)
    val labelWidth = 96.dp

    DialogTitle(stringResource(Res.string.active_ride_finished))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(stringResource(Res.string.reservation_car), result.carName, labelWidth = labelWidth)
    DetailRow(stringResource(Res.string.active_ride_ended_at), formatWeekdayDateTime(result.endTime), labelWidth = labelWidth)
    DetailRow(label = stringResource(Res.string.reservation_status), labelWidth = labelWidth) {
        Chip(stringResource(Res.string.my_reservations_status_completed), emphasized = true)
    }
    DetailRow(
        label = stringResource(Res.string.active_ride_stat_distance),
        value = stringResource(Res.string.distance_km, formatDecimal(result.distanceM / 1000.0, 1, decimal)),
        labelWidth = labelWidth
    )
    DetailRow(label = stringResource(Res.string.active_ride_bonus_points), labelWidth = labelWidth) {
        Text(
            text = stringResource(Res.string.active_ride_bonus_value, result.bonusPoints),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.reservation_close),
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(0.5f)
        )
    }
}

@Composable
private fun ActiveRidePreviewContent(uiState: ActiveRideUiState, darkTheme: Boolean = false) {
    CarSharingTheme(darkTheme = darkTheme) {
        ActiveRideContent(
            uiState = uiState,
            onRoute = { },
            onFinishClick = { },
            onConfirmFinish = { },
            onDismissFinish = { },
            onCloseResult = { },
            onRetry = { },
            onBack = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun ActiveRideLoadingPreview() {
    ActiveRidePreviewContent(ActiveRideUiState.Loading)
}

@Preview
@Composable
private fun ActiveRideErrorPreview() {
    ActiveRidePreviewContent(ActiveRideUiState.Error(Res.string.load_error_network))
}

@Preview
@Composable
private fun ActiveRideNoActiveRidePreview() {
    ActiveRidePreviewContent(ActiveRideUiState.NoActiveRide)
}

@Preview
@Composable
private fun ActiveRideSuccessPreview() {
    ActiveRidePreviewContent(sampleActiveRideSuccess)
}

@Preview
@Composable
private fun ActiveRideSuccessDarkPreview() {
    ActiveRidePreviewContent(sampleActiveRideSuccess, darkTheme = true)
}

@Preview
@Composable
private fun ActiveRideFinishDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame {
            FinishDialogContent(sampleActiveRideStats.distanceM, sampleActiveRideSummary, onCancel = { }, onConfirm = { })
        }
    }
}

@Preview
@Composable
private fun ActiveRideFinishFailedDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame {
            FinishDialogContent(
                sampleActiveRideStats.distanceM, sampleActiveRideSummary, onCancel = { }, onConfirm = { },
                error = Res.string.active_ride_error_finish
            )
        }
    }
}

@Preview
@Composable
private fun ActiveRideResultDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame { ResultDialogContent(sampleActiveRideResult, onClose = { }) }
    }
}

@Preview
@Composable
private fun ActiveRideFinishDialogDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        DialogPreviewFrame {
            FinishDialogContent(sampleActiveRideStats.distanceM, sampleActiveRideSummary, onCancel = { }, onConfirm = { })
        }
    }
}

@Preview
@Composable
private fun ActiveRideResultDialogDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        DialogPreviewFrame { ResultDialogContent(sampleActiveRideResult, onClose = { }) }
    }
}
