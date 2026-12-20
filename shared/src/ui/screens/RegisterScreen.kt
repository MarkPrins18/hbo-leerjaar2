package nl.carsharing.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAccount
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.RegisterForm
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.text
import nl.carsharing.app.ui.viewmodels.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RegisterScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onRegistered: () -> Unit = { },
    viewModel: RegisterViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.status) {
        if (uiState.status == SubmitStatus.Success) {
            onRegistered()
            viewModel.onNavigated()
        }
    }

    RegisterContent(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        onRegisterClick = viewModel::onRegister,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun RegisterContent(
    uiState: RegisterUiState,
    onFormChange: (RegisterForm) -> Unit,
    onRegisterClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    AuthFrame(stringResource(Res.string.register_title), modifier, onBack) {
        Text(stringResource(Res.string.auth_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.email,
            onValueChange = { onFormChange(form.copy(email = it)) },
            placeholder = stringResource(Res.string.auth_email_placeholder),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            isError = uiState.errors.email != null,
            modifier = Modifier.fillMaxWidth()
        )
        uiState.errors.email?.let { FieldErrorText(it.text()) }
        Text(stringResource(Res.string.auth_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.password, { onFormChange(form.copy(password = it)) }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.register_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.repeatPassword, { onFormChange(form.copy(repeatPassword = it)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        PasswordCard(form)
        PrimaryButton(
            text = stringResource(Res.string.register_title),
            onClick = onRegisterClick,
            enabled = uiState.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        SubmitFeedback(uiState.status)
    }
}

@Composable
private fun PasswordCard(form: RegisterForm) {
    DetailCard(title = stringResource(Res.string.auth_password)) {
        PasswordChecklist(password = form.password, repeatedPassword = form.repeatPassword)
    }
}

@Composable
private fun RegisterPreviewSingle(uiState: RegisterUiState, modifier: Modifier = Modifier) {
    RegisterContent(
        uiState = uiState,
        onFormChange = { },
        onRegisterClick = { },
        onBack = { },
        modifier = modifier
    )
}

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun RegisterScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            RegisterPreviewSingle(RegisterUiState(SampleAccount.registerForm), phone)
            RegisterPreviewSingle(RegisterUiState(SampleAccount.registerForm.copy(email = "jan@")), phone)
            RegisterPreviewSingle(RegisterUiState(SampleAccount.completeRegisterForm, SubmitStatus.Error(Res.string.auth_error_email_taken)), phone)
            RegisterPreviewSingle(RegisterUiState(SampleAccount.completeRegisterForm, SubmitStatus.Loading), phone)
        }
    }
}
