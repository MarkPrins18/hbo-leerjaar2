package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.decimal_separator
import nl.carsharing.app.resources.my_reservations_active_ride
import nl.carsharing.app.resources.my_reservations_cancel
import nl.carsharing.app.resources.my_reservations_date_time
import nl.carsharing.app.resources.my_reservations_from
import nl.carsharing.app.resources.my_reservations_list
import nl.carsharing.app.resources.my_reservations_months
import nl.carsharing.app.resources.my_reservations_route
import nl.carsharing.app.resources.my_reservations_start_ride
import nl.carsharing.app.resources.my_reservations_started_at
import nl.carsharing.app.resources.my_reservations_status_active
import nl.carsharing.app.resources.my_reservations_status_cancelled
import nl.carsharing.app.resources.my_reservations_status_completed
import nl.carsharing.app.resources.my_reservations_status_confirmed
import nl.carsharing.app.resources.my_reservations_status_pending
import nl.carsharing.app.resources.my_reservations_total
import nl.carsharing.app.resources.my_reservations_until
import nl.carsharing.app.resources.my_reservations_view
import nl.carsharing.app.resources.my_reservations_weekdays
import nl.carsharing.app.resources.price_amount
import nl.carsharing.app.resources.tab_rides
import nl.carsharing.app.ui.components.BottomNavigationBar
import nl.carsharing.app.ui.components.Chip
import nl.carsharing.app.ui.components.DetailCard
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.components.PhotoListRow
import nl.carsharing.app.ui.components.SecondaryButton
import nl.carsharing.app.ui.components.SectionHeader
import nl.carsharing.app.ui.components.TitleBar
import nl.carsharing.app.ui.formatDecimal
import nl.carsharing.app.ui.formatTime
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.ArrowForward
import nl.carsharing.app.ui.icons.DateRange
import nl.carsharing.app.ui.icons.PlayArrow
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

enum class MyReservationStatus { Pending, Confirmed, Cancelled, Completed }

/**
 * A reservation of the logged-in user; [canStart] is true when a ride can be started now
 * (confirmed and inside the reserved period).
 */
data class MyReservationItem(
    val id: Int,
    val carName: String,
    val status: MyReservationStatus,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double,
    val canStart: Boolean = false
) {
    val isOpen: Boolean get() = status == MyReservationStatus.Pending || status == MyReservationStatus.Confirmed
}

data class MyActiveRide(val id: Int, val carName: String, val startedAt: LocalTime)

internal val sampleMyActiveRide = MyActiveRide(1, "Toyota Yaris", LocalTime(14, 5))

internal val sampleMyReservations = listOf(
    MyReservationItem(
        id = 1,
        carName = "Toyota Yaris",
        status = MyReservationStatus.Confirmed,
        start = LocalDateTime(2026, 11, 20, 10, 0),
        end = LocalDateTime(2026, 11, 21, 10, 0),
        totalPrice = 45.0,
        canStart = true
    ),
    MyReservationItem(
        id = 2,
        carName = "Tesla Model 3",
        status = MyReservationStatus.Confirmed,
        start = LocalDateTime(2026, 12, 2, 9, 0),
        end = LocalDateTime(2026, 12, 4, 18, 0),
        totalPrice = 158.0
    ),
    MyReservationItem(
        id = 3,
        carName = "Hyundai Nexo",
        status = MyReservationStatus.Cancelled,
        start = LocalDateTime(2026, 11, 9, 8, 0),
        end = LocalDateTime(2026, 11, 9, 17, 0),
        totalPrice = 65.0
    )
)

/**
 * S06: the reservations of the logged-in user and the ride in progress. State lives in
 * [MyReservationsViewModel], which survives rotation; [onCancel] is for the navigation layer.
 */
@Composable
fun MyReservationsScreen(
    modifier: Modifier = Modifier,
    onViewRide: (Int) -> Unit = { },
    onRoute: (Int) -> Unit = { },
    onStartRide: (Int) -> Unit = { },
    onCancel: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: MyReservationsViewModel = viewModel { MyReservationsViewModel() }
) {
    val state by viewModel.state.collectAsState()

    MyReservationsContent(
        activeRide = state.activeRide,
        reservations = state.reservations,
        onViewRide = onViewRide,
        onRoute = onRoute,
        onStartRide = onStartRide,
        onCancel = { id ->
            viewModel.cancel(id)
            onCancel(id)
        },
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun MyReservationsContent(
    activeRide: MyActiveRide?,
    reservations: List<MyReservationItem>,
    onViewRide: (Int) -> Unit,
    onRoute: (Int) -> Unit,
    onStartRide: (Int) -> Unit,
    onCancel: (Int) -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekdays = stringArrayResource(Res.array.my_reservations_weekdays)
    val months = stringArrayResource(Res.array.my_reservations_months)

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TitleBar(stringResource(Res.string.tab_rides))
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (activeRide != null) {
                item(key = "active-ride-header") { SectionHeader(stringResource(Res.string.my_reservations_active_ride)) }
                item(key = "active-ride") { ActiveRideCard(activeRide, onView = { onViewRide(activeRide.id) }) }
            }
            item(key = "reservations-header") {
                SectionHeader(stringResource(Res.string.my_reservations_list, reservations.size))
            }
            items(reservations, key = { it.id }) { reservation ->
                ReservationCard(
                    reservation = reservation,
                    weekdays = weekdays,
                    months = months,
                    onRoute = { onRoute(reservation.id) },
                    onStartRide = { onStartRide(reservation.id) },
                    onCancel = { onCancel(reservation.id) }
                )
            }
        }
        BottomNavigationBar(selectedTab = NavigationTab.Rides, onTabClick = onTabClick)
    }
}

