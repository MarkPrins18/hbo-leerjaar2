package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.time.Duration
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.active_ride_acceleration_value
import nl.carsharing.app.resources.active_ride_avg_acceleration
import nl.carsharing.app.resources.active_ride_avg_deceleration
import nl.carsharing.app.resources.active_ride_bonus_points
import nl.carsharing.app.resources.active_ride_bonus_value
import nl.carsharing.app.resources.active_ride_speed_value
import nl.carsharing.app.resources.active_ride_stat_avg_speed
import nl.carsharing.app.resources.active_ride_stat_distance
import nl.carsharing.app.resources.decimal_separator
import nl.carsharing.app.resources.distance_km
import nl.carsharing.app.resources.grouping_separator
import nl.carsharing.app.resources.my_reservations_months
import nl.carsharing.app.resources.my_reservations_status_completed
import nl.carsharing.app.resources.my_reservations_weekdays
import nl.carsharing.app.resources.reservation_close
import nl.carsharing.app.resources.ride_history_date
import nl.carsharing.app.resources.ride_history_date_label
import nl.carsharing.app.resources.ride_history_details
import nl.carsharing.app.resources.ride_history_distance_duration
import nl.carsharing.app.resources.ride_history_duration_hours
import nl.carsharing.app.resources.ride_history_duration_label
import nl.carsharing.app.resources.ride_history_duration_minutes
import nl.carsharing.app.resources.ride_history_empty
import nl.carsharing.app.resources.ride_history_section
import nl.carsharing.app.resources.ride_history_stat_rides
import nl.carsharing.app.resources.ride_history_stat_total_distance
import nl.carsharing.app.resources.ride_history_time_label
import nl.carsharing.app.resources.ride_history_time_range
import nl.carsharing.app.resources.ride_history_title
import nl.carsharing.app.ui.components.AppDialog
import nl.carsharing.app.ui.components.AppDialogFrame
import nl.carsharing.app.ui.components.Chip
import nl.carsharing.app.ui.components.DetailRow
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.components.PhotoListRow
import nl.carsharing.app.ui.components.ScreenScaffold
import nl.carsharing.app.ui.components.SecondaryButton
import nl.carsharing.app.ui.components.SectionHeader
import nl.carsharing.app.ui.components.StatRow
import nl.carsharing.app.ui.formatDecimal
import nl.carsharing.app.ui.formatTime
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.DateRange
import nl.carsharing.app.ui.icons.LocationOn
import nl.carsharing.app.ui.icons.Schedule
import nl.carsharing.app.ui.theme.CarSharingTheme
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

private val DialogLabelWidth = 128.dp

/**
 * S09: the completed rides of the logged-in user, with the details dialog S09a. State lives in
 * [RideHistoryViewModel], which survives rotation; [onBack] is for the navigation layer (back to S08).
 */
@Composable
fun RideHistoryScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: RideHistoryViewModel = viewModel { RideHistoryViewModel() }
) {
    val state by viewModel.state.collectAsState()

    RideHistoryContent(
        state = state,
        modifier = modifier,
        onRideClick = viewModel::onRideClick,
        onDismissDetails = viewModel::dismissDetails,
        onBack = onBack,
        onTabClick = onTabClick
    )
}

