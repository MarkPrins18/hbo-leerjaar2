package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session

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
    private val session: Session
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, status = it.status.clearedError()) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, status = it.status.clearedError()) }
    }

    fun onTogglePasswordVisible() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onLogin() {
        val form = _uiState.value
        if (!form.canSubmit) return
        _uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val status = submit {
                session.save(authRepository.login(form.email.trim(), form.password))
            }
            _uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        _uiState.update { it.copy(status = SubmitStatus.Idle) }
    }
}
