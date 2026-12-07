package app.naseem.ui.screens

import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.core.Native
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.Heading
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaScreen(s: UserSettings, openSettings: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val place = s.place
    Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp + app.naseem.ui.LocalBottomInset.current), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Heading("Qibla", Modifier.fillMaxWidth())
        if (place == null) {
            Body("Set your location first so the direction to the Kaaba can be calculated.", muted = true)
            PillButton("Set location", onClick = openSettings)
            return@Column
        }
        val bearing = remember(place) { Native.qiblaBearing(place.lat, place.lng) }
        val distance = remember(place) { Native.qiblaDistanceKm(place.lat, place.lng) }
        var heading by remember { mutableFloatStateOf(0f) }
        var hasCompass by remember { mutableStateOf(true) }

        DisposableEffect(place) {
            val sm = ctx.getSystemService(android.content.Context.SENSOR_SERVICE) as SensorManager
            val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (sensor == null) {
                hasCompass = false
                onDispose { }
            } else {
                val declination = GeomagneticField(place.lat.toFloat(), place.lng.toFloat(), place.elevation.toFloat(), System.currentTimeMillis()).declination
                var fs = 0f
                var fc = 1f
                val rot = FloatArray(9)
                val ori = FloatArray(3)
                val l = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        SensorManager.getRotationMatrixFromVector(rot, e.values)
                        SensorManager.getOrientation(rot, ori)
                        val a = Math.toRadians((Math.toDegrees(ori[0].toDouble()) + declination))
                        // low-pass filter on the unit vector so the needle does not jump at 0/360
                        fs += 0.18f * (sin(a).toFloat() - fs)
                        fc += 0.18f * (cos(a).toFloat() - fc)
                        val deg = ((Math.toDegrees(Math.atan2(fs.toDouble(), fc.toDouble())) + 360.0) % 360.0).toFloat()
                        if (abs(deg - heading) > 0.6f) heading = deg
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
                onDispose { sm.unregisterListener(l) }
            }
        }

        val diff = (((bearing - heading + 540.0) % 360.0) - 180.0).toFloat()
        val aligned = hasCompass && abs(diff) < 3f
        LaunchedEffect(aligned) { if (aligned) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }

        Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(300.dp).rotate(if (hasCompass) -heading else 0f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(300.dp)) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val r = size.minDimension / 2 - 6.dp.toPx()
                    drawCircle(p.line, r, c, style = Stroke(2.dp.toPx()))
                    for (i in 0 until 72) {
                        val a = Math.toRadians(i * 5.0)
                        val long = i % 9 == 0
                        val r2 = r - (if (long) 16.dp.toPx() else 8.dp.toPx())
                        drawLine(if (long) p.text else p.muted, Offset(c.x + (r * sin(a)).toFloat(), c.y - (r * cos(a)).toFloat()), Offset(c.x + (r2 * sin(a)).toFloat(), c.y - (r2 * cos(a)).toFloat()), strokeWidth = if (long) 2.5.dp.toPx() else 1.dp.toPx())
                    }
                }
                Text("N", color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 26.dp))
                Text("S", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
                Text("E", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 26.dp))
                Text("W", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 26.dp))
                // Qibla marker on the dial
                Box(Modifier.size(300.dp).rotate(bearing.toFloat())) {
                    Canvas(Modifier.size(300.dp)) {
                        val w = 16.dp.toPx()
                        val path = Path().apply {
                            moveTo(size.width / 2, 34.dp.toPx())
                            lineTo(size.width / 2 - w, 70.dp.toPx())
                            lineTo(size.width / 2 + w, 70.dp.toPx())
                            close()
                        }
                        drawPath(path, p.accent)
                        drawLine(p.accent, Offset(size.width / 2, 70.dp.toPx()), Offset(size.width / 2, size.height / 2 - 30.dp.toPx()), strokeWidth = 3.dp.toPx())
                    }
                }
            }
            // fixed pointer (the top of the phone)
            Canvas(Modifier.size(300.dp)) {
                val path = Path().apply {
                    moveTo(size.width / 2, 0f)
                    lineTo(size.width / 2 - 8.dp.toPx(), 14.dp.toPx())
                    lineTo(size.width / 2 + 8.dp.toPx(), 14.dp.toPx())
                    close()
                }
                drawPath(path, if (aligned) p.accent else p.text)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Eyebrow("Direction to the Kaaba")
                Text("${bearing.roundToInt()}° from true north", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Body("%,d km from ${place.name}".format(distance.roundToInt()), muted = true)
                if (!hasCompass) Body("This phone has no compass sensor. Face ${bearing.roundToInt()}° using a map or a physical compass.", muted = true, size = 13)
                else if (aligned) Body("You are facing the Qibla.")
                else Body("Turn ${if (diff > 0) "right" else "left"} ${abs(diff).roundToInt()}°", muted = true)
                Body("Hold the phone flat and away from magnets. If the needle drifts, move it in a figure of eight to calibrate.", muted = true, size = 12)
            }
        }
    }
}
