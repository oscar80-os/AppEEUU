package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import com.example.ui.components.LegalDisclaimerCard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.theme.ObraSeguraTokens

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onLanguageChange: (String) -> Unit,
    onCompanyNameChange: (String) -> Unit,
    onFontSizeChange: (FontSizeOption) -> Unit,
    onPinChange: (String) -> Unit,
    onEraseAllData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var companyInput by remember { mutableStateOf(settings.companyName) }
    var companySavedMessage by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinSavedMessage by remember { mutableStateOf(false) }

    var showEraseDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.companyName) {
        companyInput = settings.companyName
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
                            .height(48.dp)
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
                            .height(48.dp)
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
                                .height(48.dp)
                                .testTag("settings_font_${option.key}"),
                        )
                    }
                }
            }
        }

        // Company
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
                PrimaryNavyButton(
                    text = stringResource(R.string.settings_company_save),
                    icon = Icons.Rounded.Save,
                    enabled = companyInput.trim().isNotEmpty(),
                    onClick = {
                        onCompanyNameChange(companyInput.trim())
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

        // Erase All Data
        item {
            SettingsCard(
                title = stringResource(R.string.settings_data_section),
                icon = Icons.Rounded.DeleteForever,
            ) {
                OutlinedButton(
                    onClick = { showEraseDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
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
            onSave = { newPin ->
                onPinChange(newPin)
                pinSavedMessage = true
                showPinDialog = false
            },
        )
    }

    if (showEraseDialog) {
        AlertDialog(
            onDismissRequest = { showEraseDialog = false },
            title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
            text = { Text(stringResource(R.string.settings_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEraseDialog = false
                        onEraseAllData()
                    },
                    modifier = Modifier.testTag("settings_confirm_erase_button"),
                ) {
                    Text(
                        text = stringResource(R.string.settings_delete_confirm_button),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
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
    onSave: (String) -> Unit,
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val pinLenErr = stringResource(R.string.onboarding_pin_error)
    val pinMismatchErr = stringResource(R.string.settings_pin_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_pin_change)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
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
                        if (it.length <= 4 && it.all(Char::isDigit)) {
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
                        newPin.length != 4 -> errorText = pinLenErr
                        newPin != confirmPin -> errorText = pinMismatchErr
                        else -> onSave(newPin)
                    }
                },
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
