package app.naseem.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import app.naseem.data.Bookmarks
import app.naseem.data.Keys
import app.naseem.data.MPage
import app.naseem.data.MWord
import app.naseem.data.Mushaf
import app.naseem.data.MushafPrefs
import app.naseem.data.MushafRepo
import app.naseem.data.QcfFonts
import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.pressScale
import app.naseem.ui.tappable
import app.naseem.ui.PillButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * The Mushaf page view of the original: the Quran as printed, line by line. Madani uses each page's own QCF font; the Indo-Pak
 * editions use the bundled Nastaleeq. Swipe between pages, pinch to zoom (double-tap resets), tap a verse for its bar.
 */
@Composable
fun MushafReaderScreen(
    vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, startPage: Int,
    close: () -> Unit, onVerseMode: (surah: Int, ayah: Int) -> Unit,
    onTafsir: (Int, Int) -> Unit, onTranslation: (Int, Int) -> Unit, onPage: (Int) -> Unit,
    onFlowing: (Int, Int) -> Unit = { _, _ -> },
    onSettings: () -> Unit = {},
) {
    val ctx = LocalContext.current
    var ed by remember { mutableStateOf(MushafPrefs.edition(ctx)) }
    var page0 by remember { mutableIntStateOf(startPage) }
    var headNow by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val scope = rememberCoroutineScope()
    // The settings sheet lives above this screen (in the Quran tab), so it can stay open while the screen is swapped. The script or line count
    // being changed there lands in MushafPrefs; this screen follows it, keeping the place by the verse at the top of the page.
    val rev = MushafPrefs.rev.intValue
    LaunchedEffect(rev) {
        val now = MushafPrefs.edition(ctx)
        if (now != ed) {
            val verse = headNow
            val pg = if (verse != null) try { MushafRepo.pageOfVerse(ctx, now, verse.first, verse.second) } catch (e: CancellationException) { throw e } catch (e: Exception) { null } else null
            page0 = (pg ?: page0).coerceIn(1, now.pages)
            ed = now
        }
    }
    key(ed) {
        PagerScreen(vm, s, repo, surahs, ed, page0, close, onVerseMode, onTafsir, onTranslation, onPage, onFlowing, onSettings) { h -> headNow = h }
    }
}

