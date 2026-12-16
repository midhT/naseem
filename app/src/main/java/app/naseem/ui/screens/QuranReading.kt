package app.naseem.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import app.naseem.data.MPage
import app.naseem.data.MWord
import app.naseem.data.Mushaf
import app.naseem.data.MushafRepo
import app.naseem.data.QcfFonts
import kotlin.math.max
import kotlin.math.min
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Ayah
import app.naseem.data.Bookmarks
import app.naseem.data.Keys
import app.naseem.data.MushafPrefs
import app.naseem.data.QWord
import app.naseem.data.QuranRepo
import app.naseem.data.QuranTranslations
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Ayahs per list item; the list scrolls and follows the recitation in these steps. */
private const val CH = 4
/** List items before the first block of ayahs: the surah card and the bismillah. */
private const val LEAD = 2

private class WSpan(val ayah: Int, val pos: Int, val start: Int, val end: Int)

private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

/**
 * Reading, as on Quran.com: one surah as the printed lines, full width and stacked page after page (no page frame), with the surah card and its
 * bismillah first (only for surahs that have one). An Arabic / Translation switch sits in the surah card; tapping a word recites it, holding
 * shows its meaning, the recited word is lit and the list follows the recitation. If the printed pages cannot be loaded (no connection the first
 * time) the Arabic falls back to plain flowing text. The place being read is remembered, so "Continue reading" returns here.
 */
