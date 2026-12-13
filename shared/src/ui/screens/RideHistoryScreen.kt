package nl.carsharing.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleRides
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.RideHistoryUiState
import nl.carsharing.app.ui.viewmodels.RideHistoryViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val DialogLabelWidth = 128.dp

@Composable
fun RideHistoryScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: RideHistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Only the visual state of the details dialog; S09a shows the same ride, so no request
    var selectedRideId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selectedRide = (uiState as? RideHistoryUiState.Success)?.rides?.find { it.id == selectedRideId }

    RideHistoryContent(
        uiState = uiState,
        onRideClick = { selectedRideId = it },
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )

    selectedRide?.let { ride ->
        AppDialog(onDismissRequest = { selectedRideId = null }) {
            RideDetailsDialogContent(ride, onClose = { selectedRideId = null })
        }
    }
}

@Composable
fun RideHistoryContent(
    uiState: RideHistoryUiState,
    onRideClick: (Int) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val grouping = stringResource(Res.string.grouping_separator)

    ScreenScaffold(stringResource(Res.string.ride_history_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            RideHistoryUiState.Loading -> LoadingIndicator(bodyModifier)
            is RideHistoryUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            RideHistoryUiState.Empty, is RideHistoryUiState.Success -> {
                val rides = (uiState as? RideHistoryUiState.Success)?.rides.orEmpty()
                val totalKm = ((uiState as? RideHistoryUiState.Success)?.totalDistanceM ?: 0) / 1000.0

                LazyColumn(
                    contentPadding = ScreenContentPadding,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = bodyModifier
                ) {
                    item(key = "stats") {
                        StatRow(
                            firstLabel = stringResource(Res.string.ride_history_stat_rides),
                            firstValue = rides.size.toString(),
                            secondLabel = stringResource(Res.string.ride_history_stat_total_distance),
                            secondValue = stringResource(Res.string.distance_km, formatDecimal(totalKm, 0, separator, grouping))
                        )
                    }
                    item(key = "section") {
                        SectionHeader(stringResource(Res.string.ride_history_section), Modifier.padding(top = 8.dp))
                    }
                    if (rides.isEmpty()) {
                        item(key = "empty") { EmptyText(stringResource(Res.string.ride_history_empty)) }
                    }
                    items(rides, key = { it.id }) { ride ->
                        RideHistoryCard(ride, onClick = { onRideClick(ride.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RideHistoryCard(ride: RideHistoryItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val separator = stringResource(Res.string.decimal_separator)
    val distance = stringResource(Res.string.distance_km, formatDecimal(ride.distanceM / 1000.0, 1, separator))

    PhotoListRow(onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = ride.carName.ifBlank { stringResource(Res.string.car_unknown) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Chip(stringResource(Res.string.active_ride_bonus_value, ride.bonusPoints), emphasized = true)
        }
        RideInfoLine(AppIcons.DateRange, formatWeekdayDate(ride.start.date))
        RideInfoLine(
            AppIcons.Schedule,
            stringResource(Res.string.ride_history_time_range, formatTime(ride.start.time), formatTime(ride.end.time))
        )
        RideInfoLine(
            AppIcons.LocationOn,
            stringResource(Res.string.ride_history_distance_duration, distance, formatDurationText(ride.duration)),
            muted = true
        )
    }
}

@Composable
private fun RideInfoLine(icon: ImageVector, text: String, muted: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ColumnScope.RideDetailsDialogContent(ride: RideHistoryItem, onClose: () -> Unit) {
    val separator = stringResource(Res.string.decimal_separator)

    DialogTitle(stringResource(Res.string.ride_history_details))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = ride.carName.ifBlank { stringResource(Res.string.car_unknown) },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = ride.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Chip(stringResource(Res.string.my_reservations_status_completed), emphasized = true)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    DetailRow(
        label = stringResource(Res.string.ride_history_date_label),
        value = formatWeekdayDate(ride.start.date),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.ride_history_time_label),
        value = stringResource(Res.string.ride_history_time_range, formatTime(ride.start.time), formatTime(ride.end.time)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.ride_history_duration_label),
        value = formatDurationText(ride.duration),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_stat_distance),
        value = stringResource(Res.string.distance_km, formatDecimal(ride.distanceM / 1000.0, 1, separator)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_stat_avg_speed),
        value = stringResource(Res.string.active_ride_speed_value, ride.avgSpeedKmh),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_acceleration),
        value = stringResource(Res.string.active_ride_acceleration_value, formatDecimal(ride.avgAcceleration, 1, separator)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.active_ride_avg_deceleration),
        value = stringResource(Res.string.active_ride_acceleration_value, formatDecimal(ride.avgDeceleration, 1, separator)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(label = stringResource(Res.string.active_ride_bonus_points), labelWidth = DialogLabelWidth) {
        Text(
            text = stringResource(Res.string.active_ride_bonus_value, ride.bonusPoints),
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
private fun RideHistoryPreview(uiState: RideHistoryUiState, modifier: Modifier = Modifier) {
    RideHistoryContent(
        uiState = uiState,
        onRideClick = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = RideHistoryUiState.Success(SampleRides.history)

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun RideHistoryScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            RideHistoryPreview(previewState, phone)
            RideHistoryPreview(RideHistoryUiState.Empty, phone)
            RideHistoryPreview(RideHistoryUiState.Loading, phone)
            RideHistoryPreview(RideHistoryUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview
@Composable
private fun RideDetailsDialogPreview() {
    CarSharingTheme {
        DialogPreviewFrame { RideDetailsDialogContent(SampleRides.history.first(), onClose = { }) }
    }
}
