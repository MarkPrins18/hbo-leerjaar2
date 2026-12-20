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
    onGoToReservationsClick: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: ReservationViewModel = koinViewModel { parametersOf(carId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReservationContent(
        uiState = uiState,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onConfirmClick = viewModel::onConfirm,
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
        onDismiss = {
            viewModel.onNavigated()
            onBack()
        },
        onGoToReservationsClick = {
            viewModel.onNavigated()
            onGoToReservationsClick()
        }
    )
}

@Composable
fun ReservationContent(
    uiState: ReservationUiState,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirmClick: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.reservation_title), NavigationTab.Search, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            ReservationUiState.Loading -> LoadingIndicator(bodyModifier)
            is ReservationUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is ReservationUiState.Success ->
                ReservationForm(uiState, onStartChange, onEndChange, onConfirmClick, bodyModifier)
        }
    }
}

@Composable
private fun ReservationForm(
    uiState: ReservationUiState.Success,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirmClick: () -> Unit,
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
        LabeledDateTimeField(stringResource(Res.string.reservation_start), uiState.start, onStartChange)
        LabeledDateTimeField(stringResource(Res.string.reservation_end), uiState.end, onEndChange)
        if (uiState.periodInvalid) {
            FieldErrorText(stringResource(Res.string.reservation_error_period))
        }
        PrimaryButton(
            text = stringResource(Res.string.reservation_confirm),
            onClick = onConfirmClick,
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
    onValueChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        DateTimeField(value = value, onValueChange = onValueChange)
    }
}

@Composable
private fun CarHeader(car: ReservationCar, modifier: Modifier = Modifier) {
    PhotoListRow(onClick = null, modifier = modifier) {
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
    onDismiss: () -> Unit,
    onGoToReservationsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onDismiss, modifier = modifier) {
        ConfirmationDialogContent(car, confirmation, onDismiss, onGoToReservationsClick)
    }
}

@Composable
private fun ColumnScope.ConfirmationDialogContent(
    car: ReservationCar,
    confirmation: ReservationConfirmation,
    onDismiss: () -> Unit,
    onGoToReservationsClick: () -> Unit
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
            onClick = onDismiss,
            modifier = Modifier.weight(1f)
        )
        PrimaryButton(
            text = stringResource(Res.string.reservation_to_rides),
            onClick = onGoToReservationsClick,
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
        onConfirmClick = { },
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
            ConfirmationDialogContent(SampleReservations.car, SampleReservations.confirmation, onDismiss = { }, onGoToReservationsClick = { })
        }
    }
}
