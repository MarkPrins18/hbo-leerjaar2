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
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.text
import nl.carsharing.app.ui.viewmodels.*
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RentalTermsScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onSaved: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    decimalSeparator: String = stringResource(Res.string.decimal_separator),
    viewModel: RentalTermsViewModel = koinViewModel { parametersOf(carId, decimalSeparator) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val status = (uiState as? RentalTermsUiState.Success)?.status

    LaunchedEffect(status) {
        if (status == SubmitStatus.Success) {
            onSaved()
            viewModel.onNavigated()
        }
    }

    RentalTermsContent(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        onSaveClick = viewModel::onSave,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun RentalTermsContent(
    uiState: RentalTermsUiState,
    onFormChange: (RentalTermsForm) -> Unit,
    onSaveClick: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.rental_terms_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            RentalTermsUiState.Loading -> LoadingIndicator(bodyModifier)
            is RentalTermsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is RentalTermsUiState.Success -> RentalTermsFields(uiState, onFormChange, onSaveClick, bodyModifier)
        }
    }
}

@Composable
private fun RentalTermsFields(
    uiState: RentalTermsUiState.Success,
    onFormChange: (RentalTermsForm) -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    val errors = uiState.errors
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        PhotoListRow(onClick = null) {
            Text(uiState.carName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(uiState.licensePlate, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Chip(
                text = stringResource(if (uiState.forRent) Res.string.rental_terms_for_rent else Res.string.rental_terms_not_for_rent),
                emphasized = uiState.forRent
            )
        }

        SectionHeader(stringResource(Res.string.rental_terms_price), Modifier.padding(top = 8.dp))
        DetailCard(title = null) {
            TextFormRow(
                label = stringResource(Res.string.rental_terms_price_per_day),
                value = form.pricePerDay,
                number = true,
                placeholder = stringResource(Res.string.rental_terms_price_per_day_placeholder),
                error = errors.pricePerDay?.text()
            ) { onFormChange(form.copy(pricePerDay = it)) }
        }

        SectionHeader(stringResource(Res.string.rental_terms_pickup), Modifier.padding(top = 8.dp))
        LocationCard(
            location = form.pickupLocation,
            start = form.pickupTimeStart,
            end = form.pickupTimeEnd,
            locationError = errors.pickupLocation,
            timeError = errors.pickupTime,
            onLocationChange = { onFormChange(form.copy(pickupLocation = it)) },
            onStartChange = { onFormChange(form.copy(pickupTimeStart = it)) },
            onEndChange = { onFormChange(form.copy(pickupTimeEnd = it)) }
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            SectionHeader(stringResource(Res.string.rental_terms_return))
            Chip(stringResource(Res.string.rental_terms_optional))
        }
        LocationCard(
            location = form.returnLocation,
            start = form.returnTimeStart,
            end = form.returnTimeEnd,
            locationError = errors.returnLocation,
            timeError = errors.returnTime,
            onLocationChange = { onFormChange(form.copy(returnLocation = it)) },
            onStartChange = { onFormChange(form.copy(returnTimeStart = it)) },
            onEndChange = { onFormChange(form.copy(returnTimeEnd = it)) }
        )

        PrimaryButton(
            text = stringResource(Res.string.common_save),
            onClick = onSaveClick,
            enabled = uiState.canSave,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        SubmitFeedback(uiState.status)
    }
}

// One time error per window, under the second time (components.md *Veldfouten*: two fields, one error)
@Composable
private fun LocationCard(
    location: String,
    start: LocalTime?,
    end: LocalTime?,
    locationError: FieldError?,
    timeError: FieldError?,
    onLocationChange: (String) -> Unit,
    onStartChange: (LocalTime?) -> Unit,
    onEndChange: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier
) {
    DetailCard(title = null, modifier = modifier) {
        TextFormRow(
            label = stringResource(Res.string.rental_terms_location),
            value = location,
            placeholder = stringResource(Res.string.rental_terms_location_placeholder),
            error = locationError?.text(),
            onValueChange = onLocationChange
        )
        FormRow(stringResource(Res.string.rental_terms_from)) { fieldModifier ->
            TimeField(start, onStartChange, fieldModifier, isError = timeError != null, onClearClick = { onStartChange(null) })
        }
        FormRow(stringResource(Res.string.rental_terms_until), error = timeError?.text()) { fieldModifier ->
            TimeField(end, onEndChange, fieldModifier, isError = timeError != null, onClearClick = { onEndChange(null) })
        }
    }
}

private fun previewSuccess(form: RentalTermsForm = SampleCars.termsForm, status: SubmitStatus = SubmitStatus.Idle) =
    RentalTermsUiState.Success(
        carName = SampleCars.yaris.name,
        licensePlate = SampleCars.yaris.licensePlate,
        forRent = true,
        form = form,
        status = status
    )

@Composable
private fun RentalTermsPreviewSingle(uiState: RentalTermsUiState, modifier: Modifier = Modifier) {
    RentalTermsContent(
        uiState = uiState,
        onFormChange = { },
        onSaveClick = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun RentalTermsScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            RentalTermsPreviewSingle(previewSuccess(), phone)
            RentalTermsPreviewSingle(
                previewSuccess(RentalTermsForm(pricePerDay = "0", pickupTimeStart = LocalTime(20, 0), pickupTimeEnd = LocalTime(8, 0)))
                    .copy(forRent = false),
                phone
            )
            RentalTermsPreviewSingle(RentalTermsUiState.Loading, phone)
            RentalTermsPreviewSingle(RentalTermsUiState.Error(Res.string.car_detail_error_not_found), phone)
        }
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun RentalTermsSavePreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            RentalTermsPreviewSingle(previewSuccess(status = SubmitStatus.Loading), phone)
            RentalTermsPreviewSingle(previewSuccess(status = SubmitStatus.Error(Res.string.error_network)), phone)
        }
    }
}
