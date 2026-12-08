package app.naseem.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Content
import app.naseem.data.Dhikr
import app.naseem.data.DhikrGroup
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.Haptics
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Per-day progress for every routine, kept in SharedPreferences. The streak rule is the original app's:
 * a day counts only when BOTH the morning and the evening routine were completed. Completion credit is never
 * taken back by "Start over", so a finished day cannot flap.
 */
private object AdhkarStore {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("naseem_adhkar", Context.MODE_PRIVATE)
    fun today(): String = LocalDate.now().toString()

    fun loadProgress(ctx: Context, day: String, group: String): Map<String, Int> {
        val raw = prefs(ctx).getString("p:$day:$group", "") ?: ""
        val out = HashMap<String, Int>()
        raw.split(';').forEach { kv ->
            val i = kv.indexOf('=')
            if (i > 0) kv.substring(i + 1).toIntOrNull()?.let { out[kv.substring(0, i)] = it }
        }
        return out
    }

    fun loadLog(ctx: Context, day: String, group: String): List<String> =
        (prefs(ctx).getString("l:$day:$group", "") ?: "").split(',').filter { it.isNotBlank() }

    fun isDone(ctx: Context, day: String, group: String): Boolean = prefs(ctx).getBoolean("done:$day:$group", false)
    fun hasCredit(ctx: Context, day: String, group: String): Boolean = prefs(ctx).getBoolean("credit:$day:$group", false)

    fun save(ctx: Context, day: String, group: String, progress: Map<String, Int>, log: List<String>, done: Boolean) {
        val e = prefs(ctx).edit()
        e.putString("p:$day:$group", progress.entries.joinToString(";") { "${it.key}=${it.value}" })
        e.putString("l:$day:$group", log.joinToString(","))
        e.putBoolean("done:$day:$group", done)
        if (done) e.putBoolean("credit:$day:$group", true)
        e.apply()
    }

    private fun qualifies(ctx: Context, day: LocalDate): Boolean =
        hasCredit(ctx, day.toString(), "morning") && hasCredit(ctx, day.toString(), "evening")

    /** (current, best). Today may still be in progress, so the run stays alive through yesterday. */
    fun streak(ctx: Context): Pair<Int, Int> {
        val today = LocalDate.now()
        var d = if (qualifies(ctx, today)) today else today.minusDays(1)
        var cur = 0
        while (qualifies(ctx, d)) { cur++; d = d.minusDays(1) }
        val p = prefs(ctx)
        val best = maxOf(p.getInt("best", 0), cur)
        if (best != p.getInt("best", 0)) p.edit().putInt("best", best).apply()
        return cur to best
    }

    /** (counts done, counts total) for one routine today. */
    fun summary(ctx: Context, day: String, g: DhikrGroup): Pair<Int, Int> {
        val prog = loadProgress(ctx, day, g.id)
        val done = isDone(ctx, day, g.id)
        var a = 0
        var b = 0
        g.items.forEach { b += it.count; a += if (done) it.count else minOf(prog[it.id] ?: 0, it.count) }
        return a to b
    }
}

@Composable
private fun Bar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(p.accent))
    }
}

@Composable
fun AdhkarScreen(haptics: Boolean = true) {
    val ctx = LocalContext.current
    val groups = remember { Content.adhkar(ctx) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val g = groups.firstOrNull { it.id == openId }
    if (g != null) {
        BackHandler { openId = null; refresh++ }
        Session(g, haptics) { openId = null; refresh++ }
        return
    }
    val p = LocalPalette.current
    val day = AdhkarStore.today()
    val streak = remember(refresh) { AdhkarStore.streak(ctx) }
    val core = groups.filter { it.id == "morning" || it.id == "evening" }
    val rest = groups.filter { it.id != "morning" && it.id != "evening" }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp + LocalBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Eyebrow("A MOMENT OF REMEMBRANCE")
                Heading("Adhkar")
            }
        }
        item {
            FlatCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${streak.first} day streak", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Body("Best ${streak.second} days · a day counts when you complete both morning and evening", muted = true, size = 12)
                    }
                }
            }
        }
        item { Eyebrow("TODAY") }
        itemsIndexed(core, key = { _, it -> it.id }) { _, grp ->
            val (a, b) = remember(refresh, grp.id) { AdhkarStore.summary(ctx, day, grp) }
            val complete = b > 0 && a >= b
            FlatCard(Modifier.fillMaxWidth(), onClick = { openId = grp.id }, padding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (grp.id == "morning") "Morning adhkar" else "Evening adhkar", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Body(if (grp.id == "morning") "Start with remembrance" else "End with remembrance", muted = true, size = 13)
                        }
                        Text(if (complete) "Done ✓" else if (a == 0) "Not started" else "$a / $b", color = if (complete) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Bar(if (b == 0) 0f else a.toFloat() / b)
                }
            }
        }
        item { Eyebrow("LIBRARY") }
        itemsIndexed(rest, key = { _, it -> it.id }) { _, grp ->
            val (a, b) = remember(refresh, grp.id) { AdhkarStore.summary(ctx, day, grp) }
            FlatCard(Modifier.fillMaxWidth(), onClick = { openId = grp.id }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(grp.title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Body("${grp.items.size} supplications" + if (a > 0) " · ${if (a >= b) "done today" else "$a of $b counted"}" else "", muted = true, size = 12)
                    }
                    Text("›", color = p.muted, fontSize = 22.sp)
                }
            }
        }
        item {
            Body("Texts and references are entered from standard collections. Entries marked “to be verified” have not yet been checked against a printed source.", muted = true, size = 12)
        }
    }
}

