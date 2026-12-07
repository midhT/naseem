package app.naseem.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Keys
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import kotlinx.coroutines.delay

private data class Preset(val name: String, val arabic: String, val target: Int)

private val presets = listOf(
    Preset("SubhanAllah", "سُبْحَانَ ٱللَّٰهِ", 33),
    Preset("Alhamdulillah", "ٱلْحَمْدُ لِلَّٰهِ", 33),
    Preset("Allahu Akbar", "ٱللَّٰهُ أَكْبَرُ", 34),
    Preset("La ilaha illa Allah", "لَا إِلَٰهَ إِلَّا ٱللَّٰهُ", 100),
    Preset("Astaghfirullah", "أَسْتَغْفِرُ ٱللَّٰهَ", 100),
    Preset("Salawat", "ٱللَّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", 100),
)

@Composable
fun TasbeehScreen(vm: AppVm, s: UserSettings, back: () -> Unit) {
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var count by remember { mutableIntStateOf(s.tasbeehCount) }
    var preset by remember { mutableIntStateOf(s.tasbeehPreset.coerceIn(0, presets.size - 1)) }
    val cur = presets[preset]
    var rounds by remember { mutableIntStateOf(0) }

    // persist shortly after the last tap instead of on every tap
    LaunchedEffect(count, preset) {
        delay(600)
        vm.edit { it[Keys.TASBEEH_COUNT] = count; it[Keys.TASBEEH_PRESET] = preset; it[Keys.TASBEEH_TARGET] = cur.target }
    }

    Column(Modifier.fillMaxSize().padding(bottom = app.naseem.ui.LocalBottomInset.current)) {
        TopBar("Tasbeeh", back)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEachIndexed { i, pr -> Chip(pr.name, i == preset) { preset = i; count = 0; rounds = 0 } }
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(cur.arabic, color = p.text, fontSize = 32.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center)
            Box(
                Modifier.size(260.dp).clip(CircleShape).background(p.surface).border(BorderStroke(2.dp, if (count >= cur.target) p.accent else p.line), CircleShape)
                    .clickable {
                        count += 1
                        if (count >= cur.target) { app.naseem.ui.Haptics.done(ctx, s.haptics); rounds += 1; count = 0 }
                        else app.naseem.ui.Haptics.tick(ctx, s.haptics)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", color = p.text, fontSize = 84.sp, fontWeight = FontWeight.Bold)
                    Body("of ${cur.target}", muted = true)
                }
            }
            Body(if (rounds > 0) "Rounds completed: $rounds" else "Tap the circle to count", muted = true)
            PillButton("Reset", filled = false) { count = 0; rounds = 0 }
        }
    }
}
