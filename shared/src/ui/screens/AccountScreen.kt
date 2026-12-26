package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.data.*
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAccount
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.text
import nl.carsharing.app.ui.viewmodels.*
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel

private enum class AccountDialog { Options, ChangeEmail, ChangePassword, DeleteAccount, ReportProblem, Theme, Language }

private val sampleAccountState = AccountUiState.Success(SampleAccount.summary)

@Composable
fun AccountScreen(
    themeMode: ThemeMode,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    onThemeModeChange: (ThemeMode) -> Unit = { },
    onLanguageChange: (AppLanguage) -> Unit = { },
    onMyCarsClick: () -> Unit = { },
    onRideHistoryClick: () -> Unit = { },
    onLogout: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: AccountViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    val showDialog: (AccountDialog?) -> Unit = {
        dialog = it
        viewModel.onDialogChange()
    }

    AccountContent(
        uiState = uiState,
        themeMode = themeMode,
        language = language,
        onEditAccountClick = { showDialog(AccountDialog.Options) },
        onThemeClick = { showDialog(AccountDialog.Theme) },
        onLanguageClick = { showDialog(AccountDialog.Language) },
        onMyCarsClick = onMyCarsClick,
        onRideHistoryClick = onRideHistoryClick,
        onLogout = onLogout,
        onReportProblemClick = { showDialog(AccountDialog.ReportProblem) },
        onRetry = viewModel::refresh,
        onTabClick = onTabClick,
        modifier = modifier
    )

    val state = uiState as? AccountUiState.Success
    val accountDeleted = state?.deleteAccount?.status == SubmitStatus.Success
    LaunchedEffect(accountDeleted) {
        if (accountDeleted) {
            showDialog(null)
            onLogout()
        }
    }
    if (state != null) {
        when (dialog) {
            AccountDialog.Options -> AccountOptionsDialog(
                email = state.account.email,
                onChangeEmailClick = { showDialog(AccountDialog.ChangeEmail) },
                onChangePasswordClick = { showDialog(AccountDialog.ChangePassword) },
                onDeleteAccountClick = { showDialog(AccountDialog.DeleteAccount) },
                onDismiss = { showDialog(null) }
            )
            AccountDialog.ChangeEmail -> ChangeEmailDialog(
                currentEmail = state.account.email,
                form = state.changeEmail,
                onNewEmailChange = viewModel::onNewEmailChange,
                onPasswordChange = viewModel::onEmailPasswordChange,
                onTogglePasswordVisible = viewModel::onToggleEmailPasswordVisible,
                onConfirm = viewModel::onChangeEmail,
                onDismiss = { if (state.changeEmail.status != SubmitStatus.Loading) showDialog(AccountDialog.Options) }
            )
            AccountDialog.ChangePassword -> ChangePasswordDialog(
                form = state.changePassword,
                onCurrentPasswordChange = viewModel::onCurrentPasswordChange,
                onNewPasswordChange = viewModel::onNewPasswordChange,
                onRepeatPasswordChange = viewModel::onRepeatPasswordChange,
                onToggleCurrentPasswordVisible = viewModel::onToggleCurrentPasswordVisible,
                onToggleNewPasswordVisible = viewModel::onToggleNewPasswordVisible,
                onToggleRepeatPasswordVisible = viewModel::onToggleRepeatPasswordVisible,
                onConfirm = viewModel::onChangePassword,
                onDismiss = { if (state.changePassword.status != SubmitStatus.Loading) showDialog(AccountDialog.Options) }
            )
            AccountDialog.DeleteAccount -> DeleteAccountDialog(
                form = state.deleteAccount,
                onPasswordChange = viewModel::onDeletePasswordChange,
                onTogglePasswordVisible = viewModel::onToggleDeletePasswordVisible,
                onConfirm = viewModel::onDeleteAccount,
                onDismiss = { if (state.deleteAccount.status != SubmitStatus.Loading) showDialog(AccountDialog.Options) }
            )
            AccountDialog.ReportProblem -> ReportProblemDialog(
                form = state.problemReport,
                onTypeChange = viewModel::onProblemTypeChange,
                onSummaryChange = viewModel::onProblemSummaryChange,
                onStepsChange = viewModel::onProblemStepsChange,
                onConfirm = viewModel::onReportProblem,
                onDismiss = { if (state.problemReport.status != SubmitStatus.Loading) showDialog(null) }
            )
            AccountDialog.Theme -> ChoiceDialog(
                title = stringResource(Res.string.account_theme),
                hint = stringResource(Res.string.theme_hint),
                options = ThemeMode.entries,
                selected = themeMode,
                label = { it.label },
                onConfirm = {
                    onThemeModeChange(it)
                    showDialog(null)
                },
                onDismiss = { showDialog(null) }
            )
            AccountDialog.Language -> ChoiceDialog(
                title = stringResource(Res.string.account_language),
                hint = stringResource(Res.string.language_hint),
                options = AppLanguage.entries,
                selected = language,
                label = { it.label },
                onConfirm = {
                    onLanguageChange(it)
                    showDialog(null)
                },
                onDismiss = { showDialog(null) }
            )
            null -> { }
        }
    }
}

