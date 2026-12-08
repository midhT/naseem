package app.naseem.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Keys
import app.naseem.data.UserSettings
import java.io.File
import java.time.LocalTime

/** Time-of-day wording for the greeting line. */
fun dayPart(hour: Int): String = when (hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..20 -> "Good evening"
    else -> "Good night"
}

fun salam(name: String): String = if (name.isBlank()) "Assalamu alaikum" else "Assalamu alaikum, ${name.trim()}"

private fun photoFile(ctx: android.content.Context) = File(ctx.filesDir, "profile.jpg")

/** Reads the picked image, centre-crops it to a square no bigger than 512 px and stores it privately in the app's own storage. */
private fun savePhoto(ctx: android.content.Context, uri: Uri): Boolean = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
    val side = minOf(bmp.width, bmp.height)
    val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
    val out = if (side > 512) Bitmap.createScaledBitmap(square, 512, 512, true) else square
    photoFile(ctx).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    true
}.getOrDefault(false)

/** The profile picture if there is one, otherwise the Arabic letter nūn, as in the web app's brand mark. */
@Composable
fun Avatar(s: UserSettings, size: Dp, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val bmp = remember(s.photo) { if (s.photo > 0L) runCatching { BitmapFactory.decodeFile(photoFile(ctx).path) }.getOrNull() else null }
    var m = modifier.size(size).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m.background(p.surface2), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(), "Profile picture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text("ن", color = p.text, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Top bar of Home: your picture on the left (opens Settings), the Naseem mark and name centred, and a light/dark switch on the right.
 */
@Composable
fun BrandHeader(s: UserSettings, vm: AppVm, onProfile: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth().height(44.dp)) {
        Avatar(s, 40.dp, Modifier.align(Alignment.CenterStart), onClick = onProfile)
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF050505)), contentAlignment = Alignment.Center) {
                Image(painterResource(app.naseem.R.drawable.ic_launcher_fg), null, Modifier.size(40.dp), contentScale = ContentScale.Crop)
            }
            Text("NASEEM", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        }
        Box(
            Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).border(BorderStroke(1.dp, p.line), CircleShape)
                .clickable { vm.edit { it[Keys.THEME] = if (p.dark) 2 else 1 } },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(if (p.dark) androidx.compose.material.icons.Icons.Rounded.LightMode else androidx.compose.material.icons.Icons.Rounded.DarkMode, if (p.dark) "Switch to light theme" else "Switch to dark theme", tint = p.text, modifier = Modifier.size(20.dp))
        }
    }
}

/** Picker + save. Returns a function that opens the system photo picker. */
@Composable
fun rememberPhotoPicker(vm: AppVm): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && savePhoto(ctx.applicationContext, uri)) vm.edit { it[Keys.PHOTO] = System.currentTimeMillis() }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** Keeps its own text while you type and saves a moment after you stop, so the saved value never fights the cursor. */
@Composable
fun NameField(initial: String, onCommit: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "Your name") {
    val p = LocalPalette.current
    var text by rememberSaveable { mutableStateOf(initial) }
    LaunchedEffect(text) {
        if (text != initial) { kotlinx.coroutines.delay(500); onCommit(text.trim()) }
    }
    BasicTextField(
        value = text, onValueChange = { if (it.length <= 40) text = it }, singleLine = true,
        textStyle = TextStyle(color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(p.accent),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) Text(hint, color = p.muted, fontSize = 18.sp)
                inner()
            }
        },
    )
}

/** Who you are: picture, name and the greeting. Sits at the top of Settings, which is where everything personal now lives. */
@Composable
fun ProfileCard(vm: AppVm, s: UserSettings) {
    val p = LocalPalette.current
    val pick = rememberPhotoPicker(vm)
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(s, 96.dp, onClick = pick)
            Text(if (s.photo > 0) "Change picture" else "Add a picture", color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = pick).padding(4.dp))
            Text(salam(s.name), color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Body(dayPart(LocalTime.now().hour), muted = true, size = 14)
            NameField(s.name, { v -> vm.edit { it[Keys.NAME] = v } })
        }
    }
}

