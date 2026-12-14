package app.naseem.ui.screens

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
 * Reading: one surah as continuous text across the whole screen (no page frame), like Quran.com's Reading mode. An Arabic / Translation switch
 * sits in the surah card; tapping a word recites it, holding shows its meaning, the recited word is lit and the list follows the recitation.
 * The place being read is remembered, so "Continue reading" returns here.
 */
@Composable
internal fun ReadingFlow(
    vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, surahs: List<Surah>, startAyah: Int,
    close: () -> Unit, onVerseMode: (Int, Int) -> Unit, onTafsir: (Int, Int) -> Unit, onSurah: (Int) -> Unit,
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
    var tick by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    var translationView by remember { mutableStateOf(false) }
    var selected by remember(surah.number) { mutableStateOf<Int?>(null) }
    var follow by remember(surah.number) { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var memorise by remember { mutableStateOf<Int?>(null) }
    var share by remember { mutableStateOf<Triple<Int, String, String?>?>(null) }
    val state = rememberLazyListState()
    val sura = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
    val indoFont = remember { try { FontFamily(android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/indopak_nastaleeq.ttf")) } catch (e: Exception) { FontFamily.Serif } }
    val indoOn = remember(tick) { MushafPrefs.edition(ctx).indopak }
    val hold = remember(tick) { MushafPrefs.wordHold(ctx) }
    val trLayout = remember(tick) { MushafPrefs.trLayout(ctx) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(surah.number, retry) {
        error = null
        try {
            val l = repo.ayahs(surah.number)
            ayahs = l
            if (startAyah > CH) state.scrollToItem(LEAD + (startAyah - 1) / CH)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = "This surah needs an internet connection the first time you open it." }
    }
    // word data: tap to recite, hold for meaning, the Indo-Pak words, the recited-word highlight. Cached after the first read.
    LaunchedEffect(surah.number) {
        words = try { repo.wordsOf(surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    LaunchedEffect(surah.number, s.quranTranslationId) {
        trMap = null
        if (s.quranTranslationId != 20) trMap = try { repo.translationMap(surah.number, s.quranTranslationId) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }

    fun topAyah(): Int = ((state.firstVisibleItemIndex - LEAD).coerceAtLeast(0) * CH + 1).coerceIn(1, surah.ayahs)
    // keep the place: while reading, and the moment the screen closes
    LaunchedEffect(surah.number) {
        snapshotFlow { state.firstVisibleItemIndex }.collectLatest {
            delay(1200)
            val a = topAyah()
            vm.edit { e -> e[Keys.QURAN_SURAH] = surah.number; e[Keys.QURAN_AYAH] = a; e[Keys.QURAN_MODE] = 1 }
        }
    }
    DisposableEffect(surah.number) {
        onDispose {
            val a = topAyah()
            vm.edit { e -> e[Keys.QURAN_SURAH] = surah.number; e[Keys.QURAN_AYAH] = a; e[Keys.QURAN_MODE] = 1 }
        }
    }
    // a swipe by the reader pauses following; "Follow recitation" brings it back
    LaunchedEffect(state.isScrollInProgress) { if (state.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.current, player.surah, follow, ayahs) {
        if (follow && ayahs != null && player.current > 0 && player.surah == surah.number) {
            val target = LEAD + (player.current - 1) / CH
            if (state.layoutInfo.visibleItemsInfo.none { it.index == target }) {
                auto = true
                try { state.animateScrollToItem(target) } finally { auto = false }
            }
        }
    }

    if (settings) ReadingSheet(vm, s, repo, onChanged = { tick++ }) { settings = false }
    memorise?.let { a -> AddToMemorySheet(vm, surah.number, a, surah.ayahs) { memorise = null } }
    share?.let { (a, ar, tr) -> ShareCardDialog(surah.english, surah.number, a, ar, tr) { share = null } }

    val playingHere = player.active && player.surah == surah.number
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            QuranBar(title = "${surah.number}. ${surah.english}", sub = "${surah.ayahs} ayahs · ${surah.revelation}", onBack = close) {
                QIconButton(if (playingHere && player.playing) QI.PAUSE else QI.PLAY, "Play", tint = p.accent) {
                    if (playingHere) player.toggle() else { follow = true; player.play(surah.number, surah.english, selected ?: topAyah(), surah.ayahs, reciter) }
                }
                QIconButton(QI.SLIDERS, "Reading settings") { settings = true }
            }
            ModeSwitch(true, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { _ ->
                vm.edit { it[Keys.QURAN_MODE] = 0 }
                onVerseMode(surah.number, topAyah())
            }
            if (playingHere && !follow) Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) { Chip("Follow recitation", false) { follow = true } }
            player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
            val list = ayahs
            when {
                error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Body(error ?: "", muted = true); PillButton("Try again") { retry++ } }
                list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(6) { Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(p.surface2)) }
                }
                else -> {
                    val chunks = remember(list) { list.chunked(CH) }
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
                                TranslationChunk(chunk, trMap, trLayout, (s.quranFont * 0.62f).toInt().coerceAtLeast(14), selected, playingHere, player.current) { a -> selected = if (selected == a) null else a }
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
        val text = buildAnnotatedString {
            chunk.forEach { a ->
                withStyle(SpanStyle(color = p.accent, fontWeight = FontWeight.Bold, fontSize = (size * 0.8f).sp)) { append("${a.number} ") }
                if (playingHere && current == a.number) withStyle(SpanStyle(background = p.accent.copy(alpha = 0.16f))) { append(textOf(a)) } else append(textOf(a))
                append("  ")
            }
        }
        Text(text, color = p.text, fontSize = size.sp, lineHeight = (size * 1.6f).sp, textAlign = if (layout == "just") TextAlign.Justify else TextAlign.Start, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
    }
}
