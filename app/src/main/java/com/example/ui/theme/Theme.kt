package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

@Immutable
data class ExtendedColors(
    val success: Color = SuccessGreen,
    val successContainer: Color = SuccessContainer,
    val onSuccessContainer: Color = OnSuccessContainer,
    val warning: Color = WarningAmber,
    val warningContainer: Color = WarningContainer,
    val onWarningContainer: Color = OnWarningContainer,
    val accentOrange: Color = SafetyOrange,
    val onAccentOrange: Color = OnSafetyOrange,
    val subtleBorder: Color = OutlineSubtle,
    val navySoft: Color = NavySoft,
)

val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors() }

private val ObraSeguraColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = NavyDark,
    secondary = SafetyOrange,
    onSecondary = OnSafetyOrange,
    secondaryContainer = SafetyOrangeContainer,
    onSecondaryContainer = WarningAmber,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    tertiaryContainer = SuccessContainer,
    onTertiaryContainer = OnSuccessContainer,
    background = BackgroundLight,
    onBackground = TextPrimary,
    surface = SurfaceLight,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondary,
    outline = OutlineLight,
    outlineVariant = OutlineSubtle,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = OnDangerContainer,
)

private val ObraSeguraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ObraSeguraTheme(
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScaleMultiplier).coerceIn(0.85f, 1.85f),
    )

    CompositionLocalProvider(
        LocalExtendedColors provides ExtendedColors(),
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = ObraSeguraColorScheme,
            typography = ObraSeguraTypography,
            shapes = ObraSeguraShapes,
            content = content,
        )
    }
}

object ObraSeguraTokens {
    val colors: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}
