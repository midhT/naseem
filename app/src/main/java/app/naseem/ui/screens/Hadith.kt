package app.naseem.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.HadithApi
import app.naseem.data.HadithDetail
import app.naseem.data.HadithItem
import app.naseem.data.HadithTopic
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar

private val langs = listOf("en" to "English", "ar" to "العربية", "ur" to "اردو")
private fun langName(code: String) = langs.firstOrNull { it.first == code }?.second ?: code

/**
 * HadeethEnc, as in the web app (Arabic, English, Urdu): topics, then the entries of a topic, then one hadith with its
 * reference and grading when the source supplies them. Search filters topics, and the entries inside a topic.
 */
@Composable
fun HadithScreen(back: () -> Unit) {
    val p = LocalPalette.current
    var lang by rememberSaveable { mutableStateOf("en") }
    var topic by remember { mutableStateOf<HadithTopic?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = openId != null) { openId = null }
    BackHandler(enabled = openId == null && topic != null) { topic = null }
    val onBack: () -> Unit = {
        if (openId != null) openId = null else if (topic != null) topic = null else back()
    }
    val t = topic
    val id = openId
    Column(Modifier.fillMaxSize()) {
        TopBar(if (id != null) "Hadith" else t?.title ?: "Hadith library", onBack)
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            langs.forEach { (c, n) -> Chip(n, lang == c) { lang = c } }
        }
        if (id != null) HadithDetailView(id, lang)
        else if (t != null) HadithEntries(t, lang) { openId = it }
        else HadithTopics(lang) { topic = it }
    }
}

@Composable
private fun HadithTopics(lang: String, onPick: (HadithTopic) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var topics by remember(lang) { mutableStateOf<List<HadithTopic>?>(null) }
    var error by remember(lang) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(lang, retry) {
        error = null
        try { topics = HadithApi.topics(ctx, lang) } catch (e: Exception) { error = "Could not connect to HadeethEnc. Check your connection and try again." }
    }
    LibrarySearch(query, { query = it }, "Search topics", Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp))
    val list = topics
    val err = error
    if (err != null) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Body(err, muted = true); PillButton("Try again") { retry++ } }
    } else if (list == null) {
        Body("Loading topics…", Modifier.padding(20.dp), muted = true)
    } else {
        val q = query.trim().lowercase()
        val shown = if (q.isEmpty()) list else list.filter { it.title.lowercase().contains(q) }
        TopicList(shown, onPick)
    }
}

@Composable
private fun TopicList(shown: List<HadithTopic>, onPick: (HadithTopic) -> Unit) {
    val p = LocalPalette.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shown.isEmpty()) item(key = "none") { Body("No matching topics.", muted = true) }
        items(shown, key = { it.id }) { t ->
            FlatCard(Modifier.fillMaxWidth(), onClick = { onPick(t) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (t.count > 0) Body("${t.count} hadith", muted = true, size = 13)
                    }
                    Text("›", color = p.muted, fontSize = 24.sp)
                }
            }
        }
        item(key = "note") { Body("A curated multilingual hadith encyclopedia, not a complete edition of Sahih al-Bukhari or Sahih Muslim. Content comes from HadeethEnc and needs an internet connection; entries you have opened may show offline from a temporary cache. Translations can differ between editions.", Modifier.padding(top = 6.dp), muted = true, size = 12) }
    }
}

