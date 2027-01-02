package app.naseem.ui.shell

import android.os.Build
import com.kyant.backdrop.isRuntimeShaderSupported
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize

// Adapted from LastWave (https://github.com/Clash-Projects/lastwave-native), GPL-3.0: shell/LiquidBottomTabs.kt.
// Naseem keeps the glass capsule, the draggable lens droplet, the press magnification and the drag highlight; the scroll-collapse geometry is left out
// (the bar stays full size in this mode).
// Collapse: MainActivity wraps the bar in collapsingNavBar(progress) and shows LiquidTabsPill (below) in its place, the same choreography LastWave uses.

private val LocalTabScale = staticCompositionLocalOf { { 1f } }

@Composable
private fun RowScope.TabItem(selected: Boolean, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scale = LocalTabScale.current
    Column(
        Modifier
            .graphicsLayer { shape = Capsule(); clip = true }
            .selectable(selected = selected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer { val s = scale(); scaleX = s; scaleY = s },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** The iOS-look navigation bar: a glass capsule over the page with a lens droplet that follows the selected tab and can be dragged between tabs. */
@Composable
internal fun LiquidTabsBar(
    items: List<LiquidNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onScrubSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val pal = app.naseem.ui.LocalPalette.current
    val isDark = pal.dark
    val perf = app.naseem.ui.LocalPerf.current
    val glass = !perf && Build.VERSION.SDK_INT >= 31   // blur + vibrancy (off in performance mode)
    val lensOn = glass && isRuntimeShaderSupported()   // refraction needs the runtime shader (Android 13+)
    val accentColor = pal.text
    val inactive = pal.text.copy(alpha = 0.55f)
    val tabsCount = items.size
    val barPad = 5.dp
    val barHeight = 72.dp
    val tabHeight = barHeight - barPad * 2
    val containerColor = if (!glass) pal.surface2 else if (!isDark) pal.surface.copy(alpha = 0.30f) else pal.surface.copy(alpha = 0.34f)

    val tabsBackdrop = rememberLayerBackdrop()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp).padding(bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val barWidth = (((maxWidth - 10.dp) / tabsCount).coerceIn(68.dp, 124.dp) * tabsCount + 10.dp).coerceAtMost(maxWidth)
        BoxWithConstraints(Modifier.width(barWidth).height(barHeight), contentAlignment = Alignment.CenterStart) {
            val density = LocalDensity.current
            val maxW = constraints.maxWidth.coerceAtLeast(1)
            val tabWidth = with(density) { ((maxW.toFloat() - 2 * barPad.toPx()) / tabsCount).coerceAtLeast(1f) }
            val offsetAnimation = remember { Animatable(0f) }
            val panelOffset by remember(density, maxW) {
                derivedStateOf {
                    val fraction = (offsetAnimation.value / maxW.toFloat()).fastCoerceIn(-1f, 1f)
                    with(density) { 4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
                }
            }
            val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
            val currentTabWidth by rememberUpdatedState(tabWidth)
            val currentIsLtr by rememberUpdatedState(isLtr)
            val currentSelected by rememberUpdatedState(selectedIndex)
            val currentOnSelect by rememberUpdatedState(onSelect)
            val currentOnScrub by rememberUpdatedState(onScrubSelect)
            val scope = rememberCoroutineScope()
            var currentIndex by remember { mutableIntStateOf(selectedIndex.fastCoerceIn(0, tabsCount - 1)) }
            val drag = remember(scope, tabsCount) {
                var dragged = false
                DampedDragAnimation(
                    animationScope = scope,
                    initialValue = currentSelected.fastCoerceIn(0, tabsCount - 1).toFloat(),
                    valueRange = 0f..(tabsCount - 1).toFloat(),
                    visibilityThreshold = 0.001f,
                    initialScale = 1f,
                    pressedScale = 78f / 56f,
                    onDragStarted = { dragged = false },
                    onDragStopped = {
                        val target = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                        currentIndex = target
                        animateToValue(target.toFloat())
                        if (dragged) { if (target != currentSelected) currentOnScrub(target) } else currentOnSelect(currentSelected)
                        scope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
                    },
                    onDrag = { _, dragAmount ->
                        if (abs(dragAmount.x) > 1f) dragged = true
                        updateValue((targetValue + dragAmount.x / currentTabWidth * if (currentIsLtr) 1f else -1f).fastCoerceIn(0f, (tabsCount - 1).toFloat()))
                        scope.launch { offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x) }
                    },
                )
            }
            LaunchedEffect(tabsCount) { snapshotFlow { currentSelected.fastCoerceIn(0, tabsCount - 1) }.collectLatest { currentIndex = it } }
            LaunchedEffect(drag) { snapshotFlow { currentIndex }.drop(1).collectLatest { drag.animateToValue(it.toFloat()) } }
            val highlight = remember(scope, drag, density, maxW) {
                InteractiveHighlight(
                    animationScope = scope,
                    position = { size, _ ->
                        Offset(
                            if (currentIsLtr) (drag.value + 0.5f) * currentTabWidth + panelOffset else size.width - (drag.value + 0.5f) * currentTabWidth + panelOffset,
                            size.height / 2f,
                        )
                    },
                )
            }

            // the capsule: solid in performance mode, live glass otherwise
            if (perf) Box(Modifier.fillMaxSize().graphicsLayer { translationX = panelOffset }.background(containerColor, Capsule()))
            else Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            if (glass) { vibrancy(); blur(16.dp.toPx()) }
                            if (lensOn) lens(20f.dp.toPx(), 24f.dp.toPx())
                        },
                        highlight = { if (lensOn) Highlight.Default else Highlight.Default.copy(alpha = 0.25f) },
                        shadow = { Shadow(radius = 18.dp, color = Color.Black.copy(alpha = if (!isDark) 0.12f else 0.42f)) },
                        layerBlock = {
                            if (lensOn && size.width > 0f) {
                                val s = lerp(1f, 1f + 16f.dp.toPx() / size.width, drag.pressProgress)
                                scaleX = s; scaleY = s
                            }
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(if (lensOn) highlight.modifier else Modifier),
            )

            val tabContent: @Composable RowScope.() -> Unit = {
                items.forEachIndexed { idx, item ->
                    val selected = selectedIndex == idx
                    val tint = if (selected) accentColor else inactive
                    TabItem(selected, { onSelect(idx) }) {
                        app.naseem.ui.AppIcon(item.icon, null, Modifier.size(26.dp), tint)
                        Text(item.label, color = tint, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // visible tabs
            Row(Modifier.graphicsLayer { translationX = panelOffset }.height(barHeight).fillMaxWidth().padding(barPad).selectableGroup(), verticalAlignment = Alignment.CenterVertically, content = tabContent)

            // an invisible tinted copy of the tabs, magnified while pressed, that the lens droplet refracts
            if (!perf) CompositionLocalProvider(LocalTabScale provides { lerp(1f, 1.2f, drag.pressProgress) }) {
                Row(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer { translationX = panelOffset }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { Capsule() },
                            effects = {
                                val progress = drag.pressProgress
                                if (glass) { vibrancy(); blur(16.dp.toPx()) }
                                if (lensOn && progress > 0.001f) lens(24f.dp.toPx() * progress, 24f.dp.toPx() * progress)
                            },
                            highlight = { Highlight.Default.copy(alpha = drag.pressProgress) },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .then(if (lensOn) highlight.modifier else Modifier)
                        .height(tabHeight)
                        .fillMaxWidth()
                        .padding(horizontal = barPad)
                        .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                    verticalAlignment = Alignment.CenterVertically,
                    content = tabContent,
                )
            }

            // the droplet
            if (perf) Box(
                Modifier
                    .padding(horizontal = barPad)
                    .graphicsLayer { translationX = if (isLtr) drag.value * tabWidth + panelOffset else size.width - (drag.value + 1f) * tabWidth + panelOffset }
                    .then(drag.modifier)
                    .height(tabHeight)
                    .fillMaxWidth(1f / tabsCount)
                    .background(if (!isDark) Color.Black.copy(0.08f) else Color.White.copy(0.12f), Capsule()),
            ) else Box(
                Modifier
                    .padding(horizontal = barPad)
                    .graphicsLayer {
                        translationX = if (isLtr) drag.value * tabWidth + panelOffset else size.width - (drag.value + 1f) * tabWidth + panelOffset
                    }
                    .then(highlight.gestureModifier)
                    .then(drag.modifier)
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                        shape = { Capsule() },
                        effects = {
                            val progress = drag.pressProgress
                            if (lensOn && progress > 0.001f) lens(12f.dp.toPx() * progress, 16f.dp.toPx() * progress, chromaticAberration = true)
                        },
                        highlight = { if (lensOn) Highlight.Default.copy(alpha = lerp(0.38f, 1f, drag.pressProgress)) else Highlight.Default.copy(alpha = 0f) },
                        shadow = { Shadow(alpha = if (lensOn) drag.pressProgress else 0f) },
                        innerShadow = { InnerShadow(radius = 8f.dp * drag.pressProgress, alpha = if (lensOn) drag.pressProgress else 0f) },
                        layerBlock = {
                            if (lensOn) {
                                scaleX = drag.scaleX; scaleY = drag.scaleY
                                val vel = drag.velocity / 10f
                                scaleX /= 1f - (vel * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (vel * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            }
                        },
                        onDrawSurface = {
                            val progress = drag.pressProgress
                            drawRect(if (!isDark) Color.Black.copy(0.08f) else Color.White.copy(0.10f), alpha = 1f - progress)
                            if (lensOn) drawRect(Color.Black.copy(alpha = 0.03f * progress))
                        },
                    )
                    .height(tabHeight)
                    .fillMaxWidth(1f / tabsCount),
            )
        }
    }
}

/** The compact form of the Liquid Tabs bar: a glass circle with the selected tab's icon. Tap to expand. Sized by collapsedNavPill. */
@Composable
internal fun LiquidTabsPill(item: LiquidNavigationItem, backdrop: Backdrop, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pal = app.naseem.ui.LocalPalette.current
    val perf = app.naseem.ui.LocalPerf.current
    val glass = !perf && Build.VERSION.SDK_INT >= 31
    val lensOn = glass && isRuntimeShaderSupported()
    val container = if (!glass) pal.surface2 else pal.surface.copy(alpha = if (pal.dark) 0.50f else 0.45f)
    val base = modifier.fillMaxSize()
    Box(
        (if (!glass) base.background(container, Capsule()) else base.drawBackdrop(
            backdrop = backdrop,
            shape = { Capsule() },
            effects = { vibrancy(); blur(16.dp.toPx()); if (lensOn) lens(16f.dp.toPx(), 20f.dp.toPx()) },
            highlight = { Highlight.Default.copy(alpha = if (lensOn) 1f else 0.25f) },
            shadow = { Shadow(radius = 18.dp, color = Color.Black.copy(alpha = if (!pal.dark) 0.12f else 0.42f)) },
            onDrawSurface = { drawRect(container) },
        )).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { app.naseem.ui.AppIcon(item.icon, item.label, Modifier.size(24.dp), pal.text) }
}
