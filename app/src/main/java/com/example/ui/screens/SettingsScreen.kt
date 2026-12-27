package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.MainActivity
import com.example.ObraSeguraApp
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import com.example.ui.BackupStatus
import com.example.ui.BackupUiState
import com.example.ui.components.LegalDisclaimerCard
import com.example.ui.components.LocalizedAlertDialog
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.RecoveryCodeOnceDialog
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.LocaleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupUiState: BackupUiState,
    isVerifyingPin: Boolean,
    onLanguageChange: (String) -> Unit,
    onCompanyDetailsChange: (companyName: String, supervisorName: String) -> Unit,
    onFontSizeChange: (FontSizeOption) -> Unit,
    onReminderDaysChange: (Int) -> Unit,
    onChangePinWithVerification: (currentPin: String, newPin: String, onResult: (String?) -> Unit) -> Unit,
    onBeforeLaunchFilePicker: () -> Unit,
    onCreateBackupFileSelected: (Uri?) -> Unit,
    onRestoreBackupFileSelected: (Uri?) -> Unit,
    onCancelPendingBackupDialog: () -> Unit,
    onCancelPendingRestoreConfirm: () -> Unit,
    onExecuteCreateBackup: (password: String) -> Unit,
    onInspectSelectedBackup: (password: String) -> Unit,
    onConfirmStagedRestore: (onRestartReady: () -> Unit) -> Unit,
    onEraseAllDataWithPin: (currentPin: String, onResult: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    hasUnfinishedDraft: Boolean = false,
) {
    val context = LocalContext.current

    var companyInput by remember { mutableStateOf(settings.companyName) }
    var supervisorInput by remember { mutableStateOf(settings.supervisorName) }
    var companySavedMessage by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinSavedMessage by remember { mutableStateOf(false) }
    var newRecoveryCode by remember { mutableStateOf<String?>(null) }

    var showEraseDialog by remember { mutableStateOf(false) }
    var emailCopiedMessage by remember { mutableStateOf(false) }

    val privacyUrl = stringResource(R.string.settings_privacy_url)
    val supportEmail = stringResource(R.string.settings_support_email)
    val supportSubject = stringResource(R.string.settings_support_email_subject)

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        onCreateBackupFileSelected(uri)
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        onRestoreBackupFileSelected(uri)
    }

    LaunchedEffect(settings.companyName, settings.supervisorName) {
        companyInput = settings.companyName
        supervisorInput = settings.supervisorName
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            )
        }

        // Language
        item {
            SettingsCard(
                title = stringResource(R.string.settings_language_section),
                icon = Icons.Rounded.Language,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = settings.languageCode == "es",
                        onClick = { onLanguageChange("es") },
                        label = {
                            Text(
                                text = stringResource(R.string.onboarding_lang_es),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("settings_lang_es"),
                    )
                    FilterChip(
                        selected = settings.languageCode == "en",
                        onClick = { onLanguageChange("en") },
                        label = {
                            Text(
                                text = stringResource(R.string.onboarding_lang_en),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("settings_lang_en"),
                    )
                }
            }
        }

        // Font Size
        item {
            SettingsCard(
                title = stringResource(R.string.settings_font_section),
                icon = Icons.Rounded.TextFields,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options = listOf(
                        FontSizeOption.NORMAL to stringResource(R.string.settings_font_normal),
                        FontSizeOption.LARGE to stringResource(R.string.settings_font_large),
                        FontSizeOption.XLARGE to stringResource(R.string.settings_font_xlarge),
                    )
                    options.forEach { (option, label) ->
                        FilterChip(
                            selected = settings.fontSize == option,
                            onClick = { onFontSizeChange(option) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("settings_font_${option.key}"),
                        )
                    }
                }
            }
        }

        // Company & Supervisor
        item {
            SettingsCard(
                title = stringResource(R.string.settings_company_section),
                icon = Icons.Rounded.Business,
            ) {
                OutlinedTextField(
                    value = companyInput,
                    onValueChange = {
                        companyInput = it
                        companySavedMessage = false
                    },
                    label = { Text(stringResource(R.string.onboarding_company_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_company_input"),
                )
                OutlinedTextField(
                    value = supervisorInput,
                    onValueChange = {
                        supervisorInput = it
                        companySavedMessage = false
                    },
                    label = { Text(stringResource(R.string.onboarding_supervisor_label)) },
                    placeholder = { Text(stringResource(R.string.onboarding_supervisor_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_supervisor_input"),
                )
                PrimaryNavyButton(
                    text = stringResource(R.string.settings_company_save),
                    icon = Icons.Rounded.Save,
                    enabled = companyInput.trim().isNotEmpty(),
                    onClick = {
                        onCompanyDetailsChange(companyInput.trim(), supervisorInput.trim())
                        companySavedMessage = true
                    },
                    testTag = "settings_company_save_button",
                )
                if (companySavedMessage) {
                    Text(
                        text = stringResource(R.string.settings_company_saved),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ObraSeguraTokens.colors.success,
                    )
                }
            }
        }

        // Optional Reminder Days
        item {
            SettingsCard(
                title = stringResource(R.string.settings_reminder_section),
                icon = Icons.Rounded.NotificationsActive,
            ) {
                Text(
                    text = stringResource(R.string.settings_reminder_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val choices = listOf(0, 30, 60, 90)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { days ->
                                FilterChip(
                                    selected = settings.reminderDays == days,
                                    onClick = { onReminderDaysChange(days) },
                                    label = {
                                        Text(
                                            text = if (days == 0) {
                                                stringResource(R.string.settings_reminder_off)
                                            } else {
                                                stringResource(R.string.settings_reminder_days, days)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("settings_reminder_$days"),
                                )
                            }
                        }
                    }
                }
            }
        }

        // PIN
        item {
            SettingsCard(
                title = stringResource(R.string.settings_pin_section),
                icon = Icons.Rounded.Lock,
            ) {
                Text(
                    text = stringResource(R.string.settings_pin_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryNavyButton(
                    text = stringResource(R.string.settings_pin_change),
                    icon = Icons.Rounded.Lock,
                    onClick = {
                        pinSavedMessage = false
                        showPinDialog = true
                    },
                    testTag = "settings_change_pin_button",
                )
                if (pinSavedMessage) {
                    Text(
                        text = stringResource(R.string.settings_pin_updated),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ObraSeguraTokens.colors.success,
                    )
                }
            }
        }

        // Encrypted Backup & Restore (SAF + AES-GCM)
        item {
            SettingsCard(
                title = stringResource(R.string.settings_backup_section),
                icon = Icons.Rounded.Backup,
            ) {
                Text(
                    text = stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val lastBackupLabel = if (settings.lastBackupAtMillis > 0L) {
                    LocaleHelper.formatDateTime(settings.lastBackupAtMillis, settings.languageCode)
                } else {
                    stringResource(R.string.settings_backup_never)
                }
                Text(
                    text = stringResource(R.string.settings_backup_last, lastBackupLabel),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                PrimaryNavyButton(
                    text = stringResource(R.string.settings_backup_create),
                    icon = Icons.Rounded.Backup,
                    enabled = !backupUiState.busy,
                    onClick = {
                        onBeforeLaunchFilePicker()
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        createBackupLauncher.launch("obra_segura_respaldo_$stamp.obraseg")
                    },
                    testTag = "settings_backup_create_button",
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.settings_backup_restore),
                    icon = Icons.Rounded.Restore,
                    enabled = !backupUiState.busy,
                    onClick = {
                        onBeforeLaunchFilePicker()
                        openBackupLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    testTag = "settings_backup_restore_button",
                )
                if (backupUiState.busy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.settings_backup_working),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                backupUiState.status?.let { status ->
                    val msg = when (status) {
                        is BackupStatus.Created -> stringResource(
                            R.string.settings_backup_created,
                            status.workerCount,
                            status.sessionCount,
                            status.signatureCount,
                        )
                        BackupStatus.CreateFailed -> stringResource(R.string.settings_backup_create_failed)
                        BackupStatus.Restored -> stringResource(R.string.settings_backup_restored)
                        BackupStatus.InvalidOrFailed -> stringResource(R.string.settings_backup_invalid)
                        BackupStatus.TooLarge -> stringResource(R.string.settings_backup_too_large)
                        BackupStatus.RestoreRecovered -> stringResource(R.string.settings_backup_restore_recovered)
                        BackupStatus.RestoreUnverified -> stringResource(R.string.settings_backup_restore_unverified)
                        BackupStatus.RestoreAbortedNoChanges -> stringResource(R.string.settings_backup_restore_no_changes)
                        BackupStatus.InsufficientStorage -> stringResource(R.string.settings_backup_no_space)
                    }
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (backupUiState.isError) MaterialTheme.colorScheme.error else ObraSeguraTokens.colors.success,
                    )
                }
            }
        }

        // Privacy
        item {
            SettingsCard(
                title = stringResource(R.string.legal_privacy_title),
                icon = Icons.Rounded.PrivacyTip,
            ) {
                Text(
                    text = stringResource(R.string.legal_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Legal Notice
        item {
            SettingsCard(
                title = stringResource(R.string.legal_notice_title),
                icon = Icons.Rounded.Gavel,
            ) {
                LegalDisclaimerCard()
                Text(
                    text = stringResource(R.string.legal_notice_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // About & Support
        item {
            SettingsCard(
                title = stringResource(R.string.settings_about_section),
                icon = Icons.Rounded.Info,
            ) {
                Text(
                    text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_developer_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.settings_support_label, supportEmail),
                    icon = Icons.Rounded.Email,
                    onClick = {
                        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$supportEmail")
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(supportEmail))
                            putExtra(Intent.EXTRA_SUBJECT, supportSubject)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val opened = runCatching {
                            context.startActivity(emailIntent)
                            true
                        }.getOrDefault(false)
                        if (!opened) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("support_email", supportEmail))
                            emailCopiedMessage = true
                        }
                    },
                    testTag = "settings_support_email_button",
                )
                if (emailCopiedMessage) {
                    Text(
                        text = stringResource(R.string.settings_support_copied, supportEmail),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ObraSeguraTokens.colors.success,
                    )
                }
                SecondaryOutlinedButton(
                    text = stringResource(R.string.settings_privacy_link_button),
                    icon = Icons.Rounded.OpenInBrowser,
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    testTag = "settings_privacy_link_button",
                )
            }
        }

        // Erase All Data (requires current PIN)
        item {
            SettingsCard(
                title = stringResource(R.string.settings_data_section),
                icon = Icons.Rounded.DeleteForever,
            ) {
                OutlinedButton(
                    onClick = { showEraseDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("settings_erase_all_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_delete_all),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showPinDialog) {
        ChangePinDialog(
            isVerifying = isVerifyingPin,
            onDismiss = { if (!isVerifyingPin) showPinDialog = false },
            onSubmit = { currentPin, newPin, onError ->
                onChangePinWithVerification(currentPin, newPin) { code ->
                    if (code == null) {
                        onError()
                    } else {
                        showPinDialog = false
                        pinSavedMessage = true
                        newRecoveryCode = code
                    }
                }
            },
        )
    }

    newRecoveryCode?.let { code ->
        RecoveryCodeOnceDialog(
            code = code,
            onDismiss = { newRecoveryCode = null },
        )
    }

    if (backupUiState.pendingCreateUri != null) {
        BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_create),
            isCreateMode = true,
            onDismiss = onCancelPendingBackupDialog,
            onConfirm = onExecuteCreateBackup,
        )
    }

    if (backupUiState.pendingRestoreUri != null) {
        BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_restore),
            isCreateMode = false,
            onDismiss = onCancelPendingBackupDialog,
            onConfirm = onInspectSelectedBackup,
        )
    }

    backupUiState.pendingInspection?.let { inspection ->
        LocalizedAlertDialog(
            onDismissRequest = onCancelPendingRestoreConfirm,
            title = { Text(stringResource(R.string.settings_backup_restore_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(
                            R.string.settings_backup_restore_confirm_body,
                            inspection.workerCount,
                            inspection.sessionCount,
                            inspection.signatureCount,
                        ),
                    )
                    if (hasUnfinishedDraft) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObraSeguraTokens.colors.warningContainer,
                            border = BorderStroke(1.dp, ObraSeguraTokens.colors.warning),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_backup_restore_draft_warning),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = ObraSeguraTokens.colors.onWarningContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupUiState.busy,
                    onClick = {
                        onConfirmStagedRestore {
                            val restartIntent = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                            context.startActivity(restartIntent)
                            LocaleHelper.findActivity(context)?.finish()
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_restore_confirm_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupUiState.busy,
                    onClick = onCancelPendingRestoreConfirm,
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showEraseDialog) {
        EraseAllDataPinDialog(
            isVerifying = isVerifyingPin,
            onDismiss = { if (!isVerifyingPin) showEraseDialog = false },
            onConfirmPin = { pin, onWrongPin ->
                onEraseAllDataWithPin(pin) { ok ->
                    if (ok) {
                        showEraseDialog = false
                    } else {
                        onWrongPin()
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            content()
        }
    }
}

@Composable
private fun ChangePinDialog(
    isVerifying: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String, newPin: String, onWrongCurrent: () -> Unit) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val pinLenErr = stringResource(R.string.onboarding_pin_error)
    val pinMismatchErr = stringResource(R.string.settings_pin_mismatch)
    val wrongCurrentErr = stringResource(R.string.settings_pin_wrong_current)

    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_pin_change)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            currentPin = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_pin_current_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            newPin = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_pin_new_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            confirmPin = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = {
                    when {
                        currentPin.length < 4 -> errorText = wrongCurrentErr
                        newPin.length != 6 -> errorText = pinLenErr
                        newPin != confirmPin -> errorText = pinMismatchErr
                        else -> onSubmit(currentPin, newPin) { errorText = wrongCurrentErr }
                    }
                },
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(if (isVerifying) R.string.pin_gate_verifying else R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    isCreateMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val minLen = if (isCreateMode) 8 else 6
    val pwdErr = stringResource(
        if (isCreateMode) R.string.settings_backup_password_error
        else R.string.settings_backup_restore_password_error,
    )
    val mismatchErr = stringResource(R.string.settings_backup_password_mismatch)
    val showLabel = stringResource(R.string.settings_backup_show_password)
    val hideLabel = stringResource(R.string.settings_backup_hide_password)

    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorText = null
                    },
                    label = {
                        Text(
                            stringResource(
                                if (isCreateMode) R.string.settings_backup_password_label
                                else R.string.settings_backup_restore_password_label,
                            ),
                        )
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.testTag("backup_password_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) hideLabel else showLabel,
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_password_input"),
                )
                if (isCreateMode) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorText = null
                        },
                        label = { Text(stringResource(R.string.settings_backup_password_confirm_label)) },
                        visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { showConfirmPassword = !showConfirmPassword },
                                modifier = Modifier.testTag("backup_password_confirm_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (showConfirmPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showConfirmPassword) hideLabel else showLabel,
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_password_confirm_input"),
                    )
                }
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        password.length < minLen -> errorText = pwdErr
                        isCreateMode && password != confirmPassword -> errorText = mismatchErr
                        else -> onConfirm(password)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("backup_password_confirm_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_continue),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("backup_password_cancel_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EraseAllDataPinDialog(
    isVerifying: Boolean,
    onDismiss: () -> Unit,
    onConfirmPin: (String, onWrongPin: () -> Unit) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val wrongPinErr = stringResource(R.string.settings_pin_wrong_current)

    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.settings_delete_confirm_body))
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            currentPin = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_pin_current_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_erase_pin_input"),
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = {
                    if (currentPin.length < 4) {
                        errorText = wrongPinErr
                    } else {
                        onConfirmPin(currentPin) { errorText = wrongPinErr }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("settings_confirm_erase_button"),
            ) {
                Text(
                    text = stringResource(
                        if (isVerifying) R.string.pin_gate_verifying
                        else R.string.settings_delete_confirm_button,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
