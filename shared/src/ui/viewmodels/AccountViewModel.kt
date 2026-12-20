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
import nl.carsharing.app.ui.models.*
import org.jetbrains.compose.resources.StringResource

sealed interface AccountUiState {
    data object Loading : AccountUiState
    data class Success(
        val account: AccountSummary,
        val changeEmail: ChangeEmailForm = ChangeEmailForm(),
        val changePassword: ChangePasswordForm = ChangePasswordForm(),
        val deleteAccount: DeleteAccountForm = DeleteAccountForm(),
        val problemReport: ProblemReportForm = ProblemReportForm()
    ) : AccountUiState {
        val changeEmailErrors: EmailErrors = changeEmail.errors()
        val canChangeEmail: Boolean get() = changeEmail.isComplete && changeEmailErrors.none
        val canChangePassword: Boolean get() = changePassword.isComplete
        val canDeleteAccount: Boolean get() = deleteAccount.isComplete
        val canReportProblem: Boolean get() = problemReport.isComplete
    }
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
                val user = async { accountRepository.getAccount() }
                val cars = async { carRepository.getMyCars() }
                val rides = async { rideRepository.getMyRides() }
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
        uiState.update {
            if (it is AccountUiState.Success) {
                it.copy(
                    changeEmail = ChangeEmailForm(),
                    changePassword = ChangePasswordForm(),
                    deleteAccount = DeleteAccountForm(),
                    problemReport = ProblemReportForm()
                )
            } else {
                it
            }
        }
    }

    fun onChangeEmailFormChange(form: ChangeEmailForm) {
        uiState.update { if (it is AccountUiState.Success) it.copy(changeEmail = form) else it }
    }

    fun onChangeEmail() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.canChangeEmail) return
        // TODO backend: change the email on the server (no endpoint yet)
    }

    fun onChangePasswordFormChange(form: ChangePasswordForm) {
        uiState.update { if (it is AccountUiState.Success) it.copy(changePassword = form) else it }
    }

    fun onChangePassword() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.canChangePassword) return
        // TODO backend: change the password on the server (no endpoint yet)
    }

    fun onDeleteAccountFormChange(form: DeleteAccountForm) {
        uiState.update { if (it is AccountUiState.Success) it.copy(deleteAccount = form) else it }
    }

    fun onDeleteAccount() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.canDeleteAccount) return
        // TODO backend: delete the account on the server before logging out (no endpoint yet)
    }

    fun onProblemReportFormChange(form: ProblemReportForm) {
        uiState.update { if (it is AccountUiState.Success) it.copy(problemReport = form) else it }
    }

    fun onReportProblem() {
        val state = uiState.value as? AccountUiState.Success ?: return
        if (!state.canReportProblem) return
        // TODO backend: send the report to the server (no endpoint yet)
    }
}
