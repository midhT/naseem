package app.naseem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

val CardShape = RoundedCornerShape(22.dp)

/**
 * Height of the floating glass chrome (nav bar, mini-player, system bar) at the bottom. Pages scroll underneath it so the glass has real content
 * to show through; each scrolling screen adds this to its bottom content padding so the last item can still be reached.
 */
val LocalBottomInset = androidx.compose.runtime.staticCompositionLocalOf { 0.dp }

/**
 * The standard card: a solid surface with a hairline edge that gets slightly stronger when the card can be pressed. No sheen, no corner light, no
 * gradient, so it reads the same on LCD and AMOLED and costs nothing to draw. (Liquid glass is kept for the floating navigation and player only.)
 */
@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    FlatCard(modifier, onClick, padding, content)
}

@Composable
fun FlatCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    val p = LocalPalette.current
    var m = modifier.clip(CardShape).background(p.surface).border(BorderStroke(if (onClick != null) 1.2.dp else 1.dp, if (onClick != null) p.line.copy(alpha = (p.line.alpha * 1.6f).coerceAtMost(0.5f)) else p.line), CardShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m.padding(padding)) { content() }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = LocalPalette.current.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, color = LocalPalette.current.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
}

@Composable
fun Body(text: String, modifier: Modifier = Modifier, muted: Boolean = false, size: Int = 15) {
    val p = LocalPalette.current
    Text(text, modifier = modifier, color = if (muted) p.muted else p.text, fontSize = size.sp, lineHeight = (size * 1.45f).sp, fontWeight = FontWeight.Medium)
}

@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, filled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (filled) p.accent else Color.Transparent)
            .border(BorderStroke(1.dp, if (filled) p.accent else p.line), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (filled) p.onAccent else p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LocalPalette.current.text)
            }
        }
        Heading(title)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape).background(if (selected) p.accent else Color.Transparent)
            .border(BorderStroke(1.dp, if (selected) p.accent else p.line), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (selected) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}

/** A clock that ticks on each whole second; only composables that read it recompose. */
@Composable
fun rememberNow(): State<ZonedDateTime> {
    val s = remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            s.value = ZonedDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    return s
}

fun clock(t: ZonedDateTime?, use24: Boolean): String =
    if (t == null) "--:--" else t.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a"))

fun countdown(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}
