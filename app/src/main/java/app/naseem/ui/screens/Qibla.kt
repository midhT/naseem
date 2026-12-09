package app.naseem.ui.screens

import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.core.Native
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CARDINALS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
private fun cardinal(deg: Double): String = CARDINALS[(((deg % 360 + 360) % 360) / 45.0).roundToInt() % 8]

/** Shortest signed angle in (-180, 180]. */
private fun wrap180(a: Float): Float {
    var x = a % 360f
    if (x > 180f) x -= 360f
    if (x <= -180f) x += 360f
    return x
}

/**
 * Qibla finder. The behaviour follows the web app: heading from the rotation-vector sensor (corrected for magnetic declination and
 * low-pass filtered), "aligned" within 4 degrees and released beyond 8 (hysteresis), one haptic on alignment, bearing and distance
 * from the Rust core. The centre shows the live heading in degrees and turns with the phone; without a sensor it falls back to the
 * Qibla bearing, as the web app does.
 *
 * Layout: a degree ring that turns with the phone (fine ticks, North in the accent colour, the Kaaba marker at the Qibla bearing),
 * a fixed marker at the top of the phone, a thin arc that shows how far is left to turn, and a small arrow that points the way.
 */
@Composable
fun QiblaScreen(s: UserSettings, openSettings: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val place = s.place
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Eyebrow("DIRECTION OF PRAYER")
            Heading("Qibla finder")
        }
        if (place == null) {
            Body("Set your location first so the direction to the Kaaba can be calculated.", muted = true)
            PillButton("Set location", onClick = openSettings)
        } else {
            val bearing = remember(place) { Native.qiblaBearing(place.lat, place.lng) }
            val distance = remember(place) { Native.qiblaDistanceKm(place.lat, place.lng) }
            var hasCompass by remember { mutableStateOf(true) }
            var gotReading by remember { mutableStateOf(false) }
            var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
            // heading in degrees, 0..360, true north; updated from the sensor callback (at most ~30 times a second)
            var heading by remember { mutableFloatStateOf(0f) }
            // the same heading without the 360 to 0 jump, so the ring turns the short way
            var unwrapped by remember { mutableFloatStateOf(0f) }

            DisposableEffect(place) {
                val sm = ctx.getSystemService(android.content.Context.SENSOR_SERVICE) as SensorManager
                val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                if (sensor == null) {
                    hasCompass = false
                    onDispose { }
                } else {
                    hasCompass = true
                    val declination = GeomagneticField(place.lat.toFloat(), place.lng.toFloat(), place.elevation.toFloat(), System.currentTimeMillis()).declination
                    var fs = 0f
                    var fc = 1f
                    var primed = false
                    var lastEmit = 0L
                    val rot = FloatArray(9)
                    val ori = FloatArray(3)
                    val l = object : SensorEventListener {
                        override fun onSensorChanged(e: SensorEvent) {
                            SensorManager.getRotationMatrixFromVector(rot, e.values)
                            SensorManager.getOrientation(rot, ori)
                            val a = Math.toRadians(Math.toDegrees(ori[0].toDouble()) + declination)
                            val sx = sin(a).toFloat()
                            val cx = cos(a).toFloat()
                            if (!primed) { fs = sx; fc = cx; primed = true }
                            // low-pass filter on the unit vector so the reading does not jump at 0/360
                            fs += 0.2f * (sx - fs)
                            fc += 0.2f * (cx - fc)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit < 33) return
                            lastEmit = now
                            val deg = ((Math.toDegrees(Math.atan2(fs.toDouble(), fc.toDouble())) + 360.0) % 360.0).toFloat()
                            if (!gotReading) { unwrapped = deg; heading = deg; gotReading = true; return }
                            val delta = wrap180(deg - heading)
                            if (abs(delta) >= 0.4f) {
                                unwrapped += delta
                                heading = deg
                            }
                        }
                        override fun onAccuracyChanged(sensor: Sensor?, a: Int) { accuracy = a }
                    }
                    sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
                    onDispose { sm.unregisterListener(l) }
                }
            }

            val live = hasCompass && gotReading
            val bearingF = bearing.toFloat()
            val diff = if (live) wrap180(bearingF - heading) else 0f
            // hysteresis as on the web: aligned within 4 degrees, released beyond 8
            var aligned by remember { mutableStateOf(false) }
            LaunchedEffect(diff, live) {
                if (!live) aligned = false
                else if (!aligned && abs(diff) <= 4f) aligned = true
                else if (aligned && abs(diff) > 8f) aligned = false
            }
            LaunchedEffect(aligned) { if (aligned) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            val glow by animateFloatAsState(if (aligned) 1f else 0f, tween(250), label = "glow")
            val ringAngle by animateFloatAsState(if (live) -unwrapped else 0f, tween(90), label = "ring")
            val turnArc by animateFloatAsState(if (live) diff else 0f, tween(90), label = "arc")
            val lowAccuracy = live && accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW

            FlatCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("LIVE COMPASS", Modifier.weight(1f))
                        Text(
                            if (!hasCompass) "No compass sensor" else if (!gotReading) "Waiting for sensor" else if (lowAccuracy) "Needs calibration" else if (aligned) "Aligned" else "Compass on",
                            color = if (aligned) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(Modifier.widthIn(max = 330.dp).fillMaxWidth(0.9f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        // 1. the ring: turns with the phone
                        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = ringAngle }, contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2, size.height / 2)
                                val r = size.minDimension / 2 - 6.dp.toPx()
                                drawCircle(p.surface2, r, c)
                                drawCircle(p.line, r, c, style = Stroke(1.dp.toPx()))
                                for (i in 0 until 180) {
                                    val deg = i * 2
                                    val north = deg == 0
                                    val ten = deg % 10 == 0
                                    val thirty = deg % 30 == 0
                                    val len = if (north) 20.dp.toPx() else if (thirty) 14.dp.toPx() else if (ten) 9.dp.toPx() else 5.dp.toPx()
                                    val a = Math.toRadians(deg.toDouble())
                                    val r1 = r - 3.dp.toPx()
                                    drawLine(
                                        if (north) p.accent else if (thirty) p.text else p.muted,
                                        Offset(c.x + (r1 * sin(a)).toFloat(), c.y - (r1 * cos(a)).toFloat()),
                                        Offset(c.x + ((r1 - len) * sin(a)).toFloat(), c.y - ((r1 - len) * cos(a)).toFloat()),
                                        strokeWidth = if (north) 3.dp.toPx() else if (thirty) 1.6.dp.toPx() else 1.dp.toPx(),
                                    )
                                }
                                // the Kaaba marker, sitting on the ring at the Qibla bearing
                                rotate(bearingF, c) {
                                    val w = 26.dp.toPx()
                                    val top = c.y - r + 24.dp.toPx()
                                    drawRoundRect(if (aligned) p.accent else p.bg, Offset(c.x - w / 2, top), Size(w, w), CornerRadius(7.dp.toPx()))
                                    drawRoundRect(p.accent, Offset(c.x - w / 2, top), Size(w, w), CornerRadius(7.dp.toPx()), style = Stroke(2.dp.toPx()))
                                    drawRoundRect(if (aligned) p.onAccent else p.accent, Offset(c.x - w / 2 + 3.dp.toPx(), top + w * 0.3f), Size(w - 6.dp.toPx(), w * 0.14f))
                                }
                            }
                            Text("N", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 30.dp))
                            Text("S", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp))
                            Text("E", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 30.dp))
                            Text("W", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 30.dp))
                        }
                        // 2. fixed on the phone: the top marker, the turn arc and the pointing arrow
                        Canvas(Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2, size.height / 2)
                            val r = size.minDimension / 2 - 6.dp.toPx()
                            val tint = if (aligned) p.accent else p.text
                            val marker = Path().apply {
                                moveTo(c.x, c.y - r + 12.dp.toPx())
                                lineTo(c.x - 9.dp.toPx(), c.y - r - 6.dp.toPx())
                                lineTo(c.x + 9.dp.toPx(), c.y - r - 6.dp.toPx())
                                close()
                            }
                            drawPath(marker, tint)
                            val ar = r * 0.66f
                            drawCircle(p.line, ar, c, style = Stroke(1.dp.toPx()))
                            if (live) {
                                drawArc(
                                    p.accent.copy(alpha = if (aligned) 1f else 0.85f), -90f, turnArc, false,
                                    Offset(c.x - ar, c.y - ar), Size(ar * 2, ar * 2), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                                )
                                rotate(turnArc, c) {
                                    val head = Path().apply {
                                        moveTo(c.x, c.y - ar - 11.dp.toPx())
                                        lineTo(c.x - 8.dp.toPx(), c.y - ar + 5.dp.toPx())
                                        lineTo(c.x + 8.dp.toPx(), c.y - ar + 5.dp.toPx())
                                        close()
                                    }
                                    drawPath(head, p.accent)
                                }
                            }
                            if (glow > 0f) drawCircle(p.accent.copy(alpha = 0.25f * glow), r + 2.dp.toPx(), c, style = Stroke(6.dp.toPx()))
                        }
                        // 3. the centre: live heading
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (live) "${heading.roundToInt() % 360}°" else "${bearing.roundToInt()}°",
                                color = if (aligned) p.accent else p.text, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (live) cardinal(heading.toDouble()) else "QIBLA",
                                color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.surface2).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("FACING", color = p.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text(if (live) "${heading.roundToInt() % 360}° ${cardinal(heading.toDouble())}" else "—", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.surface2).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("QIBLA", color = p.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text("${bearing.roundToInt()}° ${cardinal(bearing)}", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (aligned) p.accent else p.surface2).padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (!hasCompass) "No compass sensor. Face ${bearing.roundToInt()}° using a map or a physical compass."
                            else if (!gotReading) "Reading the compass…"
                            else if (aligned) "You are facing the Qibla"
                            else "Turn ${if (diff > 0) "right" else "left"} ${abs(diff).roundToInt()}°",
                            color = if (aligned) p.onAccent else p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlatCard(Modifier.weight(1f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("YOUR LOCATION")
                        Text(place.name, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        Body("%.3f°, %.3f°".format(place.lat, place.lng), muted = true, size = 11)
                    }
                }
                FlatCard(Modifier.weight(1f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("DISTANCE TO MAKKAH")
                        Text("%,d km".format(distance.roundToInt()), color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Body("Great-circle distance", muted = true, size = 11)
                    }
                }
            }
            PillButton("Change location", filled = false, modifier = Modifier.fillMaxWidth(), onClick = openSettings)
            Body(
                (if (lowAccuracy) "The compass reports low accuracy. Move the phone in a figure of eight to calibrate it. " else "") +
                    "Keep the phone flat and away from magnets or metal. Readings depend on your phone's sensor; compare with a trusted Qibla reference if the reading seems unstable.",
                muted = true, size = 12,
            )
        }
    }
}
