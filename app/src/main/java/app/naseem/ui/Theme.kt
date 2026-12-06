package app.naseem.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Monochrome graphite / paper surfaces with one optional accent. */
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
)

val AccentNames = listOf("Monochrome", "Emerald", "Gold", "Blue", "Rose")

private fun accentColor(index: Int, dark: Boolean): Color = when (index) {
    1 -> if (dark) Color(0xFF4FD1A1) else Color(0xFF14785A)
    2 -> if (dark) Color(0xFFE4B84D) else Color(0xFF8A6508)
    3 -> if (dark) Color(0xFF6CA8F5) else Color(0xFF1D5FC4)
    4 -> if (dark) Color(0xFFF08AA8) else Color(0xFFB02A54)
    else -> if (dark) Color(0xFFFFFFFF) else Color(0xFF111314)
}

fun palette(dark: Boolean, accentIndex: Int): Palette {
    val accent = accentColor(accentIndex, dark)
    return if (dark) Palette(
        true, Color(0xFF0C0E0F), Color(0xFF151819), Color(0xFF1D2122), Color(0xFFFFFFFF), Color(0xFFB9BFBD),
        Color(0x26FFFFFF), accent, Color(0xFF0C0E0F),
    ) else Palette(
        false, Color(0xFFF2F2EE), Color(0xFFFFFFFF), Color(0xFFE9E9E3), Color(0xFF0E1110), Color(0xFF4B514F),
        Color(0x26000000), accent, Color(0xFFFFFFFF),
    )
}

val LocalPalette = staticCompositionLocalOf { palette(true, 0) }

@Composable
fun NaseemTheme(themeMode: Int, accentIndex: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val p = palette(dark, accentIndex)
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted, outline = p.line,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted, outline = p.line,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
