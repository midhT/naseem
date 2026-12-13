package app.naseem.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import androidx.compose.foundation.layout.heightIn
import app.naseem.data.Ayah
import app.naseem.ui.NaseemSwitch
import app.naseem.data.Bookmarks
import app.naseem.data.JuzStart
import app.naseem.data.Hifz
import app.naseem.data.Keys
import app.naseem.data.Mushaf
import app.naseem.data.MushafRepo
import app.naseem.ui.TajweedLegend
import app.naseem.ui.tajweedAnnotated
import app.naseem.data.MushafPrefs
import app.naseem.data.OfflineCard
import app.naseem.data.PageAyah
import app.naseem.data.QWord
import app.naseem.data.QuranRepo
import app.naseem.data.QuranTranslations
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.TranslationsPicker
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.ReciteText
import app.naseem.ui.ReciterDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------------------------------
// Shared pieces: ayah actions, reader settings, Arabic with highlighted words
// ---------------------------------------------------------------------------------------------------------------------

private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(label, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 13.dp))
}

/** What you can do with one ayah: hear it from here, bookmark it, copy or share the text. */
@Composable
private fun AyahActions(title: String, arabic: String, translation: String, marked: Boolean, onPlay: () -> Unit, onTafsir: () -> Unit, onBookmark: () -> Unit, onDismiss: () -> Unit, vm: AppVm, surah: Int, ayah: Int, total: Int) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var memo by remember { mutableStateOf(false) }
    var card by remember { mutableStateOf(false) }
    if (memo) AddToMemorySheet(vm, surah, ayah, total) { memo = false; onDismiss() }
    if (card) ShareCardDialog(title.substringBefore(" $surah:"), surah, ayah, arabic, translation) { card = false; onDismiss() }
    if (memo || card) return
    val text = arabic + "\n\n" + translation + "\n— " + title
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(14.dp)) {
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            ActionRow("Play from here") { onPlay(); onDismiss() }
            ActionRow("Tafsir") { onTafsir(); onDismiss() }
            ActionRow(if (marked) "Remove bookmark" else "Bookmark") { onBookmark(); onDismiss() }
            ActionRow("Copy") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Quran", text))
                onDismiss()
            }
            ActionRow("Memorise") { memo = true }
            ActionRow("Share") { card = true }
        }
    }
}

