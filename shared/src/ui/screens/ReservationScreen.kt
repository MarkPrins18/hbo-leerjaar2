package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import org.jetbrains.compose.resources.stringResource

private val sampleReservationCar = ReservationCar(name = "Toyota Yaris", licensePlate = "AB-123-C", pricePerDay = 45.0)

private val sampleReservationConfirmation = ReservationConfirmation(
    start = LocalDateTime(2026, 11, 20, 10, 0),
    end = LocalDateTime(2026, 11, 21, 10, 0),
    totalPrice = 45.0
)

@Composable
fun ReservationScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onGoToReservations: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    var start by rememberSaveable(stateSaver = jsonSaver<LocalDateTime?>()) { mutableStateOf(null) }
    var end by rememberSaveable(stateSaver = jsonSaver<LocalDateTime?>()) { mutableStateOf(null) }
    var confirmation by rememberSaveable(stateSaver = jsonSaver<ReservationConfirmation?>()) { mutableStateOf(null) }

    ReservationContent(
        // TODO backend: load the car (GET /cars/{id}) and its price instead of sampleReservationCar
        car = sampleReservationCar,
        start = start,
        onStartChange = { start = it },
        end = end,
        onEndChange = { end = it },
        onConfirm = {
            val from = start
            val until = end
            // TODO backend: POST /reservations and show the response instead of sampleReservationConfirmation
            if (from != null && until != null && until > from) {
                confirmation = sampleReservationConfirmation.copy(start = from, end = until)
            }
        },
        confirmation = confirmation,
        onDismissConfirmation = { confirmation = null },
        onBack = onBack,
        onGoToReservations = onGoToReservations,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun ReservationContent(
    car: ReservationCar,
    start: LocalDateTime?,
    onStartChange: (LocalDateTime) -> Unit,
    end: LocalDateTime?,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirm: () -> Unit,
    confirmation: ReservationConfirmation?,
    onDismissConfirmation: () -> Unit,
    onBack: () -> Unit,
    onGoToReservations: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    // Only for the button; the server validates the period for real
    val periodInvalid = start != null && end != null && end <= start
    val canConfirm = start != null && end != null && end > start

    ScreenScaffold(stringResource(Res.string.reservation_title), NavigationTab.Search, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            CarCard(car)
            SectionHeader(stringResource(Res.string.reservation_period))
            LabeledDateTimeField(stringResource(Res.string.reservation_start), start, onStartChange)
            LabeledDateTimeField(stringResource(Res.string.reservation_end), end, onEndChange)
            if (periodInvalid) {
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
                enabled = canConfirm
            )
        }

        confirmation?.let { result ->
            AppDialog(onDismissRequest = onDismissConfirmation) {
                ConfirmationDialogContent(car, result, onDismissConfirmation, onGoToReservations)
            }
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
private fun ColumnScope.ConfirmationDialogContent(
    car: ReservationCar,
    confirmation: ReservationConfirmation,
    onClose: () -> Unit,
    onGoToReservations: () -> Unit
) {
    val separator = stringResource(Res.string.decimal_separator)
    val appColors = LocalAppColors.current
    val labelWidth = 96.dp

    DialogTitle(stringResource(Res.string.reservation_confirmed))
    DetailRow(
        label = stringResource(Res.string.reservation_car),
        value = stringResource(Res.string.reservation_car_name, car.name, car.licensePlate),
        labelWidth = labelWidth
    )
    DetailRow(stringResource(Res.string.reservation_from), DateTimeFormat.format(confirmation.start), labelWidth = labelWidth)
    DetailRow(stringResource(Res.string.reservation_to), DateTimeFormat.format(confirmation.end), labelWidth = labelWidth)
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

@Preview
@Composable
private fun ReservationScreenPreview() {
    CarSharingTheme {
        ReservationScreen()
    }
}

@Preview
@Composable
private fun ReservationInvalidPeriodPreview() {
    CarSharingTheme {
        ReservationContent(
            car = sampleReservationCar,
            start = sampleReservationConfirmation.end,
            onStartChange = { },
            end = sampleReservationConfirmation.start,
            onEndChange = { },
            onConfirm = { },
            confirmation = null,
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
        DialogPreviewFrame {
            ConfirmationDialogContent(sampleReservationCar, sampleReservationConfirmation, onClose = { }, onGoToReservations = { })
        }
    }
}

@Preview
@Composable
private fun ReservationConfirmationDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        DialogPreviewFrame {
            ConfirmationDialogContent(sampleReservationCar, sampleReservationConfirmation, onClose = { }, onGoToReservations = { })
        }
    }
}