@Composable
private fun PagerScreen(
    vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, ed: Mushaf, startPage: Int,
    close: () -> Unit, onVerseMode: (Int, Int) -> Unit, onTafsir: (Int, Int) -> Unit, onTranslation: (Int, Int) -> Unit, onPage: (Int) -> Unit, onFlowing: (Int, Int) -> Unit,
    onOpenSettings: () -> Unit, onHead: (Pair<Int, Int>?) -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val player = vm.player
    val scope = rememberCoroutineScope()
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    val pager = rememberPagerState(initialPage = (startPage - 1).coerceIn(0, ed.pages - 1)) { ed.pages }
    val firstVerse = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    var follow by remember { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var memorise by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var share by remember { mutableStateOf<Triple<Int, Int, Pair<String, String?>>?>(null) }
    var zoom by remember { mutableFloatStateOf(MushafPrefs.zoom(ctx)) }
    var ayahMode by remember { mutableStateOf(MushafPrefs.ayahMode(ctx)) }
    var holdTick by remember { mutableIntStateOf(0) }
    val page = pager.currentPage + 1
    val head = firstVerse[page]
    val headSurah = head?.let { surahs.getOrNull(it.first - 1) }

    LaunchedEffect(Unit) {
        snapshotFlow { pager.settledPage }.collect { idx ->
            onPage(idx + 1)
            kotlinx.coroutines.delay(600)
            MushafPrefs.setLastPage(ctx, ed, idx + 1)
            if (ed.pages == 604) vm.edit { it[Keys.QURAN_PAGE] = idx + 1 }
            vm.edit { it[Keys.QURAN_MODE] = 1 }
            selected = null
        }
    }
    // remember the surah and ayah at the top of the page too, so "Continue reading" and the verse view pick up from here
    LaunchedEffect(head) {
        val h = head
        if (h != null) { kotlinx.coroutines.delay(800); vm.edit { it[Keys.QURAN_SURAH] = h.first; it[Keys.QURAN_AYAH] = h.second } }
    }
    // the page being read is kept the moment the reader closes, not only after the 600 ms pause
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { MushafPrefs.setLastPage(ctx, ed, pager.currentPage + 1) } }
    // a swipe by the reader pauses following; "Follow recitation" brings it back
    LaunchedEffect(pager.isScrollInProgress) { if (pager.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.surah, player.current, follow) {
        if (follow && player.current > 0) {
            val pg = try { MushafRepo.pageOfVerse(ctx, ed, player.surah, player.current) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (pg != null && pg - 1 != pager.currentPage) {
                auto = true
                try { pager.animateScrollToPage((pg - 1).coerceIn(0, ed.pages - 1)) } finally { auto = false }
            }
        }
    }

    // choices changed in the settings sheet (which lives above this screen) are picked up here at once
    val rev = MushafPrefs.rev.intValue
    var lastPrinted by remember { mutableStateOf(MushafPrefs.printed(ctx)) }
    LaunchedEffect(rev) {
        zoom = MushafPrefs.zoom(ctx); ayahMode = MushafPrefs.ayahMode(ctx); holdTick++
        val now = MushafPrefs.printed(ctx)
        if (now != lastPrinted) {
            lastPrinted = now
            // "Flowing text" was chosen: leave the printed pages for the flowing Reading view at this place
            if (!now) head?.let { h -> onFlowing(h.first, h.second) }
        }
    }
    LaunchedEffect(head) { onHead(head) }
    memorise?.let { (sn, an) -> AddToMemorySheet(vm, sn, an, surahs.getOrNull(sn - 1)?.ayahs ?: an) { memorise = null } }
    share?.let { (sn, an, t) -> ShareCardDialog(surahs.getOrNull(sn - 1)?.english ?: "Surah $sn", sn, an, t.first, t.second) { share = null } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            QuranBar(
                title = if (headSurah != null) "${headSurah.english} · Page $page" else "Page $page",
                sub = (juzOfVerse(head).let { if (it > 0) "Juz $it · " else "" }) + ed.label,
                onBack = close,
            ) {
                QIconButton(if (player.playing && player.current > 0) QI.PAUSE else QI.PLAY, "Play", tint = p.accent) {
                    if (player.current > 0 && player.playing) player.toggle()
                    else if (head != null) {
                        val sr = surahs.getOrNull(head.first - 1)
                        if (sr != null) { follow = true; player.play(sr.number, sr.english, head.second, sr.ayahs, reciter) }
                    }
                }
                val pkey = "p:$page"
                val psaved = Bookmarks.has(s.bookmarks, pkey)
                QIconButton(if (psaved) QI.BOOKMARK_ON else QI.BOOKMARK, "Save page", tint = if (psaved) p.accent else p.text) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, pkey) } }
                QIconButton(QI.SLIDERS, "Reading settings") { onOpenSettings() }
            }
            ModeSwitch(true, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { _ ->
                vm.edit { it[Keys.QURAN_MODE] = 0 }
                if (head != null) onVerseMode(head.first, head.second) else close()
            }
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${ed.label.substringBefore(" ·")} · Page $page of ${ed.pages}", color = p.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (player.active && !follow) Chip("Follow recitation", false) { follow = true }
            }
            HorizontalPager(state = pager, reverseLayout = true, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize(), key = { it }) { idx ->
                MushafPageView(
                    vm, ed, idx + 1, zoom, ayahMode, selected, onZoom = { z -> zoom = z.coerceIn(1f, 3f); MushafPrefs.setZoom(ctx, zoom) },
                    onFirst = { sn, an -> firstVerse[idx + 1] = sn to an },
                    onWord = { w -> player.playWord(ctx, w.surah, w.ayah, w.pos, reciter, w.audio) }, holdTick = holdTick,
                    onSelect = { v -> selected = if (selected == v) null else v },
                    onStep = { d -> scope.launch { pager.animateScrollToPage((pager.currentPage + d).coerceIn(0, ed.pages - 1)) } },
                    nameOf = { sn -> surahs.getOrNull(sn - 1)?.english ?: "" },
                )
            }
        }
        val sel = selected
        if (sel != null) {
            val key = "a:${sel.first}:${sel.second}"
            val marked = Bookmarks.has(s.bookmarks, key)
            val sr = surahs.getOrNull(sel.first - 1)
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp + LocalBottomInset.current, start = 12.dp, end = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(22.dp)).padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(start = 10.dp).weight(1.1f)) {
                    Text("${sr?.english ?: "Surah ${sel.first}"} ${sel.first}:${sel.second}", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                }
                VerseBtn("Play", QI.PLAY) { if (sr != null) { follow = true; player.play(sr.number, sr.english, sel.second, sr.ayahs, reciter) }; selected = null }
                VerseBtn(if (marked) "Saved" else "Save", if (marked) QI.BOOKMARK_ON else QI.BOOKMARK) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }
                VerseBtn("Translation", QI.NOTE) { vm.edit { it[Keys.QURAN_MODE] = 0 }; onTranslation(sel.first, sel.second) }
                VerseBtn("Tafsir", QI.BOOK) { onTafsir(sel.first, sel.second) }
                VerseBtn("Memorise", QI.PLUS) { memorise = sel }
                VerseBtn("Share", QI.SHARE) {
                    scope.launch {
                        val l = try { repo.ayahs(sel.first) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                        val a = l?.getOrNull(sel.second - 1)
                        if (a != null) share = Triple(sel.first, sel.second, a.arabic to a.translation)
                    }
                }
                QIconButton(QI.CLOSE, "Close", tint = p.muted, size = 36.dp) { selected = null }
            }
        }
    }
}

