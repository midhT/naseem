package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.ui.LocalPalette
import app.naseem.ui.LocalIos
import app.naseem.ui.pressScale
import app.naseem.ui.tappable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember

/** The small line icons of the original Quran tab, drawn rather than imported so they match its stroke weight. */
enum class QI { BACK, PLAY, PAUSE, BOOKMARK, BOOKMARK_ON, PLUS, NOTE, SHARE, SLIDERS, SEARCH, BOOK, CLOSE, LOCATE, EYE_OFF }

@Composable
fun QIcon(kind: QI, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val w = if (LocalIos.current) 1.5f else 1.8f
    Canvas(modifier.size(size)) { drawQI(kind, tint, w) }
}

private fun DrawScope.drawQI(kind: QI, c: Color, sw: Float = 1.8f) {
    val u = size.minDimension / 24f
    val st = Stroke(width = sw * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun o(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, o(x1, y1), o(x2, y2), strokeWidth = sw * u, cap = StrokeCap.Round)
    when (kind) {
        QI.BACK -> drawPath(Path().apply { moveTo(15 * u, 5 * u); lineTo(8 * u, 12 * u); lineTo(15 * u, 19 * u) }, c, style = st)
        QI.PLAY -> drawPath(Path().apply { moveTo(7 * u, 4.5f * u); lineTo(19 * u, 12 * u); lineTo(7 * u, 19.5f * u); close() }, c, style = Fill)
        QI.PAUSE -> { drawRect(c, o(6.5f, 5f), Size(4f * u, 14f * u)); drawRect(c, o(13.5f, 5f), Size(4f * u, 14f * u)) }
        QI.BOOKMARK, QI.BOOKMARK_ON -> drawPath(
            Path().apply { moveTo(7 * u, 4 * u); lineTo(17 * u, 4 * u); lineTo(17 * u, 20 * u); lineTo(12 * u, 16 * u); lineTo(7 * u, 20 * u); close() },
            c, style = if (kind == QI.BOOKMARK_ON) Fill else st,
        )
        QI.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        QI.NOTE -> {
            drawRoundRect(c, o(5f, 3.5f), Size(14f * u, 17f * u), androidx.compose.ui.geometry.CornerRadius(2.5f * u), style = st)
            line(8.5f, 9f, 15.5f, 9f); line(8.5f, 13f, 15.5f, 13f); line(8.5f, 16.5f, 12.5f, 16.5f)
        }
        QI.SHARE -> {
            drawCircle(c, 2.6f * u, o(6.5f, 12f), style = st); drawCircle(c, 2.6f * u, o(17.5f, 6f), style = st); drawCircle(c, 2.6f * u, o(17.5f, 18f), style = st)
            line(8.8f, 10.8f, 15.2f, 7.2f); line(8.8f, 13.2f, 15.2f, 16.8f)
        }
        QI.SLIDERS -> {
            line(4f, 8f, 20f, 8f); line(4f, 16f, 20f, 16f)
            drawCircle(c, 2.6f * u, o(9f, 8f), style = st); drawCircle(c, 2.6f * u, o(15f, 16f), style = st)
        }
        QI.SEARCH -> { drawCircle(c, 6.2f * u, o(11f, 11f), style = st); line(16f, 16f, 20f, 20f) }
        QI.BOOK -> {
            drawPath(Path().apply { moveTo(4 * u, 5.5f * u); cubicTo(7.2f * u, 4 * u, 10 * u, 4.7f * u, 12 * u, 6.7f * u); lineTo(12 * u, 19.7f * u); cubicTo(10 * u, 17.7f * u, 7.2f * u, 17 * u, 4 * u, 18.5f * u); close() }, c, style = st)
            drawPath(Path().apply { moveTo(20 * u, 5.5f * u); cubicTo(16.8f * u, 4 * u, 14 * u, 4.7f * u, 12 * u, 6.7f * u); lineTo(12 * u, 19.7f * u); cubicTo(14 * u, 17.7f * u, 16.8f * u, 17 * u, 20 * u, 18.5f * u); close() }, c, style = st)
        }
        QI.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
        QI.LOCATE -> {
            drawCircle(c, 6.2f * u, o(12f, 12f), style = st); drawCircle(c, 1.6f * u, o(12f, 12f))
            line(12f, 2.8f, 12f, 5.8f); line(12f, 18.2f, 12f, 21.2f); line(2.8f, 12f, 5.8f, 12f); line(18.2f, 12f, 21.2f, 12f)
        }
        QI.EYE_OFF -> {
            drawPath(Path().apply { moveTo(3 * u, 12 * u); cubicTo(6 * u, 6 * u, 18 * u, 6 * u, 21 * u, 12 * u); cubicTo(18 * u, 18 * u, 6 * u, 18 * u, 3 * u, 12 * u) }, c, style = st)
            drawCircle(c, 2.6f * u, o(12f, 12f), style = st); line(4f, 4f, 20f, 20f)
        }
    }
}

@Composable
fun QIconButton(kind: QI, desc: String, tint: Color = LocalPalette.current.text, size: Dp = 40.dp, onClick: () -> Unit) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    Box(Modifier.size(size).pressScale(src, 0.88f).clip(CircleShape).tappable(src, onClick), contentAlignment = Alignment.Center) { QIcon(kind, tint, 22.dp) }
}

/** The reader's top bar: back, a title with a one-line subtitle, and the actions on the right. */
@Composable
fun QuranBar(title: String, sub: String, onBack: () -> Unit, actions: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        QIconButton(QI.BACK, "Back", onClick = onBack)
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        actions()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
}

/** The original's two-way switch: "Verse by verse | Reading". [pageMode] true selects the right-hand side. */
@Composable
fun ModeSwitch(pageMode: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val ios = LocalIos.current
    val shape = RoundedCornerShape(50)
    Row(if (ios) modifier.clip(shape).background(p.surface2).padding(3.dp) else modifier.clip(shape).border(BorderStroke(1.dp, p.line), shape).padding(4.dp)) {
        listOf(false to "Verse by verse", true to "Reading").forEach { (page, label) ->
            val on = pageMode == page
            val thumb = if (ios) (if (p.dark) Color.White.copy(alpha = 0.18f) else Color.White) else p.accent
            val src = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1f).pressScale(src, 0.96f).clip(shape).background(if (on) thumb else Color.Transparent).tappable(src) { if (!on) onChange(page) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) (if (ios) p.text else p.onAccent) else p.muted, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium) }
        }
    }
}

/** Pill tabs (Surah / Juz / Page / Bookmarks / Memory). */
@Composable
fun PillTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Row(modifier.clip(shape).border(BorderStroke(1.dp, p.line), shape).padding(4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEachIndexed { i, n ->
            val on = i == selected
            Box(Modifier.weight(if (on) 1.25f else 1f).clip(shape).background(if (on) p.accent else Color.Transparent).clickable { onSelect(i) }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(n, color = if (on) p.onAccent else p.muted, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
