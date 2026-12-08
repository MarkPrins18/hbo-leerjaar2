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
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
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
        totalPrice = 45.0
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

private val NowTickInterval = 30.seconds

// Fixed moment for the previews: the first reservation is running, the second one is still to come
private val previewNow = LocalDateTime(2026, 11, 20, 12, 0).toInstant(TimeZone.currentSystemDefault())

@Composable
fun MyReservationsScreen(
    modifier: Modifier = Modifier,
    onViewRide: (Int) -> Unit = { },
    onStartRide: () -> Unit = { },
    onRoute: ((Int) -> Unit)? = null,
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: MyReservationsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Ticks so [Start rit] appears and [Annuleren] disappears while the screen stays open
    val now by produceState(Clock.System.now()) {
        while (true) {
            delay(NowTickInterval)
            value = Clock.System.now()
        }
    }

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
        now = now,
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
    now: Instant,
    onViewRide: (Int) -> Unit,
    onRoute: ((Int) -> Unit)?,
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
                            now = now,
                            busy = uiState.busyReservationId == reservation.id,
                            actionsEnabled = uiState.busyReservationId == null,
                            onRoute = onRoute?.let { route -> { route(reservation.id) } },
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
                text = ride.carName.ifBlank { stringResource(Res.string.car_unknown) },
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
    now: Instant,
    busy: Boolean,
    actionsEnabled: Boolean,
    onRoute: (() -> Unit)?,
    onStartRide: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val start = formatWeekdayDateTime(reservation.start)
    val end = formatWeekdayDateTime(reservation.end)
    val canStart = reservation.canStart(now)
    val canCancel = reservation.canCancel(now)

    PhotoListRow(
        onClick = null,
        modifier = modifier,
        footer = if (reservation.isOpen && (onRoute != null || canStart || canCancel)) {
            { ReservationActions(canStart, canCancel, actionsEnabled, onRoute, onStartRide, onCancel) }
        } else null
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = reservation.carName.ifBlank { stringResource(Res.string.car_unknown) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            ReservationStatusChip(reservation.status)
            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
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
    canCancel: Boolean,
    enabled: Boolean,
    onRoute: (() -> Unit)?,
    onStartRide: () -> Unit,
    onCancel: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onRoute != null) {
            SecondaryButton(stringResource(Res.string.my_reservations_route), onRoute, Modifier.weight(1f), enabled = enabled)
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (canStart) {
            SecondaryButton(stringResource(Res.string.my_reservations_start_ride), onStartRide, Modifier.weight(1f), enabled = enabled)
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (canCancel) {
            SecondaryButton(stringResource(Res.string.my_reservations_cancel), onCancel, Modifier.weight(1f), enabled = enabled)
        } else {
            Spacer(Modifier.weight(1f))
        }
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
            now = previewNow,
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
private fun MyReservationsBusyPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Success(null, sampleMyReservations, busyReservationId = 1))
}

@Preview
@Composable
private fun MyReservationsDarkPreview() {
    MyReservationsPreviewContent(MyReservationsUiState.Success(sampleMyActiveRide, sampleMyReservations), darkTheme = true)
}