@Composable
internal fun ReaderSettings(vm: AppVm, s: UserSettings, repo: QuranRepo, reading: Boolean, onMode: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var showTr by remember { mutableStateOf(false) }
    var showMulti by remember { mutableStateOf(false) }
    var trName by remember { mutableStateOf("") }
    LaunchedEffect(s.quranTranslationId) {
        trName = if (s.quranTranslationId == 20) "Saheeh International" else "Translation #${s.quranTranslationId}"
        try { repo.translations().firstOrNull { it.id == s.quranTranslationId }?.let { trName = it.name } } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    if (showTr) TranslationPicker(repo, s.quranTranslationId, { o -> vm.edit { it[Keys.QURAN_TRANSLATION_ID] = o.id } }) { showTr = false }
    if (showMulti) TranslationsPicker(repo) { showMulti = false }
    var font by remember { mutableFloatStateOf(s.quranFont.toFloat()) }
    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(max = 620.dp).clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Reading settings", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Eyebrow("Mode")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Translation", !reading) { if (reading) { vm.edit { it[Keys.QURAN_MODE] = 0 }; onMode(0); onDismiss() } }
                Chip("Reading (Mushaf)", reading) { if (!reading) { vm.edit { it[Keys.QURAN_MODE] = 1 }; onMode(1); onDismiss() } }
            }
            Eyebrow("Arabic size  ${font.toInt()}")
            Slider(
                value = font, onValueChange = { font = it }, valueRange = 20f..44f,
                onValueChangeFinished = { vm.edit { it[Keys.QURAN_FONT] = font.toInt() } },
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line),
            )
            Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = font.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Show translation", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Switch(checked = s.quranTr, onCheckedChange = { v -> vm.edit { it[Keys.QURAN_TR] = v } })
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Translation", color = p.text, fontWeight = FontWeight.Bold)
                Body(trName, muted = true, size = 12)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Change", false) { showTr = true }
                    Chip("More translations", false) { showMulti = true }
                }
            }
            run {
                val mctx = LocalContext.current
                var ed by remember { mutableStateOf(MushafPrefs.edition(mctx)) }
                Text("Mushaf script", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Madani", !ed.indopak) { ed = Mushaf.MADANI; MushafPrefs.setEdition(mctx, ed) }
                    Chip("Indo-Pak", ed.indopak) { if (!ed.indopak) { ed = Mushaf.INDOPAK; MushafPrefs.setEdition(mctx, ed) } }
                }
                Body("Used in verse-by-verse and Mushaf page views. Indo-Pak shows plain text (no tajweed colours or word-by-word).", muted = true, size = 12)
            }
            run {
                val sctx = LocalContext.current
                var tj by remember { mutableStateOf(MushafPrefs.tajweed(sctx)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tajweed colours", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Colour the recitation rules in verse-by-verse mode", muted = true, size = 12)
                    }
                    Switch(checked = tj, onCheckedChange = { v -> tj = v; MushafPrefs.setTajweed(sctx, v) })
                }
                var key by remember { mutableStateOf(false) }
                if (tj) {
                    Chip(if (key) "Hide colour key" else "Show colour key", key) { key = !key }
                    if (key) TajweedLegend(p.dark, p.text)
                }
            }
            if (!reading) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Word-by-word meaning", color = p.text, fontWeight = FontWeight.Bold)
                        Body("English under each Arabic word (Quran.com data). Needs internet the first time per surah.", muted = true, size = 12)
                    }
                    Switch(checked = s.quranWbw, onCheckedChange = { v -> vm.edit { it[Keys.QURAN_WBW] = v } })
                }
            }
            PillButton("Done") { onDismiss() }
        }
    }
}

