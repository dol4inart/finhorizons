package dev.finhorizons.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

@Composable
expect fun platformDynamicColorScheme(dark: Boolean): ColorScheme?

@Composable
fun FinHorizonsTheme(themeSetting: String, useDynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = when (themeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val scheme = if (useDynamicColor) {
        platformDynamicColorScheme(dark) ?: if (dark) darkColorScheme() else lightColorScheme()
    } else {
        if (dark) darkColorScheme() else lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
