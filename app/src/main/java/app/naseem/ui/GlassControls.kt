package app.naseem.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.math.roundToInt

/**
 * Switch and slider with a liquid-glass thumb: the track is the glass source and the thumb is a lens over it, so the track colour bends
 * through the thumb as it moves. [glass] = false falls back to the standard Material controls (Settings > Appearance > Liquid glass).
 */
@Composable
fun NaseemSwitch(glass: Boolean, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    if ((!glass && !LocalIos.current) || LocalPerf.current) { Switch(checked = checked, onCheckedChange = onCheckedChange); return }
    val p = LocalPalette.current
    val state = rememberLiquidState()
    val on by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = .8f, stiffness = 500f), label = "sw")
    val trackW = 54.dp
    val thumb = 30.dp
    val pad = 3.dp
    val travel = trackW - thumb - pad * 2
    val density = LocalDensity.current
    Box(
        Modifier.width(trackW).height(34.dp).clip(CircleShape)
            .pointerInput(checked) { detectTapGestures { onCheckedChange(!checked) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.matchParentSize().liquefiable(state)
                .background(lerpColor(p.line, switchOnColor(p.accent), on), CircleShape)
                .border(BorderStroke(1.dp, p.line), CircleShape),
        )
        Box(
            Modifier.offset { IntOffset((with(density) { pad.toPx() + travel.toPx() * on }).roundToInt(), 0) }
                .size(thumb).clip(CircleShape)
                .liquid(state) {
                    shape = CircleShape
                    frost = 0.dp
                    refraction = .30f
                    curve = .14f
                    edge = .03f
                    saturation = 1.15f
                    dispersion = .06f
                    tint = Color.White.copy(alpha = if (p.dark) .22f else .55f)
                }
                .border(BorderStroke(1.dp, Color.White.copy(alpha = if (p.dark) .35f else .7f)), CircleShape),
        )
    }
}

@Composable
fun NaseemSlider(glass: Boolean, value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>) {
    val p = LocalPalette.current
    if ((!glass && !LocalIos.current) || LocalPerf.current) {
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange, colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line))
        return
    }
    val state = rememberLiquidState()
    val thumb = 30.dp
    val density = LocalDensity.current
    val currentChange by rememberUpdatedState(onValueChange)
    var widthPx by remember { mutableFloatStateOf(1f) }
    val span = valueRange.endInclusive - valueRange.start
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    fun at(x: Float): Float {
        val half = with(density) { thumb.toPx() } / 2f
        val f = ((x - half) / (widthPx - 2 * half).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return valueRange.start + f * span
    }
    Box(
        Modifier.fillMaxWidth().height(40.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(valueRange) { detectTapGestures { o -> currentChange(at(o.x)) } }
            .pointerInput(valueRange) { detectHorizontalDragGestures(onDragStart = { o -> currentChange(at(o.x)) }) { change, _ -> currentChange(at(change.position.x)) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(8.dp).liquefiable(state).clip(CircleShape).background(p.line, CircleShape)) {
            Box(Modifier.fillMaxWidth(frac).height(8.dp).background(p.accent, CircleShape))
        }
        Box(
            Modifier.offset { IntOffset(((widthPx - with(density) { thumb.toPx() }) * frac).roundToInt(), 0) }
                .size(thumb).clip(CircleShape)
                .liquid(state) {
                    shape = CircleShape
                    frost = 0.dp
                    refraction = .30f
                    curve = .14f
                    edge = .03f
                    saturation = 1.15f
                    dispersion = .06f
                    tint = Color.White.copy(alpha = if (p.dark) .22f else .55f)
                }
                .border(BorderStroke(1.dp, Color.White.copy(alpha = if (p.dark) .35f else .7f)), CircleShape),
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(a, b, t)

/** A white (or near-black) monochrome accent would make a switched-on track look blank, so it turns iOS green instead. Other accents are kept. */
private fun switchOnColor(accent: Color): Color {
    val l = accent.luminance()
    return if (l > 0.85f || l < 0.04f) Color(0xFF34C759) else accent
}
