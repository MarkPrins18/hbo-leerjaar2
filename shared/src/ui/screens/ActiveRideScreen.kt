package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.ceil
import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.active_ride_acceleration_value
import nl.carsharing.app.resources.active_ride_avg_acceleration
import nl.carsharing.app.resources.active_ride_avg_deceleration
import nl.carsharing.app.resources.active_ride_bonus_points
import nl.carsharing.app.resources.active_ride_bonus_value
import nl.carsharing.app.resources.active_ride_coordinates
import nl.carsharing.app.resources.active_ride_distance_m
import nl.carsharing.app.resources.active_ride_ended_at
import nl.carsharing.app.resources.active_ride_finish
import nl.carsharing.app.resources.active_ride_finish_confirm
import nl.carsharing.app.resources.active_ride_finished
import nl.carsharing.app.resources.active_ride_measured
import nl.carsharing.app.resources.active_ride_park_hint
import nl.carsharing.app.resources.active_ride_parking_spot
import nl.carsharing.app.resources.active_ride_speed_unit
import nl.carsharing.app.resources.active_ride_speed_value
import nl.carsharing.app.resources.active_ride_started_until
import nl.carsharing.app.resources.active_ride_stat_avg_speed
import nl.carsharing.app.resources.active_ride_stat_distance
import nl.carsharing.app.resources.active_ride_stat_driving_time
import nl.carsharing.app.resources.active_ride_stat_total_time
import nl.carsharing.app.resources.decimal_separator
import nl.carsharing.app.resources.distance_km
import nl.carsharing.app.resources.grouping_separator
import nl.carsharing.app.resources.my_reservations_active_ride
import nl.carsharing.app.resources.my_reservations_cancel
import nl.carsharing.app.resources.my_reservations_months
import nl.carsharing.app.resources.my_reservations_route
import nl.carsharing.app.resources.my_reservations_status_completed
import nl.carsharing.app.resources.reservation_car
import nl.carsharing.app.resources.reservation_close
import nl.carsharing.app.resources.reservation_status
import nl.carsharing.app.ui.components.AppDialog
import nl.carsharing.app.ui.components.AppDialogFrame
import nl.carsharing.app.ui.components.Chip
import nl.carsharing.app.ui.components.DateTimeFormat
import nl.carsharing.app.ui.components.DetailCard
import nl.carsharing.app.ui.components.DetailRow
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.components.PrimaryButton
import nl.carsharing.app.ui.components.ScreenContentPadding
import nl.carsharing.app.ui.components.ScreenScaffold
import nl.carsharing.app.ui.components.SecondaryButton
import nl.carsharing.app.ui.components.SectionHeader
import nl.carsharing.app.ui.components.StatRow
import nl.carsharing.app.ui.formatDecimal
import nl.carsharing.app.ui.formatTime
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Speed
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

private const val MAX_SPEED_KMH = 130
private const val SPEED_SEGMENTS = 12

/**
 * S07: the ride in progress, with the finish dialog S07a and the result dialog S07b. State lives in
 * [ActiveRideViewModel], which survives rotation; [onFinished] is for the navigation layer (back to S06).
 */
@Composable
fun ActiveRideScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onRoute: () -> Unit = { },
    onFinished: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ActiveRideViewModel = viewModel { ActiveRideViewModel() }
) {
    val state by viewModel.state.collectAsState()

    ActiveRideContent(
        state = state,
        modifier = modifier,
        onRoute = onRoute,
        onFinishClick = viewModel::onFinishClick,
        onConfirmFinish = viewModel::confirmFinish,
        onDismissFinish = viewModel::dismissFinishDialog,
        onCloseResult = {
            viewModel.dismissResult()
            onFinished()
        },
        onBack = onBack,
        onTabClick = onTabClick
    )
}

@Composable
fun ActiveRideContent(
    state: ActiveRideUiState,
    modifier: Modifier = Modifier,
    onRoute: () -> Unit = { },
    onFinishClick: () -> Unit = { },
    onConfirmFinish: () -> Unit = { },
    onDismissFinish: () -> Unit = { },
    onCloseResult: () -> Unit = { },
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    val separator = stringResource(Res.string.decimal_separator)
    val stats = state.stats

    Box(modifier) {
        ScreenScaffold(
            title = stringResource(Res.string.my_reservations_active_ride),
            selectedTab = NavigationTab.Rides,
            onTabClick = onTabClick,
            onBack = onBack
        ) { contentModifier ->
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = contentModifier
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
                SecondaryButton(
                    text = stringResource(Res.string.my_reservations_route),
                    onClick = onRoute,
                    modifier = Modifier.fillMaxWidth()
                )
                PrimaryButton(
                    text = stringResource(Res.string.active_ride_finish),
                    onClick = onFinishClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (state.showFinishDialog) {
            FinishDialog(stats.distanceM, state.summary, onCancel = onDismissFinish, onConfirm = onConfirmFinish)
        }
        state.result?.let { result ->
            ResultDialog(result, onClose = onCloseResult)
        }
    }
}

@Composable
private fun SpeedCard(speedKmh: Int, modifier: Modifier = Modifier) {
    val filled = ceil(speedKmh.coerceIn(0, MAX_SPEED_KMH) * SPEED_SEGMENTS / MAX_SPEED_KMH.toDouble()).toInt()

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
                    text = "0",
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
    val months = stringArrayResource(Res.array.my_reservations_months)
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
                months[end.date.month.ordinal],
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
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onCancel, modifier = modifier) {
        FinishDialogContent(distanceM, summary, onCancel, onConfirm)
    }
}

@Composable
private fun ColumnScope.FinishDialogContent(
    distanceM: Int,
    summary: ActiveRideSummary,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.my_reservations_cancel),
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        )
        PrimaryButton(
            text = stringResource(Res.string.active_ride_finish_confirm),
            onClick = onConfirm,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ResultDialog(result: FinishedRideResult, onClose: () -> Unit, modifier: Modifier = Modifier) {
    AppDialog(onDismissRequest = onClose, modifier = modifier) {
        ResultDialogContent(result, onClose)
    }
}

@Composable
private fun ColumnScope.ResultDialogContent(result: FinishedRideResult, onClose: () -> Unit) {
    val decimal = stringResource(Res.string.decimal_separator)
    val labelWidth = 96.dp

    DialogTitle(stringResource(Res.string.active_ride_finished))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(stringResource(Res.string.reservation_car), result.carName, labelWidth = labelWidth)
    DetailRow(stringResource(Res.string.active_ride_ended_at), DateTimeFormat.format(result.endTime), labelWidth = labelWidth)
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
private fun DialogTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )
}

/** Formats [value] as `h:mm`, like the ride times in the wireframe. */
private fun formatDuration(value: Duration): String =
    "${value.inWholeHours}:${(value.inWholeMinutes % 60).toString().padStart(2, '0')}"

@Preview
@Composable
private fun ActiveRideScreenPreview() {
    CarSharingTheme {
        ActiveRideContent(state = sampleActiveRideState)
    }
}

@Composable
private fun DialogPreviewFrame(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)), Alignment.Center) {
        AppDialogFrame(content = content)
    }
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
private fun ActiveRideResultDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame { ResultDialogContent(sampleActiveRideResult, onClose = { }) }
    }
}

@Preview
@Composable
private fun ActiveRideDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        ActiveRideContent(state = sampleActiveRideState)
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
