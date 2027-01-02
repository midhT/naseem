package app.naseem.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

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

val AccentNames = listOf("Monochrome", "Emerald", "Gold", "Blue", "Rose", "Custom")

private fun accentColor(index: Int, dark: Boolean, hue: Int): Color = when (index) {
    5 -> Color.hsv(hue.coerceIn(0, 359).toFloat(), if (dark) 0.52f else 0.80f, if (dark) 0.95f else 0.55f)
    1 -> if (dark) Color(0xFF4FD1A1) else Color(0xFF14785A)
    2 -> if (dark) Color(0xFFE4B84D) else Color(0xFF8A6508)
    3 -> if (dark) Color(0xFF6CA8F5) else Color(0xFF1D5FC4)
    4 -> if (dark) Color(0xFFF08AA8) else Color(0xFFB02A54)
    else -> if (dark) Color(0xFFFFFFFF) else Color(0xFF111314)
}

/**
 * [amoled] swaps the graphite dark surfaces for true black (dark mode only) so OLED pixels switch off. [hue] is the custom accent's hue,
 * the same single-number idea LastWave uses for its accent (it derives a whole scheme from one hue; here the hue picks one accent colour).
 */
fun palette(dark: Boolean, accentIndex: Int, amoled: Boolean = false, hue: Int = 160, ios: Boolean = false): Palette {
    val accent = accentColor(accentIndex, dark, hue)
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0C0E0F) else Color.White
    // iOS neutrals (LastWave's iOS theme): only the greys change, the accent stays the user's
    if (ios) return when {
        dark && amoled -> Palette(true, Color(0xFF000000), Color(0xFF0C0C0C), Color(0xFF191919), Color(0xFFF8F8FA), Color(0xFFB7B7BF), Color(0x26FFFFFF), accent, onAccent)
        dark -> Palette(true, Color(0xFF0D0D0F), Color(0xFF1C1C1E), Color(0xFF2C2C2E), Color(0xFFF8F8FA), Color(0xFFB7B7BF), Color(0x26FFFFFF), accent, onAccent)
        else -> Palette(false, Color(0xFFF6F6F8), Color(0xFFFFFFFF), Color(0xFFE8E8ED), Color(0xFF101012), Color(0xFF606068), Color(0x1F000000), accent, onAccent)
    }
    if (dark && amoled) return Palette(
        true, Color(0xFF000000), Color(0xFF0B0B0B), Color(0xFF151515), Color(0xFFFFFFFF), Color(0xFFB4B9B7),
        Color(0x26FFFFFF), accent, onAccent,
    )
    return if (dark) Palette(
        true, Color(0xFF0C0E0F), Color(0xFF151819), Color(0xFF1D2122), Color(0xFFFFFFFF), Color(0xFFB9BFBD),
        Color(0x26FFFFFF), accent, onAccent,
    ) else Palette(
        false, Color(0xFFF2F2EE), Color(0xFFFFFFFF), Color(0xFFE9E9E3), Color(0xFF0E1110), Color(0xFF4B514F),
        Color(0x26000000), accent, onAccent,
    )
}

val LocalPalette = staticCompositionLocalOf { palette(true, 0) }

/** True when the iOS look is on (Settings > Appearance). Controls read it to pick shapes, press feedback and icon weight. */
val LocalIos = staticCompositionLocalOf { false }

/** Performance mode: when true every live-glass / blur / lens / decorative-motion effect is skipped (LastWave's RenderingPolicy.Performance). */
val LocalPerf = staticCompositionLocalOf { false }

@Composable
fun NaseemTheme(themeMode: Int, accentIndex: Int, amoled: Boolean = false, hue: Int = 160, ios: Boolean = false, perf: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val p = palette(dark, accentIndex, amoled, hue, ios)
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted, outline = p.line,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted, outline = p.line,
    )
    CompositionLocalProvider(LocalPalette provides p, LocalIos provides ios, LocalPerf provides perf) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
