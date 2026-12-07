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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Content
import app.naseem.data.Dhikr
import app.naseem.data.DhikrGroup
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalPalette

@Composable
fun AdhkarScreen(haptics: Boolean = true) {
    val ctx = LocalContext.current
    val groups = remember { Content.adhkar(ctx) }
    var open by remember { mutableStateOf<DhikrGroup?>(null) }
    val p = LocalPalette.current
    val o = open
    if (o != null) {
        BackHandler { open = null }
        GroupScreen(o, haptics) { open = null }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Heading("Adhkar", Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(20.dp).let { PaddingValues(it.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), it.calculateTopPadding(), it.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), 20.dp + app.naseem.ui.LocalBottomInset.current) }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(groups, key = { it.id }) { g ->
                GlassCard(Modifier.fillMaxWidth(), onClick = { open = g }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Body("${g.items.size} supplications", muted = true, size = 12)
                        }
                    }
                }
            }
            item {
                Body("Texts and references are entered from standard collections and have not yet been verified by a scholar. Please check them against a printed source before relying on them.", muted = true, size = 12)
            }
        }
    }
}

@Composable
private fun GroupScreen(g: DhikrGroup, haptics: Boolean, close: () -> Unit) {
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val counts = remember(g.id) { mutableStateMapOf<String, Int>() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Back", false, close)
            Heading(g.title)
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(g.items, key = { it.id }) { d: Dhikr ->
                val done = counts[d.id] ?: 0
                val finished = done >= d.count
                GlassCard(Modifier.fillMaxWidth(), onClick = {
                    if (!finished) {
                        counts[d.id] = done + 1
                        if (done + 1 >= d.count) app.naseem.ui.Haptics.done(ctx, haptics) else app.naseem.ui.Haptics.tick(ctx, haptics)
                    } else counts[d.id] = 0
                }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(if (finished) "Done ✓" else "$done / ${d.count}", color = if (finished) p.accent else p.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(d.arabic, color = p.text, fontSize = 24.sp, lineHeight = 44.sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                        if (d.meaning.isNotBlank()) Body(d.meaning, muted = true, size = 14)
                        if (d.source.isNotBlank()) Eyebrow(d.source)
                    }
                }
            }
        }
    }
}
