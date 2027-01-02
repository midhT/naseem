package app.naseem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import app.naseem.ui.screens.QI
import app.naseem.ui.screens.QIcon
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
private val IosCardShape = RoundedCornerShape(26.dp)

/** iOS press feedback (LastWave's IosPressIndication): a control shrinks a little while pressed and springs back. No-op when the iOS look is off. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, down: Float = 0.95f): Modifier {
    if (!LocalIos.current) return this
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) down else 1f, spring(0.68f, if (pressed) 1100f else 380f), label = "press")
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** Ripple normally; in the iOS look no ripple, the press scale above does the work. */
@Composable
fun Modifier.tappable(source: MutableInteractionSource, onClick: () -> Unit): Modifier =
    clickable(interactionSource = source, indication = if (LocalIos.current) null else LocalIndication.current, onClick = onClick)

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
    val ios = LocalIos.current
    val shape = if (ios) IosCardShape else CardShape
    val src = remember { MutableInteractionSource() }
    var m = modifier.pressScale(src, 0.97f).clip(shape).background(p.surface)
        .border(BorderStroke(if (onClick != null && !ios) 1.2.dp else 1.dp, if (onClick != null && !ios) p.line.copy(alpha = (p.line.alpha * 1.6f).coerceAtMost(0.5f)) else p.line), shape)
    if (onClick != null) m = m.tappable(src, onClick)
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
    val ios = LocalIos.current
    val shape = RoundedCornerShape(50)
    val src = remember { MutableInteractionSource() }
    // iOS: a capsule with a faint glass rim; the outline variant becomes a tonal fill instead of a border
    val bg = if (filled) p.accent else if (ios) p.surface2 else Color.Transparent
    val rim = if (ios) (if (filled) Color.White.copy(alpha = if (p.dark) 0.18f else 0.5f) else Color.Transparent) else if (filled) p.accent else p.line
    Box(
        modifier = modifier.pressScale(src)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, rim), shape)
            .tappable(src, onClick)
            .padding(horizontal = 20.dp, vertical = if (ios) 13.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (filled) p.onAccent else p.text, fontWeight = if (ios) FontWeight.SemiBold else FontWeight.Bold, fontSize = if (ios) 15.sp else 14.sp)
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?) {
    val p = LocalPalette.current
    val ios = LocalIos.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) {
            val src = remember { MutableInteractionSource() }
            if (ios) {
                // iOS header button: a tonal circle holding a thin chevron
                Box(Modifier.size(40.dp).pressScale(src, 0.88f).clip(CircleShape).background(p.surface2).tappable(src, onBack), contentAlignment = Alignment.Center) {
                    QIcon(QI.BACK, p.text, 20.dp)
                }
            } else {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    AppIcon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.text)
                }
            }
        }
        Heading(title)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val ios = LocalIos.current
    val shape = RoundedCornerShape(50)
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(src).clip(shape).background(if (selected) p.accent else if (ios) p.surface2 else Color.Transparent)
            .border(BorderStroke(1.dp, if (selected) p.accent else if (ios) Color.Transparent else p.line), shape)
            .tappable(src, onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (selected) p.onAccent else p.text, fontSize = 13.sp, fontWeight = if (ios) FontWeight.SemiBold else FontWeight.Bold) }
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
