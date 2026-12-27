package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun PinGateScreen(
    sectionLabel: String,
    expectedLength: Int,
    isLegacyPin: Boolean,
    lockoutUntilMillis: Long,
    isVerifying: Boolean = false,
    onVerifyPin: (String, onResult: (Boolean) -> Unit) -> Unit,
    onUpgradeLegacyPin: (newPin: String, onRecoveryGenerated: (String) -> Unit) -> Unit,
    onRecoverWithCode: (code: String, newPin: String, onResult: (String?) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var showLegacyUpgradeDialog by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var generatedRecoveryCode by remember { mutableStateOf<String?>(null) }

    val remainingSeconds = ((lockoutUntilMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val isLocked = remainingSeconds > 0L

    LaunchedEffect(lockoutUntilMillis) {
        while (System.currentTimeMillis() < lockoutUntilMillis) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
        nowMillis = System.currentTimeMillis()
    }

    fun appendDigit(digit: String) {
        if (isLocked || isVerifying) return
        if (entered.length < expectedLength) {
            showError = false
            val next = entered + digit
            entered = next
            if (next.length == expectedLength) {
                onVerifyPin(next) { ok ->
                    if (!ok) {
                        showError = true
                        entered = ""
                    } else if (isLegacyPin) {
                        entered = ""
                        showLegacyUpgradeDialog = true
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.pin_gate_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.pin_gate_subtitle, expectedLength, sectionLabel),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (isLegacyPin) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.pin_gate_legacy_notice),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until expectedLength) {
                    val filled = i < entered.length
                    val dotCd = if (filled) {
                        stringResource(R.string.pin_gate_dot_cd, i + 1)
                    } else {
                        stringResource(R.string.pin_gate_dot_empty_cd, i + 1)
                    }
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .semantics { contentDescription = dotCd },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isVerifying -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("pin_verifying_indicator"),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.pin_gate_verifying),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                isLocked -> Text(
                    text = stringResource(R.string.pin_gate_locked, remainingSeconds),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pin_lockout_text"),
                )
                showError -> Text(
                    text = stringResource(R.string.pin_gate_error),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pin_error_text"),
                )
                else -> Spacer(modifier = Modifier.height(22.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "back"),
            )
            val backspaceCd = stringResource(R.string.pin_gate_backspace)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.weight(1f).height(62.dp))
                                "back" -> Surface(
                                    onClick = {
                                        if (entered.isNotEmpty() && !isVerifying) entered = entered.dropLast(1)
                                    },
                                    enabled = !isLocked && !isVerifying,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                        .testTag("pin_key_backspace"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = backspaceCd,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                else -> Surface(
                                    onClick = { appendDigit(key) },
                                    enabled = !isLocked && !isVerifying,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                        .testTag("pin_key_$key"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLegacyPin) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = { showRecoveryDialog = true },
                    enabled = !isVerifying,
                    modifier = Modifier.height(56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.recovery_use_link),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showLegacyUpgradeDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val lenErr = stringResource(R.string.onboarding_pin_error)
        val misErr = stringResource(R.string.settings_pin_mismatch)

        LocalizedAlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.settings_pin_new_label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.pin_gate_legacy_notice))
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { newPin = it; err = null } },
                        label = { Text(stringResource(R.string.settings_pin_new_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { confirmPin = it; err = null } },
                        label = { Text(stringResource(R.string.settings_pin_confirm_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isVerifying,
                    onClick = {
                        when {
                            newPin.length != 6 -> err = lenErr
                            newPin != confirmPin -> err = misErr
                            else -> onUpgradeLegacyPin(newPin) { code ->
                                showLegacyUpgradeDialog = false
                                generatedRecoveryCode = code
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(if (isVerifying) R.string.pin_gate_verifying else R.string.action_save)) }
            },
        )
    }

    if (showRecoveryDialog) {
        var code by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val invalidMsg = stringResource(R.string.recovery_invalid)
        val lenErr = stringResource(R.string.onboarding_pin_error)

        LocalizedAlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text(stringResource(R.string.recovery_enter_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; err = null },
                        label = { Text(stringResource(R.string.recovery_enter_label)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { newPin = it; err = null } },
                        label = { Text(stringResource(R.string.settings_pin_new_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isVerifying,
                    onClick = {
                        if (newPin.length != 6) {
                            err = lenErr
                        } else {
                            onRecoverWithCode(code, newPin) { newRecovery ->
                                if (newRecovery == null) {
                                    err = invalidMsg
                                } else {
                                    showRecoveryDialog = false
                                    generatedRecoveryCode = newRecovery
                                }
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(if (isVerifying) R.string.pin_gate_verifying else R.string.action_save)) }
            },
            dismissButton = {
                TextButton(
                    enabled = !isVerifying,
                    onClick = { showRecoveryDialog = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    generatedRecoveryCode?.let { code ->
        RecoveryCodeOnceDialog(
            code = code,
            onDismiss = { generatedRecoveryCode = null },
        )
    }
}

@Composable
fun RecoveryCodeOnceDialog(
    code: String,
    onDismiss: () -> Unit,
) {
    LocalizedAlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.recovery_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.recovery_body))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                ) {
                    Text(
                        text = code,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(56.dp).testTag("recovery_saved_button"),
            ) {
                Text(
                    text = stringResource(R.string.recovery_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}
