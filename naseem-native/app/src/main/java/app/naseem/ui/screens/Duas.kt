package app.naseem.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Content
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar

/** The bundled duas (the same authentic set used for Suhoor and Iftar), each with its source and grade. */
@Composable
fun DuaLibraryScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val all = remember { Content.duas(ctx) }
    val kinds = remember(all) { listOf("All") + all.map { it.`when` }.distinct() }
    var kind by remember { mutableStateOf("All") }
    val shown = remember(kind, all) { if (kind == "All") all else all.filter { it.`when` == kind } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Dua library", back)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            kinds.forEach { k -> Chip(k.replaceFirstChar { it.uppercase() }, kind == k) { kind = k } }
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shown, key = { it.id }) { d ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Eyebrow(d.`when`)
                        Text(d.arabic, color = p.text, fontSize = 24.sp, lineHeight = 42.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                        Text(d.translit, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Body(d.meaning, muted = true, size = 14)
                        Body("${d.source} · ${d.grade}", muted = true, size = 12)
                    }
                }
            }
        }
    }
}
