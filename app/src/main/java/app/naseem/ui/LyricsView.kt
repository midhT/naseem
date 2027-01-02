package app.naseem.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Quick departure, long soft landing (LastWave's lyric glide curve). */
private val LyricEase = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val ANCHOR = 0.22f
private val PreviousAlpha = 0.40f
private val FutureAlpha = floatArrayOf(0.58f, 0.44f, 0.34f, 0.26f)
private val FutureBlur = floatArrayOf(2f, 3.5f, 5f, 6.5f)
private const val PreviousBlur = 4f
private const val UnsungWord = 0.30f

/** Blur steps built once: quantised radii, so rows never allocate an effect while the list moves. Below Android 12 it falls back to fading. */
private val blurEffects: Array<BlurEffect?>? = if (android.os.Build.VERSION.SDK_INT >= 31) Array(33) { i -> if (i == 0) null else BlurEffect(i / 2f, i / 2f) } else null

private inline fun rowValue(index: Int, focus: Float, value: (Int) -> Float): Float {
    val lower = floor(focus).toInt()
    val f = focus - lower
    val a = value(index - lower)
    val b = value(index - lower - 1)
    return a + (b - a) * f
}

/**
 * The surah verse by verse, laid out like LastWave's synced lyrics. One continuous focus value glides from verse to verse and every row
 * is drawn from its distance to it: the verse being recited is sharp and full size, the ones around it fall back in size, opacity
 * and blur. The recited verse keeps its place near the top, the edges fade out, and inside it the words light up as they are said, the
 * current one with a soft glow. Dragging the list lifts the blur so any verse can be read and tapped. [verses] is (ayah number, Arabic text).
 */
@Composable
fun LyricsView(
    verses: List<Pair<Int, String>>,
    current: Int,
    word: Int,
    currentWords: List<Pair<Int, String>>?,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val perfMode = LocalPerf.current
    val state = rememberLazyListState()
    if (verses.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Loading verses…", color = p.muted, fontSize = 14.sp) }
        return
    }
    val activeIdx = verses.indexOfFirst { it.first == current }
    val focus = remember { Animatable(activeIdx.coerceAtLeast(0).toFloat()) }
    var gliding by remember { mutableStateOf(false) }
    LaunchedEffect(activeIdx) {
        if (activeIdx < 0) return@LaunchedEffect
        if (abs(focus.value - activeIdx) > 6f) focus.snapTo(activeIdx.toFloat()) else focus.animateTo(activeIdx.toFloat(), tween(520, easing = LyricEase))
    }
    // follow scroll: the active verse settles at the anchor, with the same curve as the focus
    LaunchedEffect(activeIdx, verses.size) {
        if (activeIdx < 0) return@LaunchedEffect
        gliding = true
        try {
            val vh = state.layoutInfo.viewportSize.height
            val anchor = if (vh > 0) (vh * ANCHOR).roundToInt() else 0
            val item = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIdx + 1 }
            if (item == null) state.scrollToItem(activeIdx + 1, -anchor)
            else state.animateScrollBy((item.offset - anchor).toFloat(), tween(560, easing = LyricEase))
        } finally { gliding = false }
    }
    val browsing = state.isScrollInProgress && !gliding
    val reveal by animateFloatAsState(if (browsing) 1f else 0f, tween(if (browsing) 120 else 700), label = "browse")

    LazyColumn(
        state = state,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val h = size.height
                val top = 28.dp.toPx(); val bottom = 90.dp.toPx()
                if (h > top + bottom) drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, (top / h) to Color.Black, ((h - bottom) / h) to Color.Black, 1f to Color.Transparent, startY = 0f, endY = h),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        // a lead spacer lets the first verses reach the anchor; the tail lets the last one
        item(key = "lead") { Spacer(Modifier.height(24.dp)) }
        itemsIndexed(verses, key = { _, v -> v.first }) { index, v ->
            val on = index == activeIdx
            val sweep = on && !currentWords.isNullOrEmpty() && word > 0
            val glow = p.accent
            val text: AnnotatedString = remember(v, on, sweep, word, currentWords, p) {
                buildAnnotatedString {
                    if (sweep) {
                        currentWords!!.forEachIndexed { i, (pos, w) ->
                            if (i > 0) append(" ")
                            when {
                                pos == word -> withStyle(SpanStyle(color = p.text, fontWeight = FontWeight.Bold, shadow = Shadow(glow.copy(alpha = 0.55f), Offset.Zero, 22f))) { append(w) }
                                pos < word -> withStyle(SpanStyle(color = p.text)) { append(w) }
                                else -> withStyle(SpanStyle(color = p.text.copy(alpha = UnsungWord))) { append(w) }
                            }
                        }
                    } else append(v.second)
                    withStyle(SpanStyle(color = p.muted, fontSize = 15.sp, fontWeight = FontWeight.Normal)) { append("  ﴿${v.first}﴾") }
                }
            }
            Text(
                text, color = p.text, fontSize = 27.sp, lineHeight = 52.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.Rtl),
                modifier = Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val f = focus.value
                        val a = rowValue(index, f) { r -> when { r == 0 -> 1f; r < 0 -> PreviousAlpha; else -> FutureAlpha.getOrElse(r - 1) { FutureAlpha.last() } } }
                        val s = rowValue(index, f) { r -> if (r == 0) 1f else 0.94f }
                        val b = rowValue(index, f) { r -> when { r == 0 -> 0f; r < 0 -> PreviousBlur; else -> FutureBlur.getOrElse(r - 1) { FutureBlur.last() } } } * (1f - reveal)
                        alpha = a + (maxOf(a, 0.78f) - a) * reveal
                        scaleX = s; scaleY = s
                        val fx = if (perfMode) null else blurEffects
                        if (fx != null) renderEffect = fx[(b * 2f).roundToInt().coerceIn(0, 32)] else alpha *= 1f - (b / 40f).coerceIn(0f, 0.4f)
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap(v.first) }
                    .padding(vertical = 14.dp),
            )
        }
        item(key = "tail") { Spacer(Modifier.height(420.dp)) }
    }
}
