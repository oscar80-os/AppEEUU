package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.MainActivity
import com.example.ObraSeguraApp
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import com.example.ui.components.LegalDisclaimerCard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.RecoveryCodeOnceDialog
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.BackupHelper
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onLanguageChange: (String) -> Unit,
    onCompanyDetailsChange: (companyName: String, supervisorName: String) -> Unit,
    onFontSizeChange: (FontSizeOption) -> Unit,
    onReminderDaysChange: (Int) -> Unit,
    onChangePinWithVerification: (currentPin: String, newPin: String, onResult: (String?) -> Unit) -> Unit,
    onBackupCompleted: () -> Unit,
    onEraseAllDataWithPin: (currentPin: String, onResult: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var companyInput by remember { mutableStateOf(settings.companyName) }
    var supervisorInput by remember { mutableStateOf(settings.supervisorName) }
    var companySavedMessage by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinSavedMessage by remember { mutableStateOf(false) }
    var newRecoveryCode by remember { mutableStateOf<String?>(null) }

    var showEraseDialog by remember { mutableStateOf(false) }

    // Encrypted backup & restore state
    var pendingCreateUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var validatedRestoreZip by remember { mutableStateOf<ByteArray?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupStatusMsg by remember { mutableStateOf<String?>(null) }
    var backupStatusIsError by remember { mutableStateOf(false) }

    var privacyPlaceholderMsg by remember { mutableStateOf(false) }

    val backupCreatedText = stringResource(R.string.settings_backup_created)
    val backupRestoredText = stringResource(R.string.settings_backup_restored)
    val backupInvalidText = stringResource(R.string.settings_backup_invalid)
    val privacyUrl = stringResource(R.string.settings_privacy_url)

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            pendingCreateUri = uri
            backupStatusMsg = null
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            backupStatusMsg = null
        }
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
                    enabled = !backupBusy,
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        createBackupLauncher.launch("obra_segura_respaldo_$stamp.obraseg")
                    },
                    testTag = "settings_backup_create_button",
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.settings_backup_restore),
                    icon = Icons.Rounded.Restore,
                    enabled = !backupBusy,
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    testTag = "settings_backup_restore_button",
                )
                if (backupBusy) {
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
                backupStatusMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (backupStatusIsError) MaterialTheme.colorScheme.error else ObraSeguraTokens.colors.success,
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
                    text = stringResource(
                        R.string.settings_support_label,
                        stringResource(R.string.settings_support_email),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.settings_privacy_link_button),
                    icon = Icons.Rounded.OpenInBrowser,
                    onClick = {
                        if (privacyUrl.startsWith("https://")) {
                            privacyPlaceholderMsg = false
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        } else {
                            privacyPlaceholderMsg = true
                        }
                    },
                    testTag = "settings_privacy_link_button",
                )
                if (privacyPlaceholderMsg) {
                    Text(
                        text = stringResource(R.string.settings_privacy_link_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                        color = ObraSeguraTokens.colors.onWarningContainer,
                    )
                }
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
            onDismiss = { showPinDialog = false },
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

    pendingCreateUri?.let { destUri ->
        BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_create),
            onDismiss = { pendingCreateUri = null },
            onConfirm = { password ->
                pendingCreateUri = null
                backupBusy = true
                backupStatusMsg = null
                scope.launch {
                    BackupHelper.createEncryptedBackup(context, destUri, password)
                        .onSuccess {
                            onBackupCompleted()
                            backupStatusIsError = false
                            backupStatusMsg = backupCreatedText
                        }
                        .onFailure {
                            backupStatusIsError = true
                            backupStatusMsg = backupInvalidText
                        }
                    backupBusy = false
                }
            },
        )
    }

    pendingRestoreUri?.let { srcUri ->
        BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_restore),
            onDismiss = { pendingRestoreUri = null },
            onConfirm = { password ->
                pendingRestoreUri = null
                backupBusy = true
                backupStatusMsg = null
                scope.launch {
                    BackupHelper.validateBackup(context, srcUri, password)
                        .onSuccess { zipBytes ->
                            validatedRestoreZip = zipBytes
                        }
                        .onFailure {
                            backupStatusIsError = true
                            backupStatusMsg = backupInvalidText
                        }
                    backupBusy = false
                }
            },
        )
    }

    validatedRestoreZip?.let { zipBytes ->
        AlertDialog(
            onDismissRequest = { validatedRestoreZip = null },
            title = { Text(stringResource(R.string.settings_backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.settings_backup_restore_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        validatedRestoreZip = null
                        backupBusy = true
                        scope.launch {
                            BackupHelper.restoreFromValidatedZip(context, zipBytes)
                                .onSuccess {
                                    backupStatusIsError = false
                                    backupStatusMsg = backupRestoredText
                                    (context.applicationContext as? ObraSeguraApp)?.rebuildContainer()
                                    val restartIntent = Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                    }
                                    context.startActivity(restartIntent)
                                    (context as? Activity)?.finish()
                                }
                                .onFailure {
                                    backupStatusIsError = true
                                    backupStatusMsg = backupInvalidText
                                }
                            backupBusy = false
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
                    onClick = { validatedRestoreZip = null },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showEraseDialog) {
        EraseAllDataPinDialog(
            onDismiss = { showEraseDialog = false },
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

    AlertDialog(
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
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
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
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val pwdErr = stringResource(R.string.settings_backup_password_error)

    AlertDialog(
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
                    label = { Text(stringResource(R.string.settings_backup_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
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
                onClick = {
                    if (password.length < 6) {
                        errorText = pwdErr
                    } else {
                        onConfirm(password)
                    }
                },
                modifier = Modifier.heightIn(min = 56.dp),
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
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EraseAllDataPinDialog(
    onDismiss: () -> Unit,
    onConfirmPin: (String, onWrongPin: () -> Unit) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val wrongPinErr = stringResource(R.string.settings_pin_wrong_current)

    AlertDialog(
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
                    text = stringResource(R.string.settings_delete_confirm_button),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