@Composable
fun AccountContent(
    uiState: AccountUiState,
    themeMode: ThemeMode,
    language: AppLanguage,
    onEditAccountClick: () -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onMyCarsClick: () -> Unit,
    onRideHistoryClick: () -> Unit,
    onLogout: () -> Unit,
    onReportProblemClick: () -> Unit,
    onRetry: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.account_title), NavigationTab.Account, onTabClick, modifier) { bodyModifier ->
        when (uiState) {
            AccountUiState.Loading -> LoadingIndicator(bodyModifier)
            // TODO: keep the theme and language choice reachable when the account does not load (also the dialogs above, now only shown in Success)
            is AccountUiState.Error -> Column(bodyModifier.padding(ScreenContentPadding)) {
                LoadError(uiState.message, onRetry, Modifier.weight(1f))
                SecondaryButton(
                    text = stringResource(Res.string.account_logout),
                    onClick = onLogout,
                    icon = AppIcons.Logout,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is AccountUiState.Success -> AccountDetails(
                account = uiState.account,
                themeMode = themeMode,
                language = language,
                onEditAccountClick = onEditAccountClick,
                onThemeClick = onThemeClick,
                onLanguageClick = onLanguageClick,
                onMyCarsClick = onMyCarsClick,
                onRideHistoryClick = onRideHistoryClick,
                onLogout = onLogout,
                onReportProblemClick = onReportProblemClick,
                modifier = bodyModifier
            )
        }
    }
}

@Composable
private fun AccountDetails(
    account: AccountSummary,
    themeMode: ThemeMode,
    language: AppLanguage,
    onEditAccountClick: () -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onMyCarsClick: () -> Unit,
    onRideHistoryClick: () -> Unit,
    onLogout: () -> Unit,
    onReportProblemClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        ProfileRow(account.email, onEditAccountClick)

        SectionHeader(stringResource(Res.string.account_section_appearance), Modifier.padding(top = 8.dp))
        MenuRow(
            icon = AppIcons.DarkMode,
            label = stringResource(Res.string.account_theme),
            onClick = onThemeClick,
            value = stringResource(themeMode.label)
        )

        SectionHeader(stringResource(Res.string.account_language), Modifier.padding(top = 8.dp))
        MenuRow(
            icon = AppIcons.Language,
            label = stringResource(Res.string.account_language),
            onClick = onLanguageClick,
            value = stringResource(language.label)
        )

        SectionHeader(stringResource(Res.string.account_section_your_cars), Modifier.padding(top = 8.dp))
        MenuRow(AppIcons.Key, stringResource(Res.string.account_my_cars, account.carCount), onMyCarsClick)

        SectionHeader(stringResource(Res.string.ride_history_rides), Modifier.padding(top = 8.dp))
        MenuRow(AppIcons.Schedule, stringResource(Res.string.account_ride_history_count, account.completedRides), onRideHistoryClick)

        SectionHeader(stringResource(Res.string.account_bonus_points), Modifier.padding(top = 8.dp))
        StatRow(
            firstLabel = stringResource(Res.string.account_balance),
            firstValue = account.bonusPoints.toString(),
            secondLabel = stringResource(Res.string.account_completed_rides),
            secondValue = account.completedRides.toString(),
            emphasizeFirst = true
        )

        SecondaryButton(
            text = stringResource(Res.string.account_logout),
            onClick = onLogout,
            icon = AppIcons.Logout,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        MenuRow(
            icon = AppIcons.BugReport,
            label = stringResource(Res.string.account_report_problem),
            onClick = onReportProblemClick,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun ProfileRow(email: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .background(LocalAppColors.current.photoPlaceholder, MaterialTheme.shapes.extraSmall)
        ) {
            Icon(AppIcons.Person, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = email,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(Res.string.account_edit_details),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun AccountOptionsDialog(
    email: String,
    onChangeEmailClick: () -> Unit,
    onChangePasswordClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_title),
        onDismiss = onDismiss,
        confirmButton = { SecondaryButton(stringResource(Res.string.common_close), onDismiss) },
        modifier = modifier
    ) {
        Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Mail, stringResource(Res.string.account_change_email), onChangeEmailClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Lock, stringResource(Res.string.account_change_password), onChangePasswordClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Delete, stringResource(Res.string.account_delete_account), onDeleteAccountClick)
    }
}

@Composable
internal fun ChangeEmailDialog(
    currentEmail: String,
    form: ChangeEmailForm,
    onNewEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (form.status == SubmitStatus.Success) {
        DoneDialog(
            title = stringResource(Res.string.account_change_email),
            message = stringResource(Res.string.account_email_changed, currentEmail),
            onDismiss = onDismiss,
            modifier = modifier
        )
        return
    }
    FormDialog(
        title = stringResource(Res.string.account_change_email),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = onConfirm, enabled = form.canSubmit)
        },
        dismissButton = {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss, enabled = form.status != SubmitStatus.Loading)
        },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.account_current_email, currentEmail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.account_new_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.newEmail,
            onValueChange = onNewEmailChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        if (form.emailInvalid) {
            Text(
                text = stringResource(Res.string.account_email_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.errorText
            )
        }
        Text(stringResource(Res.string.account_confirm_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.password, onPasswordChange, form.passwordVisible, onTogglePasswordVisible, Modifier.fillMaxWidth())
        Text(
            text = stringResource(Res.string.account_email_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SubmitFeedback(form.status)
    }
}

@Composable
internal fun ChangePasswordDialog(
    form: ChangePasswordForm,
    onCurrentPasswordChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onRepeatPasswordChange: (String) -> Unit,
    onToggleCurrentPasswordVisible: () -> Unit,
    onToggleNewPasswordVisible: () -> Unit,
    onToggleRepeatPasswordVisible: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (form.status == SubmitStatus.Success) {
        DoneDialog(
            title = stringResource(Res.string.account_change_password),
            message = stringResource(Res.string.account_password_changed),
            onDismiss = onDismiss,
            modifier = modifier
        )
        return
    }
    FormDialog(
        title = stringResource(Res.string.account_change_password),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = onConfirm, enabled = form.canSubmit)
        },
        dismissButton = {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss, enabled = form.status != SubmitStatus.Loading)
        },
        modifier = modifier
    ) {
        Text(stringResource(Res.string.account_current_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.currentPassword, onCurrentPasswordChange, form.currentPasswordVisible, onToggleCurrentPasswordVisible, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_new_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.newPassword, onNewPasswordChange, form.newPasswordVisible, onToggleNewPasswordVisible, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.repeatPassword, onRepeatPasswordChange, form.repeatPasswordVisible, onToggleRepeatPasswordVisible, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        PasswordChecklist(password = form.newPassword, repeatedPassword = form.repeatPassword)
        SubmitFeedback(form.status)
    }
}

@Composable
internal fun DeleteAccountDialog(
    form: DeleteAccountForm,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_delete_account),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.account_delete), onClick = onConfirm, enabled = form.canSubmit)
        },
        dismissButton = {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss, enabled = form.status != SubmitStatus.Loading)
        },
        modifier = modifier
    ) {
        Text(stringResource(Res.string.account_delete_warning), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(Res.string.account_delete_restriction),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(Res.string.account_confirm_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.password, onPasswordChange, form.passwordVisible, onTogglePasswordVisible, Modifier.fillMaxWidth())
        SubmitFeedback(form.status)
    }
}

