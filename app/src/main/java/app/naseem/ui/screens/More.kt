package app.naseem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.ui.Body
import app.naseem.ui.GlassCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalPalette

private data class Entry(val id: String, val title: String, val note: String)

private val entries = listOf(
    Entry("fasting", "Suhoor & Iftar", "Today's fasting times and duas"),
    Entry("tasbeeh", "Tasbeeh", "Counter with common dhikr presets"),
    Entry("calendar", "Calendar", "Hijri and Gregorian, with occasions"),
    Entry("quotes", "Daily quotes", "Sourced sayings, new every day"),
    Entry("settings", "Settings", "Location, calculation method, theme, reminders"),
)

@Composable
fun MoreScreen(open: (String) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("More", Modifier.padding(top = 10.dp, bottom = 4.dp))
        entries.forEach { e ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { open(e.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Body(e.note, muted = true, size = 13)
                    }
                    Text("›", color = p.muted, fontSize = 22.sp)
                }
            }
        }
    }
}
