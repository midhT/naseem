package app.naseem.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Reciters
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.Dp
import app.naseem.player.AyahPlayer
import app.naseem.ui.shell.collapseScale
import app.naseem.ui.shell.collapseSquare
import app.naseem.ui.shell.collapseVerticalPadding
import app.naseem.ui.shell.dockBesidePill
import app.naseem.ui.shell.navigationRail
import app.naseem.ui.shell.railShadow
import app.naseem.ui.shell.railTint
import io.github.fletchmckee.liquid.LiquidState
import kotlin.math.PI
import kotlin.math.sin

private fun AyahPlayer.fraction(): Float {
    if (!active || total <= 0) return 0f
    val within = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    return ((current - 1) + within) / total
}

/**
 * The small bar above the navigation while a recitation is active. Tap it to open the full player. It is liquid glass sampling the page
 * ([liquidState]) and, when the chrome collapses on scroll, it docks beside the nav pill (the same geometry LastWave uses).
 */
@Composable
fun MiniPlayer(
    player: AyahPlayer,
    liquidState: LiquidState,
    onOpen: () -> Unit,
    lift: Dp,
    collapse: () -> Float,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.dockBesidePill(lift, collapse)) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 14.dp)
                .padding(bottom = lift)
                .fillMaxWidth()
                .railShadow()
                .background(p.surface, shape)
                .navigationRail(liquidState, railTint(p.dark), shape)
                .clip(shape)
                .clickable(onClick = onOpen),
        ) {
            Row(
                Modifier.padding(start = 10.dp, end = 10.dp).collapseVerticalPadding(8.dp, 3.dp, collapse),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.collapseSquare(40.dp, 32.dp, collapse).clip(RoundedCornerShape(12.dp)).background(p.surface2), contentAlignment = Alignment.Center) {
                    Text("\u06de", color = p.text, fontSize = 22.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(player.surahName, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        if (player.loading) "Loading\u2026" else "Ayah ${player.current} of ${player.total} \u00b7 ${Reciters.names[player.reciter]}",
                        color = p.muted, fontSize = 11.sp, maxLines = 1,
                    )
                }
                Box(Modifier.collapseScale(0.85f, collapse)) {
                    RoundButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 40.dp, "Play or pause") { player.toggle() }
                }
            }
            // overall progress through the surah
            val f = player.fraction()
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).height(2.dp).clip(CircleShape).background(p.line)) {
                Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(2.dp).background(p.text))
            }
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, desc: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.size(size).clip(CircleShape).background(p.text).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = p.bg, modifier = Modifier.size(size * .55f))
    }
}

/** A wavy progress line: the played part is a travelling wave, the rest is flat. Tap or drag to jump to an ayah. */
@Composable
private fun WaveSeek(fraction: Float, playing: Boolean, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val phase = if (playing) {
        rememberInfiniteTransition(label = "wave").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "ph").value
    } else 0f
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: fraction
    Canvas(
        modifier
            .pointerInput(Unit) { detectTapGestures { o -> onSeek((o.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> dragging = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragging?.let(onSeek); dragging = null },
                    onDragCancel = { dragging = null },
                ) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
    ) {
        val w = size.width
        val mid = size.height / 2
        val stroke = 3.dp.toPx()
        val amp = 5.dp.toPx()
        val len = 22.dp.toPx()
        val x1 = w * shown
        val wave = Path()
        var x = 0f
        wave.moveTo(0f, mid)
        while (x <= x1) {
            wave.lineTo(x, mid + amp * sin(((x / len) - phase) * 2f * PI.toFloat()))
            x += 3.dp.toPx()
        }
        drawPath(wave, p.text, style = Stroke(stroke, cap = StrokeCap.Round))
        drawLine(p.line, Offset(x1, mid), Offset(w, mid), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(p.text, radius = 7.dp.toPx(), center = Offset(x1, mid + if (x1 > 0) amp * sin(((x1 / len) - phase) * 2f * PI.toFloat()) else 0f))
    }
}

/** Full-screen player: art that morphs from a rounded square to a circle while playing, wavy seek, transport, reciter and sleep timer. */
@Composable
fun FullPlayer(player: AyahPlayer, onClose: () -> Unit, onReciter: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val corner by animateFloatAsState(if (player.playing) 50f else 34f, tween(500), label = "corner")
    // the sleep timer's remaining time, refreshed each second while it runs
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(player.sleepAtMs) {
        while (player.sleepAtMs != 0L) { nowMs = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
    }
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.surface2, p.bg, p.bg)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 2.dp, bottom = 8.dp).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(p.line))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(44.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Close player", tint = p.text)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("QURAN RECITATION", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.size(44.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(248.dp).clip(RoundedCornerShape(corner.toInt().coerceIn(0, 50))).liquidGlass(RoundedCornerShape(corner.toInt().coerceIn(0, 50)), p.dark, p.surface),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("۞", color = p.text, fontSize = 84.sp)
                    Text("NASEEM · QURAN", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(26.dp))
            Text("NOW RECITING", color = p.muted, fontSize = 9.sp, letterSpacing = 2.2.sp, fontWeight = FontWeight.Bold)
            Text(player.surahName, color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            Text(
                if (player.error != null) player.error ?: "" else if (player.loading) "Loading audio…" else "Ayah ${player.current} of ${player.total}",
                color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
            )
            Text(Reciters.names[player.reciter], color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.weight(1f))

            WaveSeek(
                player.fraction(), player.playing,
                onSeek = { f -> player.seekToAyah((f * player.total).toInt() + 1) },
                modifier = Modifier.fillMaxWidth().height(36.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ayah ${player.current}", color = p.muted, fontSize = 11.sp)
                Text("of ${player.total}", color = p.muted, fontSize = 11.sp)
            }
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.previous() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipPrevious, "Previous ayah", tint = p.text) }
                RoundButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 76.dp, "Play or pause") { player.toggle() }
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.next() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipNext, "Next ayah", tint = p.text) }
            }
            Spacer(Modifier.height(18.dp))
            Text("RECITER", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Reciters.names.forEachIndexed { i, n -> Chip(n, i == player.reciter) { onReciter(i) } }
            }
            Spacer(Modifier.height(12.dp))
            val left = if (player.sleepAtMs == 0L) 0L else ((player.sleepAtMs - nowMs) / 1000).coerceAtLeast(0)
            Text(if (left > 0) "SLEEP TIMER · stops in ${countdown(left)}" else "SLEEP TIMER", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Off", player.sleepAtMs == 0L) { player.setSleep(0) }
                listOf(15, 30, 60).forEach { m -> Chip("$m min", false) { player.setSleep(m) } }
            }
        }
    }
}
