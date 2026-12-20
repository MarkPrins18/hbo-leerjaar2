package nl.carsharing.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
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
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleReservations
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.MyReservationsUiState
import nl.carsharing.app.ui.viewmodels.MyReservationsViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val NowTickInterval = 30.seconds

// Fixed moment for the previews: the first reservation is running, the second one is still to come
private val previewNow = LocalDateTime(2026, 11, 20, 12, 0).toInstant(TimeZone.currentSystemDefault())

@Composable
fun MyReservationsScreen(
    modifier: Modifier = Modifier,
    onViewRideClick: (Int) -> Unit = { },
    onRideStarted: () -> Unit = { },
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

    val uriHandler = LocalUriHandler.current
    val routeUrl = (uiState as? MyReservationsUiState.Success)?.routeUrl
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

    val actionStatus = (uiState as? MyReservationsUiState.Success)?.actionStatus
    LaunchedEffect(actionStatus) {
        if (actionStatus == SubmitStatus.Success) {
            onRideStarted()
            viewModel.onNavigated()
        }
    }

    MyReservationsContent(
        uiState = uiState,
        now = now,
        onViewRideClick = onViewRideClick,
        onRouteClick = viewModel::onRoute,
        onStartRideClick = viewModel::onStartRide,
        onCancelClick = viewModel::onCancelReservation,
        onRetry = viewModel::refresh,
        onTabClick = onTabClick,
        modifier = modifier
    )

    (actionStatus as? SubmitStatus.Error)?.let { ActionErrorDialog(it.message, viewModel::onActionErrorShown) }
}

@Composable
fun MyReservationsContent(
    uiState: MyReservationsUiState,
    now: Instant,
    onViewRideClick: (Int) -> Unit,
    onRouteClick: (Int, Int) -> Unit,
    onStartRideClick: (Int) -> Unit,
    onCancelClick: (Int) -> Unit,
    onRetry: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.tab_rides), NavigationTab.Rides, onTabClick, modifier) { bodyModifier ->
        when (uiState) {
            MyReservationsUiState.Loading -> LoadingIndicator(bodyModifier)
            is MyReservationsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            MyReservationsUiState.Empty -> EmptyText(stringResource(Res.string.my_reservations_empty), bodyModifier)
            is MyReservationsUiState.Success ->
                MyReservationsList(uiState, now, onViewRideClick, onRouteClick, onStartRideClick, onCancelClick, bodyModifier)
        }
    }
}

@Composable
private fun MyReservationsList(
    uiState: MyReservationsUiState.Success,
    now: Instant,
    onViewRideClick: (Int) -> Unit,
    onRouteClick: (Int, Int) -> Unit,
    onStartRideClick: (Int) -> Unit,
    onCancelClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        uiState.activeRide?.let { ride ->
            item(key = "active-ride-header") { SectionHeader(stringResource(Res.string.ride_in_progress)) }
            item(key = "active-ride") { ActiveRideCard(ride, onViewClick = { onViewRideClick(ride.id) }) }
        }
        item(key = "reservations-header") {
            SectionHeader(stringResource(Res.string.my_reservations_list, uiState.reservations.size))
        }
        items(uiState.reservations, key = { it.id }) { reservation ->
            ReservationCard(
                reservation = reservation,
                now = now,
                riding = uiState.activeRide != null,
                busy = uiState.busyReservationId == reservation.id,
                actionsEnabled = uiState.busyReservationId == null,
                onRouteClick = { onRouteClick(reservation.id, reservation.carId) },
                onStartRideClick = { onStartRideClick(reservation.id) },
                onCancelClick = { onCancelClick(reservation.id) }
            )
        }
    }
}

@Composable
private fun ActionErrorDialog(message: StringResource, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AppDialog(onDismissRequest = onDismiss, modifier = modifier) {
        ActionErrorDialogContent(message, onDismiss)
    }
}

@Composable
private fun ColumnScope.ActionErrorDialogContent(message: StringResource, onDismiss: () -> Unit) {
    Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.common_close),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(0.5f)
        )
    }
}

@Composable
private fun ActiveRideCard(ride: MyActiveRide, onViewClick: () -> Unit, modifier: Modifier = Modifier) {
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
            Chip(stringResource(Res.string.status_active), emphasized = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.my_reservations_started_at, formatTime(ride.startedAt)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            SecondaryButton(stringResource(Res.string.my_reservations_view), onViewClick)
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: MyReservationItem,
    now: Instant,
    riding: Boolean,
    busy: Boolean,
    actionsEnabled: Boolean,
    onRouteClick: () -> Unit,
    onStartRideClick: () -> Unit,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val start = formatWeekdayDateTime(reservation.start)
    val end = formatWeekdayDateTime(reservation.end)
    val canStart = !riding && reservation.canStart(now)
    val canCancel = reservation.canCancel(now)

    PhotoListRow(
        onClick = null,
        modifier = modifier,
        footer = if (reservation.isOpen) {
            { ReservationActions(canStart, canCancel, actionsEnabled, onRouteClick, onStartRideClick, onCancelClick) }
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
    onRouteClick: () -> Unit,
    onStartRideClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(stringResource(Res.string.route), onRouteClick, Modifier.weight(1f), enabled = enabled)
        if (canStart) {
            SecondaryButton(stringResource(Res.string.my_reservations_start_ride), onStartRideClick, Modifier.weight(1f), enabled = enabled)
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (canCancel) {
            SecondaryButton(stringResource(Res.string.my_reservations_cancel), onCancelClick, Modifier.weight(1f), enabled = enabled)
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
            MyReservationStatus.Pending -> Res.string.status_pending
            MyReservationStatus.Confirmed -> Res.string.status_confirmed
            MyReservationStatus.Cancelled -> Res.string.status_cancelled
            MyReservationStatus.Completed -> Res.string.status_completed
        }
    )

    if (status == MyReservationStatus.Confirmed) {
        Chip(text, modifier, containerColor = colors.success, contentColor = colors.onSuccess)
    } else {
        Chip(text, modifier)
    }
}

@Composable
private fun MyReservationsPreview(uiState: MyReservationsUiState, modifier: Modifier = Modifier) {
    MyReservationsContent(
        uiState = uiState,
        now = previewNow,
        onViewRideClick = { },
        onRouteClick = { _, _ -> },
        onStartRideClick = { },
        onCancelClick = { },
        onRetry = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = MyReservationsUiState.Success(SampleReservations.activeRide, SampleReservations.mine)

@Preview(widthDp = 2304, heightDp = 824)
@Composable
private fun MyReservationsScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            MyReservationsPreview(previewState, phone)
            MyReservationsPreview(previewState.copy(activeRide = null), phone)
            MyReservationsPreview(previewState.copy(busyReservationId = 2, actionStatus = SubmitStatus.Loading), phone)
            MyReservationsPreview(MyReservationsUiState.Empty, phone)
            MyReservationsPreview(MyReservationsUiState.Loading, phone)
            MyReservationsPreview(MyReservationsUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview
@Composable
private fun MyReservationsActionErrorPreview() {
    CarSharingTheme {
        DialogPreviewFrame { ActionErrorDialogContent(Res.string.my_reservations_error_cancel, onDismiss = { }) }
    }
}
