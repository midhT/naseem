package app.naseem.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.naseem.AppVm
import app.naseem.core.Methods
import app.naseem.core.NextInfo
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.Content
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.Hijri
import app.naseem.ui.LiveSkyCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.clock
import app.naseem.ui.countdown
import app.naseem.ui.rememberNow
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(vm: AppVm, s: UserSettings, openSub: (String) -> Unit, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val place = s.place
    val now = rememberNow()
    val next by remember(place, s.config) {
        derivedStateOf { place?.let { PrayerEngine.next(now.value, it, s.config) } }
    }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 10.dp)) {
                Eyebrow(place?.name ?: "Naseem")
                val zone = place?.zone ?: java.time.ZoneId.systemDefault()
                val today by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).toLocalDate() } }
                Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                val h = runCatching { Hijri.of(today, s.hijriOffset).toString() }.getOrDefault("")
                Body(h, muted = true)
            }
        }
        if (place == null) {
            item { SetLocationCard(vm, openSettings) }
        } else {
            item { LiveSkyCard(s, now) }
            item { HeroCard(next, now, s, place.zone.id) }
            item { TimesCard(s, now) }
            item { NightAndMethodCard(s) }
        }
        item {
            val q = remember { Content.quoteOfDay(ctx) }
            GlassCard(Modifier.fillMaxWidth(), onClick = { openSub("quotes") }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Eyebrow("Quote of the day")
                    Text("“${q.text}”", color = p.text, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium)
                    Body("${q.author} · ${q.source}", muted = true, size = 12)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Tasbeeh", false) { openSub("tasbeeh") }
                Chip("Calendar", false) { openSub("calendar") }
                Chip("Suhoor & Iftar", false) { openSub("fasting") }
            }
        }
    }
}

@Composable
private fun SetLocationCard(vm: AppVm, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            busy = true
            vm.useDeviceLocation(ctx) { err -> busy = false; error = err }
        } else error = "Location permission was not granted. You can search for your city instead."
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow("Welcome")
            Text("Where are you?", color = LocalPalette.current.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Body("Prayer times are calculated on your phone from your location and date, so they work anywhere in the world and offline.", muted = true)
            PillButton(if (busy) "Finding you…" else "Use my location") {
                val has = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (has) {
                    busy = true
                    vm.useDeviceLocation(ctx) { err -> busy = false; error = err }
                } else launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
            PillButton("Search for a city", filled = false, onClick = openSettings)
            error?.let { Body(it, muted = true, size = 13) }
        }
    }
}

@Composable
private fun HeroCard(next: NextInfo?, now: State<ZonedDateTime>, s: UserSettings, zoneId: String) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (next == null) {
                Body("Prayer times are not available for this place and date. Try a different high-latitude rule in Settings.", muted = true)
                return@Column
            }
            val local = now.value.withZoneSameInstant(next.at.zone)
            val remaining = Duration.between(local, next.at).seconds
            val total = Duration.between(next.prevAt, next.at).seconds.coerceAtLeast(1)
            val progress = (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
            val friday = next.prayer == Prayer.DHUHR && next.at.dayOfWeek == DayOfWeek.FRIDAY
            Eyebrow("Next prayer")
            Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(250.dp)) {
                    val stroke = 10.dp.toPx()
                    val tl = Offset(stroke / 2, stroke / 2)
                    val sz = Size(size.width - stroke, size.height - stroke)
                    drawArc(p.line, 135f, 270f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    if (progress > 0.003f) drawArc(p.accent, 135f, 270f * progress, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (friday) "Jumu’ah" else next.prayer.label, color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(next.prayer.arabic, color = p.muted, fontSize = 18.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(countdown(remaining), color = p.text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text(clock(next.at, s.use24), color = p.muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TimesCard(s: UserSettings, now: State<ZonedDateTime>) {
    val p = LocalPalette.current
    val place = s.place ?: return
    val zone = place.zone
    val date by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).toLocalDate() } }
    val today = remember(date, place, s.config) { PrayerEngine.schedule(date, place, s.config) }
    val nextPrayer by remember(place, s.config) { derivedStateOf { PrayerEngine.next(now.value, place, s.config)?.prayer } }
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
        Column {
            Prayer.entries.forEach { pr ->
                val on = pr == nextPrayer
                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pr.label, color = if (on) p.accent else p.text, fontSize = 17.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(pr.arabic, color = p.muted, fontSize = 15.sp, modifier = Modifier.padding(end = 16.dp))
                    Text(clock(today[pr.ordinal], s.use24), color = if (on) p.accent else p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun NightAndMethodCard(s: UserSettings) {
    val place = s.place ?: return
    val today = LocalDate.now(place.zone)
    val night = remember(today, place, s.config) { PrayerEngine.night(today, place, s.config) }
    val method = Methods.resolve(s.method, place)
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("Tonight")
            if (night != null) {
                Body("Islamic midnight  ${clock(night.first, s.use24)}")
                Body("Last third of the night begins  ${clock(night.second, s.use24)}")
            }
            Body("Method: ${Methods.names[method]}${if (s.method < 0) " (chosen for your location)" else ""}", muted = true, size = 12)
            Body("Calculated times are an aid; your local mosque timetable is the authority.", muted = true, size = 12)
        }
    }
}
