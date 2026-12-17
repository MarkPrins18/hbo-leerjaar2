package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.resources.*

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val canSubmit: Boolean
        get() = email.isNotBlank() && password.isNotEmpty() && status != SubmitStatus.Loading
}

/** State and events of the login screen (S04). A successful login keeps the token in [Session]. */
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val session: Session,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<LoginUiState>
        field = MutableStateFlow(LoginUiState(email = savedStateHandle[EMAIL] ?: ""))

    fun onEmailChange(email: String) {
        savedStateHandle[EMAIL] = email
        uiState.update { it.copy(email = email, status = it.status.clearedError()) }
    }

    fun onPasswordChange(password: String) {
        uiState.update { it.copy(password = password, status = it.status.clearedError()) }
    }

    fun onTogglePasswordVisible() {
        uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onLogin() {
        val form = uiState.value
        if (!form.canSubmit) return
        uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val status = submit(
                400 to Res.string.auth_error_invalid_input,
                401 to Res.string.auth_error_invalid_credentials
            ) {
                session.save(authRepository.login(form.email.trim(), form.password))
            }
            uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(status = SubmitStatus.Idle) }
    }

    private companion object {
        const val EMAIL = "email"
    }
}
