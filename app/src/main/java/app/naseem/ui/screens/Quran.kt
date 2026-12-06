package app.naseem.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Ayah
import app.naseem.data.Keys
import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.GlassCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Plays one ayah after another from everyayah.com. Playback stops when the reader is closed. */
class AyahPlayer {
    var current by mutableIntStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var mp: MediaPlayer? = null
    private var surah = 0
    private var total = 0
    private var reciter = 0

    fun play(surah: Int, ayah: Int, total: Int, reciter: Int) {
        this.surah = surah; this.total = total; this.reciter = reciter
        error = null
        start(ayah)
    }

    private fun start(a: Int) {
        mp?.release(); mp = null
        current = a; loading = true; paused = false
        val m = MediaPlayer()
        mp = m
        try {
            m.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            m.setDataSource(Reciters.url(reciter, surah, a))
            m.setOnPreparedListener { loading = false; it.start() }
            m.setOnCompletionListener { if (a < total) start(a + 1) else stop() }
            m.setOnErrorListener { _, _, _ -> error = "Audio could not be loaded. Check your connection."; stop(); true }
            m.prepareAsync()
        } catch (e: Exception) {
            error = "Audio could not be loaded."; stop()
        }
    }

    fun toggle() {
        val m = mp ?: return
        if (paused) { m.start(); paused = false } else { m.pause(); paused = true }
    }

    fun stop() {
        mp?.release(); mp = null
        current = 0; loading = false; paused = false
    }
}

@Composable
fun QuranScreen(vm: AppVm, s: UserSettings) {
    val ctx = LocalContext.current
    val repo = remember { QuranRepo(ctx.applicationContext) }
    var surahs by remember { mutableStateOf<List<Surah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Surah?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(retry) {
        error = null
        try { surahs = repo.surahs() } catch (e: Exception) { error = "The surah list needs an internet connection the first time. After that it works offline." }
    }
    val o = open
    if (o != null) {
        BackHandler { open = null }
        Reader(vm, s, repo, o) { open = null }
        return
    }
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        Heading("Quran", Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp))
        BasicTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = TextStyle(color = p.text, fontSize = 16.sp),
            cursorBrush = SolidColor(p.accent),
            modifier = Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
            decorationBox = { inner -> if (query.isEmpty()) Text("Search surah by name or number", color = p.muted, fontSize = 16.sp); inner() },
        )
        val list = surahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            else -> {
                val shown = remember(list, query) {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) list else list.filter { it.english.lowercase().contains(q) || it.number.toString() == q || it.arabic.contains(q) || it.meaning.lowercase().contains(q) }
                }
                LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.quranSurah in 1..114 && query.isEmpty()) {
                        val last = list.getOrNull(s.quranSurah - 1)
                        if (last != null) item {
                            GlassCard(Modifier.fillMaxWidth(), onClick = { open = last }) {
                                Column { Body("Continue reading", muted = true, size = 12); Body("${last.english} · ayah ${s.quranAyah}") }
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, it -> it.number }) { _, sr ->
                        GlassCard(Modifier.fillMaxWidth(), onClick = { open = sr }, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("${sr.number}", color = p.muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.size(30.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(sr.english, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Body("${sr.meaning} · ${sr.ayahs} ayahs · ${sr.revelation}", muted = true, size = 12)
                                }
                                Text(sr.arabic, color = p.text, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Reader(vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, close: () -> Unit) {
    val p = LocalPalette.current
    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val player = remember { AyahPlayer() }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var reciter by remember { mutableIntStateOf(s.reciter) }
    var showReciters by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { player.stop() } }
    LaunchedEffect(surah.number, retry) {
        error = null
        try {
            val list = repo.ayahs(surah.number)
            ayahs = list
            if (s.quranSurah == surah.number && s.quranAyah > 1 && s.quranAyah <= list.size) state.scrollToItem(s.quranAyah)
        } catch (e: Exception) { error = "This surah needs an internet connection the first time you open it." }
    }
    // remember where the reader stopped
    LaunchedEffect(surah.number) {
        snapshotFlow { state.firstVisibleItemIndex }.collectLatest { idx ->
            delay(1500)
            vm.edit { it[Keys.QURAN_SURAH] = surah.number; it[Keys.QURAN_AYAH] = idx.coerceAtLeast(1) }
        }
    }
    // follow the recitation
    LaunchedEffect(player.current) {
        val a = player.current
        if (a > 0) state.animateScrollToItem(a.coerceAtMost((ayahs?.size ?: 1)))
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, close)
            Column(Modifier.weight(1f)) {
                Text(surah.english, color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Body("${surah.meaning} · ${surah.ayahs} ayahs", muted = true, size = 12)
            }
            Text(surah.arabic, color = p.text, fontSize = 24.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(50)).background(p.accent).clickable {
                    val list = ayahs ?: return@clickable
                    if (player.current == 0) player.play(surah.number, 1, list.size, reciter) else player.toggle()
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (player.current != 0 && !player.paused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play", tint = p.onAccent)
            }
            Chip(Reciters.names[reciter], false) { showReciters = !showReciters }
            if (player.loading) Body("Loading audio…", muted = true, size = 12)
        }
        if (showReciters) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Reciters.names.forEachIndexed { i, n ->
                    Chip(n, i == reciter) {
                        reciter = i; showReciters = false
                        vm.edit { it[Keys.RECITER] = i }
                        player.stop()
                    }
                }
            }
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            else -> LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(key = "bismillah") {
                    if (surah.number != 1 && surah.number != 9) {
                        Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = 26.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), fontFamily = FontFamily.Serif)
                    } else Box(Modifier.size(1.dp))
                }
                itemsIndexed(list, key = { _, a -> a.number }) { _, a ->
                    val playing = player.current == a.number
                    GlassCard(
                        Modifier.fillMaxWidth(),
                        onClick = { player.play(surah.number, a.number, list.size, reciter) },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${a.number}", color = if (playing) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(a.arabic, color = if (playing) p.accent else p.text, fontSize = 28.sp, lineHeight = 52.sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                            Body(a.translation, muted = true, size = 15)
                        }
                    }
                }
            }
        }
    }
}
