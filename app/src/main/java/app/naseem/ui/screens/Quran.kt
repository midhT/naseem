package app.naseem.ui.screens

import android.content.Context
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDirection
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
import app.naseem.data.Bookmarks
import app.naseem.data.JuzStart
import app.naseem.data.PageAyah
import app.naseem.ui.FlatCard
import app.naseem.data.Keys
import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.player.AyahPlayer
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.GlassCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun QuranScreen(vm: AppVm, s: UserSettings) {
    val ctx = LocalContext.current
    val repo = remember { QuranRepo(ctx.applicationContext) }
    var surahs by remember { mutableStateOf<List<Surah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Surah?>(null) }
    var openAt by remember { mutableIntStateOf(0) }
    var openPage by remember { mutableIntStateOf(0) }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(retry) {
        error = null
        try { surahs = repo.surahs() } catch (e: Exception) { error = "The surah list needs an internet connection the first time. After that it works offline." }
    }
    val list = surahs
    val o = open
    if (o != null) {
        BackHandler { open = null }
        Reader(vm, s, repo, o, openAt) { open = null }
        return
    }
    if (openPage > 0 && list != null) {
        BackHandler { openPage = 0 }
        PageReader(vm, s, repo, list, openPage) { openPage = 0 }
        return
    }
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        Heading("Quran", Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Surah", "Juz", "Page", "Saved").forEachIndexed { i, n -> Chip(n, tab == i) { tab = i } }
        }
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            tab == 0 -> {
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = p.text, fontSize = 16.sp),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
                    decorationBox = { inner -> if (query.isEmpty()) Text("Search surah by name or number", color = p.muted, fontSize = 16.sp); inner() },
                )
                val shown = remember(list, query) {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) list else list.filter { it.english.lowercase().contains(q) || it.number.toString() == q || it.arabic.contains(q) || it.meaning.lowercase().contains(q) }
                }
                LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.quranSurah in 1..114 && query.isEmpty()) {
                        val last = list.getOrNull(s.quranSurah - 1)
                        if (last != null) item {
                            FlatCard(Modifier.fillMaxWidth(), onClick = { openAt = s.quranAyah; open = last }) {
                                Column { Body("Continue reading", muted = true, size = 12); Body("${last.english} · ayah ${s.quranAyah}") }
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, it -> it.number }) { _, sr ->
                        FlatCard(Modifier.fillMaxWidth(), onClick = { openAt = 0; open = sr }, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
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
            tab == 1 -> LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(JuzStart) { i, (sn, an) ->
                    val sr = list.getOrNull(sn - 1)
                    FlatCard(Modifier.fillMaxWidth(), onClick = { if (sr != null) { openAt = an; open = sr } }, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("${i + 1}", color = p.muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.size(30.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Juz ${i + 1}", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Body("Starts at ${sr?.english ?: "Surah $sn"} $sn:$an", muted = true, size = 12)
                            }
                        }
                    }
                }
            }
            tab == 2 -> Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body("The Madani Mushaf, 604 pages, page by page.", muted = true, size = 14)
                FlatCard(Modifier.fillMaxWidth(), onClick = { openPage = s.quranPage.coerceIn(1, 604) }) {
                    Column { Body("Continue", muted = true, size = 12); Body("Page ${s.quranPage.coerceIn(1, 604)}") }
                }
                var typed by remember { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicTextField(
                        value = typed, onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) typed = v }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
                        decorationBox = { inner -> if (typed.isEmpty()) Text("Go to page (1–604)", color = p.muted, fontSize = 16.sp); inner() },
                    )
                    PillButton("Open") { typed.toIntOrNull()?.takeIf { it in 1..604 }?.let { openPage = it } }
                }
            }
            else -> {
                val marks = Bookmarks.all(s.bookmarks)
                if (marks.isEmpty()) Body("Nothing saved yet. Tap the star on an ayah, or “Save” on a page.", Modifier.padding(20.dp), muted = true)
                LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(marks, key = { it }) { m ->
                        val parts = m.split(':')
                        val isPage = parts.firstOrNull() == "p"
                        val sn = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        val an = parts.getOrNull(2)?.toIntOrNull() ?: 1
                        val sr = if (!isPage) list.getOrNull(sn - 1) else null
                        FlatCard(Modifier.fillMaxWidth(), onClick = { if (isPage) openPage = sn.coerceIn(1, 604) else if (sr != null) { openAt = an; open = sr } }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (isPage) "Page $sn" else "${sr?.english ?: "Surah $sn"} · ayah $an", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Body(if (isPage) "Madani Mushaf" else "Ayah bookmark", muted = true, size = 12)
                                }
                                Chip("Remove", false) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, m) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Reader(vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, startAyah: Int, close: () -> Unit) {
    val p = LocalPalette.current
    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val player = vm.player   // app-wide: recitation keeps playing when this reader closes
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    var showReciters by remember { mutableStateOf(false) }
    var words by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    LaunchedEffect(player.surah, player.current) {
        words = null
        if (player.current > 0 && player.surah == surah.number) words = Reciters.words(player.surah, player.current)
    }

    LaunchedEffect(surah.number, retry) {
        error = null
        try {
            val list = repo.ayahs(surah.number)
            ayahs = list
            if (startAyah in 2..list.size) state.scrollToItem(startAyah)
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
    LaunchedEffect(player.current, player.surah) {
        val a = player.current
        if (a > 0 && player.surah == surah.number) state.animateScrollToItem(a.coerceAtMost((ayahs?.size ?: 1)))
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
                    if (player.current == 0 || player.surah != surah.number) player.play(surah.number, surah.english, 1, list.size, reciter) else player.toggle()
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (player.playing && player.surah == surah.number) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play", tint = p.onAccent)
            }
            Chip(reciter.name, false) { showReciters = true }
            if (player.loading) Body("Loading audio…", muted = true, size = 12)
        }
        if (showReciters) app.naseem.ui.ReciterDialog(reciters, reciter.id, { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; if (player.active) player.changeReciter(r) }) { showReciters = false }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            else -> LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(key = "bismillah") {
                    if (surah.number != 1 && surah.number != 9) {
                        Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = 26.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), fontFamily = FontFamily.Serif)
                    } else Box(Modifier.size(1.dp))
                }
                itemsIndexed(list, key = { _, a -> a.number }) { _, a ->
                    val playing = player.current == a.number && player.surah == surah.number
                    val key = "a:${surah.number}:${a.number}"
                    val marked = Bookmarks.has(s.bookmarks, key)
                    FlatCard(
                        Modifier.fillMaxWidth(),
                        onClick = { player.play(surah.number, surah.english, a.number, list.size, reciter) },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("${a.number}", color = if (playing) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(if (marked) "★" else "☆", color = if (marked) p.accent else p.muted, fontSize = 22.sp, modifier = Modifier.clickable { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }.padding(6.dp))
                            }
                            if (playing && !words.isNullOrEmpty()) app.naseem.ui.ReciteText(a.arabic, words, player.word, p.text, p.accent, 28, Modifier.fillMaxWidth())
                            else Text(a.arabic, color = if (playing) p.accent else p.text, fontSize = 28.sp, lineHeight = 52.sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                            Body(a.translation, muted = true, size = 15)
                        }
                    }
                }
            }
        }
    }
}

