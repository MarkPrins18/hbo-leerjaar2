package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.EmailErrors
import nl.carsharing.app.ui.models.RegisterForm
import nl.carsharing.app.ui.models.errors
import nl.carsharing.app.ui.models.isComplete

data class RegisterUiState(
    val form: RegisterForm = RegisterForm(),
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val errors: EmailErrors = form.errors()
    val canSubmit: Boolean
        get() = form.isComplete && errors.none && status != SubmitStatus.Loading
}

/** State and events of the register screen (S05). After registering it logs in with the same details. */
class RegisterViewModel(
    private val authRepository: AuthRepository,
    private val session: Session
) : ViewModel() {

    val uiState: StateFlow<RegisterUiState>
        field = MutableStateFlow(RegisterUiState())

    // Set once registering succeeds, so a retry after a failed login does not register again and get a 409
    private var registeredEmail: String? = null

    fun onFormChange(form: RegisterForm) {
        uiState.update { it.copy(form = form, status = it.status.clearedError()) }
    }

    fun onRegister() {
        val state = uiState.value
        if (!state.canSubmit) return
        uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val email = state.form.email.trim()
            val password = state.form.password
            val status = submit(
                401 to Res.string.auth_error_invalid_credentials,
                409 to Res.string.auth_error_email_taken
            ) {
                if (email != registeredEmail) {
                    authRepository.register(RegisterRequest(email, password))
                    registeredEmail = email
                }
                session.save(authRepository.login(LoginRequest(email, password)))
            }
            uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(status = SubmitStatus.Idle) }
    }
}
