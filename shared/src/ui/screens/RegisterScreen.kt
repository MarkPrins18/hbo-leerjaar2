package nl.carsharing.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Check
import nl.carsharing.app.ui.icons.Close
import nl.carsharing.app.ui.theme.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** S05: create an account. Calls [onRegistered] after the automatic login that follows. */
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.status) {
        if (state.status == SubmitStatus.Success) onRegistered()
    }

    RegisterContent(
        state = state,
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
    state: RegisterUiState,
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
        Text(stringResource(Res.string.register_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(
            value = state.repeatPassword,
            onValueChange = onRepeatPasswordChange,
            visible = state.repeatPasswordVisible,
            onToggleVisible = onToggleRepeatPasswordVisible,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        PasswordCard(state)
        PrimaryButton(
            text = stringResource(Res.string.register_title),
            onClick = onRegister,
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        SubmitFeedback(state.status)
    }
}

internal val PasswordRequirement.label: StringResource
    get() = when (this) {
        PasswordRequirement.MinLength -> Res.string.register_requirement_min_length
        PasswordRequirement.Uppercase -> Res.string.register_requirement_uppercase
        PasswordRequirement.Lowercase -> Res.string.register_requirement_lowercase
        PasswordRequirement.Digit -> Res.string.register_requirement_digit
        PasswordRequirement.SpecialCharacter -> Res.string.register_requirement_special
    }

@Composable
private fun PasswordCard(state: RegisterUiState) {
    DetailCard(title = stringResource(Res.string.auth_password)) {
        StrengthRow(state.strength)
        PasswordRequirement.entries.forEach { requirement ->
            RequirementRow(
                text = stringResource(requirement.label, PASSWORD_MIN_LENGTH),
                met = requirement in state.metRequirements
            )
        }
        RequirementRow(stringResource(Res.string.register_requirement_match), state.passwordsMatch)
        if (state.passwordTooLong) {
            RequirementRow(stringResource(Res.string.register_requirement_max_bytes, PASSWORD_MAX_BYTES), met = false)
        }
    }
}

@Composable
internal fun StrengthRow(strength: Int) {
    val colors = MaterialTheme.colorScheme
    val label = when {
        strength <= 2 -> Res.string.register_strength_weak
        strength <= 4 -> Res.string.register_strength_medium
        else -> Res.string.register_strength_strong
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.register_strength),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(PasswordRequirement.entries.size) { index ->
                Box(
                    Modifier
                        .size(width = 16.dp, height = 10.dp)
                        .background(if (index < strength) colors.primary else colors.outlineVariant)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun RequirementRow(text: String, met: Boolean) {
    val color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (met) AppIcons.Check else AppIcons.Close,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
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
private fun RegisterPreviewPhone(state: RegisterUiState) {
    RegisterContent(
        state = state,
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
            RegisterPreviewPhone(sampleCompleteRegisterState.copy(status = SubmitStatus.Error(AuthError.EmailTaken)))
            RegisterPreviewPhone(sampleCompleteRegisterState.copy(status = SubmitStatus.Loading))
        }
    }
}
