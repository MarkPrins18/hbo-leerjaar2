package nl.carsharing.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAuth
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.viewmodels.*
import org.koin.compose.viewmodel.koinViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    sessionExpired: Boolean = false,
    onLoggedIn: () -> Unit = { },
    onRegisterClick: () -> Unit = { },
    onBack: () -> Unit = { },
    viewModel: LoginViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.status) {
        if (uiState.status == SubmitStatus.Success) {
            onLoggedIn()
            viewModel.onNavigated()
        }
    }

    LoginContent(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisible = viewModel::onTogglePasswordVisible,
        onLogin = viewModel::onLogin,
        onRegisterClick = onRegisterClick,
        onBack = onBack,
        modifier = modifier,
        sessionExpired = sessionExpired
    )
}

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onLogin: () -> Unit,
    onRegisterClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sessionExpired: Boolean = false
) {
    AuthFrame(stringResource(Res.string.app_title), modifier, onBack) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.login_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(if (sessionExpired) Res.string.error_unauthorized else Res.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = if (sessionExpired) LocalAppColors.current.errorText else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Res.string.auth_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            placeholder = stringResource(Res.string.auth_email_placeholder),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(Res.string.auth_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            visible = uiState.passwordVisible,
            onToggleVisible = onTogglePasswordVisible,
            modifier = Modifier.fillMaxWidth()
        )
        PrimaryButton(
            text = stringResource(Res.string.login_button),
            onClick = onLogin,
            enabled = uiState.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        SubmitFeedback(uiState.status)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Text(stringResource(Res.string.login_no_account), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(Res.string.register_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(onClick = onRegisterClick)
            )
        }
    }
}

@Composable
private fun LoginPreviewSingle(uiState: LoginUiState, modifier: Modifier = Modifier) {
    LoginContent(
        uiState = uiState,
        onEmailChange = { },
        onPasswordChange = { },
        onTogglePasswordVisible = { },
        onLogin = { },
        onRegisterClick = { },
        onBack = { },
        modifier = modifier
    )
}

@Preview(widthDp = 384 * 3, heightDp = 824)
@Composable
private fun LoginScreenPreview() {
    val filled = LoginUiState(email = SampleAuth.email, password = SampleAuth.password)
    CarSharingTheme {
        PhonePreviewRow { phone ->
            LoginPreviewSingle(LoginUiState(), phone)
            LoginPreviewSingle(filled.copy(status = SubmitStatus.Error(Res.string.auth_error_invalid_credentials)), phone)
            LoginPreviewSingle(filled.copy(status = SubmitStatus.Loading), phone)
        }
    }
}
