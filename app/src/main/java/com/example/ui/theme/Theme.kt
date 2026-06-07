package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = BentoPrimary,
    secondary = BentoGreen,
    tertiary = BentoGold,
    background = BentoDarkBg,
    surface = BentoDarkSurface,
    onPrimary = BentoOnPrimary,
    onSecondary = BentoOnPrimary,
    onTertiary = BentoDarkBg,
    onBackground = BentoDarkTextPrimary,
    onSurface = BentoDarkTextPrimary,
    primaryContainer = BentoDarkSlate,
    onPrimaryContainer = BentoOnDarkSlate,
    outline = BentoCardBorder
)

private val LightColorScheme = lightColorScheme(
    primary = BentoPrimary,
    secondary = BentoGreen,
    tertiary = BentoGold,
    background = BentoLightBg,
    surface = BentoLightSurface,
    onPrimary = BentoOnPrimary,
    onSecondary = BentoOnPrimary,
    onTertiary = BentoOnPrimary,
    onBackground = BentoLightTextPrimary,
    onSurface = BentoLightTextPrimary,
    primaryContainer = BentoBlueContainer,
    onPrimaryContainer = BentoOnBlueContainer,
    outline = BentoCardBorder
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
