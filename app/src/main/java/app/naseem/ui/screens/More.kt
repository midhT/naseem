package app.naseem.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.R
import app.naseem.data.UserSettings
import app.naseem.ui.Eyebrow
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalIos
import app.naseem.ui.LocalPalette
import app.naseem.ui.ProfileCard
import app.naseem.ui.pressScale

private data class Entry(val id: String, val title: String, val note: String, @DrawableRes val icon: Int, val color: Color, val words: String = "")

private val Blue = Color(0xFF0A84FF)
private val Green = Color(0xFF30D158)
private val Orange = Color(0xFFFF9F0A)
private val Red = Color(0xFFFF453A)
private val Purple = Color(0xFFBF5AF2)
private val Teal = Color(0xFF40C8E0)
private val Pink = Color(0xFFFF375F)
private val Indigo = Color(0xFF5E5CE6)

private fun settingsEntries(s: UserSettings) = listOf(
    Entry("settings/loc", "Location", s.place?.name ?: "Not set", R.drawable.ic_cupertino_pin_outline, Blue, "city gps place"),
    Entry("settings/calc", "Prayer calculation", "Method, Asr, fine-tune, Hijri date", R.drawable.ic_cupertino_timer_outline, Indigo, "method asr hanafi shafii fajr isha hijri"),
    Entry("settings/remind", "Reminders", "Prayer and occasion notifications", R.drawable.ic_cupertino_notifications_outline, Red, "adhan notification alarm occasions"),
    Entry("settings/look", "Appearance", "Theme, accent, iOS style, performance", R.drawable.ic_cupertino_color_palette_outline, Purple, "dark light amoled accent glass ios performance tabs haptic"),
    Entry("settings/recite", "Recitation", "Reciter and audio", R.drawable.ic_cupertino_musical_notes_outline, Pink, "reciter audio qari"),
    Entry("settings/about", "About", "Open source, data sources, credits", R.drawable.ic_cupertino_information_circle, Teal, "credits licence version"),
)

private val featureEntries = listOf(
    Entry("fasting", "Suhoor & Iftar", "Today's fasting times and duas", R.drawable.ic_cupertino_cafe_outline, Orange, "ramadan fast"),
    Entry("zakat", "Zakat calculator", "A 2.5% estimate from your assets and debts", R.drawable.ic_cupertino_heart_outline, Green, "charity nisab"),
    Entry("calendar", "Calendar", "Hijri and Gregorian, with occasions", R.drawable.ic_cupertino_calendar_outline, Red, "hijri date events"),
    Entry("duas", "Dua library", "Authentic duas with source and grade", R.drawable.ic_cupertino_library_outline, Blue, "supplication"),
    Entry("hadith", "Hadith library", "Arabic, English and Urdu (online)", R.drawable.ic_cupertino_document_text_outline, Indigo, "sunnah hadeeth"),
    Entry("quotes", "Daily quotes", "Sourced sayings, new every day", R.drawable.ic_cupertino_chatbubbles_outline, Teal, "saying"),
)

/** One tab for your profile, settings and every smaller feature: profile card, search, then grouped rows with icon badges (iOS Settings layout). */
@Composable
fun MoreScreen(vm: AppVm, s: UserSettings, open: (String) -> Unit) {
    val p = LocalPalette.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val all = settingsEntries(s) + featureEntries
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp + LocalBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Heading("More")
        if (q.isEmpty()) ProfileCard(vm, s)
        // search
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.surface2).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_cupertino_search_outline), null, Modifier.size(18.dp), p.muted)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search settings and features", color = p.muted, fontSize = 15.sp)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = p.text, fontSize = 15.sp), cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
            }
            if (query.isNotEmpty()) Text("Clear", color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { query = "" })
        }
        if (q.isNotEmpty()) {
            val hit = all.filter { (it.title + " " + it.note + " " + it.words).lowercase().contains(q) }
            if (hit.isEmpty()) Text("Nothing matches \u201c$query\u201d.", color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
            else Group(hit, open)
        } else {
            Eyebrow("Settings", Modifier.padding(top = 6.dp))
            Group(settingsEntries(s), open)
            Eyebrow("Features", Modifier.padding(top = 6.dp))
            Group(featureEntries, open)
        }
    }
}

@Composable
private fun Group(rows: List<Entry>, open: (String) -> Unit) {
    val p = LocalPalette.current
    val ios = LocalIos.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (ios) 22.dp else 18.dp)).background(p.surface)) {
        rows.forEachIndexed { i, e ->
            val src = remember { MutableInteractionSource() }
            Row(
                Modifier.fillMaxWidth().pressScale(src).clickable(interactionSource = src, indication = null) { open(e.id) }.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(e.color), contentAlignment = Alignment.Center) {
                    Icon(painterResource(e.icon), null, Modifier.size(19.dp), Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(e.title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(e.note, color = p.muted, fontSize = 12.sp, maxLines = 1)
                }
                Text("\u203A", color = p.muted, fontSize = 22.sp)
            }
            if (i < rows.lastIndex) Box(Modifier.padding(start = 58.dp).fillMaxWidth().height(0.5.dp).background(p.line))
        }
    }
}
