package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.RideStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AccountRepository
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.ui.models.AccountSummary
import nl.carsharing.app.ui.models.ProblemType
import org.jetbrains.compose.resources.StringResource

data class ChangeEmailForm(
    val newEmail: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false
) {
    val emailInvalid: Boolean
        get() = newEmail.isNotBlank() && !isValidEmail(newEmail)

    val canSubmit: Boolean
        get() = isValidEmail(newEmail) && password.isNotEmpty()
}

data class ChangePasswordForm(
    val currentPassword: String = "",
    val newPassword: String = "",
    val repeatPassword: String = "",
    val currentPasswordVisible: Boolean = false,
    val newPasswordVisible: Boolean = false,
    val repeatPasswordVisible: Boolean = false
) {
    val canSubmit: Boolean
        get() = currentPassword.isNotEmpty() &&
            isValidPassword(newPassword) &&
            passwordsMatch(newPassword, repeatPassword)
}

data class DeleteAccountForm(
    val password: String = "",
    val passwordVisible: Boolean = false
) {
    val canSubmit: Boolean
        get() = password.isNotEmpty()
}

data class ProblemReportForm(
    val type: ProblemType = ProblemType.Bug,
    val summary: String = "",
    val steps: String = ""
) {
    val canSubmit: Boolean
        get() = summary.isNotBlank()
}

sealed interface AccountUiState {
    data object Loading : AccountUiState
    data class Success(
        val account: AccountSummary,
        val changeEmail: ChangeEmailForm = ChangeEmailForm(),
        val changePassword: ChangePasswordForm = ChangePasswordForm(),
        val deleteAccount: DeleteAccountForm = DeleteAccountForm(),
        val problemReport: ProblemReportForm = ProblemReportForm()
    ) : AccountUiState
    data class Error(val message: StringResource) : AccountUiState
}

class AccountViewModel(
    private val accountRepository: AccountRepository,
    private val rideRepository: RideRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<AccountUiState>
        field = MutableStateFlow<AccountUiState>(AccountUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { rideRepository.rideChanges.collect { reload() } }
        viewModelScope.launch { carRepository.carChanges.collect { reload() } }
    }

    fun refresh() {
        uiState.value = AccountUiState.Loading
        reload()
    }

    // Without Loading: the account on screen and an open dialog stay until the new data arrives
    private fun reload() {
        loader.load({ message -> uiState.update { it as? AccountUiState.Success ?: AccountUiState.Error(message) } }) {
            val account = coroutineScope {
                val user = async { accountRepository.me() }
                val cars = async { carRepository.myCars() }
                val rides = async { rideRepository.all() }
                AccountSummary(
                    email = user.await().email,
                    bonusPoints = user.await().bonusPoints,
                    completedRides = rides.await().count { it.status == RideStatus.COMPLETED },
                    carCount = cars.await().size
                )
            }
            uiState.update { (it as? AccountUiState.Success)?.copy(account = account) ?: AccountUiState.Success(account) }
        }
    }

    fun onDialogChange() {
        updateSuccess {
            it.copy(
                changeEmail = ChangeEmailForm(),
                changePassword = ChangePasswordForm(),
                deleteAccount = DeleteAccountForm(),
                problemReport = ProblemReportForm()
            )
        }
    }

    fun onNewEmailChange(email: String) {
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(newEmail = email)) }
    }

    fun onEmailPasswordChange(password: String) {
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(password = password)) }
    }

    fun onToggleEmailPasswordVisible() {
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(passwordVisible = !it.changeEmail.passwordVisible)) }
    }

    fun onChangeEmail() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.changeEmail.canSubmit) return
        // TODO backend: change the email on the server (no endpoint yet)
    }

    fun onCurrentPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(currentPassword = password)) }
    }

    fun onNewPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(newPassword = password)) }
    }

    fun onRepeatPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(repeatPassword = password)) }
    }

    fun onToggleCurrentPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(currentPasswordVisible = !it.changePassword.currentPasswordVisible))
        }
    }

    fun onToggleNewPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(newPasswordVisible = !it.changePassword.newPasswordVisible))
        }
    }

    fun onToggleRepeatPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(repeatPasswordVisible = !it.changePassword.repeatPasswordVisible))
        }
    }

    fun onChangePassword() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.changePassword.canSubmit) return
        // TODO backend: change the password on the server (no endpoint yet)
    }

    fun onDeletePasswordChange(password: String) {
        updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(password = password)) }
    }

    fun onToggleDeletePasswordVisible() {
        updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(passwordVisible = !it.deleteAccount.passwordVisible)) }
    }

    fun onDeleteAccount() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.deleteAccount.canSubmit) return
        // TODO backend: delete the account on the server before logging out (no endpoint yet)
    }

    fun onProblemTypeChange(type: ProblemType) {
        updateSuccess { it.copy(problemReport = it.problemReport.copy(type = type)) }
    }

    fun onProblemSummaryChange(summary: String) {
        updateSuccess { it.copy(problemReport = it.problemReport.copy(summary = summary)) }
    }

    fun onProblemStepsChange(steps: String) {
        updateSuccess { it.copy(problemReport = it.problemReport.copy(steps = steps)) }
    }

    fun onReportProblem() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.problemReport.canSubmit) return
        // TODO backend: send the report to the server (no endpoint yet)
    }

    private fun updateSuccess(transform: (AccountUiState.Success) -> AccountUiState.Success) {
        uiState.update { if (it is AccountUiState.Success) transform(it) else it }
    }
}
