package app.naseem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import app.naseem.ui.FlatCard
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.Content
import app.naseem.data.Dua
import app.naseem.data.Keys
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar
import app.naseem.ui.clock
import app.naseem.ui.countdown
import app.naseem.ui.rememberNow
import java.time.Duration

/** Suhoor (ends at Fajr) and Iftar (Maghrib) for today, a live countdown, and the duas you pick. */
@Composable
fun FastingScreen(vm: AppVm, s: UserSettings, back: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val place = s.place
    Column(Modifier.fillMaxSize()) {
        TopBar("Suhoor & Iftar", back)
        if (place == null) {
            Body("Set your location in Settings to see fasting times.", muted = true, modifier = Modifier.padding(20.dp))
            return@Column
        }
        val now = rememberNow()
        val day by remember(place, s) { derivedStateOf { now.value.withZoneSameInstant(place.zone).toLocalDate() } }
        val times = remember(day, place, s.config) { PrayerEngine.schedule(day, place, s.config) }
        val fajr = times[Prayer.FAJR.ordinal]
        val maghrib = times[Prayer.MAGHRIB.ordinal]
        val suhoor = remember(s.suhoorDuas) { Content.duas(ctx).filter { it.`when` == "suhoor" } }
        val iftar = remember(s.iftarDuas) { Content.duas(ctx).filter { it.`when` == "iftar" } }
        val chosenS = Content.chosenDuas(ctx, "suhoor", s.suhoorDuas)
        val chosenI = Content.chosenDuas(ctx, "iftar", s.iftarDuas)

        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp).let { PaddingValues(it.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), it.calculateTopPadding(), it.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), 20.dp + app.naseem.ui.LocalBottomInset.current) }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column { Eyebrow("Suhoor ends"); Text(clock(fajr, s.use24), color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
                            Column(horizontalAlignment = Alignment.End) { Eyebrow("Iftar"); Text(clock(maghrib, s.use24), color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
                        }
                        val target = when {
                            fajr != null && now.value.isBefore(fajr) -> "Suhoor ends in" to fajr
                            maghrib != null && now.value.isBefore(maghrib) -> "Iftar in" to maghrib
                            else -> null
                        }
                        if (target != null) {
                            val secs by remember(target.second) { derivedStateOf { Duration.between(now.value, target.second).seconds } }
                            Eyebrow(target.first)
                            Text(countdown(secs), color = p.text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Body("Today's fast has ended. May Allah accept it.", muted = true)
                        }
                        Body("Fajr and Maghrib follow your calculation method in Settings. Stop eating at Fajr, break the fast at Maghrib.", muted = true, size = 13)
                    }
                }
            }
            // The dua for the moment comes first: during the day the next thing is Iftar, otherwise Suhoor.
            val iftarFirst = fajr != null && maghrib != null && !now.value.isBefore(fajr) && now.value.isBefore(maghrib)
            val suhoorItem: @Composable () -> Unit = { DuaSection("Suhoor", suhoor, chosenS.map { it.id }.toSet()) { ids -> vm.edit { it[Keys.SUHOOR_DUAS] = ids.joinToString(",") } } }
            val iftarItem: @Composable () -> Unit = { DuaSection("Iftar", iftar, chosenI.map { it.id }.toSet()) { ids -> vm.edit { it[Keys.IFTAR_DUAS] = ids.joinToString(",") } } }
            item { if (iftarFirst) iftarItem() else suhoorItem() }
            item { if (iftarFirst) suhoorItem() else iftarItem() }
            item { Body("The duas marked “On widget” appear on the Suhoor & Iftar widget. Each shows its source and grade.", muted = true, size = 12) }
        }
    }
}

@Composable
private fun DuaSection(title: String, all: List<Dua>, chosen: Set<String>, save: (List<String>) -> Unit) {
    val p = LocalPalette.current
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    // One dua at a time: the first one picked for the widget, or the first one in the list.
    val main = all.firstOrNull { it.id in chosen } ?: all.firstOrNull()
    val more = all.filter { it.id != main?.id }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow("$title dua")
        if (main != null) DuaCard(main, main.id in chosen, all, chosen, save)
        if (more.isNotEmpty()) {
            Text(
                if (expanded) "Hide other duas" else "More duas (${more.size})", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { expanded = !expanded }.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            if (expanded) more.forEach { d -> DuaCard(d, d.id in chosen, all, chosen, save) }
        }
    }
}

@Composable
private fun DuaCard(d: Dua, on: Boolean, all: List<Dua>, chosen: Set<String>, save: (List<String>) -> Unit) {
    val p = LocalPalette.current
    val toggle = {
        val next = if (on) chosen - d.id else chosen + d.id
        if (next.isNotEmpty()) save(all.map { it.id }.filter { it in next })
    }
    FlatCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(d.translit, color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Chip(if (on) "On widget" else "Off widget", on) { toggle() }
            }
            Text(d.arabic, color = p.text, fontSize = 22.sp, lineHeight = 40.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
            Body(d.meaning, muted = true, size = 13)
            Body("${d.source} · ${d.grade}", muted = true, size = 12)
        }
    }
}
