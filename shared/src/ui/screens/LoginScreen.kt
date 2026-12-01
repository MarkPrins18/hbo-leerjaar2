package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.theme.*
import org.koin.compose.viewmodel.koinViewModel
import org.jetbrains.compose.resources.stringResource

/** S04: log in with email and password. Calls [onLoggedIn] once the token is kept. */
@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.status) {
        if (state.status == SubmitStatus.Success) onLoggedIn()
    }

    LoginContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisible = viewModel::onTogglePasswordVisible,
        onLogin = viewModel::onLogin,
        onRegisterClick = onRegisterClick,
        modifier = modifier
    )
}

@Composable
fun LoginContent(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onLogin: () -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuthFrame(stringResource(Res.string.app_title), modifier) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.login_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(Res.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Res.string.auth_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = state.email,
            onValueChange = onEmailChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(Res.string.auth_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            visible = state.passwordVisible,
            onToggleVisible = onTogglePasswordVisible,
            modifier = Modifier.fillMaxWidth()
        )
        PrimaryButton(
            text = stringResource(Res.string.login_button),
            onClick = onLogin,
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        SubmitFeedback(state.status)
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

/** Screen frame for login and register: a [TitleBar] without bottom navigation, the user is not logged in yet. */
@Composable
internal fun AuthFrame(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TitleBar(title, onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding),
            content = content
        )
    }
}

/** Spinner while the form is sent, the error message when it failed. */
@Composable
internal fun SubmitFeedback(status: SubmitStatus, modifier: Modifier = Modifier) {
    when (status) {
        SubmitStatus.Loading -> CircularProgressIndicator(
            modifier = modifier.padding(top = 4.dp).size(24.dp),
            strokeWidth = 2.dp
        )
        is SubmitStatus.Error -> Text(
            text = stringResource(status.error.message),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.errorText,
            modifier = modifier
        )
        SubmitStatus.Idle, SubmitStatus.Success -> { }
    }
}

private val sampleLoginState = LoginUiState(email = "eigenaar1@carshare.nl", password = "Geheim123!")

@Composable
private fun LoginPreviewPhone(state: LoginUiState) {
    LoginContent(
        state = state,
        onEmailChange = { },
        onPasswordChange = { },
        onTogglePasswordVisible = { },
        onLogin = { },
        onRegisterClick = { },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    )
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun LoginScreenPreview() {
    CarSharingTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
        ) {
            LoginPreviewPhone(LoginUiState())
            LoginPreviewPhone(sampleLoginState.copy(status = SubmitStatus.Error(AuthError.InvalidCredentials)))
            LoginPreviewPhone(sampleLoginState.copy(status = SubmitStatus.Loading))
        }
    }
}