@Composable
private fun Session(g: DhikrGroup, haptics: Boolean, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val day = remember { AdhkarStore.today() }
    val progress = remember(g.id) { mutableStateMapOf<String, Int>().also { it.putAll(AdhkarStore.loadProgress(ctx, day, g.id)) } }
    val log = remember(g.id) { mutableStateListOf<String>().also { it.addAll(AdhkarStore.loadLog(ctx, day, g.id)) } }
    var done by remember(g.id) { mutableStateOf(AdhkarStore.isDone(ctx, day, g.id)) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    fun persist() = AdhkarStore.save(ctx, day, g.id, progress, log, done)
    fun countOf(d: Dhikr): Int = if (done) d.count else minOf(progress[d.id] ?: 0, d.count)

    fun tap(index: Int, d: Dhikr) {
        if (done) return
        val cur = progress[d.id] ?: 0
        if (cur >= d.count) return
        progress[d.id] = cur + 1
        log.add(d.id)
        val itemFinished = cur + 1 >= d.count
        val all = g.items.all { (progress[it.id] ?: 0) >= it.count }
        if (all) done = true
        persist()
        if (itemFinished) Haptics.done(ctx, haptics) else Haptics.tick(ctx, haptics)
        if (itemFinished && !all) {
            val next = g.items.indexOfFirst { (progress[it.id] ?: 0) < it.count }
            if (next >= 0 && next != index) scope.launch { listState.animateScrollToItem(next) }
        }
    }

    fun undo() {
        if (done || log.isEmpty()) return
        val id = log.removeAt(log.lastIndex)
        val n = (progress[id] ?: 0) - 1
        if (n <= 0) progress.remove(id) else progress[id] = n
        persist()
        Haptics.tick(ctx, haptics)
    }

    fun startOver() {
        progress.clear(); log.clear(); done = false
        persist()
    }

    BackHandler { close() }
    var counted = 0
    var total = 0
    g.items.forEach { total += it.count; counted += countOf(it) }
    val itemsDone = g.items.count { countOf(it) >= it.count }

    Column(Modifier.fillMaxSize()) {
        TopBar(g.title, close)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(if (total == 0) 0f else counted.toFloat() / total)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Body("$itemsDone of ${g.items.size} supplications", Modifier.weight(1f), muted = true, size = 13)
                if (!done) Text(
                    "Undo last count", color = if (log.isEmpty()) p.muted.copy(alpha = 0.5f) else p.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = log.isNotEmpty()) { undo() }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            if (done) {
                FlatCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("✓ Alhamdulillah", color = p.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Body("You completed this routine. It counts for today.", muted = true, size = 13)
                        PillButton("Start over", filled = false) { startOver() }
                    }
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(g.items, key = { _, it -> it.id }) { index, d ->
                val n = countOf(d)
                val finished = n >= d.count
                FlatCard(Modifier.fillMaxWidth().alpha(if (finished) 0.6f else 1f), onClick = { tap(index, d) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(d.title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            CountRing(n, d.count)
                        }
                        Text(d.arabic, color = p.text, fontSize = 24.sp, lineHeight = 46.sp, textAlign = TextAlign.End, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                        if (d.meaning.isNotBlank()) Body(d.meaning, muted = true, size = 14)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (d.source.isNotBlank()) Box(Modifier.weight(1f)) { Eyebrow(d.source) }
                            if (!d.verified) Text(
                                "to be verified", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A progress ring with the running count inside; a tick when the dhikr is complete. */
@Composable
private fun CountRing(n: Int, total: Int) {
    val p = LocalPalette.current
    val frac = if (total <= 0) 0f else (n.toFloat() / total).coerceIn(0f, 1f)
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(48.dp)) {
            val w = 4.dp.toPx()
            val inset = w / 2
            val d = Size(size.width - w, size.height - w)
            drawArc(color = p.line, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = d, style = Stroke(w))
            if (frac > 0f) drawArc(color = p.accent, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false, topLeft = Offset(inset, inset), size = d, style = Stroke(w, cap = StrokeCap.Round))
        }
        if (n >= total) Text("✓", color = p.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        else Text(if (total == 1) "1" else "$n", color = p.text, fontSize = if (n >= 100) 11.sp else 14.sp, fontWeight = FontWeight.Bold)
    }
}
