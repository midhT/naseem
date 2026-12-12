package app.naseem.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import app.naseem.data.Ayah
import app.naseem.data.Hifz
import app.naseem.data.HifzItem
import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.Haptics
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import java.time.LocalDate

private data class QItem(val s: Int, val a: Int, val retry: Boolean)

private class ReviewSession(first: List<QItem>) {
    val queue = mutableStateListOf<QItem>().also { it.addAll(first) }
    val total = first.size
    var pos by mutableIntStateOf(0)
    var remembered by mutableIntStateOf(0)
    var again by mutableIntStateOf(0)
}

private fun markerDigits(n: Int): String = n.toString().map { "٠١٢٣٤٥٦٧٨٩"[it - '0'] }.joinToString("")

/**
 * Memorisation: the deck, due counts, and review sessions (recite, hear it, first-word hint, reveal, Not yet / Remembered),
 * the same flow as the web app's Quran Memory. Add ayahs with [AddToMemorySheet].
 */
@Composable
fun MemoryScreen(vm: AppVm, s: UserSettings, repo: QuranRepo, back: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var version by remember { mutableIntStateOf(0) }
    var session by remember { mutableStateOf<ReviewSession?>(null) }
    var names by remember { mutableStateOf<Map<Int, Surah>>(emptyMap()) }
    LaunchedEffect(Unit) { names = runCatching { repo.surahs().associateBy { it.number } }.getOrDefault(emptyMap()) }

    val items = remember(version) { Hifz.all(ctx) }
    val today = LocalDate.now()
    val dueCount = remember(items) { items.count { it.isDue(today) } }
    val strong = remember(items) { items.count { it.box >= 3 } }

    val active = session
    if (active != null) {
        BackHandler { session = null; version++ }
        Review(vm, s, repo, active, names) { session = null; version++ }
        return
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Memory", back)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FlatCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("${items.size}", "In memory")
                        Stat("$dueCount", "Due today")
                        Stat("$strong", "Well known")
                    }
                }
            }
            item {
                val n = minOf(dueCount, 30)
                PillButton(
                    when {
                        dueCount > 0 -> "Review $n ayah${if (n == 1) "" else "s"} now"
                        items.isNotEmpty() -> "Nothing due today"
                        else -> "Review"
                    },
                ) {
                    if (dueCount > 0) {
                        Haptics.tick(ctx, s.haptics)
                        session = ReviewSession(Hifz.due(ctx, today).take(30).map { QItem(it.surah, it.ayah, false) })
                    }
                }
            }
            if (items.isEmpty()) {
                item {
                    Body("Build your list from the reader: open an ayah's actions and choose Memorise. Each ayah comes back for review at growing gaps of 1, 3, 7, 14, 30 and 60 days.", muted = true, size = 14)
                }
            } else {
                val grouped = items.groupBy { it.surah }
                items(grouped.keys.sorted(), key = { it }) { sn ->
                    val rows = grouped[sn].orEmpty()
                    val due = rows.count { it.isDue(today) }
                    FlatCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("$sn. ${names[sn]?.english ?: "Surah $sn"}", color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Body("${ranges(rows)} · ${rows.size} ayah${if (rows.size == 1) "" else "s"}", muted = true, size = 12)
                            }
                            if (due > 0) {
                                Text(
                                    "$due due", color = p.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(p.accent).padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                "Remove", color = p.muted, fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { Hifz.removeSurah(ctx, sn); version++ }.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "1-7, 9" style summary of the ayah numbers held for one surah. */
private fun ranges(rows: List<HifzItem>): String {
    val nums = rows.map { it.ayah }.sorted()
    if (nums.isEmpty()) return ""
    val parts = ArrayList<String>()
    var start = nums[0]; var prev = nums[0]
    for (n in nums.drop(1)) {
        if (n == prev + 1) { prev = n; continue }
        parts += if (start == prev) "$start" else "$start-$prev"
        start = n; prev = n
    }
    parts += if (start == prev) "$start" else "$start-$prev"
    return "Ayah " + parts.joinToString(", ")
}

@Composable
private fun Stat(value: String, label: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Body(label, muted = true, size = 12)
    }
}

@Composable
private fun Review(vm: AppVm, s: UserSettings, repo: QuranRepo, session: ReviewSession, names: Map<Int, Surah>, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    val cache = remember { mutableStateOf<Map<Int, List<Ayah>>>(emptyMap()) }
    val done = session.pos >= session.queue.size

    Column(Modifier.fillMaxSize()) {
        if (done) {
            TopBar("Review complete", close)
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlatCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${session.remembered}", color = p.text, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        Body("of ${session.total} ayah${if (session.total == 1) "" else "s"} recalled", muted = true)
                        if (session.again > 0) Body("${session.again} will come back tomorrow.", muted = true, size = 13)
                    }
                }
                PillButton("Done") { close() }
            }
        } else {
        val item = session.queue[session.pos]
        var revealed by remember(session.pos) { mutableStateOf(false) }
        var hint by remember(session.pos) { mutableStateOf(false) }
        LaunchedEffect(item.s) {
            if (cache.value[item.s] == null) {
                val l = runCatching { repo.ayahs(item.s) }.getOrNull()
                if (l != null) cache.value = cache.value + (item.s to l)
            }
        }
        val list = cache.value[item.s]
        val ayah = list?.firstOrNull { it.number == item.a }
        val name = names[item.s]?.english ?: "Surah ${item.s}"

        TopBar("$name · ${item.s}:${item.a}", close)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("${session.pos + 1} of ${session.queue.size}", muted = true, size = 12)
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow("Recite from memory")
                    Body("Say this ayah aloud, then reveal it to check yourself.", muted = true, size = 14)
                    if (hint) {
                        val first = ayah?.arabic?.trim()?.split(Regex("\\s+"))?.firstOrNull() ?: "—"
                        Text(first, color = p.accent, fontSize = 26.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), style = TextStyle(textDirection = TextDirection.Rtl))
                    }
                    if (revealed) {
                        if (ayah == null) Body("The text needs an internet connection the first time.", muted = true)
                        else {
                            Text(
                                ayah.arabic.trim() + " ﴿" + markerDigits(item.a) + "﴾", color = p.text, fontSize = 28.sp, lineHeight = 52.sp,
                                fontFamily = FontFamily.Serif, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), style = TextStyle(textDirection = TextDirection.Rtl),
                            )
                            if (ayah.translation.isNotBlank()) Body(ayah.translation, muted = true, size = 14)
                        }
                    } else {
                        // the text stays hidden behind a solid cover until you choose to reveal it
                        Box(
                            Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(14.dp)).background(p.surface2).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Body("Hidden", muted = true, size = 14) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Hear it", false) {
                    Haptics.tick(ctx, s.haptics)
                    val total = list?.size ?: names[item.s]?.ayahs ?: item.a
                    vm.player.play(item.s, name, item.a, total, reciter)
                }
                Chip("First word", hint) { Haptics.tick(ctx, s.haptics); hint = true }
            }
            if (!revealed) {
                PillButton("Reveal") { Haptics.tick(ctx, s.haptics); revealed = true }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Not yet", Modifier.weight(1f), filled = false) {
                        Haptics.tick(ctx, s.haptics)
                        Hifz.mark(ctx, "${item.s}:${item.a}", false)
                        if (!item.retry) { session.again++; session.queue.add(QItem(item.s, item.a, true)) }
                        vm.player.stop()
                        session.pos++
                    }
                    PillButton("Remembered", Modifier.weight(1f)) {
                        Haptics.done(ctx, s.haptics)
                        if (!item.retry) Hifz.mark(ctx, "${item.s}:${item.a}", true)
                        session.remembered++
                        vm.player.stop()
                        session.pos++
                    }
                }
            }
        }
        }
    }
}