@Composable
internal fun ReportProblemDialog(
    form: ProblemReportForm,
    onTypeChange: (ProblemType) -> Unit,
    onSummaryChange: (String) -> Unit,
    onStepsChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (form.status == SubmitStatus.Success) {
        DoneDialog(
            title = stringResource(Res.string.account_report_problem),
            message = stringResource(Res.string.report_sent),
            onDismiss = onDismiss,
            modifier = modifier
        )
        return
    }
    FormDialog(
        title = stringResource(Res.string.account_report_problem),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.report_send), onClick = onConfirm, enabled = form.canSubmit)
        },
        dismissButton = {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss, enabled = form.status != SubmitStatus.Loading)
        },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.report_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.report_type), style = MaterialTheme.typography.bodyMedium)
        ChoiceChips(ProblemType.entries, form.type, onTypeChange) { stringResource(it.label) }
        Text(stringResource(Res.string.report_summary), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.summary,
            onValueChange = onSummaryChange,
            isError = form.summaryError != null,
            modifier = Modifier.fillMaxWidth()
        )
        form.summaryError?.let { FieldErrorText(it.text()) }
        Text(stringResource(Res.string.report_steps), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.steps,
            onValueChange = onStepsChange,
            minLines = 3,
            isError = form.stepsError != null,
            modifier = Modifier.fillMaxWidth()
        )
        form.stepsError?.let { FieldErrorText(it.text()) }
        SubmitFeedback(form.status)
    }
}