/** Juz of a verse, from the table of where each juz starts; 0 if unknown. */
private fun juzOfVerse(v: Pair<Int, Int>?): Int {
    if (v == null) return 0
    var j = 0
    app.naseem.data.JuzStart.forEachIndexed { i, (sn, an) -> if (v.first > sn || (v.first == sn && v.second >= an)) j = i + 1 }
    return j
}

@Composable
internal fun VerseBtn(label: String, icon: QI, onClick: () -> Unit) {
    val p = LocalPalette.current
    val src = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(Modifier.pressScale(src, 0.88f).clip(RoundedCornerShape(14.dp)).tappable(src, onClick).padding(horizontal = 7.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        QIcon(icon, p.text, 20.dp)
        Text(label, color = p.muted, fontSize = 9.sp, maxLines = 1)
    }
}

// ---------------------------------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MushafPageView(
    vm: AppVm, ed: Mushaf, n: Int, zoom: Float, ayahMode: Boolean, selected: Pair<Int, Int>?, onZoom: (Float) -> Unit,
    onFirst: (Int, Int) -> Unit, onSelect: (Pair<Int, Int>?) -> Unit, onStep: (Int) -> Unit, nameOf: (Int) -> String,
    onWord: (MWord) -> Unit, holdTick: Int,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val player = vm.player
    var page by remember(ed, n) { mutableStateOf<MPage?>(null) }
    var fams by remember(ed, n) { mutableStateOf<Map<Int, FontFamily>>(emptyMap()) }
    var failed by remember(ed, n) { mutableStateOf<String?>(null) }
    var retry by remember(ed, n) { mutableIntStateOf(0) }
    val sura = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
    val indoFace = remember { Typeface.createFromAsset(ctx.assets, "fonts/indopak_nastaleeq.ttf") }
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
            pg.lines.firstOrNull()?.firstOrNull()?.let { onFirst(it.surah, it.ayah) }
            page = pg
        } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = e.message ?: e.javaClass.simpleName }
    }
    val pg = page
    if (pg == null) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (failed != null) {
                Body("Could not load page $n: $failed", muted = true)
                PillButton("Try again") { retry++ }
            } else {
                // skeleton lines while the page and its font arrive
                repeat(15) { Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(8.dp)).background(p.surface2).padding(vertical = 12.dp)) }
            }
        }
        return
    }

    val zoomNow by androidx.compose.runtime.rememberUpdatedState(zoom)
    val hScroll = rememberScrollState()
    val vk = if (player.active) "${player.surah}:${player.current}" else ""
    val gold = if (p.dark) Color(0xFFD9B863) else Color(0xFF8A6D2F)
    val indo = ed.indopak

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onSelect(null) }, onDoubleTap = { onZoom(1f) }) }
            .pointerInput(Unit) {
                // two fingers resize the page (the text is refitted, as in the original); one finger scrolls
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var z = 0f
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.size > 1) {
                            if (z == 0f) z = zoomNow
                            z = (z * ev.calculateZoom()).coerceIn(1f, 3f)
                            onZoom(z)
                            ev.changes.forEach { it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
    ) {
        val boxW = maxWidth
        val narrow = ed == Mushaf.MADANI && n <= 2
        val availPx = with(density) { (boxW * zoom - 32.dp - 24.dp).toPx() } * (if (narrow) 0.8f else 1f)
        val gapPx = 0.28f * 40f
        val indoPaint = remember { Paint().also { it.typeface = indoFace; it.textSize = 40f } }
        fun nat(line: List<MWord>): Float = line.sumOf { w ->
            (if (indo) indoPaint.measureText(w.text) else QcfFonts.width40(w.page, w.text)).toDouble()
        }.toFloat() + gapPx * (line.size - 1)
        val natural = remember(pg, fams) { pg.lines.map { nat(it) } }
        val widest = max(1f, natural.maxOrNull() ?: 1f)
        // fs is in pixels (the widths above are pixel widths at 40px); text sizes in Compose are sp, so convert
        val fitted = max(8f * density.density, min((if (indo) 64f else 56f) * density.density, 40f * availPx / widest))
        // "Ayah per line" wraps words inside each ayah, so the size must not be the full-line fit (that left one or two words per line)
        val fs = if (ayahMode) min(fitted, 30f * density.density) else fitted
        val fsSp = with(density) { fs.toSp() }

        val hold = remember(holdTick) { MushafPrefs.wordHold(ctx) }
        var tipFor by remember(ed, n) { mutableStateOf<MWord?>(null) }
        val word: @Composable (MWord) -> Unit = { w ->
            val inVerse = selected != null && w.surah == selected.first && w.ayah == selected.second
            val active = w.verse == vk && !w.end && w.pos == player.word
            val tapped = !w.end && player.tapSurah == w.surah && player.tapAyah == w.ayah && player.tapPos == w.pos
            val fam = if (indo) indoFam else (fams[w.page] ?: FontFamily.Serif)
            Box {
            Text(
                w.text,
                color = if (w.end) gold else p.text,
                style = TextStyle(fontSize = fsSp, lineHeight = fsSp * (if (indo) 2.1f else 1.7f), fontFamily = fam, fontWeight = FontWeight.Normal),
                softWrap = false,
                modifier = Modifier
                    .background(if (tapped) WordTapColor.copy(alpha = 0.34f) else if (active) p.accent.copy(alpha = 0.32f) else if (inVerse) p.accent.copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(4.dp))
                    .combinedClickable(
                        onClick = { onSelect(w.surah to w.ayah); if (!w.end) onWord(w) },
                        onLongClick = { if (!w.end) tipFor = w },
                    ),
            )
            if (tipFor == w) WordTip(wordTipText(hold, w.gloss, w.translit)) { tipFor = null }
            }
        }
        // "Ayah per line": the same words, regrouped so every ayah starts on its own line and wraps within itself
        val rows: List<List<MWord>> = if (!ayahMode) pg.lines else buildList {
            var cur = ArrayList<MWord>()
            for (w in pg.lines.flatten()) {
                if (cur.isNotEmpty() && cur.last().verse != w.verse) { add(cur); cur = ArrayList() }
                cur.add(w)
            }
            if (cur.isNotEmpty()) add(cur)
        }
        Column(
            Modifier.fillMaxSize().horizontalScroll(hScroll).verticalScroll(rememberScrollState()).padding(bottom = 24.dp + LocalBottomInset.current),
        ) {
          Column(Modifier.width(boxW * zoom).padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 14.dp)) {
                val surahName = pg.lines.lastOrNull()?.lastOrNull()?.surah ?: 0
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text(if (pg.juz > 0) "Juz ${pg.juz}" else "", color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(nameOf(surahName), color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                rows.forEachIndexed { i, line ->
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
                                Text("  " + w0.surah.toString().padStart(3, '0'), fontFamily = sura, fontSize = 34.sp, color = if (p.dark) Color(0xFFE8D7A5) else Color(0xFF5D4A22))
                            }
                        }
                        if (w0.surah != 1 && w0.surah != 9) {
                            Text(
                                if (indo) "بِسۡمِ اللّٰہِ الرَّحۡمٰنِ الرَّحِیۡمِ" else "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                color = p.text, fontSize = fsSp * 0.8f, fontFamily = if (indo) indoFam else FontFamily.Serif, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            )
                        }
                    }
                    val short = !ayahMode && (narrow || natural.getOrElse(i) { widest } < widest * 0.86f)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        if (ayahMode) {
                            FlowRow(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(with(density) { (fs * 0.28f).toDp() }),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) { line.forEach { w -> word(w) } }
                        } else Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (short) Arrangement.spacedBy(with(density) { (fs * 0.28f).toDp() }, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) { line.forEach { w -> word(w) } }
                    }
                    if (ayahMode) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                }
                Text("$n", color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NavBtn("Previous page", n > 1, Modifier.weight(1f)) { onStep(-1) }
                NavBtn("Next page", n < ed.pages, Modifier.weight(1f)) { onStep(1) }
            }
          }
        }
    }
}

@Composable
private fun NavBtn(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.clip(shape).border(BorderStroke(1.dp, p.line), shape).then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (enabled) p.text else p.muted.copy(alpha = 0.4f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}
