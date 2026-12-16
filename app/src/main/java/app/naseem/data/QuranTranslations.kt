package app.naseem.data

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.ui.Body
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton

/** Up to three translations shown under each verse, plus their text size. Kept in SharedPreferences. */
object QuranTranslations {
    const val MAX = 3
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("naseem_quran_tr", Context.MODE_PRIVATE)

    fun selected(ctx: Context): List<Int> {
        val raw = prefs(ctx).getString("ids", null) ?: return listOf(20)
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().take(MAX)
    }

    fun set(ctx: Context, ids: List<Int>) {
        MushafPrefs.rev.intValue++
        prefs(ctx).edit().putString("ids", ids.distinct().take(MAX).joinToString(",")).apply()
    }

    /** Text size multiplier, 0.85 to 1.3. */
    fun size(ctx: Context): Float = prefs(ctx).getFloat("size", 1f).coerceIn(0.85f, 1.3f)

    fun setSize(ctx: Context, v: Float) {
        MushafPrefs.rev.intValue++
        prefs(ctx).edit().putFloat("size", v.coerceIn(0.85f, 1.3f)).apply()
    }

    /** For one surah: translation id -> the verses' text in order (index 0 = ayah 1). */
    suspend fun verses(repo: QuranRepo, surah: Int, ids: List<Int>): Map<Int, List<String>> {
        val out = LinkedHashMap<Int, List<String>>()
        for (id in ids) {
            val m = repo.translationMap(surah, id)
            out[id] = m.toSortedMap().values.toList()
        }
        return out
    }
}

/** Multi-select list of Quran.com translations (English and Urdu first), with a text-size slider. Shows itself as a dialog. */
@Composable
fun TranslationsPicker(repo: QuranRepo, onDone: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var all by remember { mutableStateOf<List<TrOption>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(QuranTranslations.selected(ctx)) }
    var size by remember { mutableFloatStateOf(QuranTranslations.size(ctx)) }
    LaunchedEffect(Unit) {
        try { all = repo.translations() } catch (e: Exception) { error = "The translation list needs an internet connection the first time." }
    }
    val rows = remember(all, query) {
        val list = all ?: emptyList()
        val q = query.trim().lowercase()
        val f = if (q.isEmpty()) list else list.filter { it.name.lowercase().contains(q) || it.lang.lowercase().contains(q) }
        f.groupBy { it.lang.replaceFirstChar { c -> c.uppercase() } }
            .toList()
            .sortedWith(compareBy({ when (it.first.lowercase()) { "english" -> 0; "urdu" -> 1; else -> 2 } }, { it.first }))
    }
    Dialog(onDismissRequest = { QuranTranslations.set(ctx, chosen); onDone() }) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Translations", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Body("Pick up to ${QuranTranslations.MAX}. They appear under each verse in this order. Selected: ${chosen.size}.", muted = true, size = 12)
            BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 15.sp), cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                decorationBox = { inner -> if (query.isEmpty()) Text("Search translations", color = p.muted, fontSize = 15.sp); inner() },
            )
            when {
                error != null -> Body(error ?: "", muted = true)
                all == null -> Body("Loading…", muted = true)
                else -> LazyColumn(Modifier.height(320.dp)) {
                    rows.forEach { (lang, list) ->
                        item(key = "h_$lang") { Text(lang.uppercase(), color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)) }
                        items(list, key = { "t_${it.id}" }) { t ->
                            val on = t.id in chosen
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    chosen = if (on) chosen - t.id else if (chosen.size < QuranTranslations.MAX) chosen + t.id else chosen
                                }.padding(horizontal = 6.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(t.name, color = if (on) p.accent else p.text, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                                if (on) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Text("Translation text size", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = size, onValueChange = { v -> size = v; QuranTranslations.setSize(ctx, v) }, valueRange = 0.85f..1.3f,
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line),
            )
            PillButton("Done") { QuranTranslations.set(ctx, chosen); onDone() }
        }
    }
}
