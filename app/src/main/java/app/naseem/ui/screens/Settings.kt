package app.naseem.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import app.naseem.AppVm
import app.naseem.core.Methods
import app.naseem.core.Place
import app.naseem.core.Prayer
import app.naseem.data.Keys
import app.naseem.data.UserSettings
import app.naseem.location.Locator
import app.naseem.ui.AccentNames
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import app.naseem.ui.palette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppVm, s: UserSettings, startPage: String = "", back: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startPage) }
    val reciters by vm.reciters.collectAsState()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun search() {
        if (query.trim().length < 2) return
        busy = true; status = null
        scope.launch {
            val r = runCatching { Locator.search(query) }
            busy = false
            r.onSuccess { results = it; status = if (it.isEmpty()) "No place found. Try another spelling." else null }
            r.onFailure { status = "Search needs an internet connection." }
        }
    }

    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { g ->
        if (g.values.any { it }) {
            busy = true; status = "Finding your position…"
            vm.useDeviceLocation(ctx) { err -> busy = false; status = err }
        } else status = "Location permission denied. You can search for a city instead."
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun toggleNotify(i: Int, on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.edit { it[Keys.NOTIFY] = if (on) s.notify or (1 shl i) else s.notify and (1 shl i).inv() }
    }

    Column(Modifier.fillMaxSize()) {
        val titles = mapOf("loc" to "Location", "calc" to "Prayer calculation", "remind" to "Reminders", "look" to "Appearance", "recite" to "Recitation", "about" to "About")
        TopBar(titles[page] ?: "Settings") { if (page.isEmpty() || startPage.isNotEmpty()) back() else page = "" }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp + app.naseem.ui.LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(18.dp)) {

            if (page.isEmpty()) {
                app.naseem.ui.ProfileCard(vm, s)
                val place = s.place?.name ?: "Not set"
                val rec = reciters.firstOrNull { it.id == s.reciterId }?.name ?: "Mishari Rashid al-`Afasy"
                val look = listOf("System", "Dark", "Light").getOrElse(s.theme) { "System" } + (if (s.amoled) " · AMOLED" else "") + " · " + AccentNames.getOrElse(s.accent) { "" }
                val on = Prayer.entries.count { s.notify and (1 shl it.ordinal) != 0 }
                MenuRow("Location", place) { page = "loc" }
                MenuRow("Prayer calculation", "Method, Asr, fine-tune, Hijri date") { page = "calc" }
                MenuRow("Reminders", (if (on == 0) "Prayers off" else "$on of ${Prayer.entries.size} prayers") + (if (s.occasionNotify and 3 != 0) " · occasions on" else "")) { page = "remind" }
                MenuRow("Appearance", look) { page = "look" }
                MenuRow("Recitation", rec) { page = "recite" }
                MenuRow("About", "Open source, data sources") { page = "about" }
            }
            if (page == "loc") Section("Location") {
                Body(s.place?.let { "${it.name}\n${"%.3f".format(it.lat)}°, ${"%.3f".format(it.lng)}° · ${it.zoneId}" + (if (it.elevation > 1) " · ${it.elevation.toInt()} m" else "") } ?: "Not set", muted = s.place == null)
                PillButton(if (busy) "Please wait…" else "Use my current location") {
                    if (busy) return@PillButton
                    val fine = ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) { busy = true; status = "Finding your position…"; vm.useDeviceLocation(ctx) { err -> busy = false; status = err } }
                    else locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                TextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search any city in the world") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    colors = TextFieldDefaults.colors(focusedContainerColor = p.surface2, unfocusedContainerColor = p.surface2, focusedTextColor = p.text, unfocusedTextColor = p.text, focusedIndicatorColor = p.accent, unfocusedIndicatorColor = p.line),
                    modifier = Modifier.fillMaxWidth(),
                )
                PillButton("Search", filled = false) { search() }
                status?.let { Body(it, muted = true, size = 13) }
                results.forEach { r ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).clickable { vm.setPlace(r); results = emptyList(); query = ""; status = "Location set." }.padding(12.dp)) {
                        Column { Text(r.name, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp); Body("${r.zoneId}${if (r.elevation > 1) " · ${r.elevation.toInt()} m" else ""}", muted = true, size = 12) }
                    }
                }
            }

            if (page == "calc") Section("Calculation method") {
                Body("Automatic picks a method for your coordinates. It is a starting point; choose the method your local mosque or authority follows.", muted = true, size = 13)
                ChipRow {
                    Chip("Automatic", s.method < 0) { vm.edit { it[Keys.METHOD] = -1 } }
                    Methods.names.forEachIndexed { i, n -> Chip(n, s.method == i) { vm.edit { it[Keys.METHOD] = i } } }
                }
                val shown = s.place?.let { Methods.resolve(s.method, it) } ?: s.method.takeIf { it >= 0 }
                if (shown != null) Body("${Methods.names[shown]} — ${Methods.angles[shown]}${if (s.method < 0) " (automatic)" else ""}", size = 13)
                Eyebrow("Asr")
                ChipRow { Chip("Standard (Shafi‘i, Maliki, Hanbali)", !s.hanafi) { vm.edit { it[Keys.HANAFI] = false } }; Chip("Hanafi", s.hanafi) { vm.edit { it[Keys.HANAFI] = true } } }
                Eyebrow("Far north / far south")
                ChipRow {
                    listOf("By latitude", "None", "Middle of night", "One seventh", "Angle based").forEachIndexed { i, n ->
                        Chip(n, s.highLat == i - 1) { vm.edit { it[Keys.HIGH_LAT] = i - 1 } }
                    }
                }
            }

            if (page == "calc") Section("Fine-tune (minutes)") {
                Body("Add or subtract minutes for each time, for example to match a local timetable.", muted = true, size = 13)
                Prayer.entries.forEach { pr ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(pr.label, color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Stepper(s.adjust[pr.ordinal], -30, 30) { v -> vm.edit { it[Keys.ADJUST] = s.adjust.toMutableList().also { l -> l[pr.ordinal] = v }.joinToString(",") } }
                    }
                }
            }

            if (page == "calc") Section("Hijri date") {
                Body("Shift the Hijri date by whole days to match your local moon sighting.", muted = true, size = 13)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Day offset", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Stepper(s.hijriOffset, -2, 2) { v -> vm.edit { it[Keys.HIJRI_OFFSET] = v } }
                }
            }

            if (page == "remind") Section("Reminders") {
                Body("A notification when the time begins. No audio is played in this version.", muted = true, size = 13)
                Prayer.entries.forEach { pr ->
                    val on = s.notify and (1 shl pr.ordinal) != 0
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(pr.label, color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        app.naseem.ui.NaseemSwitch(s.glassUi, checked = on, onCheckedChange = { toggleNotify(pr.ordinal, it) })
                    }
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    Body("For on-the-minute delivery, allow “Alarms & reminders” for this app.", muted = true, size = 12)
                    PillButton("Open alarm permission", filled = false) {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }

            if (page == "remind") Section("Islamic occasions") {
                Body("A notification for dates in the Hijri calendar: Eids, births and martyrdoms of the Ahlul Bayt, Laylat al-Qadr and more.", muted = true, size = 13)
                val modes = s.occasionNotify and 3
                fun setModes(bit: Int, on: Boolean) {
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                    vm.edit { it[Keys.OCC_NOTIFY] = if (on) modes or bit else modes and bit.inv() }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("On the morning (8:00)", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = modes and 1 != 0, onCheckedChange = { setModes(1, it) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("The evening before (20:00)", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = modes and 2 != 0, onCheckedChange = { setModes(2, it) })
                }
                Eyebrow("Which occasions")
                ChipRow {
                    listOf(1 to "Celebrations", 2 to "Commemorations", 4 to "Other").forEach { (bit, n) ->
                        Chip(n, s.occasionKinds and bit != 0) { vm.edit { it[Keys.OCC_KINDS] = s.occasionKinds xor bit } }
                    }
                }
            }

            if (page == "look") Section("Appearance") {
                Eyebrow("Theme")
                ChipRow { listOf("System", "Dark", "Light").forEachIndexed { i, n -> Chip(n, s.theme == i) { vm.edit { it[Keys.THEME] = i } } } }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AMOLED black", color = p.text, fontWeight = FontWeight.Bold)
                        Body("True black in dark mode, so OLED screens switch pixels off. Turn off for a softer graphite on LCD screens.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.amoled, onCheckedChange = { v -> vm.edit { it[Keys.AMOLED] = v } })
                }
                Eyebrow("Accent")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentNames.forEachIndexed { i, n ->
                        val c = palette(p.dark, i, s.amoled, s.accentHue).accent
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(c)
                                .border(BorderStroke(if (s.accent == i) 3.dp else 1.dp, if (s.accent == i) p.text else p.line), CircleShape)
                                .clickable { vm.edit { it[Keys.ACCENT] = i } },
                        )
                    }
                }
                Body(AccentNames.getOrElse(s.accent) { "" }, muted = true, size = 12)
                if (s.accent == 5) {
                    Body("Hue", muted = true, size = 12)
                    app.naseem.ui.NaseemSlider(s.glassUi, s.accentHue.toFloat(), { v -> vm.edit { it[Keys.ACCENT_HUE] = v.toInt() } }, 0f..359f)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Liquid glass controls", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Glass thumbs on switches and the hue slider. Off uses the standard controls.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.glassUi, onCheckedChange = { v -> vm.edit { it[Keys.GLASS_UI] = v } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Liquid Tabs navigation", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Glass capsule bar with a draggable lens; collapses to a round button while you scroll. Off uses the classic bar.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.liquidTabs, onCheckedChange = { v -> vm.edit { it[Keys.LIQUID_TABS] = v } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Performance mode", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Turns off live glass, blur, lens effects and background motion. Solid surfaces everywhere; same layout. Best on older phones or to save battery.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.performanceMode, onCheckedChange = { v -> vm.edit { it[Keys.PERF_MODE] = v } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("iOS style", color = p.text, fontWeight = FontWeight.Bold)
                        Body("Apple-style greys, rounder cards, capsule buttons, press-scale on every control, thinner icons and glass switches and sliders.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.iosUi, onCheckedChange = { v -> vm.edit { it[Keys.IOS_UI] = v } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Haptic feedback", color = p.text, fontWeight = FontWeight.Bold)
                        Body("A short tick on each Tasbeeh and Adhkar count.", muted = true, size = 12)
                    }
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.haptics, onCheckedChange = { v -> vm.edit { it[Keys.HAPTICS] = v } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("24-hour clock", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    app.naseem.ui.NaseemSwitch(s.glassUi, checked = s.use24, onCheckedChange = { v -> vm.edit { it[Keys.USE24] = v } })
                }
            }

            if (page == "recite") Section("Reciter") {
                Body("Used for the player and the Quran reader. Word-by-word highlighting follows the recitation timings Quran.com publishes for the reciter; if a surah has none, the player says so.", muted = true, size = 13)
                if (reciters.isEmpty()) Body("Loading reciters… (needs internet the first time)", muted = true, size = 13)
                reciters.forEach { rc ->
                    val sel = rc.id == s.reciterId
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.edit { it[Keys.RECITER_ID] = rc.id }; if (vm.player.active) vm.player.changeReciter(rc) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(rc.name, color = if (sel) p.accent else p.text, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                        if (sel) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (page == "about") Section("About") {
                Body("Naseem is free and open source, and not for sale. Prayer times are computed on your device by a Rust core (no internet needed). The internet is used only to search cities (Open-Meteo), and to fetch Quran text (alquran.cloud) and recitation audio and timings (Quran.com). The player and wavy seek bar are adapted from LastWave (GPL-3.0).", size = 13)
                Body("Prayer times are a calculation, not a ruling. Check them against your local authority.", muted = true, size = 12)
            }
            if (page == "about") Section("Credits") {
                Body("Built with love by Mir Midhat ul Ahad.", size = 14)
                Body("Player, wavy seek bar and app chrome: LastWave by Clash Projects (GPL-3.0).", size = 13)
                Body("Liquid glass shader: liquid by FletchMcKee (Apache-2.0).", size = 13)
                Body("Quran text, translations, tafsir, word-by-word, search, recitations and timings: Quran.com and alquran.cloud.", size = 13)
                Body("Hadith: HadeethEnc. Naseem grew out of the original Naseem web app.", size = 13)
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    app.naseem.ui.FlatCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Body(subtitle, muted = true, size = 13)
            }
            Text("›", color = p.muted, fontSize = 24.sp)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(title)
        app.naseem.ui.FlatCard(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = { content() }) }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("−", false) { if (value > min) onChange(value - 1) }
        Text(if (value > 0) "+$value" else "$value", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
        Chip("+", false) { if (value < max) onChange(value + 1) }
    }
}
