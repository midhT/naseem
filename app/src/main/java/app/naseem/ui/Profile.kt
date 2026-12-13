package app.naseem.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.imePadding
import kotlinx.coroutines.launch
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import app.naseem.AppVm
import app.naseem.core.Place
import app.naseem.location.Locator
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

private val STAR_SPOTS = listOf(
    .12f to .18f, .27f to .08f, .44f to .16f, .63f to .07f, .78f to .20f, .90f to .09f,
    .07f to .42f, .93f to .44f, .20f to .30f, .70f to .34f, .52f to .30f, .35f to .40f,
)

private fun crescent(c: Offset, r: Float): Path {
    val full = Path().apply { addOval(Rect(Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))) }
    val cut = Path().apply { addOval(Rect(Offset(c.x - r * .62f, c.y - r * 1.12f), Size(2 * r, 2 * r))) }
    return Path.combine(PathOperation.Difference, full, cut)
}

/**
 * The big picture at the top of each onboarding step, drawn with the app's own palette so it follows the theme and accent.
 * kind: 0 welcome, 1 name, 2 notifications, 3 location, 4 prayer settings (Asr shadow), 5 done.
 */
@Composable
private fun HeroScene(kind: Int, hanafi: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val loop = rememberInfiniteTransition(label = "hero")
    val tw by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "tw")
    val shadow by animateFloatAsState(if (hanafi) 2f else 1f, tween(600), label = "shadow")
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.fillMaxWidth().height(196.dp).clip(shape).background(p.surface).border(BorderStroke(1.dp, p.line), shape)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val d = density
            val tau = (2 * PI).toFloat()
            fun stars(count: Int, base: Float) {
                STAR_SPOTS.take(count).forEachIndexed { i, (fx, fy) ->
                    val pulse = .55f + .45f * sin((tw + i * .17f) * tau)
                    drawCircle(p.text.copy(alpha = (base * pulse).coerceIn(0f, 1f)), radius = (if (i % 3 == 0) 1.8f else 1.2f) * d, center = Offset(fx * w, fy * h))
                }
            }
            when (kind) {
                0 -> {
                    stars(12, .8f)
                    drawCircle(p.accent.copy(alpha = .10f), radius = h * .42f, center = Offset(w * .5f, h * .46f))
                    drawCircle(p.accent.copy(alpha = .08f), radius = h * .56f, center = Offset(w * .5f, h * .46f))
                    drawPath(crescent(Offset(w * .5f, h * .46f), h * .26f), p.accent)
                    drawOval(p.surface2, topLeft = Offset(-.2f * w, h * .80f), size = Size(1.4f * w, h * .5f))
                    drawOval(p.line, topLeft = Offset(-.2f * w, h * .80f), size = Size(1.4f * w, h * .5f), style = Stroke(1f * d))
                }
                1 -> {
                    val c = Offset(w * .5f, h * .5f)
                    repeat(3) { i ->
                        val ph = (tw + i / 3f) % 1f
                        drawCircle(p.accent.copy(alpha = (1f - ph) * .35f), radius = h * (.28f + ph * .30f), center = c, style = Stroke(2f * d))
                    }
                    stars(6, .5f)
                }
                2 -> {
                    val c = Offset(w * .5f, h * .52f)
                    val ph = tw
                    drawCircle(p.accent.copy(alpha = .10f), radius = h * .40f, center = c)
                    drawCircle(p.accent.copy(alpha = (1f - ph) * .30f), radius = h * (.30f + ph * .18f), center = c, style = Stroke(2f * d))
                    val swing = sin(tw * tau * 2f) * 12f
                    val bw = h * .17f
                    val bh = h * .20f
                    rotate(swing, pivot = Offset(c.x, c.y - bh)) {
                        val bell = Path().apply {
                            moveTo(c.x - bw, c.y + bh * .55f)
                            cubicTo(c.x - bw, c.y - bh * 1.15f, c.x + bw, c.y - bh * 1.15f, c.x + bw, c.y + bh * .55f)
                            lineTo(c.x + bw * 1.3f, c.y + bh * .80f)
                            lineTo(c.x - bw * 1.3f, c.y + bh * .80f)
                            close()
                        }
                        drawPath(bell, p.accent)
                        drawCircle(p.accent, radius = bw * .22f, center = Offset(c.x, c.y - bh * .92f))
                        drawCircle(p.accent, radius = bw * .26f, center = Offset(c.x, c.y + bh * 1.08f))
                    }
                    drawCircle(p.text, radius = 7f * d, center = Offset(c.x + bw * 1.05f, c.y - bh * .75f))
                    drawCircle(p.surface, radius = 3f * d, center = Offset(c.x + bw * 1.05f, c.y - bh * .75f))
                }
                3 -> {
                    stars(7, .6f)
                    drawPath(crescent(Offset(w * .84f, h * .22f), h * .11f), p.accent)
                    val ground = h * .84f
                    val sil = lerp(p.surface2, p.text, .30f)
                    // the main dome and its hall
                    val cx = w * .5f
                    val dr = h * .27f
                    drawArc(sil, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(cx - dr, ground - h * .22f - dr), size = Size(2 * dr, 2 * dr))
                    drawRect(sil, topLeft = Offset(cx - dr, ground - h * .22f), size = Size(2 * dr, h * .22f))
                    drawLine(sil, Offset(cx, ground - h * .22f - dr), Offset(cx, ground - h * .22f - dr - h * .09f), strokeWidth = 3f * d, cap = StrokeCap.Round)
                    drawCircle(p.accent, radius = 3.5f * d, center = Offset(cx, ground - h * .22f - dr - h * .10f))
                    // two minarets with pointed tops
                    listOf(cx - dr - h * .12f, cx + dr + h * .12f).forEach { mx ->
                        val mw = h * .05f
                        val top = ground - h * .55f
                        drawRect(sil, topLeft = Offset(mx - mw, top), size = Size(2 * mw, ground - top))
                        val cap = Path().apply { moveTo(mx - mw * 1.3f, top); lineTo(mx, top - h * .13f); lineTo(mx + mw * 1.3f, top); close() }
                        drawPath(cap, sil)
                        drawCircle(p.accent.copy(alpha = .35f + .55f * (.5f + .5f * sin(tw * tau))), radius = 2.5f * d, center = Offset(mx, top + h * .08f))
                    }
                    // lit doorway and windows
                    drawArc(p.accent.copy(alpha = .85f), startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(cx - h * .05f, ground - h * .12f - h * .05f), size = Size(h * .10f, h * .10f))
                    drawRect(p.accent.copy(alpha = .85f), topLeft = Offset(cx - h * .05f, ground - h * .12f), size = Size(h * .10f, h * .12f))
                    drawRect(sil, topLeft = Offset(0f, ground), size = Size(w, h - ground))
                }
                4 -> {
                    val ground = h * .82f
                    drawRect(p.surface2, topLeft = Offset(0f, ground), size = Size(w, h - ground))
                    drawLine(p.line, Offset(0f, ground), Offset(w, ground), strokeWidth = 1f * d)
                    val bx = w * .46f
                    val stick = h * .30f
                    val top = Offset(bx, ground - stick)
                    val tip = Offset(bx + stick * shadow, ground)
                    val sun = Offset(top.x + (top.x - tip.x) * .7f, top.y + (top.y - tip.y) * .7f)
                    drawLine(p.accent.copy(alpha = .45f), sun, tip, strokeWidth = 1.5f * d)
                    drawCircle(p.accent.copy(alpha = .16f), radius = h * .17f, center = sun)
                    drawCircle(p.accent, radius = h * .075f, center = sun)
                    repeat(8) { i ->
                        val a = i * tau / 8f + tw * tau * .1f
                        drawLine(p.accent.copy(alpha = .7f), Offset(sun.x + cos(a) * h * .105f, sun.y + sin(a) * h * .105f), Offset(sun.x + cos(a) * h * .14f, sun.y + sin(a) * h * .14f), strokeWidth = 2f * d, cap = StrokeCap.Round)
                    }
                    drawLine(p.text.copy(alpha = .28f), Offset(bx, ground), tip, strokeWidth = 7f * d, cap = StrokeCap.Round)
                    drawLine(p.text, Offset(bx, ground), top, strokeWidth = 4f * d, cap = StrokeCap.Round)
                }
                else -> {
                    val c = Offset(w * .5f, h * .5f)
                    repeat(3) { i ->
                        val ph = (tw + i / 3f) % 1f
                        drawCircle(p.accent.copy(alpha = (1f - ph) * .30f), radius = h * (.22f + ph * .30f), center = c, style = Stroke(2f * d))
                    }
                    drawCircle(p.accent, radius = h * .21f, center = c)
                    val tick = Path().apply {
                        moveTo(c.x - h * .09f, c.y + h * .005f)
                        lineTo(c.x - h * .025f, c.y + h * .07f)
                        lineTo(c.x + h * .10f, c.y - h * .07f)
                    }
                    drawPath(tick, p.onAccent, style = Stroke(width = 7f * d, cap = StrokeCap.Round))
                    for (i in 0 until 6) {
                        val a = i * tau / 6f + tw * tau * .15f
                        val r = h * (.38f + .04f * sin((tw + i * .2f) * tau))
                        val sp = Offset(c.x + cos(a) * r * 1.6f, c.y + sin(a) * r)
                        val arm = (3.5f + (i % 2) * 2f) * d
                        drawLine(p.accent, Offset(sp.x - arm, sp.y), Offset(sp.x + arm, sp.y), strokeWidth = 1.6f * d, cap = StrokeCap.Round)
                        drawLine(p.accent, Offset(sp.x, sp.y - arm), Offset(sp.x, sp.y + arm), strokeWidth = 1.6f * d, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepTitle(text: String) {
    val p = LocalPalette.current
    Text(text, color = p.text, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

/**
 * First-run setup: six short scenes (welcome, name and picture, reminders, location, prayer settings, done). Every step except the
 * first and last can be skipped, and everything can be changed later in Settings.
 */
@Composable
fun Onboarding(vm: AppVm, s: UserSettings, finish: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = 5
    val pick = rememberPhotoPicker(vm)
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val name = s.name.trim()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var cityQuery by remember { mutableStateOf("") }
    var cityResults by remember { mutableStateOf<List<Place>>(emptyList()) }
    fun searchCity() {
        if (cityQuery.trim().length < 2) return
        busy = true; note = null
        scope.launch {
            val r = runCatching { Locator.search(cityQuery) }
            busy = false
            r.onSuccess { cityResults = it; note = if (it.isEmpty()) "No place found. Try another spelling." else null }
            r.onFailure { note = "City search needs an internet connection." }
        }
    }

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
    fun go(to: Int) { Haptics.tick(ctx, s.haptics); note = null; step = to.coerceIn(0, last) }
    /** Skip everything at once. The one thing that cannot be skipped is where you pray from, because prayer times depend on it. */
    fun skipAll() {
        if (s.place != null) { Haptics.done(ctx, s.haptics); finish() }
        else { go(3); note = "Choose where you pray from. Prayer times need a place." }
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(last + 1) { i ->
                    val c by animateColorAsState(if (i <= step) p.accent else p.line, tween(300), label = "seg")
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(c))
                }
            }
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f))
                if (step != 3 && step != last) Text("Skip all", color = p.muted, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).clickable { skipAll() }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (targetState > initialState) (slideInHorizontally(tween(320)) { it / 5 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(220)) { -it / 5 } + fadeOut(tween(160)))
                    else (slideInHorizontally(tween(320)) { -it / 5 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(160)))
                },
                label = "onboarding",
            ) { shown ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (shown) {
                        0 -> {
                            HeroScene(0, s.hanafi)
                            Text("Assalamu alaikum", color = p.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            StepTitle("Welcome to Naseem")
                            Body("Naseem means a gentle breeze. Your quiet companion for prayer times, the Quran, adhkar, Tasbeeh and the Qibla, all calculated right on your phone. Bismillah.", muted = true)
                        }
                        1 -> {
                            HeroScene(1, s.hanafi, Modifier.height(150.dp))
                            StepTitle("What should we call you?")
                            Avatar(s, 104.dp, onClick = pick)
                            PillButton(if (s.photo > 0) "Change picture" else "Add a picture", filled = false, onClick = pick)
                            NameField(s.name, { v -> vm.edit { it[Keys.NAME] = v } })
                            Body("We’ll greet you like a friend would. Your name and picture stay on this phone.", muted = true, size = 13)
                        }
                        2 -> {
                            HeroScene(2, s.hanafi)
                            StepTitle(if (name.isEmpty()) "Shall we remind you?" else "$name, shall we remind you?")
                            Body("A gentle notification when each prayer begins, so the day never runs away from you. No sound, and you choose which prayers in Settings.", muted = true)
                            PillButton("Yes, remind me") {
                                if (android.os.Build.VERSION.SDK_INT >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                else { vm.edit { it[Keys.NOTIFY] = (1 shl 0) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 5) }; note = "Reminders are on for the five prayers." }
                            }
                        }
                        3 -> {
                            HeroScene(3, s.hanafi)
                            StepTitle("Where are you praying from?")
                            Body("Prayer times and the Qibla depend on where you stand. They are worked out on your phone, so they keep working anywhere, even offline.", muted = true)
                            val placeName = s.place?.name
                            if (placeName != null) Text("✓  $placeName", color = p.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            PillButton(if (busy) "Finding you…" else if (placeName != null) "Update my location" else "Use my location") {
                                val has = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (has) { busy = true; vm.useDeviceLocation(ctx) { err -> busy = false; note = err } }
                                else locLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
                            }
                            Body("Or search for your city:", muted = true, size = 13)
                            androidx.compose.foundation.text.BasicTextField(
                                value = cityQuery, onValueChange = { cityQuery = it }, singleLine = true,
                                textStyle = TextStyle(color = p.text, fontSize = 17.sp), cursorBrush = SolidColor(p.accent),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { searchCity() }),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 14.dp),
                                decorationBox = { inner -> if (cityQuery.isEmpty()) Text("Search any city in the world", color = p.muted, fontSize = 17.sp); inner() },
                            )
                            PillButton("Search", filled = false) { searchCity() }
                            cityResults.forEach { r ->
                                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).clickable { vm.setPlace(r); cityResults = emptyList(); cityQuery = ""; note = null }.padding(12.dp)) {
                                    Column { Text(r.name, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp); Body(r.zoneId, muted = true, size = 12) }
                                }
                            }
                        }
                        4 -> {
                            HeroScene(4, s.hanafi)
                            StepTitle("Make it yours")
                            Body(if (s.hanafi) "Hanafi: Asr begins when a shadow is twice the object’s height, so it comes later." else "Standard: Asr begins when a shadow equals the object’s height, so it comes earlier.", muted = true, size = 14)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Standard", !s.hanafi) { vm.edit { it[Keys.HANAFI] = false } }
                                Chip("Hanafi", s.hanafi) { vm.edit { it[Keys.HANAFI] = true } }
                            }
                            Eyebrow("Theme")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("System", "Dark", "Light").forEachIndexed { i, n -> Chip(n, s.theme == i) { vm.edit { it[Keys.THEME] = i } } }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("AMOLED black", color = p.text, fontWeight = FontWeight.Bold)
                                    Body("Pure black in dark mode.", muted = true, size = 12)
                                }
                                Switch(checked = s.amoled, onCheckedChange = { v -> vm.edit { it[Keys.AMOLED] = v } })
                            }
                        }
                        else -> {
                            HeroScene(5, s.hanafi)
                            StepTitle(if (name.isEmpty()) "Ma sha Allah, you’re all set" else "Ma sha Allah, you’re all set, $name")
                            Body("May your prayers be accepted. Times are a calculation, not a ruling, so check them with your local authority. Everything here can be changed from your picture on the home screen.", muted = true)
                        }
                    }
                    note?.let { Body(it, muted = true, size = 13) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) PillButton("Back", filled = false) { go(step - 1) } else Box(Modifier.width(1.dp))
                Box(Modifier.weight(1f))
                val needPlace = step == 3 && s.place == null
                PillButton(if (step == last) "Start" else if (needPlace) "Choose a place first" else "Next") {
                    if (needPlace) note = "Use your location or search for your city to continue."
                    else if (step == last) { Haptics.done(ctx, s.haptics); finish() } else go(step + 1)
                }
            }
        }
    }
}
