package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.theme.*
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
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onRepeatPasswordChange = viewModel::onRepeatPasswordChange,
        onTogglePasswordVisible = viewModel::onTogglePasswordVisible,
        onToggleRepeatPasswordVisible = viewModel::onToggleRepeatPasswordVisible,
        onRegister = viewModel::onRegister,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun RegisterContent(
    uiState: RegisterUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onRepeatPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onToggleRepeatPasswordVisible: () -> Unit,
    onRegister: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuthFrame(stringResource(Res.string.register_title), modifier, onBack) {
        Text(stringResource(Res.string.auth_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        if (uiState.emailInvalid) {
            Text(
                text = stringResource(Res.string.account_email_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.errorText
            )
        }
        Text(stringResource(Res.string.auth_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            visible = uiState.passwordVisible,
            onToggleVisible = onTogglePasswordVisible,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(Res.string.register_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(
            value = uiState.repeatPassword,
            onValueChange = onRepeatPasswordChange,
            visible = uiState.repeatPasswordVisible,
            onToggleVisible = onToggleRepeatPasswordVisible,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        PasswordCard(uiState)
        PrimaryButton(
            text = stringResource(Res.string.register_title),
            onClick = onRegister,
            enabled = uiState.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        SubmitFeedback(uiState.status)
    }
}

@Composable
private fun PasswordCard(uiState: RegisterUiState) {
    DetailCard(title = stringResource(Res.string.auth_password)) {
        PasswordChecklist(password = uiState.password, repeatedPassword = uiState.repeatPassword)
    }
}

private val sampleRegisterState = RegisterUiState(
    email = "jan@voorbeeld.nl",
    password = "Geheim123",
    repeatPassword = "",
    passwordVisible = true
)

private val sampleCompleteRegisterState = sampleRegisterState.copy(password = "Geheim123!", repeatPassword = "Geheim123!")

@Composable
private fun RegisterPreviewPhone(uiState: RegisterUiState) {
    RegisterContent(
        uiState = uiState,
        onEmailChange = { },
        onPasswordChange = { },
        onRepeatPasswordChange = { },
        onTogglePasswordVisible = { },
        onToggleRepeatPasswordVisible = { },
        onRegister = { },
        onBack = { },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    )
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun RegisterScreenPreview() {
    CarSharingTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
        ) {
            RegisterPreviewPhone(sampleRegisterState)
            RegisterPreviewPhone(sampleCompleteRegisterState.copy(status = SubmitStatus.Error(Res.string.auth_error_email_taken)))
            RegisterPreviewPhone(sampleCompleteRegisterState.copy(status = SubmitStatus.Loading))
        }
    }
}
