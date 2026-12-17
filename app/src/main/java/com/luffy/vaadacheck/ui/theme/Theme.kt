package com.luffy.vaadacheck.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

// Light theme only (spec section 8). No dynamic colour: the stamp colours must never change.
private val VaadaColors = lightColorScheme(
    primary = StampBlue,
    onPrimary = Paper,
    secondary = Ink,
    onSecondary = Paper,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = FormBlue,
    onSurfaceVariant = Ink,
    surfaceContainer = FormBlue,
    outline = RuleLine,
    outlineVariant = RuleLine,
    error = Contradicted,
    onError = Paper,
)

val LocalAnekFonts = staticCompositionLocalOf<AnekFonts> { error("VaadaCheckTheme missing") }

@Composable
fun VaadaCheckTheme(content: @Composable () -> Unit) {
    val fonts = rememberAnekFonts()
    CompositionLocalProvider(LocalAnekFonts provides fonts) {
        MaterialTheme(
            colorScheme = VaadaColors,
            typography = vaadaTypography(fonts),
            content = content,
        )
    }
}
