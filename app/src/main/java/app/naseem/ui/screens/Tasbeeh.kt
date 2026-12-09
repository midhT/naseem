package app.naseem.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.Haptics
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar

private class Zikr(val id: String, val name: String, val arabic: String, val meaning: String, val defTarget: Int)

private val zikrs = listOf(
    Zikr("subhanallah", "SubhanAllah", "سُبْحَانَ ٱللَّٰهِ", "Glory be to Allah", 33),
    Zikr("alhamdulillah", "Alhamdulillah", "ٱلْحَمْدُ لِلَّٰهِ", "All praise is for Allah", 33),
    Zikr("allahu_akbar", "Allahu Akbar", "ٱللَّٰهُ أَكْبَرُ", "Allah is the Greatest", 33),
    Zikr("la_ilaha", "La ilaha illa Allah", "لَا إِلَٰهَ إِلَّا ٱللَّٰهُ", "There is no god but Allah", 100),
    Zikr("astaghfirullah", "Astaghfirullah", "أَسْتَغْفِرُ ٱللَّٰهَ", "I seek Allah's forgiveness", 100),
    Zikr("salawat", "Salawat", "ٱللَّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", "O Allah, send blessings upon Muhammad", 100),
    Zikr("bihamdihi", "SubhanAllahi wa bihamdihi", "سُبْحَانَ ٱللَّٰهِ وَبِحَمْدِهِ", "Glory and praise be to Allah", 100),
    Zikr("hawqala", "La hawla wa la quwwata", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِٱللَّٰهِ", "There is no power or strength except with Allah", 100),
    Zikr("free", "Free count", "", "Count anything, no target", 0),
)

private const val AFTER = "after"

/** After every prayer: 33, 33, 33, then the 100th as La ilaha illa Allah. */
private val guided = listOf("subhanallah" to 33, "alhamdulillah" to 33, "allahu_akbar" to 33, "la_ilaha" to 1)

private val targets = listOf(33, 99, 100, 1000)

private fun zikr(id: String): Zikr = zikrs.firstOrNull { it.id == id } ?: zikrs[0]

private object TasbeehStore {
    fun prefs(ctx: Context) = ctx.getSharedPreferences("naseem_tasbeeh", Context.MODE_PRIVATE)
}

/** Counter for dhikr: the after-prayer set walks you through 33-33-33-1; single dhikr have an adjustable target and a lifetime total. */
@Composable
fun TasbeehPane(haptics: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val prefs = remember { TasbeehStore.prefs(ctx) }
    var sel by remember { mutableStateOf(prefs.getString("sel", AFTER) ?: AFTER) }
    var count by remember(sel) { mutableIntStateOf(prefs.getInt("count:$sel", 0)) }
    var step by remember(sel) { mutableIntStateOf(prefs.getInt("step:$sel", 0).coerceIn(0, guided.size - 1)) }
    var rounds by remember(sel) { mutableIntStateOf(prefs.getInt("rounds:$sel", 0)) }
    var finished by remember(sel) { mutableStateOf(prefs.getBoolean("fin:$sel", false)) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    var customText by rememberSaveable { mutableStateOf("") }

    val isGuided = sel == AFTER
    val cur = if (isGuided) zikr(guided[step].first) else zikr(sel)
    var target by remember(sel, step) { mutableIntStateOf(if (isGuided) guided[step].second else prefs.getInt("target:$sel", cur.defTarget)) }
    var lifetime by remember(cur.id) { mutableIntStateOf(prefs.getInt("total:${cur.id}", 0)) }

    fun save() {
        prefs.edit().putString("sel", sel).putInt("count:$sel", count).putInt("step:$sel", step).putInt("rounds:$sel", rounds)
            .putBoolean("fin:$sel", finished).putInt("total:${cur.id}", lifetime).apply()
    }

    fun tap() {
        if (finished) return
        count += 1
        lifetime += 1
        if (isGuided) {
            if (count >= target) {
                Haptics.done(ctx, haptics)
                if (step < guided.size - 1) {
                    // the lifetime total belongs to the dhikr just finished
                    prefs.edit().putInt("total:${cur.id}", lifetime).apply()
                    step += 1; count = 0
                } else finished = true
            } else Haptics.tick(ctx, haptics)
        } else if (target > 0 && count >= target) {
            Haptics.done(ctx, haptics)
            rounds += 1; count = 0
        } else Haptics.tick(ctx, haptics)
        save()
    }

    fun undo() {
        if (isGuided && finished) { finished = false; count = (target - 1).coerceAtLeast(0); if (lifetime > 0) lifetime -= 1; save(); return }
        if (count > 0) { count -= 1; if (lifetime > 0) lifetime -= 1 }
        else if (isGuided && step > 0) {
            prefs.edit().putInt("total:${cur.id}", lifetime).apply()
            step -= 1; count = (guided[step].second - 1).coerceAtLeast(0)
            val pid = guided[step].first
            prefs.edit().putInt("total:$pid", (prefs.getInt("total:$pid", 0) - 1).coerceAtLeast(0)).apply()
        }
        Haptics.tick(ctx, haptics)
        save()
    }

    fun reset() { count = 0; step = 0; rounds = 0; finished = false; save() }

    fun setTarget(t: Int) {
        target = t; count = 0
        prefs.edit().putInt("target:$sel", t).apply()
        save()
    }

    if (customOpen) {
        AlertDialog(
            onDismissRequest = { customOpen = false },
            title = { Text("Custom target") },
            text = {
                TextField(
                    value = customText, onValueChange = { v -> customText = v.filter { it.isDigit() }.take(6) }, singleLine = true,
                    placeholder = { Text("e.g. 300") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = customText.toIntOrNull() ?: 0
                    if (t > 0) setTarget(t)
                    customOpen = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { customOpen = false }) { Text("Cancel") } },
        )
    }

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 16.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("After prayer", isGuided) { sel = AFTER; prefs.edit().putString("sel", AFTER).apply() }
            zikrs.forEach { z -> Chip(z.name, sel == z.id) { sel = z.id; prefs.edit().putString("sel", z.id).apply() } }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isGuided) {
                Eyebrow("AFTER PRAYER · STEP ${step + 1} OF ${guided.size}")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    guided.forEachIndexed { i, _ ->
                        Box(
                            Modifier.size(if (i == step) 10.dp else 7.dp).clip(CircleShape)
                                .background(if (i <= step) p.accent else p.line),
                        )
                    }
                }
            }
            if (cur.arabic.isNotBlank()) Text(cur.arabic, color = p.text, fontSize = 32.sp, lineHeight = 52.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center)
            Text(cur.name, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Body(cur.meaning, muted = true, size = 13)

            if (finished) {
                Text("100 complete. Alhamdulillah.", color = p.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 40.dp))
            } else {
                val shown = if (target > 0) target else 100
                val shownCount = if (target > 0) count else count % 100
                TapRing(shownCount, shown, if (target > 0) "of $target" else "$count total", 250.dp) { tap() }
            }

            if (!isGuided && cur.id != "free") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Body("Target", Modifier.padding(top = 8.dp, end = 4.dp), muted = true, size = 13)
                    targets.forEach { t -> Chip("$t", target == t) { setTarget(t) } }
                    Chip(if (target in targets) "Custom" else "$target", target !in targets) { customText = ""; customOpen = true }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Undo", false) { undo() }
                Chip("Reset", false) { reset() }
            }
            val note = buildString {
                if (!isGuided && rounds > 0) append("Rounds: $rounds  ·  ")
                append("All-time ${cur.name}: $lifetime")
            }
            Body(note, muted = true, size = 12)
        }
    }
}

/** Kept for callers that still open the counter on its own; the Adhkar tab already contains it. */
@Composable
fun TasbeehScreen(vm: AppVm, s: UserSettings, back: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Tasbeeh", back)
        TasbeehPane(s.haptics, Modifier.weight(1f))
    }
}
