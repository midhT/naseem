package app.naseem.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import app.naseem.data.QuranRepo
import app.naseem.player.Ambient
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import app.naseem.ui.glass.GlassMediaControls
import app.naseem.ui.glass.GlassMediaControlsColors
import app.naseem.ui.glass.GlassScope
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
            if (pos == current) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold, background = accent.copy(alpha = 0.25f))) { append(w) } else append(w)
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
                    AppIcon(Icons.Rounded.Close, "Stop and close player", tint = p.muted, modifier = Modifier.size(20.dp))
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
        AppIcon(icon, desc, tint = p.onAccent, modifier = Modifier.size(size * .55f))
    }
}

/** Whether a reciter has per-word timings for a surah, looked up lazily (a few at a time) and remembered for the session. */
private object WordTimingCache {
    private val known = HashMap<String, Boolean>()
    private val gate = Semaphore(3)

    fun peek(reciterId: String, surah: Int): Boolean? = known["$reciterId:$surah"]

    suspend fun has(reciterId: String, surah: Int): Boolean {
        val key = "$reciterId:$surah"
        known[key]?.let { return it }
        return gate.withPermit {
            known[key] ?: run {
                val ok = try {
                    val r = Reciters.recitation(reciterId, surah)
                    r.verses.any { v -> v.wordAt(v.to) > 0 || v.wordAt(v.from + 1) > 0 }
                } catch (e: Exception) { false }
                known[key] = ok
                ok
            }
        }
    }
}

private fun initials(name: String): String {
    val parts = name.split(' ', '-').filter { w -> w.isNotEmpty() && w[0].isLetter() }
    return parts.take(2).joinToString("") { w -> w.first().uppercaseChar().toString() }.ifEmpty { "?" }
}

/**
 * Searchable list of every reciter Quran.com offers, each with an initials avatar. When [surah] is given, a tag says whether that reciter
 * has word-by-word timings for it ("Word by word") or only verse timings ("Verse by verse"); it is looked up as the row scrolls into view.
 */
