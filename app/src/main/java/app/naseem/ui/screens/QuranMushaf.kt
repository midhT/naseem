package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import app.naseem.data.MPage
import app.naseem.data.Mushaf
import app.naseem.data.MushafPrefs
import app.naseem.data.MushafRepo
import app.naseem.data.QuranRepo
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max
import kotlin.math.min

/**
 * The printed Mushaf, line by line: each page shows its real lines (right to left, spread to the page width), in the chosen layout
 * (Madani 15-line, Indo-Pak, Indo-Pak 15- and 16-line). Swipe between pages, pinch to zoom, tap a verse for its menu.
 * Words come from Quran.com with their line numbers; the text is drawn with the system Arabic font (Madani) or the bundled Nastaleeq (Indo-Pak).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MushafReaderScreen(
    vm: AppVm, s: UserSettings, surahs: List<Surah>, ed: Mushaf, startPage: Int,
    close: () -> Unit, onEdition: (Mushaf?) -> Unit, onVerse: (surah: Int, ayah: Int) -> Unit, onTranslation: (surah: Int, ayah: Int) -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val player = vm.player
    val pager = rememberPagerState(initialPage = (startPage - 1).coerceIn(0, ed.pages - 1)) { ed.pages }
    var follow by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val firstVerse = remember { mutableStateMapOf<Int, String>() }
    val page = pager.currentPage + 1

    if (picker) Dialog(onDismissRequest = { picker = false }) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Mushaf layout", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
            Mushaf.entries.forEach { m ->
                Text(
                    m.label + if (m == ed) "  ✓" else "", color = if (m == ed) p.accent else p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { picker = false; if (m != ed) onEdition(m) }.padding(horizontal = 8.dp, vertical = 13.dp),
                )
            }
            Text(
                "Flowing text (Madani, reflows to your screen)", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { picker = false; onEdition(null) }.padding(horizontal = 8.dp, vertical = 13.dp),
            )
        }
    }

    // remember the place (the Madani layout shares the app's page counter)
    LaunchedEffect(ed) {
        snapshotFlow { pager.settledPage }.collectLatest { idx ->
            if (ed == Mushaf.MADANI) vm.edit { it[app.naseem.data.Keys.QURAN_PAGE] = idx + 1 }
        }
    }
    // follow the recitation onto the page the verse is on
    LaunchedEffect(player.current, player.surah, follow) {
        if (follow && player.active && player.current > 0) {
            val pg = try { MushafRepo.pageOfVerse(ctx, ed, player.surah, player.current) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (pg != null && pg - 1 != pager.currentPage) pager.animateScrollToPage((pg - 1).coerceIn(0, ed.pages - 1))
        }
    }
    LaunchedEffect(pager.isScrollInProgress) { if (pager.isScrollInProgress && pager.currentPage != pager.settledPage) { /* a swipe by the user: stop following */ follow = false } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, close)
            Column(Modifier.weight(1f)) {
                Text("Page $page", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Body("of ${ed.pages} · ${ed.label}", muted = true, size = 12)
            }
            Chip("Translation", false) {
                vm.edit { it[app.naseem.data.Keys.QURAN_MODE] = 0 }
                val v = firstVerse[page]
                val sn = v?.substringBefore(':')?.toIntOrNull(); val an = v?.substringAfter(':')?.toIntOrNull()
                if (sn != null && an != null) onTranslation(sn, an) else close()
            }
            Chip("Layout", false) { picker = true }
        }
        if (player.active) Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(if (follow) "Following recitation" else "Follow recitation", follow) { follow = !follow }
        }
        HorizontalPager(state = pager, reverseLayout = true, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize(), key = { it }) { idx ->
            MushafPageView(vm, s, ed, idx + 1, onVerse) { v -> firstVerse[idx + 1] = v }
        }
    }
}

@Composable
private fun MushafPageView(vm: AppVm, s: UserSettings, ed: Mushaf, n: Int, onVerse: (Int, Int) -> Unit, onFirst: (String) -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val player = vm.player
    var page by remember(ed, n) { mutableStateOf<MPage?>(null) }
    var failed by remember(ed, n) { mutableStateOf<String?>(null) }
    var retry by remember(ed, n) { mutableStateOf(0) }
    LaunchedEffect(ed, n, retry) {
        failed = null
        try { page = MushafRepo.page(ctx, ed, n); page?.lines?.firstOrNull()?.firstOrNull()?.let { onFirst(it.verse) } } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = e.message ?: e.javaClass.simpleName }
    }
    val pg = page
    if (pg == null) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (failed != null) {
                Body("Could not load this page: $failed. Check your connection, or switch layout to Flowing.", muted = true)
                PillButton("Try again") { retry++ }
            } else Body("Loading page $n…", muted = true)
        }
        return
    }
    val fam = remember(ed) { if (ed.indopak) FontFamily(Font("fonts/indopak_nastaleeq.ttf", ctx.assets)) else FontFamily.Serif }
    val tm = rememberTextMeasurer()
    val density = LocalDensity.current
    var scale by remember { mutableFloatStateOf(1f) }
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    val vk = if (player.active) "${player.surah}:${player.current}" else ""

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = 1f; tx = 0f; ty = 0f }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.size > 1) {
                            scale = (scale * ev.calculateZoom()).coerceIn(1f, 3f)
                            val pan = ev.calculatePan(); tx += pan.x; ty += pan.y
                            ev.changes.forEach { it.consume() }
                        } else if (scale > 1.02f) {
                            val pan = ev.calculatePan(); tx += pan.x; ty += pan.y
                            ev.changes.forEach { it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
    ) {
        val availPx = with(density) { (maxWidth - 28.dp).toPx() }
        val base = s.quranFont.coerceIn(20, 44)
        // one font size for the whole page: the widest line must still fit
        val fontSp = remember(pg, availPx, base, fam) {
            var widest = 1f
            pg.lines.forEach { line ->
                val w = line.sumOf { tm.measure(it.text, TextStyle(fontSize = base.sp, fontFamily = fam)).size.width } + (line.size - 1).coerceAtLeast(0) * with(density) { 6.dp.toPx() }
                widest = max(widest, w.toFloat())
            }
            base * min(1f, availPx / widest)
        }
        Column(
            Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = tx; translationY = ty }
                .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
                .padding(bottom = 24.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            pg.lines.forEach { line ->
                val short = line.size <= 2
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (short) Arrangement.Center else Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        line.forEach { w ->
                            val inVerse = w.verse == vk
                            val on = inVerse && w.pos == player.word && !w.end
                            Text(
                                w.text, color = if (on || inVerse) p.accent else p.text, fontSize = fontSp.sp, fontFamily = fam,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, softWrap = false,
                                modifier = Modifier.padding(horizontal = if (short) 4.dp else 0.dp).clickable {
                                    val sn = w.verse.substringBefore(':').toIntOrNull(); val an = w.verse.substringAfter(':').toIntOrNull()
                                    if (sn != null && an != null) onVerse(sn, an)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
