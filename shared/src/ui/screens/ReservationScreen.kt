package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.ReservationError
import nl.carsharing.app.ui.viewmodels.ReservationUiState
import nl.carsharing.app.ui.viewmodels.ReservationViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val sampleReservationCar = ReservationCar(name = "Toyota Yaris", licensePlate = "AB-123-C", pricePerDay = 45.0)

private val sampleReservationConfirmation = ReservationConfirmation(
    start = LocalDateTime(2026, 11, 20, 10, 0),
    end = LocalDateTime(2026, 11, 21, 10, 0),
    totalPrice = 45.0
)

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
        onDismissConfirmation = {
            viewModel.onDismissConfirmation()
            onBack()
        },
        onRetry = viewModel::retry,
        onBack = onBack,
        onGoToReservations = onGoToReservations,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun ReservationContent(
    uiState: ReservationUiState,
    onStartChange: (LocalDateTime) -> Unit,
    onEndChange: (LocalDateTime) -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onGoToReservations: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.reservation_title), NavigationTab.Search, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            ReservationUiState.Loading -> LoadingIndicator(bodyModifier)
            is ReservationUiState.Error -> ErrorView(stringResource(uiState.message), onRetry, bodyModifier)
            is ReservationUiState.Success -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = bodyModifier
                        .verticalScroll(rememberScrollState())
                        .padding(ScreenContentPadding)
                ) {
                    CarCard(uiState.car)
                    SectionHeader(stringResource(Res.string.reservation_period))
                    LabeledDateTimeField(stringResource(Res.string.reservation_start), uiState.start, onStartChange)
                    LabeledDateTimeField(stringResource(Res.string.reservation_end), uiState.end, onEndChange)
                    if (uiState.periodInvalid) {
                        ErrorText(stringResource(Res.string.reservation_error_period))
                    }
                    uiState.error?.let { ErrorText(stringResource(it.message)) }
                    PrimaryButton(
                        text = stringResource(Res.string.reservation_confirm),
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        enabled = uiState.canConfirm
                    )
                }

                uiState.confirmation?.let { result ->
                    AppDialog(onDismissRequest = onDismissConfirmation) {
                        ConfirmationDialogContent(uiState.car, result, onDismissConfirmation, onGoToReservations)
                    }
                }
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
        PriceRow(car.pricePerDay, amountStyle = MaterialTheme.typography.titleMedium)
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
        value = formatMoney(confirmation.totalPrice),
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

@Composable
private fun ReservationPreviewContent(uiState: ReservationUiState, darkTheme: Boolean = false) {
    CarSharingTheme(darkTheme = darkTheme) {
        ReservationContent(
            uiState = uiState,
            onStartChange = { },
            onEndChange = { },
            onConfirm = { },
            onDismissConfirmation = { },
            onRetry = { },
            onBack = { },
            onGoToReservations = { },
            onTabClick = { }
        )
    }
}

@Preview
@Composable
private fun ReservationLoadingPreview() {
    ReservationPreviewContent(ReservationUiState.Loading)
}

@Preview
@Composable
private fun ReservationErrorPreview() {
    ReservationPreviewContent(ReservationUiState.Error(Res.string.load_error_network))
}

@Preview
@Composable
private fun ReservationSuccessPreview() {
    ReservationPreviewContent(ReservationUiState.Success(sampleReservationCar))
}

@Preview
@Composable
private fun ReservationSuccessDarkPreview() {
    ReservationPreviewContent(ReservationUiState.Success(sampleReservationCar), darkTheme = true)
}

@Preview
@Composable
private fun ReservationInvalidPeriodPreview() {
    ReservationPreviewContent(
        ReservationUiState.Success(
            sampleReservationCar,
            start = sampleReservationConfirmation.end,
            end = sampleReservationConfirmation.start
        )
    )
}

@Preview
@Composable
private fun ReservationOverlapPreview() {
    ReservationPreviewContent(
        ReservationUiState.Success(
            sampleReservationCar,
            start = sampleReservationConfirmation.start,
            end = sampleReservationConfirmation.end,
            error = ReservationError.Overlap
        )
    )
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