@Composable
fun ReciterDialog(list: List<Reciter>, selectedId: String, onPick: (Reciter) -> Unit, surah: Int = 0, onDismiss: () -> Unit) {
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
            LazyColumn(Modifier.height(380.dp)) {
                items(shown, key = { it.id }) { r ->
                    val on = r.id == selectedId
                    var tag by remember(r.id, surah) { mutableStateOf(if (surah > 0) WordTimingCache.peek(r.id, surah) else null) }
                    LaunchedEffect(r.id, surah) { if (surah > 0 && tag == null) tag = WordTimingCache.has(r.id, surah) }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(r); onDismiss() }.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) p.accent else p.surface2).border(BorderStroke(1.dp, p.line), CircleShape), contentAlignment = Alignment.Center) {
                            Text(initials(r.name), color = if (on) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(r.name, color = if (on) p.accent else p.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                            if (surah > 0) {
                                val t = tag
                                Text(
                                    if (t == null) "Checking timings…" else if (t) "Word by word" else "Verse by verse",
                                    color = if (t == true) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (on) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The surahs that will play after the current one; tapping one starts it. */
@Composable
private fun QueueDialog(player: AyahPlayer, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val upcoming = if (player.surah in 1..113) (player.surah + 1..minOf(114, player.surah + 10)).toList() else emptyList()
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Up next", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Now playing: ${player.surah}. ${player.surahName}", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (upcoming.isEmpty()) {
                Text("This is the last surah. Playback stops when it ends.", color = p.muted, fontSize = 14.sp)
            } else {
                if (player.surahInfo == null) Text("Surah names are not available yet, so jumping is off.", color = p.muted, fontSize = 12.sp)
                Text("The recitation continues into these automatically.", color = p.muted, fontSize = 12.sp)
                LazyColumn(Modifier.height(320.dp)) {
                    items(upcoming, key = { it }) { n ->
                        val name = player.surahInfo?.invoke(n)?.first ?: "Surah $n"
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { player.jumpToSurah(n); onDismiss() }.padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("$n", color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                            Text(name, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Mixes ambient loops under the recitation. Only reachable when assets/ambient/manifest.json lists sounds. */
@Composable
private fun AmbientDialog(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ambient sounds", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Plays under the recitation. Nothing starts until you switch it on.", color = p.muted, fontSize = 12.sp)
            Text("Overall volume", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Slider(
                value = Ambient.master, onValueChange = { v -> Ambient.updateMaster(v) }, valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line),
            )
            Ambient.sounds.forEach { sd ->
                val on = Ambient.isActive(sd.id)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(sd.name, on) { Ambient.toggle(sd.id) }
                    Slider(
                        value = Ambient.volumeOf(sd.id), onValueChange = { v -> Ambient.setVolume(sd.id, v) }, valueRange = 0f..1f, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line),
                    )
                }
            }
        }
    }
}

/**
 * Full-screen player, laid out like LastWave's: a close handle and title on top, the artwork area (here the recited ayah itself, with the
 * current word lit) or the lyrics list, the title block, the wavy seek bar with times, big transport buttons, then reciter, queue,
 * lyrics, ambient and sleep timer. Pulling the top bar or the artwork down closes it.
 *
 * [loadVerses] supplies (ayah number, Arabic text) for the lyrics view; by default the cached surah text from [QuranRepo] is used.
 */
@Composable
fun FullPlayer(
    player: AyahPlayer,
    reciters: List<Reciter>,
    onClose: () -> Unit,
    onReciter: (Reciter) -> Unit,
    modifier: Modifier = Modifier,
    loadVerses: (suspend (Int) -> List<Pair<Int, String>>)? = null,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showReciters by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showAmbient by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var words by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var ayahText by remember { mutableStateOf("") }
    var verses by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var versesFor by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { Ambient.attach(ctx) }
    LaunchedEffect(player.surah, player.current) {
        val s = player.surah; val a = player.current
        if (a > 0) { words = Reciters.words(s, a); ayahText = words?.joinToString(" ") { it.second }.orEmpty() }
    }
    LaunchedEffect(player.surah, showLyrics) {
        val s = player.surah
        if (showLyrics && s > 0 && versesFor != s) {
            verses = emptyList()
            val loader = loadVerses
            val list = try {
                if (loader != null) loader(s) else QuranRepo(ctx.applicationContext).ayahs(s).map { it.number to it.arabic }
            } catch (e: Exception) { emptyList() }
            verses = list
            if (list.isNotEmpty()) versesFor = s
        }
    }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(player.sleepAtMs) {
        while (player.sleepAtMs != 0L) { nowMs = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
    }
    if (showReciters) ReciterDialog(reciters, player.reciter.id, onReciter, player.surah) { showReciters = false }
    if (showQueue) QueueDialog(player) { showQueue = false }
    if (showAmbient) AmbientDialog { showAmbient = false }

    // pull down to close: the whole screen follows the finger and either slides away or springs back
    val drag = remember { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
    val dragMod = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragEnd = { scope.launch { if (drag.value > thresholdPx) onClose() else drag.animateTo(0f) } },
            onDragCancel = { scope.launch { drag.animateTo(0f) } },
            onVerticalDrag = { change, dy -> change.consume(); scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } },
        )
    }

    PlayerGlassHost(android.os.Build.VERSION.SDK_INT >= 33 && !LocalPerf.current, modifier.fillMaxSize().offset { IntOffset(0, drag.value.roundToInt()) }, p.bg, LocalIos.current, player.surah) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().then(dragMod), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(44.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    AppIcon(Icons.Rounded.KeyboardArrowDown, "Close player", tint = p.text)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text(if (showLyrics) "Lyrics" else "Quran recitation", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.stop(); onClose() }, contentAlignment = Alignment.Center) {
                    AppIcon(Icons.Rounded.Close, "Stop and close player", tint = p.text)
                }
            }
            if (showLyrics) {
                LyricsView(verses, player.current, player.word, words, onTap = { n -> player.seekToAyah(n) }, modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp))
            } else {
                Spacer(Modifier.weight(1f))
                // the artwork area: the ayah being recited, word by word
                Box(
                    Modifier.fillMaxWidth().then(dragMod).clip(RoundedCornerShape(32.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(32.dp)).padding(horizontal = 20.dp, vertical = 26.dp),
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
            }
            if (LocalIos.current) {
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth()) {
                    Text(player.surahName, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(player.reciter.name, color = p.accent, fontSize = 16.sp, maxLines = 1)
                    Text(
                        if (player.error != null) player.error ?: "" else if (player.loading) "Loading recitation…" else "Ayah ${player.current} of ${player.total}",
                        color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                IosSeekBar(player.fraction(), onSeek = { f -> player.seekToFraction(f) })
            } else {
            Text(player.surahName, color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                if (player.error != null) player.error ?: "" else if (player.loading) "Loading recitation…" else "Ayah ${player.current} of ${player.total}",
                color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
            )
            Text(player.reciter.name, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            WavySeek(player.fraction(), player.playing, onSeek = { f -> player.seekToFraction(f) }, accent = p.accent)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(mmss(player.positionMs), color = p.muted, fontSize = 11.sp)
                Text("-" + mmss((player.durationMs - player.positionMs).coerceAtLeast(0)), color = p.muted, fontSize = 11.sp)
            }
            val glass = LocalGlassScope.current
            if (glass != null) {
                // MaterialGlass media controls: play shoots the previous and next buttons out, pause slides them back in
                with(glass) {
                    GlassMediaControls(
                        playing = player.playing, onPlayingChange = { player.toggle() }, onReplay = { player.previous() }, onForward = { player.next() },
                        modifier = Modifier.padding(top = 10.dp),
                        colors = GlassMediaControlsColors(p.surface2, p.text, p.surface2, p.text, p.accent, p.onAccent),
                    )
                }
            } else
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.previous() }, contentAlignment = Alignment.Center) { AppIcon(Icons.Rounded.SkipPrevious, "Previous ayah", tint = p.text) }
                RoundButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 76.dp, "Play or pause") { player.toggle() }
                Box(Modifier.size(52.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { player.next() }, contentAlignment = Alignment.Center) { AppIcon(Icons.Rounded.SkipNext, "Next ayah", tint = p.text) }
            }
            Spacer(Modifier.height(16.dp))
            val left = if (player.sleepAtMs == 0L) 0L else ((player.sleepAtMs - nowMs) / 1000).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Reciter", false) { showReciters = true }
                Chip("Lyrics", showLyrics) { showLyrics = !showLyrics }
                Chip("Queue", false) { showQueue = true }
                if (Ambient.sounds.isNotEmpty()) Chip("Ambient", Ambient.activeIds.isNotEmpty()) { showAmbient = true }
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


/** The scope MaterialGlass draws into, when the full player is hosting it (Android 13+). Null elsewhere. */
internal val LocalGlassScope = androidx.compose.runtime.staticCompositionLocalOf<GlassScope?> { null }

/** The player's root. On Android 13+ it is a glass scope, so glass controls refract everything drawn in the player; below that a plain box. */
@Composable
private fun PlayerGlassHost(glass: Boolean, modifier: Modifier, bg: androidx.compose.ui.graphics.Color, ios: Boolean, surah: Int, content: @Composable BoxScope.() -> Unit) {
    if (glass) {
        GlassScope(modifier) {
            androidx.compose.runtime.CompositionLocalProvider(LocalGlassScope provides this) {
                Box(Modifier.fillMaxSize().background(bg)) { if (ios) PlayerBackdrop(surah, Modifier.matchParentSize()); content() }
            }
        }
    } else Box(modifier.background(bg)) { if (ios) PlayerBackdrop(surah, Modifier.matchParentSize()); content() }
}
