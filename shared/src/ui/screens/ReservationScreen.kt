package nl.carsharing.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.decimal_separator
import nl.carsharing.app.resources.price_amount
import nl.carsharing.app.resources.price_per_day
import nl.carsharing.app.resources.reservation_car
import nl.carsharing.app.resources.reservation_car_name
import nl.carsharing.app.resources.reservation_close
import nl.carsharing.app.resources.reservation_confirm
import nl.carsharing.app.resources.reservation_confirmed
import nl.carsharing.app.resources.reservation_end
import nl.carsharing.app.resources.reservation_error_period
import nl.carsharing.app.resources.reservation_from
import nl.carsharing.app.resources.reservation_period
import nl.carsharing.app.resources.reservation_start
import nl.carsharing.app.resources.reservation_status
import nl.carsharing.app.resources.reservation_status_confirmed
import nl.carsharing.app.resources.reservation_title
import nl.carsharing.app.resources.reservation_to
import nl.carsharing.app.resources.reservation_to_rides
import nl.carsharing.app.resources.reservation_total
import nl.carsharing.app.ui.components.BottomNavigationBar
import nl.carsharing.app.ui.components.Chip
import nl.carsharing.app.ui.components.DateTimeField
import nl.carsharing.app.ui.components.DateTimeFormat
import nl.carsharing.app.ui.components.DetailRow
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.components.PhotoListRow
import nl.carsharing.app.ui.components.PrimaryButton
import nl.carsharing.app.ui.components.SecondaryButton
import nl.carsharing.app.ui.components.SectionHeader
import nl.carsharing.app.ui.components.TitleBar
import nl.carsharing.app.ui.formatDecimal
import nl.carsharing.app.ui.theme.BorderThick
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.stringResource

data class ReservationCar(
    val name: String,
    val licensePlate: String,
    val pricePerDay: Double
)

/** Result of a created reservation, shown in the confirmation dialog (S03a). */
data class ReservationConfirmation(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double
)

internal val sampleReservationCar = ReservationCar(name = "Toyota Yaris", licensePlate = "AB-123-C", pricePerDay = 45.0)

internal val sampleReservationConfirmation = ReservationConfirmation(
    start = LocalDateTime(2026, 11, 20, 10, 0),
    end = LocalDateTime(2026, 11, 21, 10, 0),
    totalPrice = 45.0
)

/**
 * S03: reserve a car for a period, with the confirmation dialog S03a. State lives in
 * [ReservationViewModel], which survives rotation.
 */
@Composable
fun ReservationScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onGoToReservations: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ReservationViewModel = viewModel { ReservationViewModel() }
) {
    val state by viewModel.state.collectAsState()

    // Alternative without a ViewModel (not active, for comparison): rememberSaveable with a
    // Saver. LocalDateTime is not saveable by default, so it is stored as a String.
    //
    // val localDateTimeSaver = Saver<LocalDateTime?, String>(
    //     save = { it?.toString() },
    //     restore = { LocalDateTime.parse(it) }
    // )
    // var start by rememberSaveable(stateSaver = localDateTimeSaver) { mutableStateOf<LocalDateTime?>(null) }
    // var end by rememberSaveable(stateSaver = localDateTimeSaver) { mutableStateOf<LocalDateTime?>(null) }
    // var confirmation by remember { mutableStateOf<ReservationConfirmation?>(null) }  // not saved
    //
    // Pass them on with onStartChange = { start = it }, onEndChange = { end = it }, etc.
    // Imports: androidx.compose.runtime.saveable.Saver and rememberSaveable.

    ReservationContent(
        state = state,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onConfirm = viewModel::confirm,
        onDismissConfirmation = viewModel::dismissConfirmation,
        onBack = onBack,
        onGoToReservations = onGoToReservations,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun ReservationContent(
    state: ReservationUiState,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onBack: () -> Unit,
    onGoToReservations: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TitleBar(stringResource(Res.string.reservation_title), onBack = onBack)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                CarCard(state.car)
                SectionHeader(stringResource(Res.string.reservation_period))
                LabeledDateTimeField(stringResource(Res.string.reservation_start), state.start, onStartChange)
                LabeledDateTimeField(stringResource(Res.string.reservation_end), state.end, onEndChange)
                if (state.periodInvalid) {
                    Text(
                        text = stringResource(Res.string.reservation_error_period),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                PrimaryButton(
                    text = stringResource(Res.string.reservation_confirm),
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    enabled = state.canConfirm
                )
            }
            BottomNavigationBar(selectedTab = NavigationTab.Search, onTabClick = onTabClick)
        }

        state.confirmation?.let { result ->
            ConfirmationDialog(
                car = state.car,
                confirmation = result,
                onClose = onDismissConfirmation,
                onGoToReservations = onGoToReservations
            )
        }
    }
}

@Composable
private fun LabeledDateTimeField(
    label: String,
    value: LocalDateTime?,
    onValueChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        DateTimeField(value = value, onValueChange = onValueChange)
    }
}

