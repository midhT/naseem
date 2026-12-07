package app.naseem.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.Hijri
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(s: UserSettings, back: () -> Unit) {
    val p = LocalPalette.current
    val zone = s.place?.zone ?: java.time.ZoneId.systemDefault()
    val today = remember { LocalDate.now(zone) }
    val todayH = remember(today, s.hijriOffset) { Hijri.of(today, s.hijriOffset) }
    var shift by remember { mutableIntStateOf(0) }
    // month being shown
    val index = (todayH.year * 12 + (todayH.month - 1)) + shift
    val year = Math.floorDiv(index, 12)
    val month = Math.floorMod(index, 12) + 1
    val first = remember(year, month, s.hijriOffset) { Hijri.toGregorian(year, month, 1, s.hijriOffset) }
    val length = remember(year, month) { Hijri.monthLength(year, month) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = app.naseem.ui.LocalBottomInset.current)) {
        TopBar("Calendar", back)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Chip("‹", false) { shift -= 1 }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${Hijri.months[month - 1]} $year AH", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (first != null) Body("${first.format(DateTimeFormatter.ofPattern("MMM yyyy"))} – ${first.plusDays((length - 1).toLong()).format(DateTimeFormatter.ofPattern("MMM yyyy"))}", muted = true, size = 12)
                }
                Chip("›", false) { shift += 1 }
            }
            if (first == null) {
                Body("This month is outside the range of the built-in Hijri calendar.", muted = true)
            } else {
                val lead = first.dayOfWeek.value % 7  // Sunday first
                Row(Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { Text(it, Modifier.weight(1f), color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                }
                val cells = lead + length
                val rows = (cells + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0 until 7) {
                            val day = r * 7 + c - lead + 1
                            if (day < 1 || day > length) {
                                Box(Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val g = first.plusDays((day - 1).toLong())
                                val isToday = g == today
                                val marked = Hijri.occasion(month, day) != null
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (isToday) p.accent else if (marked) p.surface2 else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("$day", color = if (isToday) p.onAccent else p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        Text("${g.dayOfMonth}", color = if (isToday) p.onAccent else p.muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                val events = (1..length).mapNotNull { d -> Hijri.occasion(month, d)?.let { d to it } }
                if (events.isNotEmpty()) GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Eyebrow("This month")
                        events.forEach { (d, name) ->
                            val g = first.plusDays((d - 1).toLong())
                            Body("$d ${Hijri.months[month - 1]} · $name · ${g.format(DateTimeFormatter.ofPattern("EEE d MMM"))}", size = 14)
                        }
                    }
                }
                Body("Dates follow the Umm al-Qura calendar. Local moon sighting can differ by a day; adjust it in Settings. Dates of some observances vary between communities.", muted = true, size = 12)
            }
        }
    }
}
