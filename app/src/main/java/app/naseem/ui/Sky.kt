package app.naseem.ui

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.UserSettings
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.sin

/**
 * The live sky: a painted sky that follows the local prayer schedule, from first light to daylight, sunset and night.
 * Ported from the web app's Salah sky (same phases, colours, sun arc and crescent moon), drawn in one Canvas.
 */
enum class SkyPhase(
    val label: String, val eyebrow: String, val title: String, val subtitle: String,
    val top: Color, val mid: Color, val bottom: Color, val midAt: Float,
    val sun: Color, val sunGlow: Color, val sunAlpha: Float, val moonAlpha: Float, val starAlpha: Float,
) {
    NIGHT("Night", "THE NIGHT IS QUIET", "A moment for reflection.", "The moon and stars mark the quiet hours.",
        Color(0xFF07100E), Color(0xFF101D18), Color(0xFF1A2B21), .60f, Color(0xFFB4C998), Color(0x00A8CA95), 0f, .80f, .90f),
    DAWN("First light", "FAJR · FIRST LIGHT", "A new day begins.", "The sky slowly opens before sunrise.",
        Color(0xFF1B2925), Color(0xFF3B5A47), Color(0xFF765D4D), .62f, Color(0xFFC0B38D), Color(0x40D6B886), .55f, .30f, .15f),
    MORNING("Morning", "AFTER SUNRISE", "The day is unfolding.", "Soft daylight follows the first light.",
        Color(0xFF263F35), Color(0xFF597A5E), Color(0xFF879270), .65f, Color(0xFFC9D0A1), Color(0x3DA8CA95), .95f, 0f, 0f),
    MIDDAY("Midday", "DHUHR · MIDDAY", "Pause and return to prayer.", "The sun reaches its highest point.",
        Color(0xFF3C5D49), Color(0xFF64835F), Color(0xFF87916D), .62f, Color(0xFFD3D9A7), Color(0x48D4DEA8), 1f, 0f, 0f),
    AFTERNOON("Afternoon", "ASR · AFTERNOON", "Keep your day in balance.", "The light begins its gradual descent.",
        Color(0xFF374B3E), Color(0xFF6D7655), Color(0xFF826F57), .64f, Color(0xFFD0BD91), Color(0x33CFB98B), 1f, 0f, 0f),
    SUNSET("Sunset", "MAGHRIB · SUNSET", "A day comes to a close.", "The horizon shifts into the evening.",
        Color(0xFF26352E), Color(0xFF715D4B), Color(0xFF28382B), .62f, Color(0xFFC29A79), Color(0x38C49071), 1f, .15f, .10f),
}

data class SkyState(val phase: SkyPhase, /** 0 at sunrise, 1 at sunset; 0 outside daylight. */ val progress: Float)

/** Same rules as the web app: phase by prayer boundaries, sun position by the fraction of the day between sunrise and Maghrib. */
fun skyState(now: ZonedDateTime, times: List<ZonedDateTime?>): SkyState {
    val fajr = times[Prayer.FAJR.ordinal]
    val sunrise = times[Prayer.SUNRISE.ordinal]
    val dhuhr = times[Prayer.DHUHR.ordinal]
    val asr = times[Prayer.ASR.ordinal]
    val maghrib = times[Prayer.MAGHRIB.ordinal]
    val isha = times[Prayer.ISHA.ordinal]
    if (fajr == null || sunrise == null || dhuhr == null || asr == null || maghrib == null || isha == null) return SkyState(SkyPhase.NIGHT, 0f)
    val phase = when {
        now.isBefore(fajr) || !now.isBefore(isha) -> SkyPhase.NIGHT
        now.isBefore(sunrise) -> SkyPhase.DAWN
        now.isBefore(dhuhr) -> SkyPhase.MORNING
        now.isBefore(asr) -> SkyPhase.MIDDAY
        now.isBefore(maghrib) -> SkyPhase.AFTERNOON
        else -> SkyPhase.SUNSET
    }
    val span = java.time.Duration.between(sunrise, maghrib).seconds.toFloat()
    val progress = if (span > 0) (java.time.Duration.between(sunrise, now).seconds / span).coerceIn(0f, 1f) else 0f
    return SkyState(phase, progress)
}

@Composable
private fun animationsOn(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }.getOrDefault(true)
    }
}

/** Slow star twinkle; only exists in the composition while stars are visible, so the daytime sky costs nothing. */
@Composable
private fun twinkle(): State<Float> {
    val t = rememberInfiniteTransition(label = "twinkle")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "tw")
}