/** Dialog to add the ayah you are on, the whole surah, or a range, to the memorisation deck. */
@Composable
fun AddToMemorySheet(vm: AppVm, surah: Int, ayah: Int, total: Int, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var from by remember { mutableIntStateOf(ayah.coerceIn(1, total.coerceAtLeast(1))) }
    var to by remember { mutableIntStateOf(ayah.coerceIn(1, total.coerceAtLeast(1))) }
    var note by remember { mutableStateOf<String?>(null) }
    val max = total.coerceAtLeast(1)
    Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add to memory", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Body("Ayahs you add come back for review at growing gaps.", muted = true, size = 13)
            PillButton("This ayah (${ayah})") {
                val n = Hifz.add(ctx, surah, ayah, ayah); note = if (n == 0) "Already in your memory." else "Added."; if (n > 0) onDone()
            }
            PillButton("Whole surah ($max ayahs)", filled = false) {
                val n = Hifz.add(ctx, surah, 1, max); note = if (n == 0) "Already in your memory." else "Added $n ayahs."; if (n > 0) onDone()
            }
            Eyebrow("Range")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Body("From", muted = true, size = 13)
                Chip("−", false) { if (from > 1) from-- }
                Text("$from", color = p.text, fontWeight = FontWeight.Bold)
                Chip("+", false) { if (from < max) { from++; if (to < from) to = from } }
                Body("to", muted = true, size = 13)
                Chip("−", false) { if (to > from) to-- }
                Text("$to", color = p.text, fontWeight = FontWeight.Bold)
                Chip("+", false) { if (to < max) to++ }
            }
            PillButton("Add ayah $from to $to", filled = false) {
                val n = Hifz.add(ctx, surah, from, to); note = if (n == 0) "Already in your memory." else "Added $n ayah${if (n == 1) "" else "s"}."; if (n > 0) onDone()
            }
            note?.let { Body(it, muted = true, size = 13) }
        }
    }
}
