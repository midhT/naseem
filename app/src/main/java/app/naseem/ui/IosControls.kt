package app.naseem.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Apple-style scrubber: a thin rounded track that swells under the finger; tap or drag to seek (the seek is committed on release). */
@Composable
fun IosSeekBar(fraction: Float, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = (drag ?: fraction).coerceIn(0f, 1f)
    val h by animateDpAsState(if (drag != null) 12.dp else 6.dp, spring(0.7f, 600f), label = "seekh")
    Box(
        modifier.fillMaxWidth().height(30.dp)
            .pointerInput(Unit) { detectTapGestures { o -> onSeek((o.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let(onSeek); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ -> change.consume(); drag = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(h).clip(CircleShape).background(p.text.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(p.text.copy(alpha = 0.85f)))
        }
    }
}

/** Apple-style segmented control: one thumb that slides (spring) under the selected label. */
@Composable
fun IosSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val pos by animateFloatAsState(selected.toFloat(), spring(0.8f, 500f), label = "seg")
    val thumb = if (p.dark) Color.White.copy(alpha = 0.18f) else Color.White
    Box(modifier.fillMaxWidth().clip(CircleShape).background(p.surface2).padding(3.dp)) {
        Row(
            Modifier.fillMaxWidth().drawBehind {
                val w = size.width / options.size
                drawRoundRect(thumb, Offset(pos * w, 0f), Size(w, size.height), CornerRadius(size.height / 2f))
            },
        ) {
            options.forEachIndexed { i, t ->
                val src = remember { MutableInteractionSource() }
                Box(
                    Modifier.weight(1f).pressScale(src).clickable(interactionSource = src, indication = null) { onSelect(i) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t, color = if (i == selected) p.text else p.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
            }
        }
    }
}