/** First-run setup: welcome, name and picture, notifications, location, calculation and look, done. Everything can be skipped and changed later in Settings. */
@Composable
fun Onboarding(vm: AppVm, s: UserSettings, finish: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = 5
    val pick = rememberPhotoPicker(vm)
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            // the five fard prayers: Fajr, Dhuhr, Asr, Maghrib, Isha
            vm.edit { it[Keys.NOTIFY] = (1 shl 0) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 5) }
            note = "Reminders are on for the five prayers. You can change this in Settings."
        } else note = "Notifications are off. You can turn them on later in Settings."
    }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            busy = true
            vm.useDeviceLocation(ctx) { err -> busy = false; note = err }
        } else note = "Location permission was not granted. You can search for your city in Settings."
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(last + 1) { i -> Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(if (i <= step) p.accent else p.line)) }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (step) {
                    0 -> {
                        Box(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(p.text), contentAlignment = Alignment.Center) { Text("ن", color = p.bg, fontSize = 52.sp, fontWeight = FontWeight.Bold) }
                        Text("Assalamu alaikum", color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("Welcome. Bismillah.", color = p.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Body("Naseem means a gentle breeze. It is a quiet daily companion: accurate prayer times from your location, the Quran with recitation, adhkar, Tasbeeh and Qibla. Setup takes a minute and everything can be skipped.", muted = true)
                    }
                    1 -> {
                        Text("What should we call you?", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Avatar(s, 120.dp, onClick = pick)
                        PillButton(if (s.photo > 0) "Change picture" else "Choose a picture", filled = false, onClick = pick)
                        NameField(s.name, { v -> vm.edit { it[Keys.NAME] = v } })
                        Body("We’ll greet you the way a friend would. Your name and picture never leave this phone.", muted = true, size = 13)
                    }
                    2 -> {
                        Text(if (s.name.isBlank()) "Prayer reminders" else "${s.name.trim()}, shall we remind you?", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Body("Allow notifications so Naseem can tell you when each prayer begins. No sound is played, and you choose which prayers in Settings.", muted = true)
                        PillButton("Allow notifications") {
                            if (android.os.Build.VERSION.SDK_INT >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else { vm.edit { it[Keys.NOTIFY] = (1 shl 0) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 5) }; note = "Reminders are on for the five prayers." }
                        }
                    }
                    3 -> {
                        Text("Where are you?", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Body("Prayer times and the Qibla direction are calculated on your phone from your location, so they work anywhere and offline.", muted = true)
                        if (s.place != null) Body("Location set: ${s.place.name}", size = 15)
                        PillButton(if (busy) "Finding you…" else "Use my location") {
                            val has = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (has) { busy = true; vm.useDeviceLocation(ctx) { err -> busy = false; note = err } }
                            else locLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                        Body("To type a city instead, skip this and use Settings afterwards.", muted = true, size = 13)
                    }
                    4 -> {
                        Text("Calculation and look", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Eyebrow("Asr time")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Earlier (Standard)", !s.hanafi) { vm.edit { it[Keys.HANAFI] = false } }
                            Chip("Later (Hanafi)", s.hanafi) { vm.edit { it[Keys.HANAFI] = true } }
                        }
                        Eyebrow("Theme")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("System", "Dark", "Light").forEachIndexed { i, n -> Chip(n, s.theme == i) { vm.edit { it[Keys.THEME] = i } } }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("AMOLED black", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Switch(checked = s.amoled, onCheckedChange = { v -> vm.edit { it[Keys.AMOLED] = v } })
                        }
                        Body("The calculation method is chosen automatically for your location; change it in Settings.", muted = true, size = 13)
                    }
                    else -> {
                        Text(if (s.name.isBlank()) "You're all set" else "You're all set, ${s.name.trim()}", color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Body("May your prayers be accepted. Times are a calculation, not a ruling, so check them against your local authority. Everything here can be changed in Settings from your picture on the home screen.", muted = true)
                    }
                }
                note?.let { Body(it, muted = true, size = 13) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) PillButton("Back", filled = false) { note = null; step-- } else Box(Modifier.width(1.dp))
                Box(Modifier.weight(1f))
                if (step in 1..4) Text("Skip", color = p.muted, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { note = null; step++ }.padding(14.dp))
                PillButton(if (step == last) "Start" else "Next") { if (step == last) finish() else { note = null; step++ } }
            }
        }
    }
}
