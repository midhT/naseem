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
// Index
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun QuranScreen(vm: AppVm, s: UserSettings) {
    val ctx = LocalContext.current
    val repo = remember { QuranRepo(ctx.applicationContext) }
    val scope = rememberCoroutineScope()
    var surahs by remember { mutableStateOf<List<Surah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Surah?>(null) }
    var openAt by remember { mutableIntStateOf(0) }
    var openPage by remember { mutableIntStateOf(0) }
    var edition by remember { mutableStateOf(MushafPrefs.edition(ctx)) }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var tafsirKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var memory by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        error = null
        try { surahs = repo.surahs() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            error = "The surah list needs an internet connection the first time. After that it works offline."
        }
    }
    val list = surahs

    /** Opens an ayah in whichever mode the reader is set to. Reading mode needs the page number, which is fetched once and remembered. */
    fun openAyah(sr: Surah, ayah: Int) {
        notice = null
        if (s.quranMode == 1) {
            scope.launch {
                val pg = try { repo.pageOf(sr.number, ayah.coerceAtLeast(1)) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                if (pg != null) openPage = pg else {
                    notice = "Reading mode needs an internet connection the first time for this place. Opened in translation mode instead."
                    openAt = ayah; open = sr
                }
            }
        } else { openAt = ayah; open = sr }
    }

    if (memory) {
        BackHandler { memory = false }
        MemoryScreen(vm, s, repo) { memory = false }
        return
    }
    if (searching && list != null) {
        BackHandler { searching = false }
        QuranSearchScreen(vm, s, repo, open = { sn, an -> searching = false; list.getOrNull(sn - 1)?.let { openAyah(it, an) } }, back = { searching = false })
        return
    }
    val tk = tafsirKey
    if (tk != null && list != null) {
        BackHandler { tafsirKey = null }
        TafsirScreen(vm, s, repo, list, tk.first, tk.second) { tafsirKey = null }
        return
    }
    val o = open
    if (o != null) {
        BackHandler { open = null }
        Reader(vm, s, repo, o, openAt, close = { open = null }, onTafsir = { sn, an -> openAt = an; tafsirKey = sn to an }, onReading = { a ->
            scope.launch {
                val pg = try { repo.pageOf(o.number, a) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                if (pg != null) { open = null; openPage = pg }
            }
        })
        return
    }
    val ed = edition
    if (openPage > 0 && list != null && ed != null) {
        BackHandler { openPage = 0 }
        MushafReaderScreen(
            vm, s, list, ed, openPage, close = { openPage = 0 },
            onEdition = { m ->
                MushafPrefs.setEdition(ctx, m); edition = m
            },
            onVerse = { sn, an -> tafsirKey = sn to an },
            onTranslation = { sn, an -> list.getOrNull(sn - 1)?.let { sr -> openPage = 0; openAt = an; open = sr } },
        )
        return
    }
    if (openPage > 0 && list != null) {
        BackHandler { openPage = 0 }
        PageReader(vm, s, repo, list, openPage, close = { openPage = 0 }, onTafsir = { sn, an, pg -> openPage = pg; tafsirKey = sn to an }, onTranslation = { sn, an ->
            val sr = list.getOrNull(sn - 1)
            if (sr != null) { openPage = 0; openAt = an; open = sr }
        })
        return
    }
    val p = LocalPalette.current
    val bottom = 24.dp + LocalBottomInset.current
    var typedPage by remember { mutableStateOf("") }
    when {
        error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
        }
        list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
        else -> {
            val jump = remember(query) {
                val m = Regex("^\\s*(\\d{1,3})\\s*[:.]\\s*(\\d{1,3})\\s*$").find(query)
                if (m == null) null else (m.groupValues[1].toInt() to m.groupValues[2].toInt())
            }
            val shown = remember(list, query) {
                val q = query.trim().lowercase()
                if (q.isEmpty()) list else list.filter { it.english.lowercase().contains(q) || it.number.toString() == q || it.arabic.contains(q) || it.meaning.lowercase().contains(q) }
            }
            val last = list.getOrNull(s.quranSurah - 1)
            val quick = listOf(Triple("Ayatul Kursi", 2, 255), Triple("Surah Yaseen", 36, 1), Triple("Surah Al-Mulk", 67, 1), Triple("Surah Al-Kahf", 18, 1))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottom),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (query.isEmpty()) {
                    item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("THE NOBLE QURAN", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = 34.sp, lineHeight = 56.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            Text("Read, listen and reflect, one ayah at a time.", color = p.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
                notice?.let { n -> item(key = "notice", span = { GridItemSpan(maxLineSpan) }) { Body(n, muted = true, size = 13) } }
                if (query.isEmpty()) {
                    item(key = "continue", span = { GridItemSpan(maxLineSpan) }) {
                        FlatCard(Modifier.fillMaxWidth(), onClick = {
                            if (s.quranMode == 1) openPage = s.quranPage.coerceIn(1, 604)
                            else if (last != null) openAyah(last, s.quranAyah)
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Eyebrow("Last read")
                                    Text(
                                        if (s.quranMode == 1) "Page ${s.quranPage.coerceIn(1, 604)}" else "${last?.english ?: "Al-Fatihah"} · ayah ${s.quranAyah}",
                                        color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp),
                                    )
                                    Body(if (s.quranMode == 1) "Reading mode · Madani Mushaf" else "Translation mode", muted = true, size = 12)
                                }
                                Text(last?.arabic.orEmpty(), color = p.text, fontSize = 26.sp, fontFamily = FontFamily.Serif)
                            }
                        }
                    }
                    item(key = "offline", span = { GridItemSpan(maxLineSpan) }) { OfflineCard(repo) }
                    item(key = "quicklabel", span = { GridItemSpan(maxLineSpan) }) { Eyebrow("Quick links") }
                    gridItems(quick, key = { it.first }) { (label, sn, an) ->
                        val target = list.getOrNull(sn - 1)
                        FlatCard(Modifier.fillMaxWidth(), onClick = { if (target != null) openAyah(target, an) }, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(label, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (an > 1) "$sn:$an" else (target?.arabic ?: ""), color = p.muted, fontSize = 13.sp, fontFamily = FontFamily.Serif, maxLines = 1)
                            }
                        }
                    }
                }
                item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 8.dp)) { UnderlineTabs(listOf("Surah", "Juz", "Page", "Bookmarks", "Memory"), tab) { tab = it } }
                }
                when (tab) {
                    0 -> {
                        item(key = "versesearch", span = { GridItemSpan(maxLineSpan) }) {
                            FlatCard(Modifier.fillMaxWidth(), onClick = { searching = true }, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                                Text("Search verses in the whole Quran", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                            BasicTextField(
                                value = query, onValueChange = { query = it }, singleLine = true,
                                textStyle = TextStyle(color = p.text, fontSize = 16.sp),
                                cursorBrush = SolidColor(p.accent),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                                decorationBox = { inner -> if (query.isEmpty()) Text("Search surah, or jump to 2:255", color = p.muted, fontSize = 16.sp); inner() },
                            )
                        }
                        if (jump != null) {
                            val js = list.getOrNull(jump.first - 1)
                            if (js != null && jump.second in 1..js.ayahs) item(key = "jump", span = { GridItemSpan(maxLineSpan) }) {
                                FlatCard(Modifier.fillMaxWidth(), onClick = { openAyah(js, jump.second) }) {
                                    Column { Body("Go to", muted = true, size = 12); Body("${js.english} · ayah ${jump.second}") }
                                }
                            }
                        }
                        gridItems(shown, key = { "s${it.number}" }) { sr -> SurahTile(sr) { openAyah(sr, 0) } }
                    }
                    1 -> gridItemsIndexed(JuzStart, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, (sn, an) ->
                        val sr = list.getOrNull(sn - 1)
                        FlatCard(Modifier.fillMaxWidth(), onClick = { if (sr != null) openAyah(sr, an) }, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                NumberBadge(i + 1)
                                Column(Modifier.weight(1f)) {
                                    Text("Juz ${i + 1}", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Body("Starts at ${sr?.english ?: "Surah $sn"} $sn:$an", muted = true, size = 12)
                                }
                                Text(sr?.arabic.orEmpty(), color = p.text, fontSize = 20.sp, fontFamily = FontFamily.Serif)
                            }
                        }
                    }
                    2 -> {
                        item(key = "pagehelp", span = { GridItemSpan(maxLineSpan) }) { Body("Swipe between pages. Pick a layout below.", muted = true, size = 14) }
                        item(key = "pageed", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Flowing", edition == null) { MushafPrefs.setEdition(ctx, null); edition = null }
                                Mushaf.entries.forEach { m -> Chip(m.label, edition == m) { MushafPrefs.setEdition(ctx, m); edition = m } }
                            }
                        }
                        item(key = "pagecont", span = { GridItemSpan(maxLineSpan) }) {
                            FlatCard(Modifier.fillMaxWidth(), onClick = { openPage = s.quranPage.coerceIn(1, 604) }) {
                                Column { Body("Continue", muted = true, size = 12); Body("Page ${s.quranPage.coerceIn(1, 604)}") }
                            }
                        }
                        item(key = "pagego", span = { GridItemSpan(maxLineSpan) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BasicTextField(
                                    value = typedPage, onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) typedPage = v }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent),
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                                    decorationBox = { inner -> if (typedPage.isEmpty()) Text("Go to page (1–604)", color = p.muted, fontSize = 16.sp); inner() },
                                )
                                PillButton("Open") { typedPage.toIntOrNull()?.takeIf { it in 1..604 }?.let { openPage = it } }
                            }
                        }
                    }
                    3 -> bookmarkItems(vm, s, repo, list, { sr, an -> openAyah(sr, an) }, { pg -> openPage = pg })
                    else -> {
                        item(key = "memory", span = { GridItemSpan(maxLineSpan) }) {
                            val st = Hifz.stats(ctx)
                            FlatCard(Modifier.fillMaxWidth(), onClick = { memory = true }) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Eyebrow("Hifz memory")
                                    Text("${st.total} ayahs in memory · ${st.due} due today", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Body("Add ayahs from any verse's menu (Memorise), then review them on a 1, 3, 7, 14, 30 and 60 day schedule.", muted = true, size = 13)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** quran.com-style tabs: plain labels with an accent underline under the selected one. */
@Composable
private fun UnderlineTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, n ->
                val on = i == selected
                Column(Modifier.weight(1f).clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(n, color = if (on) p.text else p.muted, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(vertical = 12.dp))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) p.accent else p.line.copy(alpha = 0f)))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    }
}

