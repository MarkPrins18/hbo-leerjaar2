package nl.carsharing.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.MyReservationsUiState
import nl.carsharing.app.ui.viewmodels.MyReservationsViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val sampleMyActiveRide = MyActiveRide(1, "Toyota Yaris", LocalTime(14, 5))

private val sampleMyReservations = listOf(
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

@Composable
fun MyReservationsScreen(
    modifier: Modifier = Modifier,
    onViewRide: (Int) -> Unit = { },
    onStartRide: () -> Unit = { },
    onRoute: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: MyReservationsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Coming back (e.g. after a ride) shows fresh data
    LaunchedEffect(Unit) { viewModel.reload() }
    LaunchedEffect((uiState as? MyReservationsUiState.Success)?.rideStarted) {
        if ((uiState as? MyReservationsUiState.Success)?.rideStarted == true) {
            onStartRide()
            viewModel.onNavigated()
        }
    }

    MyReservationsContent(
        uiState = uiState,
        onViewRide = onViewRide,
        onRoute = onRoute,
        onStartRide = viewModel::onStartRide,
        onCancel = viewModel::onCancel,
        onActionErrorShown = viewModel::onActionErrorShown,
        onRetry = viewModel::refresh,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun MyReservationsContent(
    uiState: MyReservationsUiState,
    onViewRide: (Int) -> Unit,
    onRoute: (Int) -> Unit,
    onStartRide: (Int) -> Unit,
    onCancel: (Int) -> Unit,
    onActionErrorShown: () -> Unit,
    onRetry: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.tab_rides), NavigationTab.Rides, onTabClick, modifier) { bodyModifier ->
        when (uiState) {
            MyReservationsUiState.Loading -> LoadingIndicator(bodyModifier)
            MyReservationsUiState.Empty -> EmptyText(stringResource(Res.string.my_reservations_empty), bodyModifier)
            is MyReservationsUiState.Error -> ErrorView(stringResource(uiState.message), onRetry, bodyModifier)
            is MyReservationsUiState.Success -> {
                LazyColumn(
                    contentPadding = ScreenContentPadding,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = bodyModifier
                ) {
                    if (uiState.activeRide != null) {
                        item(key = "active-ride-header") { SectionHeader(stringResource(Res.string.my_reservations_active_ride)) }
                        item(key = "active-ride") {
                            ActiveRideCard(uiState.activeRide, onView = { onViewRide(uiState.activeRide.id) })
                        }
                    }
                    item(key = "reservations-header") {
                        SectionHeader(stringResource(Res.string.my_reservations_list, uiState.reservations.size))
                    }
                    items(uiState.reservations, key = { it.id }) { reservation ->
                        ReservationCard(
                            reservation = reservation,
                            onRoute = { onRoute(reservation.id) },
                            onStartRide = { onStartRide(reservation.id) },
                            onCancel = { onCancel(reservation.id) }
                        )
                    }
                }
                uiState.actionError?.let { ActionErrorDialog(it, onActionErrorShown) }
            }
        }
    }
}

@Composable
private fun ActionErrorDialog(message: StringResource, onClose: () -> Unit) {
    AppDialog(onDismissRequest = onClose) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            SecondaryButton(
                text = stringResource(Res.string.reservation_close),
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(0.5f)
            )
        }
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
    onRoute: () -> Unit,
    onStartRide: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val start = formatWeekdayDateTime(reservation.start)
    val end = formatWeekdayDateTime(reservation.end)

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
                text = formatMoney(reservation.totalPrice),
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

@Composable
private fun MyReservationsPreviewContent(uiState: MyReservationsUiState, darkTheme: Boolean = false) {
    CarSharingTheme(darkTheme = darkTheme) {
        MyReservationsContent(
            uiState = uiState,
            onViewRide = { },
            onRoute = { },
            onStartRide = { },
            onCancel = { },
            onActionErrorShown = { },
            onRetry = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun MyReservationsLoadingPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Loading)
}

@Preview
@Composable
private fun MyReservationsErrorPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Error(Res.string.load_error_network))
}

@Preview
@Composable
private fun MyReservationsEmptyPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Empty)
}

@Preview
@Composable
private fun MyReservationsSuccessPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Success(sampleMyActiveRide, sampleMyReservations))
}

@Preview
@Composable
private fun MyReservationsNoActiveRidePreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Success(null, sampleMyReservations))
}

@Preview
@Composable
private fun MyReservationsActionErrorPreview() {
    MyReservationsPreviewContent(
        MyReservationsUiState.Success(null, sampleMyReservations, actionError = Res.string.my_reservations_error_cancel)
    )
}

@Preview
@Composable
private fun MyReservationsDarkPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Success(sampleMyActiveRide, sampleMyReservations), darkTheme = true)
}
