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

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val repeatPassword: String = "",
    val passwordVisible: Boolean = false,
    val repeatPasswordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val emailInvalid: Boolean
        get() = email.isNotBlank() && !isValidEmail(email)

    val canSubmit: Boolean
        get() = isValidEmail(email) &&
            isValidPassword(password) &&
            passwordsMatch(password, repeatPassword) &&
            status != SubmitStatus.Loading
}

/** State and events of the register screen (S05). After registering it logs in with the same details. */
class RegisterViewModel(
    private val authRepository: AuthRepository,
    private val session: Session,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<RegisterUiState>
        field = MutableStateFlow(RegisterUiState(email = savedStateHandle[EMAIL] ?: ""))

    // Set once registering succeeds, so a retry after a failed login does not register again and get a 409
    private var registeredEmail: String? = null

    fun onEmailChange(email: String) {
        savedStateHandle[EMAIL] = email
        uiState.update { it.copy(email = email, status = it.status.clearedError()) }
    }

    fun onPasswordChange(password: String) {
        uiState.update { it.copy(password = password, status = it.status.clearedError()) }
    }

    fun onRepeatPasswordChange(repeatPassword: String) {
        uiState.update { it.copy(repeatPassword = repeatPassword, status = it.status.clearedError()) }
    }

    fun onTogglePasswordVisible() {
        uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onToggleRepeatPasswordVisible() {
        uiState.update { it.copy(repeatPasswordVisible = !it.repeatPasswordVisible) }
    }

    fun onRegister() {
        val form = uiState.value
        if (!form.canSubmit) return
        uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val email = form.email.trim()
            val status = submit(
                400 to Res.string.auth_error_invalid_input,
                401 to Res.string.auth_error_invalid_credentials,
                409 to Res.string.auth_error_email_taken
            ) {
                if (email != registeredEmail) {
                    authRepository.register(email, form.password)
                    registeredEmail = email
                }
                session.save(authRepository.login(email, form.password))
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
