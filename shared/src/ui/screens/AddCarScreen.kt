package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.viewmodels.AddCarUiState
import nl.carsharing.app.ui.viewmodels.AddCarViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AddCarScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onCarCreated: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: AddCarViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.status) {
        if (uiState.status == SubmitStatus.Success) {
            onCarCreated(uiState.createdCarId!!)
            viewModel.onNavigated()
        }
    }

    AddCarContent(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        onCheck = viewModel::onCheck,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun AddCarContent(
    uiState: AddCarUiState,
    onFormChange: (CarImportForm) -> Unit,
    onCheck: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    ScreenScaffold(stringResource(Res.string.form_add_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            SectionHeader(stringResource(Res.string.form_step_check))
            Text(stringResource(Res.string.detail_license_plate), style = MaterialTheme.typography.bodyMedium)
            CompactTextField(
                value = form.licensePlate,
                onValueChange = { onFormChange(form.copy(licensePlate = it)) },
                placeholder = stringResource(Res.string.detail_license_plate_placeholder),
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(Res.string.form_drive), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DriveType.entries.forEach { drive ->
                    Chip(
                        text = stringResource(drive.label),
                        emphasized = drive == form.driveType,
                        modifier = Modifier.clickable { onFormChange(form.copy(driveType = drive)) }
                    )
                }
            }
            TextFormRow(
                stringResource(form.driveType.capacityLabel),
                form.capacity,
                number = true,
                placeholder = stringResource(form.driveType.capacityPlaceholder)
            ) {
                onFormChange(form.copy(capacity = it))
            }
            if (form.driveType == DriveType.Fuel) {
                CheckboxFormRow(stringResource(Res.string.detail_automatic), form.automaticTransmission) {
                    onFormChange(form.copy(automaticTransmission = it))
                }
            }
            PrimaryButton(
                text = stringResource(Res.string.form_check_rdw),
                onClick = onCheck,
                enabled = uiState.canSubmit,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
            SubmitFeedback(uiState.status)
        }
    }
}

@Composable
internal fun AddCarPreviewSingle(modifier: Modifier = Modifier) {
    AddCarContent(
        uiState = AddCarUiState(SampleCars.importForm),
        onFormChange = { },
        onCheck = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AddCarScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            AddCarPreviewSingle(modifier = phone)
        }
    }
}
