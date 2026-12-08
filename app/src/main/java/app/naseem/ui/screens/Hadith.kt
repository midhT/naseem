package app.naseem.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar

private val langs = listOf("en" to "English", "ar" to "العربية", "ur" to "اردو")

/** HadeethEnc, as in the web app: online only, topics then entries then one hadith with its attribution and grade when the source supplies them. */
@Composable
fun HadithScreen(back: () -> Unit) {
    val p = LocalPalette.current
    var lang by remember { mutableStateOf("en") }
    var topics by remember { mutableStateOf<List<HadithTopic>>(emptyList()) }
    var topic by remember { mutableStateOf<HadithTopic?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var items by remember { mutableStateOf<List<HadithItem>>(emptyList()) }
    var detail by remember { mutableStateOf<HadithDetail?>(null) }
    var status by remember { mutableStateOf<String?>("Loading topics…") }
    var retry by remember { mutableIntStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lang, retry) {
        status = "Loading topics…"; topics = emptyList(); topic = null; items = emptyList()
        try { topics = HadithApi.topics(lang); topic = topics.firstOrNull(); status = null } catch (e: Exception) { status = "Could not connect to HadeethEnc. Check your connection." }
    }
    LaunchedEffect(topic, page, lang) {
        val t = topic ?: return@LaunchedEffect
        status = "Loading entries…"
        try { items = HadithApi.list(lang, t.id, page); status = if (items.isEmpty()) "No entries in this topic yet." else null } catch (e: Exception) { items = emptyList(); status = "Entries could not be loaded." }
    }
    LaunchedEffect(openId, lang) {
        val id = openId ?: run { detail = null; return@LaunchedEffect }
        detail = null; status = "Opening…"
        try { detail = HadithApi.one(lang, id); status = null } catch (e: Exception) { status = "This hadith could not be loaded." }
    }
    BackHandler(enabled = openId != null) { openId = null }

    Column(Modifier.fillMaxSize()) {
        TopBar("Hadith library", if (openId != null) ({ openId = null }) else back)
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            langs.forEach { (c, n) -> Chip(n, lang == c) { lang = c } }
        }
        status?.let { Body(it, Modifier.padding(20.dp), muted = true, size = 13) }
        if (status != null && topics.isEmpty()) PillButton("Try again", Modifier.padding(horizontal = 20.dp)) { retry++ }
        val d = detail
        if (openId != null) {
            if (d != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(d.title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(d.text, color = p.text, fontSize = if (lang == "en") 17.sp else 22.sp, lineHeight = if (lang == "en") 26.sp else 38.sp, fontFamily = if (lang == "en") FontFamily.Default else FontFamily.Serif, textAlign = if (lang == "en") TextAlign.Start else TextAlign.End, modifier = Modifier.fillMaxWidth())
                }
                if (d.attribution.isNotBlank()) { Eyebrow("Reference"); Body(d.attribution, muted = true, size = 14) }
                if (d.grade.isNotBlank()) { Eyebrow("Grading"); Body(d.grade, muted = true, size = 14) }
                if (d.explanation.isNotBlank()) { Eyebrow("Explanation"); Body(d.explanation, size = 14) }
            }
        } else if (topics.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                topics.forEach { t -> Chip(t.title, topic?.id == t.id) { topic = t; page = 1 } }
            }
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.id }) { h ->
                    GlassCard(Modifier.fillMaxWidth(), onClick = { openId = h.id }) {
                        Column { Eyebrow("Hadith ${h.id}"); Text(h.title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Chip("Previous", false) { if (page > 1) page-- }
                        Body("Page $page", muted = true, size = 13)
                        Chip("Next", false) { if (items.size >= 20) page++ }
                    }
                }
                item { Body("A curated multilingual hadith encyclopedia, not a complete edition of Sahih al-Bukhari or Sahih Muslim. Content is supplied by HadeethEnc and needs an internet connection.", muted = true, size = 12) }
            }
        }
    }
}
