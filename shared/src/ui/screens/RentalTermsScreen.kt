package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.sample.SampleRentalTerms
import nl.carsharing.app.ui.components.*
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
        onSave = viewModel::onSave,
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
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.rental_terms_title), NavigationTab.Account, onTabClick, modifier, onBack,
        busy = (uiState as? RentalTermsUiState.Success)?.status == SubmitStatus.Loading
    ) { bodyModifier ->
        when (uiState) {
            RentalTermsUiState.Loading -> LoadingIndicator(bodyModifier)
            is RentalTermsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is RentalTermsUiState.Success -> RentalTermsFields(uiState, onFormChange, onSave, bodyModifier)
        }
    }
}

@Composable
private fun RentalTermsFields(
    uiState: RentalTermsUiState.Success,
    onFormChange: (RentalTermsForm) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        PhotoListRow(uiState.carId, onClick = null) {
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
                stringResource(Res.string.rental_terms_price_per_day),
                form.pricePerDay,
                number = true,
                placeholder = stringResource(Res.string.rental_terms_price_per_day_placeholder),
                error = uiState.errors.pricePerDay?.text()
            ) { value ->
                onFormChange(form.copy(pricePerDay = value.filter { it.isDigit() || it == ',' || it == '.' }))
            }
        }

        SectionHeader(stringResource(Res.string.rental_terms_pickup), Modifier.padding(top = 8.dp))
        LocationCard(
            location = form.pickupLocation,
            locationError = uiState.errors.pickupLocation?.text(),
            start = form.pickupTimeStart,
            end = form.pickupTimeEnd,
            onLocationChange = { onFormChange(form.copy(pickupLocation = it)) },
            onStartChange = { onFormChange(form.copy(pickupTimeStart = it)) },
            onEndChange = { onFormChange(form.copy(pickupTimeEnd = it)) }
        )
        form.pickupTimeError()?.let { FieldErrorText(stringResource(it.message)) }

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
            locationError = uiState.errors.returnLocation?.text(),
            start = form.returnTimeStart,
            end = form.returnTimeEnd,
            onLocationChange = { onFormChange(form.copy(returnLocation = it)) },
            onStartChange = { onFormChange(form.copy(returnTimeStart = it)) },
            onEndChange = { onFormChange(form.copy(returnTimeEnd = it)) }
        )
        form.returnTimeError()?.let { FieldErrorText(stringResource(it.message)) }

        PrimaryButton(
            text = stringResource(Res.string.common_save),
            onClick = onSave,
            enabled = uiState.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        SubmitFeedback(uiState.status)
    }
}

@Composable
private fun LocationCard(
    location: String,
    locationError: String?,
    start: String,
    end: String,
    onLocationChange: (String) -> Unit,
    onStartChange: (String) -> Unit,
    onEndChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    DetailCard(title = null, modifier = modifier) {
        TextFormRow(
            stringResource(Res.string.rental_terms_location),
            location,
            placeholder = stringResource(Res.string.rental_terms_location_placeholder),
            error = locationError,
            onValueChange = onLocationChange
        )
        FormRow(stringResource(Res.string.rental_terms_from)) { fieldModifier ->
            TimeField(start, onStartChange, fieldModifier)
        }
        FormRow(stringResource(Res.string.rental_terms_until)) { fieldModifier ->
            TimeField(end, onEndChange, fieldModifier)
        }
    }
}

@Composable
private fun TimeField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    CompactTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit).take(TIME_DIGITS)) },
        placeholder = stringResource(Res.string.rental_terms_time_placeholder),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = TimeVisualTransformation,
        modifier = modifier
    )
}

private object TimeVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val formatted = if (digits.length > 2) "${digits.take(2)}:${digits.drop(2)}" else digits
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = if (offset <= 2) offset else offset + 1

            override fun transformedToOriginal(offset: Int): Int =
                (if (offset <= 2) offset else offset - 1).coerceAtMost(digits.length)
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

@Composable
private fun RentalTermsPreviewPhone(uiState: RentalTermsUiState) {
    RentalTermsContent(
        uiState = uiState,
        onFormChange = { },
        onSave = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    )
}

private val sampleRentalTermsState = RentalTermsUiState.Success(
    carId = SampleCars.yaris.id,
    carName = SampleCars.yaris.name,
    licensePlate = SampleCars.yaris.licensePlate,
    forRent = true,
    form = SampleRentalTerms.form
)

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun RentalTermsScreenPreview() {
    CarSharingTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
        ) {
            RentalTermsPreviewPhone(sampleRentalTermsState)
            RentalTermsPreviewPhone(
                sampleRentalTermsState.copy(
                    forRent = false,
                    form = RentalTermsForm(pricePerDay = "0", pickupTimeStart = "2000", pickupTimeEnd = "0800"),
                    status = SubmitStatus.Error(Res.string.error_network)
                )
            )
            RentalTermsPreviewPhone(RentalTermsUiState.Loading)
            RentalTermsPreviewPhone(RentalTermsUiState.Error(Res.string.error_network))
        }
    }
}
