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

/**
 * Qibla finder, laid out like the original app: a dial whose rose turns with the phone's heading, a fixed notch at the top,
 * the Kaaba marker and needle on the rose at the Qibla bearing, the bearing in the centre, and an "aligned" state (accent glow,
 * banner and one haptic) when the phone faces the Qibla. The bearing and distance come from the Rust core; the heading from
 * the rotation-vector sensor, corrected for magnetic declination and low-pass filtered.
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
            var heading by remember { mutableFloatStateOf(0f) }
            var hasCompass by remember { mutableStateOf(true) }
            var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
            // unwrapped heading, so the dial turns the short way across 0/360 instead of spinning back
            var unwrapped by remember { mutableFloatStateOf(0f) }
            var lastHeading by remember { mutableFloatStateOf(0f) }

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
                    val rot = FloatArray(9)
                    val ori = FloatArray(3)
                    val l = object : SensorEventListener {
                        override fun onSensorChanged(e: SensorEvent) {
                            SensorManager.getRotationMatrixFromVector(rot, e.values)
                            SensorManager.getOrientation(rot, ori)
                            val a = Math.toRadians(Math.toDegrees(ori[0].toDouble()) + declination)
                            // low-pass filter on the unit vector so the needle does not jump at 0/360
                            fs += 0.18f * (sin(a).toFloat() - fs)
                            fc += 0.18f * (cos(a).toFloat() - fc)
                            val deg = ((Math.toDegrees(Math.atan2(fs.toDouble(), fc.toDouble())) + 360.0) % 360.0).toFloat()
                            if (abs(deg - heading) > 0.6f) {
                                val delta = ((deg - lastHeading + 540f) % 360f) - 180f
                                unwrapped += delta
                                lastHeading = deg
                                heading = deg
                            }
                        }
                        override fun onAccuracyChanged(sensor: Sensor?, a: Int) { accuracy = a }
                    }
                    sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
                    onDispose { sm.unregisterListener(l) }
                }
            }

            val diff = (((bearing - heading + 540.0) % 360.0) - 180.0).toFloat()
            // hysteresis so the aligned state does not flicker at the edge
            var aligned by remember { mutableStateOf(false) }
            LaunchedEffect(diff, hasCompass) {
                if (!hasCompass) aligned = false
                else if (!aligned && abs(diff) < 3f) aligned = true
                else if (aligned && abs(diff) > 6f) aligned = false
            }
            LaunchedEffect(aligned) { if (aligned) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            val glow by animateFloatAsState(if (aligned) 1f else 0f, tween(250), label = "glow")
            val roseAngle by animateFloatAsState(if (hasCompass) -unwrapped else 0f, tween(110), label = "rose")
            val lowAccuracy = hasCompass && accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW

            FlatCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("LIVE COMPASS", Modifier.weight(1f))
                        Text(
                            if (!hasCompass) "No compass sensor" else if (lowAccuracy) "Needs calibration" else if (aligned) "Aligned" else "Compass on",
                            color = if (aligned) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(Modifier.widthIn(max = 320.dp).fillMaxWidth(0.86f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        // the rose: turns with the phone; carries ticks, N/E/S/W, the Kaaba marker and the needle
                        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = roseAngle }, contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2, size.height / 2)
                                val r = size.minDimension / 2 - 12.dp.toPx()
                                drawCircle(p.surface2, r, c)
                                drawCircle(p.accent.copy(alpha = 0.32f + 0.5f * glow), r, c, style = Stroke((1.5f + 2f * glow).dp.toPx()))
                                if (glow > 0f) drawCircle(p.accent.copy(alpha = 0.22f * glow), r + 5.dp.toPx(), c, style = Stroke(6.dp.toPx()))
                                drawCircle(p.line, r * 0.9f, c, style = Stroke(1.dp.toPx()))
                                drawCircle(p.line.copy(alpha = p.line.alpha * 0.8f), r * 0.6f, c, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))))
                                for (i in 0 until 72) {
                                    val major = i % 18 == 0
                                    val mid = i % 9 == 0
                                    val len = if (major) 14.dp.toPx() else if (mid) 10.dp.toPx() else 5.dp.toPx()
                                    val a = Math.toRadians(i * 5.0)
                                    val r1 = r * 0.9f
                                    drawLine(
                                        if (major) p.text else p.muted,
                                        Offset(c.x + (r1 * sin(a)).toFloat(), c.y - (r1 * cos(a)).toFloat()),
                                        Offset(c.x + ((r1 - len) * sin(a)).toFloat(), c.y - ((r1 - len) * cos(a)).toFloat()),
                                        strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx(),
                                    )
                                }
                                rotate(bearing.toFloat(), c) {
                                    // needle toward the Kaaba
                                    drawLine(p.accent, Offset(c.x, c.y - 38.dp.toPx()), Offset(c.x, c.y - r * 0.72f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                                    val head = Path().apply {
                                        moveTo(c.x, c.y - r * 0.72f - 12.dp.toPx())
                                        lineTo(c.x - 8.dp.toPx(), c.y - r * 0.72f + 4.dp.toPx())
                                        lineTo(c.x + 8.dp.toPx(), c.y - r * 0.72f + 4.dp.toPx())
                                        close()
                                    }
                                    drawPath(head, p.accent)
                                    // Kaaba marker on the rim
                                    val w = 22.dp.toPx()
                                    val top = c.y - r - 3.dp.toPx()
                                    drawRoundRect(p.bg, Offset(c.x - w / 2, top), Size(w, w), CornerRadius(6.dp.toPx()))
                                    drawRoundRect(p.accent, Offset(c.x - w / 2, top + w * 0.3f), Size(w, w * 0.16f))
                                    drawRoundRect(p.accent, Offset(c.x - w / 2, top), Size(w, w), CornerRadius(6.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                                }
                            }
                            Text("N", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp))
                            Text("S", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp))
                            Text("E", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 44.dp))
                            Text("W", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 44.dp))
                        }
                        // fixed notch at the top of the phone
                        Canvas(Modifier.fillMaxSize()) {
                            val path = Path().apply {
                                moveTo(size.width / 2, 12.dp.toPx())
                                lineTo(size.width / 2 - 7.dp.toPx(), 0f)
                                lineTo(size.width / 2 + 7.dp.toPx(), 0f)
                                close()
                            }
                            drawPath(path, if (aligned) p.accent else p.muted)
                        }
                        // bearing badge in the centre
                        Box(
                            Modifier.size(66.dp).clip(CircleShape).background(p.bg).border(BorderStroke(1.dp, if (aligned) p.accent else p.line), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${bearing.roundToInt()}°", color = if (aligned) p.accent else p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("QIBLA", color = p.muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            }
                        }
                    }
                    Text("${cardinal(bearing)} · ${bearing.roundToInt()}° from true north", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (aligned) p.accent else p.surface2).padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (!hasCompass) "No compass sensor. Face ${bearing.roundToInt()}° using a map or a physical compass."
                            else if (aligned) "You are facing the Qibla"
                            else "Turn ${if (diff > 0) "right" else "left"} ${abs(diff).roundToInt()}°",
                            color = if (aligned) p.onAccent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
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