@Composable
private fun ActiveRideCard(ride: MyActiveRide, onView: () -> Unit, modifier: Modifier = Modifier) {
    DetailCard(title = null, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = ride.carName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Chip(stringResource(Res.string.my_reservations_status_active), emphasized = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.my_reservations_started_at, formatTime(ride.startedAt)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            SecondaryButton(stringResource(Res.string.my_reservations_view), onView)
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: MyReservationItem,
    weekdays: List<String>,
    months: List<String>,
    onRoute: () -> Unit,
    onStartRide: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val start = formatReservationDateTime(reservation.start, weekdays, months)
    val end = formatReservationDateTime(reservation.end, weekdays, months)

    PhotoListRow(
        onClick = null,
        modifier = modifier,
        footer = if (reservation.isOpen) {
            { ReservationActions(reservation.canStart, onRoute, onStartRide, onCancel) }
        } else null
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = reservation.carName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            ReservationStatusChip(reservation.status)
        }
        DateLine(AppIcons.DateRange, start, stringResource(Res.string.my_reservations_from, start))
        DateLine(AppIcons.ArrowForward, end, stringResource(Res.string.my_reservations_until, end))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.price_amount, formatDecimal(reservation.totalPrice, 2, separator)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(stringResource(Res.string.my_reservations_total), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DateLine(icon: ImageVector, text: String, description: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ColumnScope.ReservationActions(
    canStart: Boolean,
    onRoute: () -> Unit,
    onStartRide: () -> Unit,
    onCancel: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(stringResource(Res.string.my_reservations_route), onRoute, Modifier.weight(1f))
        if (canStart) {
            SecondaryButton(stringResource(Res.string.my_reservations_start_ride), onStartRide, Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        SecondaryButton(stringResource(Res.string.my_reservations_cancel), onCancel, Modifier.weight(1f))
    }
}

@Composable
private fun ReservationStatusChip(status: MyReservationStatus, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val text = stringResource(
        when (status) {
            MyReservationStatus.Pending -> Res.string.my_reservations_status_pending
            MyReservationStatus.Confirmed -> Res.string.my_reservations_status_confirmed
            MyReservationStatus.Cancelled -> Res.string.my_reservations_status_cancelled
            MyReservationStatus.Completed -> Res.string.my_reservations_status_completed
        }
    )

    if (status == MyReservationStatus.Confirmed) {
        Chip(text, modifier, containerColor = colors.success, contentColor = colors.onSuccess)
    } else {
        Chip(text, modifier)
    }
}

/** [weekdays] starts on Monday and [months] on January, matching the ordinals of the enums. */
@Composable
private fun formatReservationDateTime(value: LocalDateTime, weekdays: List<String>, months: List<String>): String =
    stringResource(
        Res.string.my_reservations_date_time,
        weekdays[value.date.dayOfWeek.ordinal],
        value.date.day,
        months[value.date.month.ordinal],
        formatTime(value.time)
    )

@Preview
@Composable
private fun MyReservationsScreenPreview() {
    CarSharingTheme {
        MyReservationsContent(
            activeRide = sampleMyActiveRide,
            reservations = sampleMyReservations,
            onViewRide = { },
            onRoute = { },
            onStartRide = { },
            onCancel = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun MyReservationsNoActiveRidePreview() {
    CarSharingTheme {
        MyReservationsContent(
            activeRide = null,
            reservations = sampleMyReservations,
            onViewRide = { },
            onRoute = { },
            onStartRide = { },
            onCancel = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun MyReservationsDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        MyReservationsContent(
            activeRide = sampleMyActiveRide,
            reservations = sampleMyReservations,
            onViewRide = { },
            onRoute = { },
            onStartRide = { },
            onCancel = { },
            onTabClick = { }
        )
    }
}
