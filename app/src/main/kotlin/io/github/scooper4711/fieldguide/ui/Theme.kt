package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The pages' own ink (entry.css): the link and trait reds on light, the pale link red on dark.
private val light = lightColorScheme(
    primary = Color(0xFF6B1D0E), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD2), onPrimaryContainer = Color(0xFF3E0500),
    secondary = Color(0xFF98513D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3DDD3), onSecondaryContainer = Color(0xFF2C160D),
)

private val dark = darkColorScheme(
    primary = Color(0xFFF0A78F), onPrimary = Color(0xFF4A0E04),
    primaryContainer = Color(0xFF6B1D0E), onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = Color(0xFFE7BDAF), onSecondary = Color(0xFF442A20),
    secondaryContainer = Color(0xFF5A3A2E), onSecondaryContainer = Color(0xFFF3DDD3),
)

@Composable
fun FieldGuideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}
