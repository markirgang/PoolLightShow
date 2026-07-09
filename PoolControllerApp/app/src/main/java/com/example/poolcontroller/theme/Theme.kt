package com.example.poolcontroller.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PoolPrimary,
    secondary = PoolSecondary,
    tertiary = PoolAccent,
    background = PoolDarkBackground,
    surface = PoolCardBackground,
    onPrimary = Color(0xFF0A0F1D),
    onSecondary = Color(0xFF0A0F1D),
    onTertiary = Color.White,
    onBackground = TextWhite,
    onSurface = TextWhite
)

@Composable
fun PoolControllerTheme(
    darkTheme: Boolean = true, // Force dark theme for premium pool vibe
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
