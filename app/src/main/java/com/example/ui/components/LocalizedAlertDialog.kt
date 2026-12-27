package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties

/**
 * Wraps Material 3 AlertDialog so its separate window always keeps the active
 * overridden app or talk locale (Context + Configuration) even when the phone's
 * system language differs.
 */
@Composable
fun LocalizedAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val activeContext = LocalContext.current
    val activeConfig = LocalConfiguration.current

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            CompositionLocalProvider(
                LocalContext provides activeContext,
                LocalConfiguration provides activeConfig,
            ) {
                confirmButton()
            }
        },
        modifier = modifier,
        dismissButton = dismissButton?.let { slot ->
            {
                CompositionLocalProvider(
                    LocalContext provides activeContext,
                    LocalConfiguration provides activeConfig,
                ) {
                    slot()
                }
            }
        },
        icon = icon?.let { slot ->
            {
                CompositionLocalProvider(
                    LocalContext provides activeContext,
                    LocalConfiguration provides activeConfig,
                ) {
                    slot()
                }
            }
        },
        title = title?.let { slot ->
            {
                CompositionLocalProvider(
                    LocalContext provides activeContext,
                    LocalConfiguration provides activeConfig,
                ) {
                    slot()
                }
            }
        },
        text = text?.let { slot ->
            {
                CompositionLocalProvider(
                    LocalContext provides activeContext,
                    LocalConfiguration provides activeConfig,
                ) {
                    slot()
                }
            }
        },
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties,
    )
}