private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

private sealed interface PageBlock {
    data class Header(val a: PageAyah) : PageBlock
    data class Para(val ayahs: List<PageAyah>) : PageBlock
}

private fun blocks(list: List<PageAyah>): List<PageBlock> {
    val out = mutableListOf<PageBlock>()
    var cur = mutableListOf<PageAyah>()
    for (a in list) {
        if (a.number == 1) {
            if (cur.isNotEmpty()) { out += PageBlock.Para(cur); cur = mutableListOf() }
            out += PageBlock.Header(a)
        }
        cur += a
    }
    if (cur.isNotEmpty()) out += PageBlock.Para(cur)
    return out
}

/** One page of the Madani Mushaf: the ayahs flow as printed, tap one to hear it, and the page itself can be saved. */
@Composable
private fun PageReader(vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, startPage: Int, close: () -> Unit) {
    val p = LocalPalette.current
    var page by remember { mutableIntStateOf(startPage.coerceIn(1, 604)) }
    var ayahs by remember { mutableStateOf<List<PageAyah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var showEn by rememberSaveable { mutableStateOf(false) }
    val player = vm.player
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    val state = rememberLazyListState()
    val key = "p:$page"
    val saved = Bookmarks.has(s.bookmarks, key)

    LaunchedEffect(page, retry) {
        error = null
        ayahs = null
        try {
            ayahs = repo.page(page)
            state.scrollToItem(0)
            vm.edit { it[Keys.QURAN_PAGE] = page }
        } catch (e: Exception) { error = "This page needs an internet connection the first time you open it." }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, close)
            Column(Modifier.weight(1f)) {
                Text("Page $page", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Body("of 604 · Madani Mushaf", muted = true, size = 12)
            }
            Chip(if (saved) "★ Saved" else "☆ Save", saved) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("‹ Previous", false) { if (page > 1) page-- }
            Chip("Next ›", false) { if (page < 604) page++ }
            Chip(if (showEn) "Arabic only" else "With English", showEn) { showEn = !showEn }
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            else -> {
                val parts = remember(list) { blocks(list) }
                LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(parts.size) { idx ->
                        when (val b = parts[idx]) {
                            is PageBlock.Header -> FlatCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(b.a.surahArabic, color = p.text, fontSize = 26.sp, fontFamily = FontFamily.Serif)
                                    Body(b.a.surahEnglish, muted = true, size = 13)
                                    if (b.a.surah != 1 && b.a.surah != 9) Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = 22.sp, fontFamily = FontFamily.Serif)
                                }
                            }
                            is PageBlock.Para -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val text = buildAnnotatedString {
                                    b.ayahs.forEach { a ->
                                        val on = player.current == a.number && player.surah == a.surah
                                        val color = if (on) p.accent else p.text
                                        withLink(
                                            LinkAnnotation.Clickable(
                                                tag = "${a.surah}:${a.number}",
                                                styles = TextLinkStyles(style = SpanStyle(color = color)),
                                                linkInteractionListener = {
                                                    val total = surahs.getOrNull(a.surah - 1)?.ayahs
                                                    if (total != null) player.play(a.surah, a.surahEnglish, a.number, total, reciter)
                                                },
                                            ),
                                        ) { append(a.arabic + " \uFD3F" + arabicDigits(a.number) + "\uFD3E  ") }
                                    }
                                }
                                Text(
                                    text, color = p.text, fontSize = 27.sp, lineHeight = 54.sp, fontFamily = FontFamily.Serif,
                                    style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Justify, fontSize = 27.sp, lineHeight = 54.sp, color = p.text),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (showEn) b.ayahs.forEach { a -> Body("${a.number}. ${a.translation}", muted = true, size = 14) }
                            }
                        }
                    }
                }
            }
        }
    }
}
