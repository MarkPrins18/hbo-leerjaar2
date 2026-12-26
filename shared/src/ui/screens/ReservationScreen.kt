package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleReservations
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.ReservationUiState
import nl.carsharing.app.ui.viewmodels.ReservationViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val DialogLabelWidth = 96.dp

@Composable
fun ReservationScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onGoToReservations: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ReservationViewModel = koinViewModel { parametersOf(carId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReservationContent(
        uiState = uiState,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onConfirm = viewModel::onConfirm,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )

    val success = uiState as? ReservationUiState.Success ?: return
    val confirmation = success.confirmation ?: return
    ConfirmationDialog(
        car = success.car,
        confirmation = confirmation,
        onClose = {
            viewModel.onNavigated()
            onBack()
        },
        onGoToReservations = {
            viewModel.onNavigated()
            onGoToReservations()
        }
    )
}

@Composable
fun ReservationContent(
    uiState: ReservationUiState,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirm: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = currentDate()
) {
    ScreenScaffold(stringResource(Res.string.reservation_title), NavigationTab.Search, onTabClick, modifier, onBack,
        busy = (uiState as? ReservationUiState.Success)?.status == SubmitStatus.Loading
    ) { bodyModifier ->
        when (uiState) {
            ReservationUiState.Loading -> LoadingIndicator(bodyModifier)
            is ReservationUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is ReservationUiState.Success ->
                ReservationForm(uiState, today, onStartChange, onEndChange, onConfirm, bodyModifier)
        }
    }
}

@Composable
private fun ReservationForm(
    uiState: ReservationUiState.Success,
    today: LocalDate,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        CarHeader(uiState.car)
        SectionHeader(stringResource(Res.string.reservation_period))
        LabeledDateTimeField(stringResource(Res.string.reservation_start), uiState.start, today, onStartChange)
        LabeledDateTimeField(stringResource(Res.string.reservation_end), uiState.end, today, onEndChange)
        if (uiState.periodInvalid) {
            FieldErrorText(stringResource(Res.string.reservation_error_period))
        }
        if (uiState.periodTooLong) {
            FieldErrorText(stringResource(Res.string.reservation_error_too_long, MAX_RESERVATION_DURATION.inWholeDays.toInt()))
        }
        uiState.price?.let { PriceCard(it, uiState.car.pricePerDay) }
        PrimaryButton(
            text = stringResource(Res.string.reservation_confirm),
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = uiState.canConfirm
        )
        SubmitFeedback(uiState.status)
    }
}

@Composable
private fun LabeledDateTimeField(
    label: String,
    value: LocalDateTime?,
    minDate: LocalDate,
    onValueChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        DateTimeField(value = value, onValueChange = onValueChange, minDate = minDate)
    }
}

@Composable
private fun PriceCard(price: ReservationPrice, pricePerDay: Double, modifier: Modifier = Modifier) {
    DetailCard(title = null, modifier = modifier) {
        DetailRow(stringResource(Res.string.reservation_days), price.days.toString())
        DetailRow(stringResource(Res.string.my_cars_price_per_day), formatMoney(pricePerDay))
        DetailRow(stringResource(Res.string.reservation_total), formatMoney(price.total), bold = true)
    }
}

@Composable
private fun CarHeader(car: ReservationCar, modifier: Modifier = Modifier) {
    PhotoListRow(car.id, onClick = null, modifier = modifier) {
        Text(text = car.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Text(
            text = car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PriceRow(car.pricePerDay)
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
    AppDialog(onDismissRequest = onClose, modifier = modifier) {
        ConfirmationDialogContent(car, confirmation, onClose, onGoToReservations)
    }
}

@Composable
private fun ColumnScope.ConfirmationDialogContent(
    car: ReservationCar,
    confirmation: ReservationConfirmation,
    onClose: () -> Unit,
    onGoToReservations: () -> Unit
) {
    val appColors = LocalAppColors.current

    DialogTitle(stringResource(Res.string.reservation_confirmed))
    DetailRow(
        label = stringResource(Res.string.reservation_car),
        value = stringResource(Res.string.reservation_car_name, car.name, car.licensePlate),
        labelWidth = DialogLabelWidth
    )
    DetailRow(stringResource(Res.string.reservation_from), DateTimeFormat.format(confirmation.start), labelWidth = DialogLabelWidth)
    DetailRow(stringResource(Res.string.reservation_to), DateTimeFormat.format(confirmation.end), labelWidth = DialogLabelWidth)
    DetailRow(label = stringResource(Res.string.reservation_status), labelWidth = DialogLabelWidth) {
        Chip(
            text = stringResource(Res.string.reservation_status_confirmed),
            containerColor = appColors.success,
            contentColor = appColors.onSuccess
        )
    }
    DetailRow(
        label = stringResource(Res.string.reservation_total),
        value = formatMoney(confirmation.totalPrice),
        labelWidth = DialogLabelWidth,
        bold = true
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(
            text = stringResource(Res.string.common_close),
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

@Composable
private fun ReservationPreview(uiState: ReservationUiState, modifier: Modifier = Modifier) {
    ReservationContent(
        uiState = uiState,
        onStartChange = { },
        onEndChange = { },
        onConfirm = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

private val previewState = ReservationUiState.Success(SampleReservations.car)

@Preview(widthDp = 1920, heightDp = 824)
@Composable
private fun ReservationScreenPreview() {
    val start = SampleReservations.confirmation.start
    val end = SampleReservations.confirmation.end
    val overlap = SubmitStatus.Error(Res.string.reservation_error_overlap)

    CarSharingTheme {
        PhonePreviewRow { phone ->
            ReservationPreview(previewState, phone)
            ReservationPreview(previewState.copy(start = end, end = start), phone)
            ReservationPreview(previewState.copy(start = start, end = end, status = overlap), phone)
            ReservationPreview(ReservationUiState.Loading, phone)
            ReservationPreview(ReservationUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview
@Composable
private fun ReservationConfirmationPreview() {
    CarSharingTheme {
        DialogPreviewFrame {
            ConfirmationDialogContent(SampleReservations.car, SampleReservations.confirmation, onClose = { }, onGoToReservations = { })
        }
    }
}