/** One ayah's Arabic. Word-by-word cells (Arabic over English) when [glosses] are loaded, otherwise plain text; the word being recited is lit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AyahArabic(a: Ayah, playing: Boolean, glosses: List<QWord>?, recWords: List<Pair<Int, String>>?, curWord: Int, fontSp: Int, tajweed: String? = null, indo: String? = null) {
    val p = LocalPalette.current
    val ictx = LocalContext.current
    val indoFont = remember { try { FontFamily(android.graphics.Typeface.createFromAsset(ictx.assets, "fonts/indopak_nastaleeq.ttf")) } catch (e: Exception) { FontFamily.Serif } }
    if (glosses != null && glosses.isNotEmpty()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                glosses.forEach { w ->
                    val on = playing && w.pos == curWord
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(w.arabic, color = if (on) p.accent else p.text, fontSize = fontSp.sp, fontFamily = FontFamily.Serif, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.playingTint(on))
                        Text(w.gloss, color = if (on) p.accent else p.muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 96.dp))
                    }
                }
            }
        }
    } else if (indo != null) {
        Text(indo, color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 2.1f).sp, textAlign = TextAlign.Right, style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = indoFont, modifier = Modifier.fillMaxWidth().playingTint(playing))
    } else if (playing && recWords != null && recWords.isNotEmpty()) {
        ReciteText(a.arabic, recWords, curWord, p.text, p.accent, fontSp, Modifier.fillMaxWidth(), TextAlign.Right)
    } else if (tajweed != null) {
        Text(tajweedAnnotated(tajweed, if (playing) p.accent else p.text, p.dark), color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.Right, style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().playingTint(playing))
    } else {
        Text(a.arabic, color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.Right, style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().playingTint(playing))
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Translation mode: one surah, verse by verse
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun VerseReader(vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, startAyah: Int, close: () -> Unit, onTafsir: (Int, Int) -> Unit, onReading: (Int) -> Unit) {
    val p = LocalPalette.current
    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val player = vm.player   // app-wide: recitation keeps playing when this reader closes
    val state = rememberLazyListState()
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    var showReciters by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var follow by remember { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var recWords by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var glossMap by remember { mutableStateOf<Map<Int, List<QWord>>?>(null) }
    var glossError by remember { mutableStateOf(false) }
    var trMap by remember { mutableStateOf<Map<Int, String>?>(null) }
    val rctx = LocalContext.current
    var trTick by remember { mutableIntStateOf(0) }
    val extraIds = remember(s.quranTranslationId, trTick) { QuranTranslations.selected(rctx).filter { it != s.quranTranslationId } }
    var extras by remember { mutableStateOf<Map<Int, List<String>>>(emptyMap()) }
    val tjOn = remember(trTick) { MushafPrefs.tajweed(rctx) }
    var tjMap by remember { mutableStateOf<Map<Int, String>?>(null) }
    val indoOn = remember(trTick) { MushafPrefs.edition(rctx).indopak }
    var indoMap by remember { mutableStateOf<Map<Int, String>?>(null) }
    LaunchedEffect(surah.number, indoOn) {
        indoMap = if (!indoOn) null else try { MushafRepo.indopak(rctx, surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    LaunchedEffect(surah.number, tjOn) {
        tjMap = if (!tjOn) null else try { MushafRepo.tajweed(rctx, surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    LaunchedEffect(surah.number, extraIds) {
        extras = if (extraIds.isEmpty()) emptyMap() else try { QuranTranslations.verses(repo, surah.number, extraIds) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyMap() }
    }

    LaunchedEffect(surah.number, s.quranTranslationId) {
        trMap = null
        if (s.quranTranslationId != 20) {
            try { trMap = repo.translationMap(surah.number, s.quranTranslationId) } catch (e: CancellationException) { throw e } catch (e: Exception) { trMap = null }
        }
    }
    LaunchedEffect(player.surah, player.current) {
        recWords = null
        if (player.current > 0 && player.surah == surah.number) recWords = Reciters.words(player.surah, player.current)
    }
    LaunchedEffect(surah.number, s.quranWbw) {
        glossError = false
        if (s.quranWbw) {
            try { glossMap = repo.wordsOf(surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { glossMap = null; glossError = true }
        }
    }
    LaunchedEffect(surah.number, retry) {
        error = null
        try {
            val list = repo.ayahs(surah.number)
            ayahs = list
            if (startAyah in 2..list.size) state.scrollToItem(startAyah)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = "This surah needs an internet connection the first time you open it." }
    }
    // remember where the reader stopped
    LaunchedEffect(surah.number) {
        snapshotFlow { state.firstVisibleItemIndex }.collectLatest { idx ->
            delay(1500)
            vm.edit { it[Keys.QURAN_SURAH] = surah.number; it[Keys.QURAN_AYAH] = idx.coerceAtLeast(1) }
        }
    }
    // follow the recitation (not while the finger is on the list)
    // a swipe by the reader pauses following; "Locate" brings it back
    LaunchedEffect(state.isScrollInProgress) { if (state.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.current, player.surah, follow) {
        val a = player.current
        if (follow && a > 0 && player.surah == surah.number) {
            auto = true
            try { state.animateScrollToItem(a.coerceAtMost(ayahs?.size ?: 1)) } finally { auto = false }
        }
    }
    if (showReciters) ReciterDialog(reciters, reciter.id, { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; if (player.active) player.changeReciter(r) }) { showReciters = false }
    if (showSettings) ReaderSettings(vm, s, repo, false, { _ -> onReading((state.firstVisibleItemIndex).coerceIn(1, ayahs?.size ?: 1)) }) { showSettings = false; trTick++ }
    var shareFor by remember { mutableStateOf<Ayah?>(null) }
    var memFor by remember { mutableStateOf<Ayah?>(null) }
    shareFor?.let { a -> ShareCardDialog(surah.english, surah.number, a.number, a.arabic, trMap?.get(a.number) ?: a.translation) { shareFor = null } }
    memFor?.let { a -> AddToMemorySheet(vm, surah.number, a.number, surah.ayahs) { memFor = null } }

    Column(Modifier.fillMaxSize()) {
        QuranBar(surah.english, "${surah.meaning} · ${surah.ayahs} Ayahs · ${surah.revelation}", close) {
            QIconButton(if (player.playing && player.surah == surah.number) QI.PAUSE else QI.PLAY, "Play", tint = p.accent) {
                val l = ayahs
                if (l != null) {
                    if (player.current == 0 || player.surah != surah.number) { follow = true; player.play(surah.number, surah.english, 1, l.size, reciter) } else player.toggle()
                }
            }
            QIconButton(QI.SLIDERS, "Reading settings") { showSettings = true }
        }
        ModeSwitch(false, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { _ ->
            vm.edit { it[Keys.QURAN_MODE] = 1 }
            onReading((state.firstVisibleItemIndex).coerceIn(1, ayahs?.size ?: 1))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(reciter.name, false) { showReciters = true }
            if (player.active && player.surah == surah.number) if (!follow) Chip("Locate", false) { follow = true }
            if (player.loading) Body("Loading audio…", muted = true, size = 12)
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        if (glossError) Body("Word-by-word data needs an internet connection the first time for this surah.", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13)
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(5) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.12f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(p.surface2))
                    Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(p.surface2))
                    Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(p.surface2))
                } }
            }
            else -> LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + LocalBottomInset.current)) {
                item(key = "bismillah") {
                    if (surah.number != 1 && surah.number != 9) {
                        Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.accent, fontSize = (s.quranFont - 2).sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), fontFamily = FontFamily.Serif)
                    } else Box(Modifier.size(1.dp))
                }
                itemsIndexed(list, key = { _, a -> a.number }) { _, a ->
                    val playing = player.current == a.number && player.surah == surah.number
                    val key = "a:${surah.number}:${a.number}"
                    val marked = Bookmarks.has(s.bookmarks, key)
                    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${surah.number}:${a.number}", color = if (playing) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                            QIconButton(if (playing && player.playing) QI.PAUSE else QI.PLAY, "Play ayah ${a.number}", tint = if (playing) p.accent else p.muted, size = 36.dp) {
                                if (playing) player.toggle() else { follow = true; player.play(surah.number, surah.english, a.number, list.size, reciter) }
                            }
                            QIconButton(if (marked) QI.BOOKMARK_ON else QI.BOOKMARK, "Bookmark", tint = if (marked) p.accent else p.muted, size = 36.dp) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }
                            QIconButton(QI.PLUS, "Add to memory", tint = if (Hifz.has(rctx, surah.number, a.number)) p.accent else p.muted, size = 36.dp) { memFor = a }
                            QIconButton(QI.NOTE, "Tafsir", tint = p.muted, size = 36.dp) { onTafsir(surah.number, a.number) }
                            QIconButton(QI.SHARE, "Share", tint = p.muted, size = 36.dp) { shareFor = a }
                        }
                        AyahArabic(a, playing, if (s.quranWbw) glossMap?.get(a.number) else null, recWords, player.word, s.quranFont, tjMap?.get(a.number), indoMap?.get(a.number))
                        if (s.quranTr) TrCard("R${s.quranTranslationId}", trMap?.get(a.number) ?: a.translation, 15)
                        if (s.quranTr) extras.forEach { (id, l) -> l.getOrNull(a.number - 1)?.let { t -> TrCard("R$id", t, (15 * QuranTranslations.size(rctx)).toInt()) } }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                }
            }
        }
    }
}

/** A translation under its verse: a tinted card with the translation's id in the corner, as in the original. */
@Composable
private fun TrCard(tag: String, text: String, size: Int) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.accent.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tag, color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text, color = p.text, fontSize = size.sp, lineHeight = (size * 1.5f).sp)
    }
}

/** The verse or word being recited gets a soft tinted background, so it stands out even when the accent colour is the same as the text colour. */
@Composable
private fun Modifier.playingTint(on: Boolean): Modifier {
    if (!on) return this
    val p = LocalPalette.current
    return this.clip(RoundedCornerShape(8.dp)).background(p.accent.copy(alpha = if (p.dark) 0.2f else 0.14f))
}