/** One surah as a numbered tile: badge and Arabic name on top, then the English name, its meaning, and ayah count with revelation place. */
@Composable
private fun SurahTile(sr: Surah, onClick: () -> Unit) {
    val p = LocalPalette.current
    FlatCard(Modifier.fillMaxWidth(), onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(sr.number)
                Spacer(Modifier.weight(1f))
                Text(sr.arabic, color = p.text, fontSize = 21.sp, fontFamily = FontFamily.Serif, maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            Text(sr.english, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sr.meaning, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${sr.ayahs} ayahs · ${sr.revelation}", color = p.muted, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun NumberBadge(n: Int) {
    val p = LocalPalette.current
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(p.surface2), contentAlignment = Alignment.Center) {
        Text("$n", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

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
private fun ReaderSettings(vm: AppVm, s: UserSettings, repo: QuranRepo, reading: Boolean, onMode: (Int) -> Unit, onDismiss: () -> Unit) {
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
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(18.dp),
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Translation", color = p.text, fontWeight = FontWeight.Bold)
                    Body(trName, muted = true, size = 12)
                }
                Chip("Change", false) { showTr = true }
                Chip("More translations", false) { showMulti = true }
            }
            run {
                val sctx = LocalContext.current
                var tj by remember { mutableStateOf(MushafPrefs.tajweed(sctx)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tajweed colours", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Colour the recitation rules in verse-by-verse mode", muted = true, size = 12)
                    }
                    NaseemSwitch(s.glassUi, tj) { v -> tj = v; MushafPrefs.setTajweed(sctx, v) }
                }
                if (tj) TajweedLegend(p.dark, p.text)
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
private fun AyahArabic(a: Ayah, playing: Boolean, glosses: List<QWord>?, recWords: List<Pair<Int, String>>?, curWord: Int, fontSp: Int, tajweed: String? = null) {
    val p = LocalPalette.current
    if (glosses != null && glosses.isNotEmpty()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                glosses.forEach { w ->
                    val on = playing && w.pos == curWord
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(w.arabic, color = if (on) p.accent else p.text, fontSize = fontSp.sp, fontFamily = FontFamily.Serif, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                        Text(w.gloss, color = if (on) p.accent else p.muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 96.dp))
                    }
                }
            }
        }
    } else if (playing && recWords != null && recWords.isNotEmpty()) {
        ReciteText(a.arabic, recWords, curWord, p.text, p.accent, fontSp, Modifier.fillMaxWidth())
    } else if (tajweed != null) {
        Text(tajweedAnnotated(tajweed, if (playing) p.accent else p.text, p.dark), color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
    } else {
        Text(a.arabic, color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Translation mode: one surah, verse by verse
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Reader(vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, startAyah: Int, close: () -> Unit, onTafsir: (Int, Int) -> Unit, onReading: (Int) -> Unit) {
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
    var actionAyah by remember { mutableStateOf<Ayah?>(null) }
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
    LaunchedEffect(player.current, player.surah) {
        val a = player.current
        if (a > 0 && player.surah == surah.number && !state.isScrollInProgress) state.animateScrollToItem(a.coerceAtMost(ayahs?.size ?: 1))
    }
    if (showReciters) ReciterDialog(reciters, reciter.id, { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; if (player.active) player.changeReciter(r) }) { showReciters = false }
    if (showSettings) ReaderSettings(vm, s, repo, false, { _ -> onReading((state.firstVisibleItemIndex).coerceIn(1, ayahs?.size ?: 1)) }) { showSettings = false; trTick++ }
    val sel = actionAyah
    if (sel != null) {
        val key = "a:${surah.number}:${sel.number}"
        AyahActions(
            "${surah.english} ${surah.number}:${sel.number}", sel.arabic, trMap?.get(sel.number) ?: sel.translation, Bookmarks.has(s.bookmarks, key),
            onPlay = { ayahs?.let { l -> player.play(surah.number, surah.english, sel.number, l.size, reciter) } },
            onTafsir = { onTafsir(surah.number, sel.number) },
            onBookmark = { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } },
            onDismiss = { actionAyah = null },
            vm = vm, surah = surah.number, ayah = sel.number, total = surah.ayahs,
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, close)
            Column(Modifier.weight(1f)) {
                Text(surah.english, color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Body("${surah.meaning} · ${surah.ayahs} ayahs", muted = true, size = 12)
            }
            Text(surah.arabic, color = p.text, fontSize = 24.sp, fontFamily = FontFamily.Serif)
            Chip("Aa", false) { showSettings = true }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            UnderlineTabs(listOf("Translation", "Reading"), 0) { i ->
                if (i == 1) { vm.edit { it[Keys.QURAN_MODE] = 1 }; onReading(state.firstVisibleItemIndex.coerceIn(1, ayahs?.size ?: 1)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(50)).background(p.accent).clickable {
                    val l = ayahs
                    if (l != null) {
                        if (player.current == 0 || player.surah != surah.number) player.play(surah.number, surah.english, 1, l.size, reciter) else player.toggle()
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (player.playing && player.surah == surah.number) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play", tint = p.onAccent)
            }
            Chip(reciter.name, false) { showReciters = true }
            if (player.loading) Body("Loading audio…", muted = true, size = 12)
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        if (glossError) Body("Word-by-word data needs an internet connection the first time for this surah.", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13)
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
            else -> LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(key = "bismillah") {
                    if (surah.number != 1 && surah.number != 9) {
                        Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = (s.quranFont - 2).sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), fontFamily = FontFamily.Serif)
                    } else Box(Modifier.size(1.dp))
                }
                itemsIndexed(list, key = { _, a -> a.number }) { _, a ->
                    val playing = player.current == a.number && player.surah == surah.number
                    val key = "a:${surah.number}:${a.number}"
                    val marked = Bookmarks.has(s.bookmarks, key)
                    FlatCard(Modifier.fillMaxWidth(), onClick = { actionAyah = a }) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("${surah.number}:${a.number}", color = if (playing) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (marked) Text("★", color = p.accent, fontSize = 18.sp, modifier = Modifier.padding(end = 10.dp))
                                Icon(
                                    if (playing && player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play ayah ${a.number}", tint = p.muted,
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(50)).clickable {
                                        if (playing) player.toggle() else player.play(surah.number, surah.english, a.number, list.size, reciter)
                                    }.padding(3.dp),
                                )
                            }
                            AyahArabic(a, playing, if (s.quranWbw) glossMap?.get(a.number) else null, recWords, player.word, s.quranFont, tjMap?.get(a.number))
                            if (s.quranTr) Body(trMap?.get(a.number) ?: a.translation, muted = true, size = 15)
                            if (s.quranTr) extras.forEach { (_, l) -> l.getOrNull(a.number - 1)?.let { t -> Body(t, muted = true, size = (15 * QuranTranslations.size(rctx)).toInt()) } }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Reading mode: Mushaf pages, swipe between them
// ---------------------------------------------------------------------------------------------------------------------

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

@Composable
private fun PageReader(vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, startPage: Int, close: () -> Unit, onTafsir: (Int, Int, Int) -> Unit, onTranslation: (Int, Int) -> Unit) {
    val p = LocalPalette.current
    val player = vm.player
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    val pager = rememberPagerState(initialPage = (startPage - 1).coerceIn(0, 603), pageCount = { 604 })
    val page = pager.currentPage + 1
    val heads = remember { mutableStateMapOf<Int, List<PageAyah>>() }
    var showSettings by remember { mutableStateOf(false) }
    var actionAyah by remember { mutableStateOf<PageAyah?>(null) }
    var recWords by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var follow by remember { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    val trMaps = remember { mutableStateMapOf<Int, Map<Int, String>>() }
    val key = "p:$page"
    val saved = Bookmarks.has(s.bookmarks, key)

    LaunchedEffect(player.surah, player.current) {
        recWords = null
        if (player.current > 0) recWords = Reciters.words(player.surah, player.current)
    }
    LaunchedEffect(Unit) {
        snapshotFlow { pager.settledPage }.collectLatest { idx ->
            delay(800)
            vm.edit { it[Keys.QURAN_PAGE] = idx + 1 }
        }
    }
    // a swipe by the reader switches off auto-follow; the chip below brings it back
    LaunchedEffect(pager.isScrollInProgress) { if (pager.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.surah, player.current, follow) {
        if (follow && player.current > 0) {
            val pg = try { repo.pageOf(player.surah, player.current) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (pg != null && pg - 1 != pager.currentPage) {
                auto = true
                try { pager.animateScrollToPage(pg - 1) } finally { auto = false }
            }
        }
    }
    if (showSettings) {
        ReaderSettings(vm, s, repo, true, { _ ->
            val first = heads[page]?.firstOrNull()
            if (first != null) onTranslation(first.surah, first.number) else close()
        }) { showSettings = false }
    }
    val sel = actionAyah
    if (sel != null) {
        val akey = "a:${sel.surah}:${sel.number}"
        AyahActions(
            "${sel.surahEnglish} ${sel.surah}:${sel.number}", sel.arabic,
            (if (s.quranTranslationId != 20) trMaps[s.quranTranslationId * 1000 + sel.surah]?.get(sel.number) else null) ?: sel.translation,
            Bookmarks.has(s.bookmarks, akey),
            onPlay = {
                val total = surahs.getOrNull(sel.surah - 1)?.ayahs
                if (total != null) { follow = true; player.play(sel.surah, sel.surahEnglish, sel.number, total, reciter) }
            },
            onTafsir = { onTafsir(sel.surah, sel.number, page) },
            onBookmark = { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, akey) } },
            onDismiss = { actionAyah = null },
            vm = vm, surah = sel.surah, ayah = sel.number, total = surahs.getOrNull(sel.surah - 1)?.ayahs ?: 0,
        )
    }

    Column(Modifier.fillMaxSize()) {
        val head = heads[page]?.firstOrNull()
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("Back", false, close)
            Column(Modifier.weight(1f)) {
                Text(head?.surahEnglish ?: "Page $page", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Body("Page $page of 604" + (if (head != null && head.juz > 0) " · Juz ${head.juz}" else ""), muted = true, size = 12)
            }
            Chip(if (saved) "★" else "☆", saved) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } }
            Chip("Aa", false) { showSettings = true }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            UnderlineTabs(listOf("Translation", "Reading"), 1) { i ->
                if (i == 0) {
                    vm.edit { it[Keys.QURAN_MODE] = 0 }
                    val first = heads[page]?.firstOrNull()
                    if (first != null) onTranslation(first.surah, first.number) else close()
                }
            }
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), muted = true, size = 13) }
        if (!follow && player.active) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) { Chip("Follow recitation", false) { follow = true } }
        }
        HorizontalPager(state = pager, reverseLayout = true, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize(), key = { it }) { idx ->
            PageView(idx + 1, vm, s, repo, recWords, trMaps, onData = { n, l -> heads[n] = l }, onTap = { a -> actionAyah = a })
        }
    }
}

@Composable
private fun PageView(n: Int, vm: AppVm, s: UserSettings, repo: QuranRepo, recWords: List<Pair<Int, String>>?, trMaps: SnapshotStateMap<Int, Map<Int, String>>, onData: (Int, List<PageAyah>) -> Unit, onTap: (PageAyah) -> Unit) {
    val p = LocalPalette.current
    val player = vm.player
    var ayahs by remember(n) { mutableStateOf<List<PageAyah>?>(null) }
    var failed by remember(n) { mutableStateOf(false) }
    var retry by remember(n) { mutableIntStateOf(0) }
    LaunchedEffect(n, retry) {
        failed = false
        try {
            val l = repo.page(n)
            ayahs = l
            onData(n, l)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true }
    }
    val list = ayahs
    val font = s.quranFont
    LaunchedEffect(list, s.quranTranslationId) {
        val tid = s.quranTranslationId
        if (list != null && tid != 20) {
            list.map { it.surah }.distinct().forEach { sn ->
                if (trMaps[tid * 1000 + sn] == null) {
                    try { trMaps[tid * 1000 + sn] = repo.translationMap(sn, tid) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
                }
            }
        }
    }
    when {
        failed -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("This page needs an internet connection the first time you open it.", muted = true); PillButton("Try again") { retry++ }
        }
        list == null -> Body("Loading…", Modifier.padding(20.dp), muted = true)
        else -> {
            val parts = remember(list) { blocks(list) }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                parts.forEach { b ->
                    when (b) {
                        is PageBlock.Header -> FlatCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(b.a.surahArabic, color = p.text, fontSize = 26.sp, fontFamily = FontFamily.Serif)
                                Body(b.a.surahEnglish, muted = true, size = 13)
                                if (b.a.surah != 1 && b.a.surah != 9) Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = (font - 4).sp, fontFamily = FontFamily.Serif)
                            }
                        }
                        is PageBlock.Para -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val rw = recWords
                            val text = buildAnnotatedString {
                                b.ayahs.forEach { a ->
                                    val on = player.current == a.number && player.surah == a.surah
                                    withLink(
                                        LinkAnnotation.Clickable(
                                            tag = "${a.surah}:${a.number}",
                                            styles = TextLinkStyles(style = SpanStyle(color = if (on) p.accent else p.text)),
                                            linkInteractionListener = { onTap(a) },
                                        ),
                                    ) {
                                        if (on && rw != null && rw.isNotEmpty()) {
                                            rw.forEachIndexed { i, pw ->
                                                if (i > 0) append(" ")
                                                if (pw.first == player.word) withStyle(SpanStyle(color = p.accent, fontWeight = FontWeight.Bold, background = p.accent.copy(alpha = 0.18f))) { append(pw.second) }
                                                else append(pw.second)
                                            }
                                        } else append(a.arabic)
                                        append(" ﴿" + arabicDigits(a.number) + "﴾  ")
                                    }
                                }
                            }
                            Text(
                                text, color = p.text, fontFamily = FontFamily.Serif,
                                style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Justify, fontSize = font.sp, lineHeight = (font * 1.95f).sp, color = p.text),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (s.quranTr) b.ayahs.forEach { a -> Body("${a.number}. " + ((if (s.quranTranslationId != 20) trMaps[s.quranTranslationId * 1000 + a.surah]?.get(a.number) else null) ?: a.translation), muted = true, size = 14) }
                        }
                    }
                }
            }
        }
    }
}
