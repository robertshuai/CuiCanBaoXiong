package io.github.robertshuai.gemguild.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.robertshuai.gemguild.core.GemColor
import io.github.robertshuai.gemguild.core.TokenType

private val GemGuildColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFFF59E0B),
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFF273449),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
    error = Color(0xFFEF4444)
)

@Composable
fun GemGuildTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GemGuildColors,
        content = content
    )
}

fun GemColor.uiColor(): Color = when (this) {
    GemColor.CRIMSON -> Color(0xFFE11D48)
    GemColor.AZURE -> Color(0xFF2563EB)
    GemColor.EMERALD -> Color(0xFF059669)
    GemColor.VIOLET -> Color(0xFF7C3AED)
    GemColor.PEARL -> Color(0xFF64748B)
}

fun TokenType.uiColor(): Color = when (this) {
    TokenType.CRIMSON -> Color(0xFFE11D48)
    TokenType.AZURE -> Color(0xFF2563EB)
    TokenType.EMERALD -> Color(0xFF059669)
    TokenType.VIOLET -> Color(0xFF7C3AED)
    TokenType.PEARL -> Color(0xFF64748B)
    TokenType.GOLD -> Color(0xFFF59E0B)
}
