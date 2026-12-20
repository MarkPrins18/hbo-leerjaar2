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

@Composable
fun AccountScreen(
    themeMode: ThemeMode,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    onThemeModeChange: (ThemeMode) -> Unit = { },
    onLanguageChange: (AppLanguage) -> Unit = { },
    onMyCarsClick: () -> Unit = { },
    onRideHistoryClick: () -> Unit = { },
    onLogoutClick: () -> Unit = { },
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
        onLogoutClick = onLogoutClick,
        onReportProblemClick = { showDialog(AccountDialog.ReportProblem) },
        onRetry = viewModel::refresh,
        onTabClick = onTabClick,
        modifier = modifier
    )

    val state = uiState as? AccountUiState.Success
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
                errors = state.changeEmailErrors,
                canSave = state.canChangeEmail,
                onFormChange = viewModel::onChangeEmailFormChange,
                onConfirm = {
                    viewModel.onChangeEmail()
                    showDialog(AccountDialog.Options)
                },
                onDismiss = { showDialog(AccountDialog.Options) }
            )
            AccountDialog.ChangePassword -> ChangePasswordDialog(
                form = state.changePassword,
                canSave = state.canChangePassword,
                onFormChange = viewModel::onChangePasswordFormChange,
                onConfirm = {
                    viewModel.onChangePassword()
                    showDialog(AccountDialog.Options)
                },
                onDismiss = { showDialog(AccountDialog.Options) }
            )
            AccountDialog.DeleteAccount -> DeleteAccountDialog(
                form = state.deleteAccount,
                canDelete = state.canDeleteAccount,
                onFormChange = viewModel::onDeleteAccountFormChange,
                onConfirm = {
                    viewModel.onDeleteAccount()
                    showDialog(null)
                    onLogoutClick()
                },
                onDismiss = { showDialog(AccountDialog.Options) }
            )
            AccountDialog.ReportProblem -> ReportProblemDialog(
                form = state.problemReport,
                canSend = state.canReportProblem,
                onFormChange = viewModel::onProblemReportFormChange,
                onConfirm = {
                    viewModel.onReportProblem()
                    showDialog(null)
                },
                onDismiss = { showDialog(null) }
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
    onLogoutClick: () -> Unit,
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
                    onClick = onLogoutClick,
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
                onLogoutClick = onLogoutClick,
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
    onLogoutClick: () -> Unit,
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
            onClick = onLogoutClick,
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
private fun AccountOptionsDialog(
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
private fun ChangeEmailDialog(
    currentEmail: String,
    form: ChangeEmailForm,
    errors: EmailErrors,
    canSave: Boolean,
    onFormChange: (ChangeEmailForm) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_change_email),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = onConfirm, enabled = canSave)
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.common_cancel), onDismiss) },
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
            onValueChange = { onFormChange(form.copy(newEmail = it)) },
            placeholder = stringResource(Res.string.account_new_email_placeholder),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            isError = errors.email != null,
            modifier = Modifier.fillMaxWidth()
        )
        errors.email?.let { FieldErrorText(it.text()) }
        Text(stringResource(Res.string.account_confirm_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.password, { onFormChange(form.copy(password = it)) }, Modifier.fillMaxWidth())
        Text(
            text = stringResource(Res.string.account_email_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    form: ChangePasswordForm,
    canSave: Boolean,
    onFormChange: (ChangePasswordForm) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_change_password),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = onConfirm, enabled = canSave)
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.common_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(stringResource(Res.string.account_current_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.currentPassword, { onFormChange(form.copy(currentPassword = it)) }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_new_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.newPassword, { onFormChange(form.copy(newPassword = it)) }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(form.repeatPassword, { onFormChange(form.copy(repeatPassword = it)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        PasswordChecklist(password = form.newPassword, repeatedPassword = form.repeatPassword)
    }
}

@Composable
private fun DeleteAccountDialog(
    form: DeleteAccountForm,
    canDelete: Boolean,
    onFormChange: (DeleteAccountForm) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_delete_account),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.account_delete), onClick = onConfirm, enabled = canDelete)
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.common_cancel), onDismiss) },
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
        PasswordField(form.password, { onFormChange(form.copy(password = it)) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ReportProblemDialog(
    form: ProblemReportForm,
    canSend: Boolean,
    onFormChange: (ProblemReportForm) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_report_problem),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.report_send), onClick = onConfirm, enabled = canSend)
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.common_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.report_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.report_type), style = MaterialTheme.typography.bodyMedium)
        ChoiceChips(ProblemType.entries, form.type, { onFormChange(form.copy(type = it)) }) { stringResource(it.label) }
        Text(stringResource(Res.string.report_summary), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.summary,
            onValueChange = { onFormChange(form.copy(summary = it)) },
            placeholder = stringResource(Res.string.report_summary_placeholder),
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(Res.string.report_steps), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = form.steps,
            onValueChange = { onFormChange(form.copy(steps = it)) },
            placeholder = stringResource(Res.string.report_steps_placeholder),
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(Res.string.report_device_info),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun <T : Enum<T>> ChoiceDialog(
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
        dismissButton = { SecondaryButton(stringResource(Res.string.common_cancel), onDismiss) },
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
private fun AccountPreviewSingle(uiState: AccountUiState, modifier: Modifier = Modifier, themeMode: ThemeMode = ThemeMode.System) {
    AccountContent(
        uiState = uiState,
        themeMode = themeMode,
        language = AppLanguage.Dutch,
        onEditAccountClick = { },
        onThemeClick = { },
        onLanguageClick = { },
        onMyCarsClick = { },
        onRideHistoryClick = { },
        onLogoutClick = { },
        onReportProblemClick = { },
        onRetry = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun AccountScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            AccountPreviewSingle(AccountUiState.Success(SampleAccount.account), phone)
            AccountPreviewSingle(AccountUiState.Loading, phone)
            AccountPreviewSingle(AccountUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountScreenDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        PhonePreviewRow { phone ->
            AccountPreviewSingle(AccountUiState.Success(SampleAccount.account), phone, ThemeMode.Dark)
        }
    }
}

@Preview
@Composable
private fun AccountOptionsDialogPreview() {
    CarSharingTheme {
        AccountOptionsDialog(SampleAccount.account.email, { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangeEmailDialogPreview() {
    CarSharingTheme {
        val form = ChangeEmailForm(newEmail = "jan@")
        ChangeEmailDialog(SampleAccount.account.email, form, form.errors(), canSave = false, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangePasswordDialogPreview() {
    CarSharingTheme {
        ChangePasswordDialog(ChangePasswordForm(newPassword = SampleAccount.registerForm.password), canSave = false, { }, { }, { })
    }
}

@Preview
@Composable
private fun DeleteAccountDialogPreview() {
    CarSharingTheme {
        DeleteAccountDialog(DeleteAccountForm(), canDelete = false, { }, { }, { })
    }
}

@Preview
@Composable
private fun ReportProblemDialogPreview() {
    CarSharingTheme {
        ReportProblemDialog(ProblemReportForm(), canSend = false, { }, { }, { })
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