@Composable
internal fun ReadingFlow(
    vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, surahs: List<Surah>, startAyah: Int,
    close: () -> Unit, onSettings: () -> Unit, onTop: (Int) -> Unit,
    onVerseMode: (Int, Int) -> Unit, onTafsir: (Int, Int) -> Unit, onSurah: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val player = vm.player
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    var ayahs by remember(surah.number) { mutableStateOf<List<Ayah>?>(null) }
    var words by remember(surah.number) { mutableStateOf<Map<Int, List<QWord>>?>(null) }
    var trMap by remember(surah.number) { mutableStateOf<Map<Int, String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var translationView by remember { mutableStateOf(false) }
    var selected by remember(surah.number) { mutableStateOf<Int?>(null) }
    var follow by remember(surah.number) { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var memorise by remember { mutableStateOf<Int?>(null) }
    var share by remember { mutableStateOf<Triple<Int, String, String?>?>(null) }
    // the reading choices are keyed on MushafPrefs.rev: a change in the shared settings sheet shows here at once, every time
    val rev = MushafPrefs.rev.intValue
    val ed = remember(rev) { MushafPrefs.edition(ctx) }
    val indoOn = ed.indopak
    val hold = remember(rev) { MushafPrefs.wordHold(ctx) }
    val trLayout = remember(rev) { MushafPrefs.trLayout(ctx) }
    val trSizeSp = remember(rev) { (16 * QuranTranslations.size(ctx)).toInt() }
    var range by remember(surah.number, ed) { mutableStateOf<IntRange?>(null) }
    var linesFail by remember(surah.number, ed) { mutableStateOf(false) }
    val firstAyah = remember(surah.number, ed) { mutableStateMapOf<Int, Int>() }
    var topA by remember(surah.number) { mutableIntStateOf(startAyah.coerceAtLeast(1)) }
    var placed by remember(surah.number) { mutableStateOf(false) }
    val state = rememberLazyListState()
    val sura = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
    val indoFont = remember { try { FontFamily(android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/indopak_nastaleeq.ttf")) } catch (e: Exception) { FontFamily.Serif } }

    LaunchedEffect(surah.number, retry) {
        error = null
        try { ayahs = repo.ayahs(surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = "This surah needs an internet connection the first time you open it." }
    }
    // word data: tap to recite, hold for meaning, the recited-word highlight in the plain-text fallback. Cached after the first read.
    LaunchedEffect(surah.number) {
        words = try { repo.wordsOf(surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    LaunchedEffect(surah.number, s.quranTranslationId) {
        trMap = null
        if (s.quranTranslationId != 20) trMap = try { repo.translationMap(surah.number, s.quranTranslationId) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    // which printed pages this surah spans (two lookups, remembered after the first time)
    LaunchedEffect(surah.number, ed) {
        linesFail = false; range = null
        try {
            val a = MushafRepo.pageOfVerse(ctx, ed, surah.number, 1)
            val b = MushafRepo.pageOfVerse(ctx, ed, surah.number, surah.ayahs)
            if (a != null && b != null && b >= a) range = a..b else linesFail = true
        } catch (e: CancellationException) { throw e } catch (e: Exception) { linesFail = true }
    }

    val list = ayahs
    val linesOk = !translationView && range != null
    val needList = translationView || (range == null && linesFail)
    val ready = linesOk || (needList && list != null)

    suspend fun indexOf(a: Int): Int {
        val r = range
        if (linesOk && r != null) {
            val pg = try { MushafRepo.pageOfVerse(ctx, ed, surah.number, a.coerceIn(1, surah.ayahs)) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            return 1 + ((pg ?: r.first) - r.first).coerceIn(0, r.last - r.first)
        }
        return LEAD + (a - 1) / CH
    }
    fun currentTop(): Int {
        val i = state.firstVisibleItemIndex
        val r = range
        if (linesOk && r != null) return firstAyah[r.first + (i - 1).coerceIn(0, r.last - r.first)] ?: topA
        return ((i - LEAD).coerceAtLeast(0) * CH + 1).coerceIn(1, surah.ayahs)
    }
    // put the list at the right place when it first has content, and again when the view changes (Arabic / Translation, script)
    LaunchedEffect(translationView, ready) {
        if (!ready) return@LaunchedEffect
        val a = if (!placed) startAyah else topA
        placed = true
        state.scrollToItem(if (a > 1) indexOf(a) else 0)
    }
    // keep the place: while reading, and the moment the screen closes
    LaunchedEffect(surah.number) {
        snapshotFlow { state.firstVisibleItemIndex to firstAyah.size }.collectLatest {
            if (placed) { val a = currentTop(); topA = a; onTop(a) }
            delay(1200)
            val a = topA
            vm.edit { e -> e[Keys.QURAN_SURAH] = surah.number; e[Keys.QURAN_AYAH] = a; e[Keys.QURAN_MODE] = 1 }
        }
    }
    DisposableEffect(surah.number) {
        onDispose {
            val a = topA
            vm.edit { e -> e[Keys.QURAN_SURAH] = surah.number; e[Keys.QURAN_AYAH] = a; e[Keys.QURAN_MODE] = 1 }
        }
    }
    // a swipe by the reader pauses following; "Follow recitation" brings it back
    LaunchedEffect(state.isScrollInProgress) { if (state.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.current, player.surah, follow, ready) {
        if (follow && ready && player.current > 0 && player.surah == surah.number) {
            val target = indexOf(player.current)
            if (state.layoutInfo.visibleItemsInfo.none { it.index == target }) {
                auto = true
                try { state.animateScrollToItem(target) } finally { auto = false }
            }
        }
    }

    memorise?.let { a -> AddToMemorySheet(vm, surah.number, a, surah.ayahs) { memorise = null } }
    share?.let { (a, ar, tr) -> ShareCardDialog(surah.english, surah.number, a, ar, tr) { share = null } }

    val playingHere = player.active && player.surah == surah.number
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            QuranBar(title = "${surah.number}. ${surah.english}", sub = "${surah.ayahs} ayahs · ${surah.revelation}", onBack = close) {
                QIconButton(if (playingHere && player.playing) QI.PAUSE else QI.PLAY, "Play", tint = p.accent) {
                    if (playingHere) player.toggle() else { follow = true; player.play(surah.number, surah.english, selected ?: topA, surah.ayahs, reciter) }
                }
                QIconButton(QI.SLIDERS, "Reading settings") { onSettings() }
            }
            ModeSwitch(true, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { _ ->
                vm.edit { it[Keys.QURAN_MODE] = 0 }
                onVerseMode(surah.number, topA)
            }
            if (playingHere && !follow) Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) { Chip("Follow recitation", false) { follow = true } }
            player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
            when {
                needList && error != null && list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Body(error ?: "", muted = true); PillButton("Try again") { retry++ } }
                !ready -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(6) { Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(p.surface2)) }
                }
                else -> {
                    val chunks = remember(list) { list?.chunked(CH) ?: emptyList() }
                    LazyColumn(state = state, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 28.dp + LocalBottomInset.current + (if (selected != null) 80.dp else 0.dp))) {
                        item(key = "head") {
                            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    val gold = if (p.dark) Color(0xFFE8D7A5) else Color(0xFF5D4A22)
                                    Row {
                                        Text("surah", fontFamily = sura, fontSize = 34.sp, color = gold)
                                        Text("  " + surah.number.toString().padStart(3, '0'), fontFamily = sura, fontSize = 34.sp, color = gold)
                                    }
                                    Column {
                                        Text(surah.english, color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        Text(surah.meaning, color = p.muted, fontSize = 13.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Chip("Arabic", !translationView) { translationView = false }
                                    Chip("Translation", translationView) { translationView = true }
                                }
                            }
                        }
                        val r = range
                        if (linesOk && r != null) {
                            // the printed lines, page after page, full width; the banner and bismillah are drawn where the surah starts
                            items(r.last - r.first + 1, key = { "p${r.first + it}" }) { i ->
                                val n = r.first + i
                                ReadingPage(vm, ed, n, surah.number, hold, selected, onFirst = { a -> firstAyah[n] = a }, onWord = { w -> player.playWord(ctx, w.surah, w.ayah, w.pos, reciter, w.audio) }, onSelect = { a -> selected = if (selected == a) null else a })
                            }
                        } else if (list != null) {
                            item(key = "bism") {
                                if (surah.number != 1 && surah.number != 9) {
                                    Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.accent, fontSize = (s.quranFont).sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
                                } else Box(Modifier.height(8.dp))
                            }
                            itemsIndexed(chunks, key = { i, _ -> "c$i" }) { _, chunk ->
                                val first = chunk.first().number
                                val last = chunk.last().number
                                if (!translationView) {
                                    ArabicChunk(
                                        chunk, words, indoOn, indoFont, s.quranFont, hold,
                                        hiAyah = if (playingHere && player.current in first..last) player.current else 0,
                                        hiWord = if (playingHere && player.current in first..last) player.word else 0,
                                        selAyah = selected?.takeIf { it in first..last } ?: 0,
                                        tapAyah = if (player.tapSurah == surah.number && player.tapAyah in first..last) player.tapAyah else 0,
                                        tapPos = player.tapPos,
                                    ) { a, pos ->
                                        selected = a
                                        player.playWord(ctx, surah.number, a, pos, reciter, words?.get(a)?.firstOrNull { it.pos == pos }?.audio)
                                    }
                                } else {
                                    TranslationChunk(chunk, trMap, trLayout, trSizeSp, selected, playingHere, player.current) { a -> selected = if (selected == a) null else a }
                                }
                            }
                        }
                        item(key = "end") {
                            Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text("End of Chapter", color = p.muted, fontSize = 18.sp)
                                val next = surahs.getOrNull(surah.number)
                                if (next != null) Text("Next Surah: ${next.english}", color = p.text, fontSize = 18.sp, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { onSurah(next.number) })
                                Text("Tafsir of Surah ${surah.english}", color = p.text, fontSize = 18.sp, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { onTafsir(surah.number, 1) })
                            }
                        }
                    }
                }
            }
        }
        val sel = selected
        if (sel != null) {
            val key = "a:${surah.number}:$sel"
            val marked = Bookmarks.has(s.bookmarks, key)
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp + LocalBottomInset.current, start = 12.dp, end = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(22.dp)).padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(start = 10.dp).weight(1.1f)) { Text("${surah.english} ${surah.number}:$sel", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2) }
                VerseBtn("Play", QI.PLAY) { follow = true; player.play(surah.number, surah.english, sel, surah.ayahs, reciter); selected = null }
                VerseBtn(if (marked) "Saved" else "Save", if (marked) QI.BOOKMARK_ON else QI.BOOKMARK) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }
                VerseBtn("Translation", QI.NOTE) { vm.edit { it[Keys.QURAN_MODE] = 0 }; onVerseMode(surah.number, sel) }
                VerseBtn("Tafsir", QI.BOOK) { onTafsir(surah.number, sel) }
                VerseBtn("Memorise", QI.PLUS) { memorise = sel }
                VerseBtn("Share", QI.SHARE) {
                    val a = ayahs?.getOrNull(sel - 1)
                    if (a != null) share = Triple(sel, a.arabic, trMap?.get(sel) ?: a.translation)
                }
                QIconButton(QI.CLOSE, "Close", tint = p.muted, size = 36.dp) { selected = null }
            }
        }
    }
}

/**
 * One printed page of the surah, the way Quran.com's Reading mode draws it: every line fitted to the full width (the same fit as the page view),
 * words as separate tap targets, the banner and bismillah where the surah begins. Lines belong to this surah only; a page shared with the
 * neighbouring surah shows just its own part.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadingPage(
    vm: AppVm, ed: Mushaf, n: Int, surahNo: Int, hold: String, selected: Int?,
    onFirst: (Int) -> Unit, onWord: (MWord) -> Unit, onSelect: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val player = vm.player
    var page by remember(ed, n) { mutableStateOf<MPage?>(null) }
    var fams by remember(ed, n) { mutableStateOf<Map<Int, FontFamily>>(emptyMap()) }
    var failed by remember(ed, n) { mutableStateOf<String?>(null) }
    var retry by remember(ed, n) { mutableIntStateOf(0) }
    var tipFor by remember(ed, n) { mutableStateOf<MWord?>(null) }
    val sura = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
    val indoFace = remember { android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/indopak_nastaleeq.ttf") }
    val indoFam = remember { FontFamily(indoFace) }

    LaunchedEffect(ed, n, retry) {
        failed = null
        try {
            val pg = MushafRepo.page(ctx, ed, n)
            if (pg.lines.isEmpty()) throw java.io.IOException("This page came back without its printed lines")
            if (ed == Mushaf.MADANI) {
                val map = HashMap<Int, FontFamily>()
                for (fp in pg.lines.flatten().map { it.page }.distinct()) map[fp] = QcfFonts.family(ctx, fp) ?: throw java.io.IOException("The page font could not be loaded")
                fams = map
            }
            pg.lines.flatten().firstOrNull { it.surah == surahNo }?.let { onFirst(it.ayah) }
            page = pg
        } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = e.message ?: e.javaClass.simpleName }
    }
    val pg = page
    if (pg == null) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (failed != null) {
                Body("Could not load page $n: $failed", muted = true)
                PillButton("Try again") { retry++ }
            } else repeat(12) { Box(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp)).background(p.surface2)) }
        }
        return
    }

    val indo = ed.indopak
    val gold = if (p.dark) Color(0xFFD9B863) else Color(0xFF8A6D2F)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = ed == Mushaf.MADANI && n <= 2
        val availPx = with(density) { maxWidth.toPx() } * (if (narrow) 0.8f else 1f)
        val gapPx = 0.28f * 40f
        val indoPaint = remember { android.graphics.Paint().also { it.typeface = indoFace; it.textSize = 40f } }
        fun nat(line: List<MWord>): Float = line.sumOf { w ->
            (if (indo) indoPaint.measureText(w.text) else QcfFonts.width40(w.page, w.text)).toDouble()
        }.toFloat() + gapPx * (line.size - 1)
        val natural = remember(pg, fams) { pg.lines.map { nat(it) } }
        val widest = max(1f, natural.maxOrNull() ?: 1f)
        // fs is in pixels (the widths are pixel widths at 40px); text sizes in Compose are sp, so convert
        val fs = max(8f * density.density, min((if (indo) 64f else 56f) * density.density, 40f * availPx / widest))
        val fsSp = with(density) { fs.toSp() }
        val gap = with(density) { (fs * 0.28f).toDp() }

        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            pg.lines.forEachIndexed { i, full ->
                val line = full.filter { it.surah == surahNo }
                if (line.isEmpty()) return@forEachIndexed
                val w0 = line.first()
                if (w0.ayah == 1 && w0.pos == 1) {
                    // surah banner, then the bismillah where the surah has one of its own
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (p.dark) Color(0xFF3A3220) else Color(0xFFEFE5CC)).border(BorderStroke(1.5.dp, if (p.dark) Color(0xFF7A6A44) else Color(0xFFA99B7F)), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("surah", fontFamily = sura, fontSize = 34.sp, color = if (p.dark) Color(0xFFE8D7A5) else Color(0xFF5D4A22))
                            Text("  " + surahNo.toString().padStart(3, '0'), fontFamily = sura, fontSize = 34.sp, color = if (p.dark) Color(0xFFE8D7A5) else Color(0xFF5D4A22))
                        }
                    }
                    if (surahNo != 1 && surahNo != 9) {
                        Text(
                            if (indo) "بِسۡمِ اللّٰہِ الرَّحۡمٰنِ الرَّحِیۡمِ" else "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                            color = p.text, fontSize = fsSp * 0.8f, fontFamily = if (indo) indoFam else FontFamily.Serif, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                }
                val short = narrow || natural.getOrElse(i) { widest } < widest * 0.86f
                val partial = line.size < full.size
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (partial) Arrangement.spacedBy(gap) else if (short) Arrangement.spacedBy(gap, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        line.forEach { w ->
                            val active = !w.end && player.active && player.surah == w.surah && player.current == w.ayah && player.word == w.pos
                            val tapped = !w.end && player.tapSurah == w.surah && player.tapAyah == w.ayah && player.tapPos == w.pos
                            val inAyah = selected == w.ayah
                            val playing = player.active && player.surah == w.surah && player.current == w.ayah
                            Box {
                                Text(
                                    w.text,
                                    color = if (w.end) gold else p.text,
                                    style = TextStyle(fontSize = fsSp, lineHeight = fsSp * (if (indo) 2.1f else 1.7f), fontFamily = if (indo) indoFam else (fams[w.page] ?: FontFamily.Serif), fontWeight = FontWeight.Normal),
                                    softWrap = false,
                                    modifier = Modifier
                                        .background(
                                            if (tapped) WordTapColor.copy(alpha = 0.34f) else if (active) p.accent.copy(alpha = 0.32f) else if (inAyah) p.accent.copy(alpha = 0.18f) else if (playing) p.accent.copy(alpha = 0.08f) else Color.Transparent,
                                            RoundedCornerShape(4.dp),
                                        )
                                        .combinedClickable(
                                            onClick = { onSelect(w.ayah); if (!w.end) onWord(w) },
                                            onLongClick = { if (!w.end) tipFor = w },
                                        ),
                                )
                                if (tipFor == w) WordTip(wordTipText(hold, w.gloss, w.translit)) { tipFor = null }
                            }
                        }
                    }
                }
            }
            Text("$n", color = p.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        }
    }
}

/**
 * A few ayahs as one block of running Arabic. Words are laid out as a single justified paragraph (so it uses the full width and wraps like a
 * Mushaf), and taps are mapped back to words through the text layout. The ayah being recited is tinted and its current word is lit more strongly.
 */
@Composable
private fun ArabicChunk(
    chunk: List<Ayah>, words: Map<Int, List<QWord>>?, indo: Boolean, indoFont: FontFamily, fontSp: Int, hold: String,
    hiAyah: Int, hiWord: Int, selAyah: Int, tapAyah: Int, tapPos: Int, onWord: (Int, Int) -> Unit,
) {
    val p = LocalPalette.current
    val gold = if (p.dark) Color(0xFFD9B863) else Color(0xFF8A6D2F)
    val built = remember(chunk, words, indo, hiAyah, hiWord, selAyah, tapAyah, tapPos, p.accent, p.text, gold) {
        val spans = ArrayList<WSpan>()
        val text = buildAnnotatedString {
            chunk.forEach { a ->
                val soft = when { a.number == hiAyah -> p.accent.copy(alpha = 0.10f); a.number == selAyah -> p.accent.copy(alpha = 0.16f); else -> Color.Transparent }
                withStyle(SpanStyle(background = soft)) {
                    val ws = words?.get(a.number)
                    if (ws != null && ws.isNotEmpty()) {
                        ws.forEach { w ->
                            val start = length
                            val t = if (indo && w.indo.isNotBlank()) w.indo else w.arabic
                            if (a.number == tapAyah && w.pos == tapPos) withStyle(SpanStyle(color = WordTapColor, background = WordTapColor.copy(alpha = 0.32f), fontWeight = FontWeight.Bold)) { append(t) }
                            else if (a.number == hiAyah && w.pos == hiWord) withStyle(SpanStyle(color = p.accent, background = p.accent.copy(alpha = 0.32f), fontWeight = FontWeight.Bold)) { append(t) } else append(t)
                            spans += WSpan(a.number, w.pos, start, length)
                            append(" ")
                        }
                    } else {
                        // word data not loaded (yet): the plain text, split on spaces
                        a.arabic.split(" ").filter { it.isNotBlank() }.forEachIndexed { i, t ->
                            val start = length
                            if (a.number == hiAyah) withStyle(SpanStyle(color = p.accent)) { append(t) } else append(t)
                            spans += WSpan(a.number, i + 1, start, length)
                            append(" ")
                        }
                    }
                    withStyle(SpanStyle(color = gold)) { append("﴿" + arabicDigits(a.number) + "﴾") }
                }
                append("  ")
            }
        }
        text to spans
    }
    val (text, spans) = built
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var tip by remember { mutableStateOf<Triple<Int, Int, IntOffset>?>(null) }
    val onWordNow by androidx.compose.runtime.rememberUpdatedState(onWord)
    fun hit(l: TextLayoutResult, off: androidx.compose.ui.geometry.Offset): WSpan? {
        val i = l.getOffsetForPosition(off)
        return spans.firstOrNull { i >= it.start && i <= it.end }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text, color = p.text, onTextLayout = { layout = it },
            style = TextStyle(fontSize = fontSp.sp, lineHeight = (fontSp * (if (indo) 2.2f else 1.95f)).sp, textAlign = TextAlign.Justify, textDirection = TextDirection.Rtl, fontFamily = if (indo) indoFont else FontFamily.Serif),
            modifier = Modifier.fillMaxWidth().pointerInput(spans) {
                detectTapGestures(
                    onTap = { off -> layout?.let { l -> hit(l, off)?.let { onWordNow(it.ayah, it.pos) } } },
                    onLongPress = { off -> layout?.let { l -> hit(l, off)?.let { sp -> tip = Triple(sp.ayah, sp.pos, IntOffset(off.x.toInt(), (off.y - 90f).toInt().coerceAtLeast(0))) } } },
                )
            },
        )
        tip?.let { (a, pos, at) ->
            val w = words?.get(a)?.firstOrNull { it.pos == pos }
            WordTipAt(wordTipText(hold, w?.gloss.orEmpty(), w?.translit.orEmpty()), at) { tip = null }
        }
    }
}

/** The translation of a few ayahs: a card per verse, flowing text or justified text, as chosen in the settings. */
@Composable
private fun TranslationChunk(chunk: List<Ayah>, trMap: Map<Int, String>?, layout: String, size: Int, selected: Int?, playingHere: Boolean, current: Int, onTap: (Int) -> Unit) {
    val p = LocalPalette.current
    fun textOf(a: Ayah) = trMap?.get(a.number) ?: a.translation
    if (layout == "line") {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chunk.forEach { a ->
                val on = (playingHere && current == a.number) || selected == a.number
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.accent.copy(alpha = if (on) 0.18f else 0.08f)).clickable { onTap(a.number) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("${a.number}", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(textOf(a), color = p.text, fontSize = size.sp, lineHeight = (size * 1.55f).sp)
                }
            }
        }
    } else {
        val spans = ArrayList<Triple<Int, Int, Int>>()
        val text = buildAnnotatedString {
            chunk.forEach { a ->
                val st = length
                withStyle(SpanStyle(color = p.accent, fontWeight = FontWeight.Bold, fontSize = (size * 0.8f).sp)) { append("${a.number} ") }
                val on = (playingHere && current == a.number) || selected == a.number
                if (on) withStyle(SpanStyle(background = p.accent.copy(alpha = 0.16f))) { append(textOf(a)) } else append(textOf(a))
                spans += Triple(a.number, st, length)
                append("  ")
            }
        }
        var lay by remember { mutableStateOf<TextLayoutResult?>(null) }
        Text(
            text, color = p.text, fontSize = size.sp, lineHeight = (size * 1.6f).sp, textAlign = if (layout == "just") TextAlign.Justify else TextAlign.Start,
            onTextLayout = { lay = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).pointerInput(chunk) {
                detectTapGestures { pos ->
                    val l = lay ?: return@detectTapGestures
                    val i = l.getOffsetForPosition(pos)
                    spans.firstOrNull { i >= it.second && i < it.third }?.let { onTap(it.first) }
                }
            },
        )
    }
}