@Composable
private fun CarCard(car: ReservationCar, modifier: Modifier = Modifier) {
    val separator = stringResource(Res.string.decimal_separator)

    PhotoListRow(onClick = null, modifier = modifier) {
        Text(
            text = car.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.price_amount, formatDecimal(car.pricePerDay, 2, separator)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alignByBaseline()
            )
            Text(
                text = stringResource(Res.string.price_per_day),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
private fun ConfirmationDialog(
    car: ReservationCar,
    confirmation: ReservationConfirmation,
    onClose: () -> Unit,
    onGoToReservations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val separator = stringResource(Res.string.decimal_separator)
    val appColors = LocalAppColors.current
    val labelWidth = 96.dp
    val startText = remember(confirmation.start) { DateTimeFormat.format(confirmation.start) }
    val endText = remember(confirmation.end) { DateTimeFormat.format(confirmation.end) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = if (appColors.blockBorders) BorderStroke(BorderThick, MaterialTheme.colorScheme.primary) else null,
            modifier = modifier.padding(horizontal = 24.dp).fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = stringResource(Res.string.reservation_confirmed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                DetailRow(
                    label = stringResource(Res.string.reservation_car),
                    value = stringResource(Res.string.reservation_car_name, car.name, car.licensePlate),
                    labelWidth = labelWidth
                )
                DetailRow(stringResource(Res.string.reservation_from), startText, labelWidth = labelWidth)
                DetailRow(stringResource(Res.string.reservation_to), endText, labelWidth = labelWidth)
                DetailRow(label = stringResource(Res.string.reservation_status), labelWidth = labelWidth) {
                    Chip(
                        text = stringResource(Res.string.reservation_status_confirmed),
                        containerColor = appColors.success,
                        contentColor = appColors.onSuccess
                    )
                }
                DetailRow(
                    label = stringResource(Res.string.reservation_total),
                    value = stringResource(Res.string.price_amount, formatDecimal(confirmation.totalPrice, 2, separator)),
                    labelWidth = labelWidth,
                    bold = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    SecondaryButton(
                        text = stringResource(Res.string.reservation_close),
                        onClick = onClose,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = stringResource(Res.string.reservation_to_rides),
                        onClick = onGoToReservations,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun ReservationScreenPreview() {
    CarSharingTheme {
        var state by remember { mutableStateOf(ReservationUiState(car = sampleReservationCar)) }
        ReservationContent(
            state = state,
            onStartChange = { state = state.copy(start = it) },
            onEndChange = { state = state.copy(end = it) },
            onConfirm = { state = state.copy(confirmation = sampleReservationConfirmation) },
            onDismissConfirmation = { state = state.copy(confirmation = null) },
            onBack = { },
            onGoToReservations = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun ReservationInvalidPeriodPreview() {
    CarSharingTheme {
        ReservationContent(
            state = ReservationUiState(
                car = sampleReservationCar,
                start = sampleReservationConfirmation.end,
                end = sampleReservationConfirmation.start
            ),
            onStartChange = { },
            onEndChange = { },
            onConfirm = { },
            onDismissConfirmation = { },
            onBack = { },
            onGoToReservations = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun ReservationConfirmationDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        ReservationContent(
            state = ReservationUiState(
                car = sampleReservationCar,
                start = sampleReservationConfirmation.start,
                end = sampleReservationConfirmation.end,
                confirmation = sampleReservationConfirmation
            ),
            onStartChange = { },
            onEndChange = { },
            onConfirm = { },
            onDismissConfirmation = { },
            onBack = { },
            onGoToReservations = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun ReservationConfirmationPreview() {
    CarSharingTheme {
        ReservationContent(
            state = ReservationUiState(
                car = sampleReservationCar,
                start = sampleReservationConfirmation.start,
                end = sampleReservationConfirmation.end,
                confirmation = sampleReservationConfirmation
            ),
            onStartChange = { },
            onEndChange = { },
            onConfirm = { },
            onDismissConfirmation = { },
            onBack = { },
            onGoToReservations = { },
            onTabClick = { }
        )
    }
}
