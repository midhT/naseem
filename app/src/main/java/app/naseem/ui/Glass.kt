package app.naseem.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun DrawScope.drawShapeOutline(outline: Outline, brush: Brush, style: DrawStyle = Fill) {
    when (outline) {
        is Outline.Rectangle -> drawRect(brush, outline.rect.topLeft, outline.rect.size, style = style)
        is Outline.Rounded -> drawPath(Path().apply { addRoundRect(outline.roundRect) }, brush, style = style)
        is Outline.Generic -> drawPath(outline.path, brush, style = style)
    }
}

/**
 * Liquid glass, as the web app does it in "Smooth" mode: a near-opaque tint, a faint light from above, a soft shade low down and a thin
 * curved rim light (strong upper-left, faint lower-right). There is deliberately no backdrop blur: re-blurring what is behind a surface
 * on every frame is what makes budget phones stutter, and with a near-opaque tint the blur would barely show anyway.
 */
fun Modifier.liquidGlass(shape: Shape, dark: Boolean, tint: Color, rim: Float = 1f): Modifier = this
    .clip(shape)
    .background(tint)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val lit = if (dark) Color.White else Color.Black
        val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) .10f else .55f), Color.White.copy(alpha = .01f), Color.Transparent), endY = size.height * .55f)
        val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) .22f else .06f)), startY = size.height * .62f, endY = size.height)
        val rimA = Brush.linearGradient(
            0f to lit.copy(alpha = (if (dark) .50f else .16f) * rim), .24f to lit.copy(alpha = (if (dark) .22f else .08f) * rim), .52f to Color.Transparent,
            start = Offset.Zero, end = Offset(size.width, size.height),
        )
        val rimB = Brush.linearGradient(
            0f to Color.Transparent, .62f to Color.Transparent, .86f to lit.copy(alpha = .06f * rim), 1f to lit.copy(alpha = (if (dark) .16f else .06f) * rim),
            start = Offset.Zero, end = Offset(size.width, size.height),
        )
        val w1 = 1.1.dp.toPx()
        val w2 = .6.dp.toPx()
        onDrawWithContent {
            drawShapeOutline(outline, sheen)
            drawShapeOutline(outline, shade)
            drawContent()
            drawShapeOutline(outline, rimA, style = Stroke(w1))
            drawShapeOutline(outline, rimB, style = Stroke(w2))
        }
    }