private val STARS = listOf(
    .14f to .23f, .34f to .13f, .67f to .22f, .86f to .12f, .72f to .37f, .48f to .34f,
    .22f to .08f, .58f to .09f, .91f to .31f, .05f to .40f, .40f to .24f, .79f to .06f,
)

private fun darkSky(p: SkyPhase): Triple<Color, Color, Color> = when (p) {
    SkyPhase.NIGHT -> Triple(Color(0xFF050B1F), Color(0xFF0E1B3D), Color(0xFF1B2F55))
    SkyPhase.DAWN -> Triple(Color(0xFF1A2447), Color(0xFF6B4A6E), Color(0xFFE0916B))
    SkyPhase.MORNING -> Triple(Color(0xFF1F3F6B), Color(0xFF3F7DB0), Color(0xFFA8CFE0))
    SkyPhase.MIDDAY -> Triple(Color(0xFF14508F), Color(0xFF2F86CC), Color(0xFF7DC0EC))
    SkyPhase.AFTERNOON -> Triple(Color(0xFF1D4A7A), Color(0xFF4F86AE), Color(0xFFE2C58E))
    SkyPhase.SUNSET -> Triple(Color(0xFF1B1F4D), Color(0xFFA8446B), Color(0xFFF08A4B))
}

private fun lightSky(p: SkyPhase): Triple<Color, Color, Color> = when (p) {
    SkyPhase.NIGHT -> Triple(Color(0xFF2E3A6E), Color(0xFF4C5C99), Color(0xFF7782B8))
    SkyPhase.DAWN -> Triple(Color(0xFF6C7FB5), Color(0xFFE39FA0), Color(0xFFF3C58E))
    SkyPhase.MORNING -> Triple(Color(0xFF4F9AD6), Color(0xFF86C3EA), Color(0xFFCDE6F2))
    SkyPhase.MIDDAY -> Triple(Color(0xFF2F86D6), Color(0xFF5FB0EE), Color(0xFFA8D8F5))
    SkyPhase.AFTERNOON -> Triple(Color(0xFF4A8FCB), Color(0xFF8DBBDD), Color(0xFFF0D9A6))
    SkyPhase.SUNSET -> Triple(Color(0xFF51508F), Color(0xFFD9778A), Color(0xFFF6B26B))
}

