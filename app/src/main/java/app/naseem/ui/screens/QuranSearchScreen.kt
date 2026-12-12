package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.QuranRepo
import app.naseem.data.QuranSearch
import app.naseem.data.SearchHit
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import kotlinx.coroutines.delay

/** Search the Quran by word (Arabic or English), like the "Search verses" button of the web app. Tapping a result opens the reader there. */
@Composable
fun QuranSearchScreen(vm: AppVm, s: UserSettings, repo: QuranRepo, open: (surah: Int, ayah: Int) -> Unit, back: () -> Unit) {
    val p = LocalPalette.current
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf("") }
    var more by remember { mutableIntStateOf(0) }
    var surahs by remember { mutableStateOf<List<Surah>>(emptyList()) }

    LaunchedEffect(Unit) { surahs = runCatching { repo.surahs() }.getOrDefault(emptyList()) }

    // new text: wait for a pause in typing, then load the first page
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            hits = emptyList(); page = 0; totalPages = 0; error = null; searched = ""
        } else {
            delay(400)
            loading = true; error = null
            try {
                val r = QuranSearch.search(q, 1)
                hits = r.hits; page = r.page; totalPages = r.totalPages; searched = q
            } catch (e: Exception) {
                error = "Search needs an internet connection."
                hits = emptyList()
            }
            loading = false
        }
    }
    // scrolled to the end: load the next page
    LaunchedEffect(more) {
        if (more != 0 && !loading && searched.isNotEmpty() && page < totalPages) {
            loading = true
            try {
                val r = QuranSearch.search(searched, page + 1)
                hits = hits + r.hits; page = r.page; totalPages = r.totalPages
            } catch (e: Exception) {
                error = "Could not load more results."
            }
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Search verses", back)
        BasicTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
            decorationBox = { inner -> if (query.isEmpty()) Text("Search a word or phrase, Arabic or English", color = p.muted, fontSize = 16.sp); inner() },
        )
        when {
            query.trim().length < 2 -> Body("Type at least two letters.", Modifier.padding(horizontal = 20.dp), muted = true)
            error != null && hits.isEmpty() -> Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true)
                PillButton("Try again") { val q = query; query = ""; query = q }
            }
            loading && hits.isEmpty() -> Body("Searching…", Modifier.padding(horizontal = 20.dp), muted = true)
            hits.isEmpty() && searched.isNotEmpty() -> Body("No verses found for “$searched”.", Modifier.padding(horizontal = 20.dp), muted = true)
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp + LocalBottomInset.current),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(hits, key = { i, h -> "${h.surah}:${h.ayah}:$i" }) { i, h ->
                    if (i == hits.size - 1 && page < totalPages && !loading) more++
                    val name = surahs.getOrNull(h.surah - 1)?.english ?: "Surah ${h.surah}"
                    FlatCard(Modifier.fillMaxWidth(), onClick = { open(h.surah, h.ayah) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$name · ${h.surah}:${h.ayah}", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                QuranSearch.highlight(h.text, p.accent), color = p.text, fontSize = 22.sp, lineHeight = 38.sp,
                                fontFamily = FontFamily.Serif, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
                                style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.End, color = p.text, fontSize = 22.sp, lineHeight = 38.sp),
                            )
                            if (h.translation.isNotBlank()) Text(QuranSearch.highlight(h.translation, p.accent), color = p.muted, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
                if (loading) item(key = "loading") { Body("Loading more…", muted = true, size = 13) }
                if (error != null) item(key = "err") { Body(error ?: "", muted = true, size = 13) }
            }
        }
    }
}