/** Shown in place of a form dialog once its action succeeded. */
@Composable
private fun DoneDialog(title: String, message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    FormDialog(
        title = title,
        onDismiss = onDismiss,
        confirmButton = { SecondaryButton(stringResource(Res.string.common_close), onDismiss) },
        modifier = modifier
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun <T : Enum<T>> ChoiceDialog(
    title: String,
    hint: String,
    options: List<T>,
    selected: T,
    label: (T) -> StringResource,
    onConfirm: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var choice by rememberSaveable { mutableStateOf(selected) }

    FormDialog(
        title = title,
        onDismiss = onDismiss,
        confirmButton = { PrimaryButton(stringResource(Res.string.common_save), onClick = { onConfirm(choice) }) },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
                RadioOptionRow(
                    label = stringResource(label(option)),
                    selected = option == choice,
                    onClick = { choice = option }
                )
            }
        }
    }
}

@Composable
private fun DialogOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun RadioOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AccountPreviewPhone(uiState: AccountUiState, themeMode: ThemeMode = ThemeMode.System) {
    AccountContent(
        uiState = uiState,
        themeMode = themeMode,
        language = AppLanguage.Dutch,
        onEditAccountClick = { },
        onThemeClick = { },
        onLanguageClick = { },
        onMyCarsClick = { },
        onRideHistoryClick = { },
        onLogout = { },
        onReportProblemClick = { },
        onRetry = { },
        onTabClick = { },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    )
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun AccountScreenPreview() {
    CarSharingTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
        ) {
            AccountPreviewPhone(sampleAccountState)
            AccountPreviewPhone(AccountUiState.Loading)
            AccountPreviewPhone(AccountUiState.Error(Res.string.error_network))
        }
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountScreenDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)) {
            AccountPreviewPhone(sampleAccountState, themeMode = ThemeMode.Dark)
        }
    }
}

@Preview
@Composable
private fun AccountOptionsDialogPreview() {
    CarSharingTheme {
        AccountOptionsDialog(SampleAccount.summary.email, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangeEmailDialogPreview() {
    CarSharingTheme {
        ChangeEmailDialog(SampleAccount.summary.email, ChangeEmailForm(newEmail = "jan@"), { }, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangePasswordDialogPreview() {
    CarSharingTheme {
        ChangePasswordDialog(ChangePasswordForm(newPassword = "Geheim1"), { }, { }, { }, { }, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun DeleteAccountDialogPreview() {
    CarSharingTheme {
        DeleteAccountDialog(DeleteAccountForm(), { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangeEmailDialogErrorPreview() {
    CarSharingTheme {
        ChangeEmailDialog(
            SampleAccount.summary.email,
            ChangeEmailForm(newEmail = "piet@voorbeeld.nl", password = "geheim", status = SubmitStatus.Error(Res.string.auth_error_email_taken)),
            { }, { }, { }, { }, { }
        )
    }
}

@Preview
@Composable
private fun ChangePasswordDialogDonePreview() {
    CarSharingTheme {
        ChangePasswordDialog(ChangePasswordForm(status = SubmitStatus.Success), { }, { }, { }, { }, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun DeleteAccountDialogLoadingPreview() {
    CarSharingTheme {
        DeleteAccountDialog(DeleteAccountForm(password = "geheim", status = SubmitStatus.Loading), { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ReportProblemDialogPreview() {
    CarSharingTheme {
        ReportProblemDialog(ProblemReportForm(), { }, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ThemeDialogPreview() {
    CarSharingTheme {
        ChoiceDialog(
            stringResource(Res.string.account_theme),
            stringResource(Res.string.theme_hint),
            ThemeMode.entries,
            ThemeMode.System,
            { it.label },
            { },
            { }
        )
    }
}

@Preview
@Composable
private fun LanguageDialogPreview() {
    CarSharingTheme {
        ChoiceDialog(
            stringResource(Res.string.account_language),
            stringResource(Res.string.language_hint),
            AppLanguage.entries,
            AppLanguage.Dutch,
            { it.label },
            { },
            { }
        )
    }
}