@Composable
fun RideHistoryContent(
    state: RideHistoryUiState,
    modifier: Modifier = Modifier,
    onRideClick: (Int) -> Unit = { },
    onDismissDetails: () -> Unit = { },
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    val separator = stringResource(Res.string.decimal_separator)
    val grouping = stringResource(Res.string.grouping_separator)
    val weekdays = stringArrayResource(Res.array.my_reservations_weekdays)
    val months = stringArrayResource(Res.array.my_reservations_months)
    val totalKm = state.totalDistanceM / 1000.0

    Box(modifier) {
        ScreenScaffold(
            title = stringResource(Res.string.ride_history_title),
            selectedTab = NavigationTab.Account,
            onTabClick = onTabClick,
            onBack = onBack
        ) { contentModifier ->
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = contentModifier
            ) {
                item(key = "stats") {
                    StatRow(
                        firstLabel = stringResource(Res.string.ride_history_stat_rides),
                        firstValue = state.rides.size.toString(),
                        secondLabel = stringResource(Res.string.ride_history_stat_total_distance),
                        secondValue = stringResource(Res.string.distance_km, formatDecimal(totalKm, 0, separator, grouping))
                    )
                }
                item(key = "section") {
                    SectionHeader(stringResource(Res.string.ride_history_section), Modifier.padding(top = 8.dp))
                }
                if (state.rides.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(Res.string.ride_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                items(state.rides, key = { it.id }) { ride ->
                    RideHistoryCard(ride, weekdays, months, onClick = { onRideClick(ride.id) })
                }
            }
        }

        state.selectedRide?.let { ride ->
            AppDialog(onDismissRequest = onDismissDetails) {
                RideDetailsDialogContent(ride, weekdays, months, onClose = onDismissDetails)
            }
        }
    }
}

@Composable
private fun RideHistoryCard(
    ride: RideHistoryItem,
    weekdays: List<String>,
    months: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val distance = stringResource(Res.string.distance_km, formatDecimal(ride.distanceM / 1000.0, 1, separator))

    PhotoListRow(onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = ride.carName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Chip(stringResource(Res.string.active_ride_bonus_value, ride.bonusPoints), emphasized = true)
        }
        RideInfoLine(AppIcons.DateRange, formatRideDate(ride, weekdays, months))
        RideInfoLine(
            AppIcons.Schedule,
            stringResource(Res.string.ride_history_time_range, formatTime(ride.start.time), formatTime(ride.end.time))
        )
        RideInfoLine(
            AppIcons.LocationOn,
            stringResource(Res.string.ride_history_distance_duration, distance, formatRideDuration(ride.duration)),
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
private fun ColumnScope.RideDetailsDialogContent(
    ride: RideHistoryItem,
    weekdays: List<String>,
    months: List<String>,
    onClose: () -> Unit
) {
    val separator = stringResource(Res.string.decimal_separator)

    Text(
        text = stringResource(Res.string.ride_history_details),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = ride.carName,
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
        value = formatRideDate(ride, weekdays, months),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.ride_history_time_label),
        value = stringResource(Res.string.ride_history_time_range, formatTime(ride.start.time), formatTime(ride.end.time)),
        labelWidth = DialogLabelWidth
    )
    DetailRow(
        label = stringResource(Res.string.ride_history_duration_label),
        value = formatRideDuration(ride.duration),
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

/** [weekdays] starts on Monday and [months] on January, matching the ordinals of the enums. */
@Composable
private fun formatRideDate(ride: RideHistoryItem, weekdays: List<String>, months: List<String>): String {
    val date = ride.start.date
    return stringResource(
        Res.string.ride_history_date,
        weekdays[date.dayOfWeek.ordinal],
        date.day,
        months[date.month.ordinal],
        date.year
    )
}

@Composable
private fun formatRideDuration(duration: Duration): String {
    val hours = duration.inWholeHours.toInt()
    val minutes = (duration.inWholeMinutes % 60).toInt()
    return if (hours == 0) {
        stringResource(Res.string.ride_history_duration_minutes, minutes)
    } else {
        stringResource(Res.string.ride_history_duration_hours, hours, minutes)
    }
}

@Preview
@Composable
private fun RideHistoryScreenPreview() {
    CarSharingTheme {
        RideHistoryContent(state = RideHistoryUiState(sampleRideHistory))
    }
}

@Composable
private fun DialogPreviewFrame(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)), Alignment.Center) {
        AppDialogFrame(content = content)
    }
}

@Composable
private fun RideDetailsPreviewContent(ride: RideHistoryItem) {
    DialogPreviewFrame {
        RideDetailsDialogContent(
            ride = ride,
            weekdays = stringArrayResource(Res.array.my_reservations_weekdays),
            months = stringArrayResource(Res.array.my_reservations_months),
            onClose = { }
        )
    }
}

@Preview
@Composable
private fun RideDetailsDialogPreview() {
    CarSharingTheme {
        RideDetailsPreviewContent(sampleRideHistory.first())
    }
}

@Preview
@Composable
private fun RideDetailsLongRideDialogPreview() {
    CarSharingTheme {
        RideDetailsPreviewContent(sampleRideHistory[1])
    }
}

@Preview
@Composable
private fun RideHistoryEmptyPreview() {
    CarSharingTheme {
        RideHistoryContent(state = RideHistoryUiState())
    }
}

@Preview(fontScale = 2f)
@Composable
private fun RideHistoryLargeFontPreview() {
    CarSharingTheme {
        RideHistoryContent(state = RideHistoryUiState(listOf(sampleRideHistory.first().copy(carName = "Volkswagen Transporter Kombi Lang"))))
    }
}

@Preview(fontScale = 2f)
@Composable
private fun RideDetailsLargeFontDialogPreview() {
    CarSharingTheme {
        RideDetailsPreviewContent(sampleRideHistory.first().copy(carName = "Volkswagen Transporter Kombi Lang"))
    }
}

@Preview
@Composable
private fun RideHistoryDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        RideHistoryContent(state = RideHistoryUiState(sampleRideHistory))
    }
}

@Preview
@Composable
private fun RideDetailsDialogDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        RideDetailsPreviewContent(sampleRideHistory.first())
    }
}
