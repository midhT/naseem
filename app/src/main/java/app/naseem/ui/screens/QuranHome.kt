package app.naseem.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Hifz
import app.naseem.data.JuzStart
import app.naseem.data.Keys
import app.naseem.data.Mushaf
import app.naseem.data.MushafPrefs
import app.naseem.data.MushafRepo
import app.naseem.data.OfflineCard
import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The Quran tab, laid out like the original: a heading, a "Begin reading" card, the Verse by verse / Mushaf page switch,
 * pill tabs (Surah, Juz, Page, Bookmarks, Memory), and then the readers.
 */
@Composable
fun QuranScreen(vm: AppVm, s: UserSettings) {
    val ctx = LocalContext.current
    val repo = remember { QuranRepo(ctx.applicationContext) }
    val scope = rememberCoroutineScope()
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    var surahs by remember { mutableStateOf<List<Surah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Surah?>(null) }
    var openAt by remember { mutableIntStateOf(0) }
    var openPage by remember { mutableIntStateOf(0) }
    var readSurah by remember { mutableStateOf<Surah?>(null) }
    var readAt by remember { mutableIntStateOf(1) }
    var readTop by remember { mutableIntStateOf(1) }
    // the reading choices are read keyed on MushafPrefs.rev, so a change made in any screen (the settings sheet is shared) shows up here at once
    val rev = MushafPrefs.rev.intValue
    val printed = remember(rev) { MushafPrefs.printed(ctx) }
    val edition = remember(rev) { MushafPrefs.edition(ctx) }
    var tafsirKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var memory by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var typedPage by remember { mutableStateOf("") }

    LaunchedEffect(retry) {
        error = null
        try { surahs = repo.surahs() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            error = "The surah list needs an internet connection the first time. After that it works offline."
        }
    }
    val list = surahs

    /** Opens a place in whichever view the switch is on. Page view needs the page number of the ayah, fetched once and remembered. */
    fun openAyah(sr: Surah, ayah: Int) {
        notice = null
        if (s.quranMode == 1 && !printed) { readAt = ayah.coerceAtLeast(1); readSurah = sr }
        else if (s.quranMode == 1) {
            scope.launch {
                val pg = try { MushafRepo.pageOfVerse(ctx, edition, sr.number, ayah.coerceAtLeast(1)) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                if (pg != null) openPage = pg else {
                    notice = "Page view needs an internet connection the first time for this place. Opened verse by verse instead."
                    openAt = ayah; open = sr
                }
            }
        } else { openAt = ayah; open = sr }
    }

    if (showSettings) ReaderSettings(vm, s, repo, s.quranMode == 1, { _ -> }) { showSettings = false }
    // "Printed pages" chosen while reading the flowing text: carry on at the same place on the printed page
    var lastPrinted by remember { mutableStateOf(printed) }
    LaunchedEffect(printed) {
        if (printed == lastPrinted) return@LaunchedEffect
        lastPrinted = printed
        val cur = readSurah
        if (printed && cur != null) {
            val pg = try { MushafRepo.pageOfVerse(ctx, edition, cur.number, readTop.coerceAtLeast(1)) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (pg != null) { readSurah = null; openPage = pg }
            else { MushafPrefs.setPrinted(ctx, false); android.widget.Toast.makeText(ctx, "Printed pages need an internet connection the first time", android.widget.Toast.LENGTH_LONG).show() }
        }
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
    val rs = readSurah
    if (rs != null && list != null) {
        BackHandler { readSurah = null }
        ReadingFlow(
            vm, s, repo, rs, list, readAt, close = { readSurah = null }, onSettings = { showSettings = true }, onTop = { readTop = it },
            onVerseMode = { sn, an -> list.getOrNull(sn - 1)?.let { sr -> readSurah = null; openAt = an; open = sr } },
            onTafsir = { sn, an -> readAt = an; tafsirKey = sn to an },
            onSurah = { n -> list.getOrNull(n - 1)?.let { readAt = 1; readSurah = it } },
        )
        return
    }
    val o = open
    if (o != null) {
        BackHandler { open = null }
        VerseReader(vm, s, repo, o, openAt, close = { open = null }, onTafsir = { sn, an -> openAt = an; tafsirKey = sn to an }, onReading = { a ->
            scope.launch {
                val pg = if (!printed) null else try { MushafRepo.pageOfVerse(ctx, edition, o.number, a) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                if (!printed) { open = null; readAt = a.coerceAtLeast(1); readSurah = o }
                else if (pg != null) { open = null; openPage = pg } else notice = "Page view needs an internet connection the first time for this place."
            }
        })
        return
    }
    if (openPage > 0 && list != null) {
        BackHandler { openPage = 0 }
        MushafReaderScreen(
            vm, s, repo, list, openPage, close = { openPage = 0 },
            onVerseMode = { sn, an -> list.getOrNull(sn - 1)?.let { sr -> openPage = 0; openAt = an; open = sr } },
            onTafsir = { sn, an -> tafsirKey = sn to an },
            onTranslation = { sn, an -> list.getOrNull(sn - 1)?.let { sr -> openPage = 0; openAt = an; open = sr } },
            onPage = { openPage = it },
            onFlowing = { sn, an -> list.getOrNull(sn - 1)?.let { sr -> openPage = 0; readAt = an; readSurah = sr } },
            onSettings = { showSettings = true },
        )
        return
    }

    val p = LocalPalette.current
    val bottom = 24.dp + LocalBottomInset.current
    when {
        error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
        }
        list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(6) { Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(p.surface2).padding(vertical = 30.dp)) }
        }
        else -> {
            val sura = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
            val last = list.getOrNull(s.quranSurah - 1)
            val pageMode = s.quranMode == 1
            val shown = remember(list, query) {
                val q = query.trim().lowercase()
                if (q.isEmpty()) list else list.filter { it.english.lowercase().contains(q) || it.number.toString() == q || it.arabic.contains(q) || it.meaning.lowercase().contains(q) }
            }
            val jump = remember(query) {
                val m = Regex("^\\s*(\\d{1,3})\\s*[:.]\\s*(\\d{1,3})\\s*$").find(query)
                if (m == null) null else (m.groupValues[1].toInt() to m.groupValues[2].toInt())
            }
            val due = remember(tab, memory) { Hifz.stats(ctx) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(6), modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 6.dp, bottom = 6.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Eyebrow("The Holy Quran")
                        Text("Al-Quran", color = p.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text("Read, listen, memorise and return to where you left off.", color = p.muted, fontSize = 14.sp)
                    }
                }
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                    val savedPg = MushafPrefs.lastPage(ctx, edition).takeIf { it > 0 } ?: (if (edition.pages == 604) s.quranPage else 1)
                    val showPage = pageMode && printed
                    val started = s.quranSurah != 1 || s.quranAyah > 1 || s.quranPage > 1 || savedPg > 1
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(p.surface2), contentAlignment = Alignment.Center) { QIcon(QI.BOOK, p.muted, 26.dp) }
                        Column(Modifier.weight(1f)) {
                            Eyebrow(if (started) "Continue reading" else "Begin reading")
                            Text(if (showPage) "Page ${savedPg.coerceIn(1, edition.pages)}" else (last?.english ?: "Al-Fatihah"), color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(if (showPage) "${edition.label.substringBefore(" ·")} Mushaf" else "Ayah No. ${s.quranAyah.coerceAtLeast(1)}", color = p.muted, fontSize = 13.sp)
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(p.accent).clickable {
                                if (showPage) openPage = savedPg.coerceIn(1, edition.pages)
                                else if (last != null) { if (pageMode) { readAt = s.quranAyah.coerceAtLeast(1); readSurah = last } else { openAt = s.quranAyah; open = last } }
                            }.padding(horizontal = 20.dp, vertical = 11.dp),
                        ) { Text("Read", color = p.onAccent, fontWeight = FontWeight.Bold) }
                    }
                }
                if (due.due > 0) item(key = "due", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.accent.copy(alpha = 0.12f)).clickable { memory = true }.padding(horizontal = 16.dp, vertical = 11.dp)) {
                        Text("${due.due} ayah${if (due.due == 1) "" else "s"} to review today", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("Review ›", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                item(key = "mode", span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeSwitch(pageMode, Modifier.weight(1f)) { page -> vm.edit { it[Keys.QURAN_MODE] = if (page) 1 else 0 } }
                        Box(Modifier.size(48.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape).clickable { showSettings = true }, contentAlignment = Alignment.Center) { QIcon(QI.SLIDERS, p.text, 22.dp) }
                    }
                }
                item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) { PillTabs(listOf("Surah", "Juz", "Page", "Bookmarks", "Memory"), tab) { tab = it } }
                notice?.let { n -> item(key = "notice", span = { GridItemSpan(maxLineSpan) }) { Body(n, muted = true, size = 13) } }

                when (tab) {
                    0 -> {
                        item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface2).padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                QIcon(QI.SEARCH, p.muted, 20.dp)
                                BasicTextField(
                                    value = query, onValueChange = { query = it }, singleLine = true,
                                    textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent), modifier = Modifier.weight(1f),
                                    decorationBox = { inner -> if (query.isEmpty()) Text("Search surah by name or number", color = p.muted, fontSize = 16.sp); inner() },
                                )
                            }
                        }
                        item(key = "versesearch", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { searching = true }.drawBehind {
                                    drawRoundRect(p.line, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                QIcon(QI.SEARCH, p.accent, 16.dp)
                                Text("Search verses by word", color = p.muted, fontSize = 15.sp)
                            }
                        }
                        if (jump != null) {
                            val js = list.getOrNull(jump.first - 1)
                            if (js != null && jump.second in 1..js.ayahs) item(key = "jump", span = { GridItemSpan(maxLineSpan) }) {
                                FlatCard(Modifier.fillMaxWidth(), onClick = { openAyah(js, jump.second) }) { Column { Body("Go to", muted = true, size = 12); Body("${js.english} · ayah ${jump.second}") } }
                            }
                        }
                        items(shown, key = { "s${it.number}" }, span = { GridItemSpan(maxLineSpan) }) { sr ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(20.dp)).clickable { openAyah(sr, 0) }.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape).background(p.surface2).clickable {
                                        vm.player.play(sr.number, sr.english, 1, sr.ayahs, reciter)
                                    },
                                    contentAlignment = Alignment.Center,
                                ) { QIcon(QI.PLAY, p.text, 20.dp) }
                                Column(Modifier.weight(1f)) {
                                    Text("${sr.number}. ${sr.english}", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${sr.meaning} · ${sr.ayahs} Ayahs", color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("surah", fontFamily = sura, fontSize = 26.sp, color = p.muted)
                                    Text(" ${sr.number}", color = p.muted, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                    1 -> items((1..30).toList(), key = { "j$it" }, span = { GridItemSpan(2) }) { j ->
                        val (sn, an) = JuzStart[j - 1]
                        val sr = list.getOrNull(sn - 1)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(18.dp)).clickable { if (sr != null) openAyah(sr, an) }.padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("JUZ", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            Text("$j", color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(sr?.english.orEmpty(), color = p.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    2 -> {
                        item(key = "plabel", span = { GridItemSpan(maxLineSpan) }) { Eyebrow("Page view script") }
                        item(key = "pscript", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Mushaf.entries.forEach { m -> Chip(m.label, edition == m) { MushafPrefs.setEdition(ctx, m) } }
                            }
                        }
                        item(key = "pgo", span = { GridItemSpan(maxLineSpan) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BasicTextField(
                                    value = typedPage, onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) typedPage = v }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent),
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                                    decorationBox = { inner -> if (typedPage.isEmpty()) Text("Go to page (1–${edition.pages})", color = p.muted, fontSize = 16.sp); inner() },
                                )
                                PillButton("Open page") { typedPage.toIntOrNull()?.takeIf { it in 1..edition.pages }?.let { vm.edit { e -> e[Keys.QURAN_MODE] = 1 }; openPage = it } }
                            }
                        }
                        items((1..edition.pages).toList(), key = { "pg$it" }) { n ->
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(BorderStroke(1.dp, if (n == s.quranPage) p.accent else p.line), RoundedCornerShape(12.dp)).clickable { vm.edit { e -> e[Keys.QURAN_MODE] = 1 }; openPage = n }.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("$n", color = if (n == s.quranPage) p.accent else p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                        }
                        item(key = "pnote", span = { GridItemSpan(maxLineSpan) }) { Body("Page view shows the Quran exactly as printed. Pinch to zoom.", muted = true, size = 13) }
                    }
                    3 -> bookmarkItems(vm, s, repo, list, { sr, an -> openAyah(sr, an) }, { pg -> vm.edit { e -> e[Keys.QURAN_MODE] = 1 }; openPage = pg })
                    else -> item(key = "memory", span = { GridItemSpan(maxLineSpan) }) {
                        FlatCard(Modifier.fillMaxWidth(), onClick = { memory = true }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Eyebrow("Hifz memory")
                                Text("${due.total} ayahs in memory · ${due.due} due today", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Body("Add ayahs with the + on any verse, then review them on a 1, 3, 7, 14, 30 and 60 day schedule.", muted = true, size = 13)
                            }
                        }
                    }
                }
                item(key = "offline", span = { GridItemSpan(maxLineSpan) }) { OfflineCard(repo, Modifier.padding(top = 8.dp)) }
                item(key = "foot", span = { GridItemSpan(maxLineSpan) }) {
                    Body("Translation is an interpretation of meaning, not a replacement for the Arabic Qur’an. Audio is fetched on first play and is not included in the offline download.", muted = true, size = 12)
                }
            }
        }
    }
}
