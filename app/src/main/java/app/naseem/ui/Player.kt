package app.naseem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.data.Reciter
import app.naseem.data.Reciters
import app.naseem.player.AyahPlayer
import app.naseem.ui.shell.collapseScale
import app.naseem.ui.shell.collapseSquare
import app.naseem.ui.shell.collapseVerticalPadding
import app.naseem.ui.shell.dockBesidePill
import app.naseem.ui.shell.navigationRail
import app.naseem.ui.shell.railShadow
import app.naseem.ui.shell.railTint
import io.github.fletchmckee.liquid.LiquidState

internal fun AyahPlayer.fraction(): Float = if (!active || durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

private fun mmss(ms: Int): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** An ayah's words with the one being recited picked out in the accent colour. Falls back to the plain text until the words have loaded. */
@Composable
fun ReciteText(arabic: String, words: List<Pair<Int, String>>?, current: Int, base: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color, fontSize: Int, modifier: Modifier = Modifier, align: TextAlign = TextAlign.End) {
    val text = if (words.isNullOrEmpty() || current <= 0) androidx.compose.ui.text.AnnotatedString(arabic) else buildAnnotatedString {
        words.forEachIndexed { i, (pos, w) ->
            if (i > 0) append(" ")
            if (pos == current) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(w) } else append(w)
        }
    }
    Text(text, modifier = modifier, color = base, fontSize = fontSize.sp, lineHeight = (fontSize * 1.85f).sp, fontFamily = FontFamily.Serif, textAlign = align, style = TextStyle(textDirection = TextDirection.Rtl))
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
                        if (player.loading) "Loading\u2026" else "Ayah ${player.current} of ${player.total} \u00b7 ${player.reciter.name}",
                        color = p.muted, fontSize = 11.sp, maxLines = 1,
                    )
                }
                Box(Modifier.collapseScale(0.85f, collapse)) {
                    RoundButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 40.dp, "Play or pause") { player.toggle() }
                }
                // stop and dismiss: ends the recitation and removes the player
                Box(Modifier.collapseScale(0.85f, collapse).size(36.dp).clip(CircleShape).clickable { player.stop() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Stop and close player", tint = p.muted, modifier = Modifier.size(20.dp))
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
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, desc: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.size(size).clip(CircleShape).background(p.accent).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = p.onAccent, modifier = Modifier.size(size * .55f))
    }
}

/** Searchable list of every reciter Quran.com offers. Not every reciter has timings for every surah; the player says so if one doesn't. */
@Composable
fun ReciterDialog(list: List<Reciter>, selectedId: String, onPick: (Reciter) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    val shown = remember(list, q) { if (q.isBlank()) list else list.filter { it.name.contains(q.trim(), ignoreCase = true) } }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Reciter", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true, textStyle = TextStyle(color = p.text, fontSize = 15.sp), cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                decorationBox = { inner -> if (q.isEmpty()) Text("Search reciters", color = p.muted, fontSize = 15.sp); inner() },
            )
            LazyColumn(Modifier.height(360.dp)) {
                items(shown, key = { it.id }) { r ->
                    val on = r.id == selectedId
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(r); onDismiss() }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, color = if (on) p.accent else p.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                        if (on) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Full-screen player, laid out like LastWave's: a close handle and title on top, the artwork area (here the recited ayah itself, with the
 * current word lit), the title block, the wavy seek bar with times, big transport buttons, then reciter and sleep timer.
 */
@Composable
fun FullPlayer(player: AyahPlayer, reciters: List<Reciter>, onClose: () -> Unit, onReciter: (Reciter) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var showReciters by remember { mutableStateOf(false) }
    var words by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var ayahText by remember { mutableStateOf("") }
    LaunchedEffect(player.surah, player.current) {
        val s = player.surah; val a = player.current
        if (a > 0) { words = Reciters.words(s, a); ayahText = words?.joinToString(" ") { it.second }.orEmpty() }
    }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(player.sleepAtMs) {
        while (player.sleepAtMs != 0L) { nowMs = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
    }
    if (showReciters) ReciterDialog(reciters, player.reciter.id, onReciter) { showReciters = false }

    Box(modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(44.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Close player", tint = p.text)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("Quran recitation", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.stop(); onClose() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Stop and close player", tint = p.text)
                }
            }
            Spacer(Modifier.weight(1f))
            // the artwork area: the ayah being recited, word by word
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(32.dp)).padding(horizontal = 20.dp, vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AYAH ${player.current}", color = p.muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.height(190.dp), contentAlignment = Alignment.Center) {
                        Column(Modifier.verticalScrollCompat()) {
                            ReciteText(ayahText.ifBlank { "…" }, words, player.word, p.text, p.accent, 28, Modifier.fillMaxWidth(), TextAlign.Center)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(player.surahName, color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                if (player.error != null) player.error ?: "" else if (player.loading) "Loading recitation…" else "Ayah ${player.current} of ${player.total}",
                color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
            )
            Text(player.reciter.name, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            WavySeek(player.fraction(), player.playing, onSeek = { f -> player.seekToFraction(f) }, accent = p.accent)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(mmss(player.positionMs), color = p.muted, fontSize = 11.sp)
                Text("-" + mmss((player.durationMs - player.positionMs).coerceAtLeast(0)), color = p.muted, fontSize = 11.sp)
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.previous() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipPrevious, "Previous ayah", tint = p.text) }
                RoundButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 76.dp, "Play or pause") { player.toggle() }
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.next() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipNext, "Next ayah", tint = p.text) }
            }
            Spacer(Modifier.height(16.dp))
            val left = if (player.sleepAtMs == 0L) 0L else ((player.sleepAtMs - nowMs) / 1000).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Reciter", false) { showReciters = true }
                Chip("Stop", false) { player.stop(); onClose() }
                Text(if (left > 0) "Sleep · ${countdown(left)}" else "Sleep", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                Chip("Off", player.sleepAtMs == 0L) { player.setSleep(0) }
                listOf(15, 30, 60).forEach { m -> Chip("$m min", false) { player.setSleep(m) } }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun Modifier.verticalScrollCompat(): Modifier = this
