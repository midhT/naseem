// Adapted from LastWave (https://github.com/Clash-Projects/lastwave-native), GPL-3.0: ui/player/WavySeekBar.kt, WavyProgressTrack.
// Copyright (C) Clash Projects. Modified for Naseem: colours come from the palette, window/ambient checks removed, gesture and labels added here.
package app.naseem.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private fun Color.shiftTonal(lightnessDelta: Float, saturationScale: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((red * 255).toInt().coerceIn(0, 255), (green * 255).toInt().coerceIn(0, 255), (blue * 255).toInt().coerceIn(0, 255), hsv)
    val originalSaturation = hsv[1]
    hsv[1] = (hsv[1] * saturationScale).coerceIn(if (originalSaturation > 0.05f) 0.15f else 0f, 1f)
    hsv[2] = (hsv[2] + lightnessDelta).coerceIn(0.25f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun Color.rotateHue(degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((red * 255).toInt().coerceIn(0, 255), (green * 255).toInt().coerceIn(0, 255), (blue * 255).toInt().coerceIn(0, 255), hsv)
    if (hsv[1] < 0.08f) return this          // grey/white accents have no hue to turn
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun Color.luminous(min: Float): Color = if (luminance() >= min * 0.5f) this else shiftTonal(0.35f, 1f)

/**
 * LastWave's wavy progress track: three rolling gradient waves over the played part, a flat track after it and a round thumb.
 * Draw only; [fraction] is read in the draw phase, so progress ticks redraw without recomposing.
 */
@Composable
fun WavyProgressTrack(fraction: () -> Float, isPlaying: Boolean, dragging: Boolean, accent: Color, modifier: Modifier = Modifier) {
    val primary = remember(accent) { accent.luminous(0.38f) }
    val secondary = remember(accent) { accent.rotateHue(28f).luminous(0.32f) }
    val tertiary = remember(accent) { accent.rotateHue(-28f).luminous(0.28f) }
    val inactiveColor = Color.White.copy(alpha = 0.22f)
    val layer1 = remember(tertiary) { listOf(tertiary.shiftTonal(+0.18f, 0.85f).copy(alpha = 0.40f), tertiary.shiftTonal(-0.06f, 1.15f).copy(alpha = 0.30f)) }
    val layer2 = remember(secondary) { listOf(secondary.shiftTonal(-0.08f, 1.15f).copy(alpha = 0.68f), secondary.shiftTonal(+0.18f, 0.85f).copy(alpha = 0.58f)) }
    val baseline = remember(primary) { listOf(primary.shiftTonal(+0.20f, 0.90f), primary.shiftTonal(-0.05f, 1.15f)) }
    val layer3 = remember(baseline) { listOf(baseline[0].copy(alpha = 0.95f), baseline[1].copy(alpha = 0.88f)) }
    val thumbColor = remember(primary) { primary.shiftTonal(+0.06f, 1.05f) }

    // Runs only while the waves are moving; paused or dragging draws the static pose.
    val waveClockSeconds = remember { mutableFloatStateOf(0f) }
    val wavesActive = isPlaying && !dragging
    LaunchedEffect(wavesActive) {
        waveClockSeconds.floatValue = 0f
        if (!wavesActive) return@LaunchedEffect
        var startNanos = -1L
        while (true) {
            withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                waveClockSeconds.floatValue = ((now - startNanos) % WAVE_CLOCK_WRAP_NANOS) / 1_000_000_000f
            }
            delay(WAVE_FRAME_MS) // slow rolling waves look the same at 30 fps
        }
    }
    val amp1 by animateFloatAsState(if (dragging) 1.2f else 13f, tween(180), label = "Amp1")
    val amp2 by animateFloatAsState(if (dragging) 1.2f else 10f, tween(180), label = "Amp2")
    val amp3 by animateFloatAsState(if (dragging) 1.2f else 7.5f, tween(180), label = "Amp3")
    val contour1 = remember { Path() }
    val contour2 = remember { Path() }
    val contour3 = remember { Path() }

    Canvas(modifier = modifier) {
        val width = size.width
        val centerY = size.height / 2f + 7.dp.toPx()
        val thumbX = (fraction().coerceIn(0f, 1f) * width).coerceIn(0f, width)
        val trackPx = 4.5.dp.toPx()
        val half = trackPx / 2f
        val topY = centerY - half
        drawLine(inactiveColor, Offset(0f, centerY), Offset(width, centerY), trackPx, StrokeCap.Round)
        if (thumbX > 0f) {
            val transition = minOf(44.dp.toPx(), thumbX * 0.48f)
            val invTransition = if (transition > 0f) 1f / transition else 0f
            val step = 1.5.dp.toPx()
            fun smootherstep(t: Float): Float { val c = t.coerceIn(0f, 1f); return c * c * c * (c * (c * 6f - 15f) + 10f) }
            fun wave(path: Path, wavelengthDp: Float, amplitudeDp: Float, phase: Float) {
                val amplitude = amplitudeDp.dp.toPx()
                val k = (2 * PI / wavelengthDp.dp.toPx()).toFloat()
                path.reset()
                path.moveTo(0f, topY)
                var x = 0f
                while (x < thumbX) {
                    val envelope = if (invTransition > 0f) smootherstep(x * invTransition) * smootherstep((thumbX - x) * invTransition) else 1f
                    path.lineTo(x, topY - (0.5f + 0.5f * sin(x * k - phase)) * amplitude * envelope)
                    x += step
                }
                path.lineTo(thumbX, topY)
            }
            val t = waveClockSeconds.floatValue
            wave(contour1, 160f, amp1, wavePhase(t, 2.4f) + 2.2f)
            wave(contour2, 125f, amp2, wavePhase(t, 1.8f) + 1.2f)
            wave(contour3, 95f, amp3, wavePhase(t, 1.3f))
            val activeWidth = thumbX.coerceAtLeast(1f)
            val join = StrokeJoin.Round
            clipRect(left = -half, right = thumbX + half) {
                drawPath(contour1, Brush.horizontalGradient(layer1, 0f, activeWidth), style = Stroke(1.0.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawPath(contour2, Brush.horizontalGradient(layer2, 0f, activeWidth), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawPath(contour3, Brush.horizontalGradient(layer3, 0f, activeWidth), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawLine(Brush.horizontalGradient(baseline, 0f, activeWidth), Offset(0f, centerY), Offset(thumbX, centerY), trackPx, StrokeCap.Round)
            }
        }
        val thumbRadius = 7.5.dp.toPx()
        val center = Offset(thumbX, centerY)
        drawCircle(thumbColor.copy(alpha = 0.35f), thumbRadius + 3.5.dp.toPx(), center)
        drawCircle(thumbColor, thumbRadius, center)
        drawCircle(Color.White.copy(alpha = 0.55f), thumbRadius, center, style = Stroke(1.2.dp.toPx()))
    }
}

/** 93.6 s: a whole number of 2.4 s, 1.8 s and 1.3 s periods, so wrapping is seamless. */
private const val WAVE_CLOCK_WRAP_NANOS = 93_600_000_000L
private const val WAVE_FRAME_MS = 33L

private fun wavePhase(seconds: Float, periodSeconds: Float): Float {
    val cycles = seconds / periodSeconds
    return (cycles - kotlin.math.floor(cycles)) * (2 * PI).toFloat()
}

/** The track plus tap and drag: dragging shows the thumb where you are and seeks when you let go; a tap seeks straight there. */
@Composable
fun WavySeek(fraction: Float, isPlaying: Boolean, onSeek: (Float) -> Unit, accent: Color, modifier: Modifier = Modifier) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: fraction
    WavyProgressTrack(
        fraction = { shown }, isPlaying = isPlaying, dragging = drag != null, accent = accent,
        modifier = modifier.fillMaxWidth().height(48.dp)
            .pointerInput(Unit) { detectTapGestures { o -> onSeek((o.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let(onSeek); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ -> change.consume(); drag = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
    )
}
