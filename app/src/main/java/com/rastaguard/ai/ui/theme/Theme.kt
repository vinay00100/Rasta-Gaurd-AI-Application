package com.rastaguard.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RastaGuardDarkColorScheme = darkColorScheme(
    primary = PrimaryGreen,
    onPrimary = MainBackground,
    primaryContainer = GreenLightTint,
    onPrimaryContainer = BrightGreenAccent,
    secondary = SecondaryGreen,
    onSecondary = TextPrimary,
    secondaryContainer = ElevatedSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = BrightGreenAccent,
    onTertiary = MainBackground,
    tertiaryContainer = SuccessBgDark,
    onTertiaryContainer = BrightGreenAccent,
    background = MainBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SecondaryBackground,
    onSurfaceVariant = TextSecondary,
    error = DangerRed,
    onError = TextPrimary,
    errorContainer = DangerBgDark,
    onErrorContainer = DangerRed,
    outline = BorderGreen,
    outlineVariant = BorderGreen
)

@Composable
fun RastaGuardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RastaGuardDarkColorScheme,
        typography = RastaGuardTypography,
        content = content
    )
}
