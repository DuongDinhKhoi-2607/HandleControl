package com.khoi.handlecontrol.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ExtendedColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val subtleBorder: Color
)

private val DarkExtendedColors = ExtendedColors(
    success = EmeraldSuccess,
    successContainer = EmeraldContainer,
    onSuccessContainer = EmeraldOnContainer,
    warning = AmberWarning,
    warningContainer = AmberContainer,
    onWarningContainer = AmberOnContainer,
    subtleBorder = SlateOutlineSubtle
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

private val HandControlDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    background = SlateBackground,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SlateBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceVariant,
    surfaceContainerHighest = SlateSurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = CoralError,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer
)

object HandControlThemeTokens {
    val extended: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}

@Composable
fun HandleControlTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalExtendedColors provides DarkExtendedColors) {
        MaterialTheme(
            colorScheme = HandControlDarkColorScheme,
            typography = Typography,
            content = content
        )
    }
}
