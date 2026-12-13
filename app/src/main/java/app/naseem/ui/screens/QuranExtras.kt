package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import app.naseem.data.Ayah
import app.naseem.data.Bookmarks
import app.naseem.data.Keys
import app.naseem.data.QuranRepo
import app.naseem.data.Surah
import app.naseem.data.TrOption
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import kotlinx.coroutines.CancellationException

/** Searchable list of options (translations or tafsirs), grouped by language with English first. */
@Composable
private fun OptionDialog(title: String, options: List<TrOption>?, failed: Boolean, selectedId: Int, onPick: (TrOption) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    val groups = remember(options, q) {
        val all = options ?: emptyList()
        val f = if (q.isBlank()) all else all.filter { it.name.contains(q.trim(), ignoreCase = true) || it.lang.contains(q.trim(), ignoreCase = true) }
        f.groupBy { it.lang.replaceFirstChar { c -> c.uppercase() } }.toSortedMap(compareBy<String> { if (it.equals("English", ignoreCase = true)) 0 else 1 }.thenBy { it })
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true, textStyle = TextStyle(color = p.text, fontSize = 15.sp), cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                decorationBox = { inner -> if (q.isEmpty()) Text("Search name or language", color = p.muted, fontSize = 15.sp); inner() },
            )
            if (options == null && !failed) Body("Loading…", muted = true)
            if (failed) Body("The full list needs an internet connection the first time. Showing the built-in default.", muted = true, size = 13)
            LazyColumn(Modifier.height(380.dp)) {
                groups.forEach { (lang, list) ->
                    item(key = "h_$lang") { Eyebrow(lang) }
                    items(list, key = { "${lang}_${it.id}" }) { o ->
                        val on = o.id == selectedId
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(o); onDismiss() }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(o.name, color = if (on) p.accent else p.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (on) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Picks the English-or-other translation shown under the Arabic. 20 is Saheeh International, the built-in default. */
@Composable
fun TranslationPicker(repo: QuranRepo, selectedId: Int, onPick: (TrOption) -> Unit, onDismiss: () -> Unit) {
    var options by remember { mutableStateOf<List<TrOption>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try { options = repo.translations() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            failed = true
            options = listOf(TrOption(20, "Saheeh International", "english"))
        }
    }
    OptionDialog("Translation", options, failed, selectedId, onPick, onDismiss)
}

@Composable
private fun TafsirPicker(repo: QuranRepo, selectedId: Int, onPick: (TrOption) -> Unit, onDismiss: () -> Unit) {
    var options by remember { mutableStateOf<List<TrOption>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try { options = repo.tafsirs() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            failed = true
            options = listOf(TrOption(169, "Tafsir Ibn Kathir (Abridged)", "english"))
        }
    }
    OptionDialog("Tafsir", options, failed, selectedId, onPick, onDismiss)
}

/** Full-screen tafsir for one ayah, with the ayah on top, a tafsir picker and previous / next ayah. */
@Composable
fun TafsirScreen(vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, startSurah: Int, startAyah: Int, onClose: () -> Unit) {
    val p = LocalPalette.current
    var surahNo by remember { mutableIntStateOf(startSurah) }
    var ayahNo by remember { mutableIntStateOf(startAyah.coerceAtLeast(1)) }
    var text by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var ayah by remember { mutableStateOf<Ayah?>(null) }
    var name by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(s.quranTafsirId) {
        name = if (s.quranTafsirId == 169) "Tafsir Ibn Kathir (Abridged)" else "Tafsir #${s.quranTafsirId}"
        try { repo.tafsirs().firstOrNull { it.id == s.quranTafsirId }?.let { name = it.name } } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    LaunchedEffect(surahNo, ayahNo) {
        ayah = null
        try { ayah = repo.ayahs(surahNo).getOrNull(ayahNo - 1) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    LaunchedEffect(surahNo, ayahNo, s.quranTafsirId, retry) {
        text = null
        failed = false
        try { text = repo.tafsirText(s.quranTafsirId, surahNo, ayahNo) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true }
    }
    if (showPicker) TafsirPicker(repo, s.quranTafsirId, { o -> vm.edit { it[Keys.QURAN_TAFSIR_ID] = o.id } }) { showPicker = false }

    fun step(d: Int) {
        val total = surahs.getOrNull(surahNo - 1)?.ayahs ?: 1
        if (d > 0) {
            if (ayahNo < total) ayahNo++ else if (surahNo < 114) { surahNo++; ayahNo = 1 }
        } else {
            if (ayahNo > 1) ayahNo-- else if (surahNo > 1) { surahNo--; ayahNo = surahs.getOrNull(surahNo - 1)?.ayahs ?: 1 }
        }
    }

    val sr = surahs.getOrNull(surahNo - 1)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, onClose)
            Column(Modifier.weight(1f)) {
                Text("Tafsir", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Body("${sr?.english ?: "Surah $surahNo"} $surahNo:$ayahNo", muted = true, size = 12)
            }
            Chip("Change", false) { showPicker = true }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FlatCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val a = ayah
                    if (a == null) Body("Loading ayah…", muted = true) else {
                        Text(a.arabic, color = p.text, fontSize = s.quranFont.sp, lineHeight = (s.quranFont * 1.85f).sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                        Body(a.translation, muted = true, size = 14)
                    }
                }
            }
            Eyebrow(name)
            val t = text
            when {
                failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Body("This tafsir needs an internet connection the first time, or it has no entry for this ayah.", muted = true)
                    Chip("Try again", false) { retry++ }
                }
                t == null -> Body("Loading tafsir…", muted = true)
                else -> t.split("\n\n").filter { it.isNotBlank() }.forEach { para ->
                    Text(para.trim(), color = p.text, fontSize = 16.sp, lineHeight = 25.sp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 24.dp + LocalBottomInset.current), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("‹ Previous ayah", false) { step(-1) }
                Chip("Next ayah ›", false) { step(1) }
            }
        }
    }
}

/** One saved ayah: reference, an Arabic snippet and a translation snippet, tap to open, Remove to delete. */
@Composable
private fun BookmarkRow(repo: QuranRepo, surah: Surah?, sn: Int, an: Int, onOpen: () -> Unit, onRemove: () -> Unit) {
    val p = LocalPalette.current
    var ayah by remember(sn, an) { mutableStateOf<Ayah?>(null) }
    LaunchedEffect(sn, an) {
        try { ayah = repo.ayahs(sn).getOrNull(an - 1) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    FlatCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${surah?.english ?: "Surah $sn"} · $sn:$an", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Chip("Remove", false, onRemove)
            }
            val a = ayah
            if (a != null) {
                Text(a.arabic, color = p.text, fontSize = 20.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                Body(a.translation, muted = true, size = 13)
            }
        }
    }
}

/** The Bookmarks tab: saved ayahs grouped by surah, then saved Mushaf pages. */
fun LazyGridScope.bookmarkItems(vm: AppVm, s: UserSettings, repo: QuranRepo, surahs: List<Surah>, openAyah: (Surah, Int) -> Unit, openPage: (Int) -> Unit) {
    val marks = Bookmarks.all(s.bookmarks)
    val ayahMarks = marks.mapNotNull { m ->
        val parts = m.split(':')
        val sn = parts.getOrNull(1)?.toIntOrNull()
        val an = parts.getOrNull(2)?.toIntOrNull()
        if (parts.firstOrNull() == "a" && sn != null && an != null) Triple(m, sn, an) else null
    }
    val pageMarks = marks.mapNotNull { m ->
        val parts = m.split(':')
        val pn = parts.getOrNull(1)?.toIntOrNull()
        if (parts.firstOrNull() == "p" && pn != null) m to pn else null
    }
    if (ayahMarks.isEmpty() && pageMarks.isEmpty()) {
        item(key = "nomarks", span = { GridItemSpan(maxLineSpan) }) {
            Body("Nothing saved yet. Open an ayah and choose Bookmark, or tap the star on a page.", muted = true)
        }
        return
    }
    val bySurah = ayahMarks.groupBy { it.second }.toSortedMap()
    bySurah.forEach { (sn, list) ->
        val sr = surahs.getOrNull(sn - 1)
        item(key = "bh_$sn", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("${sr?.english ?: "Surah $sn"}  ·  ${list.size}")
            }
        }
        gridItems(list.sortedBy { it.third }, key = { "bm_${it.first}" }, span = { GridItemSpan(maxLineSpan) }) { (m, s1, a1) ->
            BookmarkRow(repo, sr, s1, a1, onOpen = { if (sr != null) openAyah(sr, a1) }, onRemove = { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, m) } })
        }
    }
    if (pageMarks.isNotEmpty()) {
        item(key = "bh_pages", span = { GridItemSpan(maxLineSpan) }) { Eyebrow("Pages  ·  ${pageMarks.size}") }
        gridItems(pageMarks.sortedBy { it.second }, key = { "bp_${it.first}" }, span = { GridItemSpan(maxLineSpan) }) { (m, pn) ->
            FlatCard(Modifier.fillMaxWidth(), onClick = { openPage(pn.coerceIn(1, 604)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Page $pn", color = LocalPalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Body("Uthmani Mushaf", muted = true, size = 12)
                    }
                    Chip("Remove", false) { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, m) } }
                }
            }
        }
    }
}
