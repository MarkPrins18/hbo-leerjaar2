package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.LoginForm
import nl.carsharing.app.ui.models.isComplete

data class LoginUiState(
    val form: LoginForm = LoginForm(),
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val canSubmit: Boolean
        get() = form.isComplete && status != SubmitStatus.Loading
}

/** State and events of the login screen (S04). A successful login keeps the token in [Session]. */
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val session: Session
) : ViewModel() {

    val uiState: StateFlow<LoginUiState>
        field = MutableStateFlow(LoginUiState())

    fun onFormChange(form: LoginForm) {
        uiState.update { it.copy(form = form, status = it.status.clearedError()) }
    }

    fun onLogin() {
        val state = uiState.value
        if (!state.canSubmit) return
        uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val status = submit(
                400 to Res.string.auth_error_invalid_input,
                401 to Res.string.auth_error_invalid_credentials
            ) {
                session.save(authRepository.login(state.form.email.trim(), state.form.password))
            }
            uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(status = SubmitStatus.Idle) }
    }
}