@Composable
private fun HadithEntries(topic: HadithTopic, lang: String, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val p = LocalPalette.current
    var page by remember(topic.id, lang) { mutableIntStateOf(1) }
    var items by remember(topic.id, lang) { mutableStateOf<List<HadithItem>>(emptyList()) }
    var lastPage by remember(topic.id, lang) { mutableIntStateOf(1) }
    var status by remember(topic.id, lang) { mutableStateOf<String?>("Loading entries…") }
    var retry by remember { mutableIntStateOf(0) }
    var query by remember(topic.id, lang) { mutableStateOf("") }
    var all by remember(topic.id, lang) { mutableStateOf<List<HadithItem>?>(null) }
    val searching = query.trim().length >= 2

    LaunchedEffect(topic.id, lang, page, retry) {
        status = "Loading entries…"
        try {
            val r = HadithApi.list(ctx, lang, topic.id, page)
            items = r.items; lastPage = r.lastPage
            status = if (r.items.isEmpty()) "No entries in this topic yet." else null
        } catch (e: Exception) { items = emptyList(); status = "Entries could not be loaded. Check your connection." }
    }
    LaunchedEffect(topic.id, lang, searching) {
        if (searching && all == null) {
            status = "Searching this topic…"
            try { all = HadithApi.listAll(ctx, lang, topic.id); status = null } catch (e: Exception) { status = "Search needs an internet connection." }
        }
    }
    LibrarySearch(query, { query = it }, "Search in this topic", Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp))
    val q = query.trim().lowercase()
    val source: List<HadithItem> = if (searching) (all ?: items) else items
    val shown = if (searching) source.filter { it.title.lowercase().contains(q) } else source
    status?.let { msg ->
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Body(msg, muted = true, size = 13)
            if (msg.startsWith("Entries could not")) PillButton("Retry", filled = false) { retry++ }
        }
    }
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (searching && all != null && shown.isEmpty()) item(key = "none") { Body("No matching entries.", muted = true) }
        items(shown, key = { it.id }) { h ->
            FlatCard(Modifier.fillMaxWidth(), onClick = { onOpen(h.id) }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Eyebrow("Hadith ${h.id}")
                    Text(h.title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
                }
            }
        }
        if (!searching && items.isNotEmpty()) item(key = "pager") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Chip("Previous", false) { if (page > 1) page-- }
                Body("Page $page of $lastPage", muted = true, size = 13)
                Chip("Next", false) { if (page < lastPage) page++ }
            }
        }
    }
}

@Composable
private fun HadithDetailView(id: String, lang: String) {
    val ctx = LocalContext.current.applicationContext
    val p = LocalPalette.current
    var found by remember(id) { mutableStateOf<Map<String, HadithDetail>?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, retry) {
        failed = false
        val r = HadithApi.oneAll(ctx, id)
        if (r.isEmpty()) failed = true else found = r
    }
    val map = found
    if (map == null) {
        if (failed) Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("This hadith could not be loaded. Try again when you are connected.", muted = true); PillButton("Try again") { retry++ }
        } else Body("Opening…", Modifier.padding(20.dp), muted = true)
        return
    }
    val primary = map[lang] ?: map["en"] ?: map["ar"] ?: map["ur"] ?: return
    val ar = map["ar"]
    val reference = (ar?.reference ?: "").ifBlank { primary.reference }
    val grade = (ar?.grade ?: "").ifBlank { primary.grade }
    val order = listOf(primary.lang) + listOf("ar", "en", "ur").filter { it != primary.lang && map.containsKey(it) }
    val shareBody = buildString {
        append(primary.title).append("\n\n").append(primary.text)
        if (reference.isNotBlank()) append("\n\nReference: ").append(reference)
        if (grade.isNotBlank()) append("\nGrading: ").append(grade)
        append("\n(HadeethEnc)")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Eyebrow("Hadith $id")
        Text(primary.title.ifBlank { ar?.title ?: "Hadith" }, color = p.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
        order.forEach { code ->
            val d = map[code] ?: return@forEach
            val rtl = code != "en"
            FlatCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Eyebrow(langName(code))
                    if (d.text.isNotBlank()) Text(d.text, color = p.text, fontSize = if (rtl) 22.sp else 17.sp, lineHeight = if (rtl) 38.sp else 26.sp, fontFamily = if (code == "ar") FontFamily.Serif else FontFamily.Default, textAlign = if (rtl) TextAlign.End else TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    if (d.explanation.isNotBlank()) Body(d.explanation, muted = true, size = 14)
                }
            }
        }
        if (reference.isNotBlank() || grade.isNotBlank()) {
            Body((if (reference.isNotBlank()) "Reference: $reference" else "") + (if (reference.isNotBlank() && grade.isNotBlank()) " · " else "") + (if (grade.isNotBlank()) "Grading: $grade" else ""), muted = true, size = 13)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Copy", filled = false) { copyToClipboard(ctx, "Hadith", shareBody) }
            PillButton("Share", filled = false) { shareText(ctx, shareBody) }
        }
        Body("Source: HadeethEnc. References and grading appear only when the provider supplies them; they are not reviewed by Naseem.", muted = true, size = 12)
    }
}