/** The painted sky. [skyState] decides what it shows; every change eases over about a second. */
@Composable
fun SkyCanvas(state: SkyState, modifier: Modifier = Modifier) {
    val phase = state.phase
    val pal = LocalPalette.current
    val accent = pal.accent
    val ground = pal.bg
    // The sky is tinted by the app's own accent and theme: the same phases, but the colours come from the palette the person picked.
    fun adapt(c: Color, k: Float = .10f): Color = lerp(c, accent, k)
    val tri = if (pal.dark) darkSky(phase) else lightSky(phase)
    val deep = lerp(Color(0xFF0A1410), accent, .10f)   // the land: always dark, so the caption on it stays readable in both themes
    val spec = tween<Color>(900)
    val top by animateColorAsState(adapt(tri.first), spec, label = "top")
    val mid by animateColorAsState(adapt(tri.second), spec, label = "mid")
    val bottom by animateColorAsState(adapt(tri.third), spec, label = "bottom")
    val sunC by animateColorAsState(if (phase == SkyPhase.SUNSET || phase == SkyPhase.DAWN) Color(0xFFFFB36B) else Color(0xFFFFE699), spec, label = "sun")
    val glow by animateColorAsState(Color(0x66FFE08A), spec, label = "glow")
    val fspec = tween<Float>(900)
    val sunA by animateFloatAsState(phase.sunAlpha, fspec, label = "sunA")
    val moonA by animateFloatAsState(phase.moonAlpha, fspec, label = "moonA")
    val starA by animateFloatAsState(phase.starAlpha, fspec, label = "starA")
    val prog by animateFloatAsState(state.progress, tween(1000, easing = LinearEasing), label = "prog")
    val on = animationsOn()
    val tw: State<Float> = if (on && phase.starAlpha > 0.05f) twinkle() else remember { mutableStateOf(0f) }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val d = density
        drawRect(Brush.verticalGradient(0f to top, phase.midAt to mid, 1f to bottom))
        // light skies are pale at the horizon; a soft shade under the caption keeps the white text readable
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66080F1F)), startY = h * .40f, endY = h))

        // stars
        if (starA > 0.01f) {
            STARS.forEachIndexed { i, (fx, fy) ->
                val pulse = if (on) .6f + .4f * sin((tw.value + i * .137f) * 2f * PI.toFloat()) else 1f
                drawCircle(Color(0xFFD7E5D9).copy(alpha = (starA * .75f * pulse).coerceIn(0f, 1f)), radius = (if (i % 3 == 0) 1.3f else 1f) * d, center = Offset(fx * w, fy * h * .7f))
            }
        }

        // crescent moon: a full circle with a shifted circle cut out of it
        if (moonA > 0.01f) {
            val r = 15.5f * d
            val c = Offset(w * .83f, h * .22f + r)
            val full = Path().apply { addOval(Rect(Offset(c.x - r + (-9f * d), c.y - r + 3f * d), Size(2 * r, 2 * r))) }
            val cut = Path().apply { addOval(Rect(Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))) }
            val moon = Path.combine(PathOperation.Difference, full, cut)
            drawPath(moon, lerp(Color(0xFFF2F4EF), accent, .25f).copy(alpha = moonA))
        }

        // sun on its arc: left to right between sunrise and Maghrib, highest at midday
        if (sunA > 0.01f) {
            val x = w * (.08f + .84f * prog)
            val y = h * (.77f - .53f * sin(PI.toFloat() * prog))
            val r = 21.5f * d
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = (glow.alpha * sunA * 2.2f).coerceIn(0f, 1f)), Color.Transparent), center = Offset(x, y), radius = r * 3.4f), radius = r * 3.4f, center = Offset(x, y))
            drawCircle(sunC.copy(alpha = sunA), radius = r, center = Offset(x, y))
        }

        // far and near ridgelines, then the foreground hill
        val bandH = 42f * d
        val bandBottom = h - 35f * d
        fun ridge(left: Float, width: Float, hFrac: Float, pts: List<Pair<Float, Float>>, color: Color) {
            val bh = bandH * hFrac
            val p = Path()
            pts.forEachIndexed { i, (px, py) ->
                val x = left + width * px
                val y = bandBottom - bh + bh * py
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, color)
        }
        ridge(-.05f * w, .60f * w, 1f, listOf(0f to 1f, 0f to .65f, .18f to .58f, .37f to .72f, .55f to .24f, .73f to .57f, 1f to .42f, 1f to 1f), lerp(deep, tri.second, .35f))
        ridge(w - .55f * w + .07f * w, .55f * w, .8f, listOf(0f to 1f, 0f to .65f, .24f to .47f, .42f to .63f, .58f to .12f, .76f to .50f, 1f to .40f, 1f to 1f), lerp(deep, tri.second, .18f))
        drawOval(deep, topLeft = Offset(-.15f * w, h - 76f * d), size = Size(1.3f * w, 130f * d))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, deep.copy(alpha = .5f)), startY = h - 48f * d, endY = h), topLeft = Offset(0f, h - 48f * d), size = Size(w, 48f * d))
    }
}

/** A card with the live sky behind a short caption; sits on Home. */
@Composable
fun LiveSkyCard(s: UserSettings, now: State<ZonedDateTime>, modifier: Modifier = Modifier) {
    val place = s.place ?: return
    val date by remember(place) { derivedStateOf { now.value.withZoneSameInstant(place.zone).toLocalDate() } }
    val times = remember(date, place, s.config) { PrayerEngine.schedule(date, place, s.config) }
    // the sky only needs to move a little each minute: re-evaluate on the minute, not every second
    val minute by remember { derivedStateOf { now.value.toEpochSecond() / 60 } }
    val state = remember(minute, times) { skyState(now.value.withZoneSameInstant(place.zone), times) }
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.fillMaxWidth().height(224.dp).clip(shape).border(BorderStroke(1.dp, Color(0x24FFFFFF)), shape)) {
        SkyCanvas(state, Modifier.fillMaxSize())
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 15.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF7DBD8F)))
                Text("LIVE SKY", color = Color(0xFFA7CBB0), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            Text(state.phase.label, color = Color(0xFFBECDC2), fontSize = 10.sp, letterSpacing = .6.sp)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 17.dp, end = 17.dp, bottom = 17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(state.phase.eyebrow, color = Color(0xFFAAC9B2), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(state.phase.title, color = Color(0xFFF1F6F2), fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Text(state.phase.subtitle, color = Color(0xFFC1CDC4), fontSize = 11.sp)
        }
    }
}
