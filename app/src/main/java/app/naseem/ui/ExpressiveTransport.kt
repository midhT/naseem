package app.naseem.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Transport row adapted from LastWave's ExpressiveTransportControls (GPL-3.0): side buttons press-scale and nudge in the direction of travel,
 * the play button pulses on tap and its corners morph (32dp paused, 18dp playing) while the icon cross-scales between play and pause.
 * Used when the glass controls are unavailable (Android 12 and below, or performance mode).
 */
@Composable
fun ExpressiveTransport(playing: Boolean, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val fast = spring<Float>(0.75f, 1500f)
    val slow = spring<Float>(0.8f, 650f)
    val playSrc = remember { MutableInteractionSource() }
    val prevSrc = remember { MutableInteractionSource() }
    val nextSrc = remember { MutableInteractionSource() }
    val playScale by animateFloatAsState(if (playSrc.collectIsPressedAsState().value) 0.90f else 1f, slow, label = "playPress")
    val prevScale by animateFloatAsState(if (prevSrc.collectIsPressedAsState().value) 0.88f else 1f, slow, label = "prevPress")
    val nextScale by animateFloatAsState(if (nextSrc.collectIsPressedAsState().value) 0.88f else 1f, slow, label = "nextPress")
    val pulse = remember { Animatable(1f) }
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }
    val corner by animateDpAsState(if (playing) 18.dp else 32.dp, spring(0.8f, 650f), label = "playCorner")
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(56.dp).graphicsLayer { scaleX = prevScale; scaleY = prevScale }.clip(CircleShape).background(p.surface2)
                .clickable(interactionSource = prevSrc, indication = null) { scope.launch { prevNudge.snapTo(-10f); prevNudge.animateTo(0f, fast) }; onPrevious() },
            contentAlignment = Alignment.Center,
        ) { AppIcon(Icons.Rounded.SkipPrevious, "Previous ayah", Modifier.size(30.dp).graphicsLayer { translationX = prevNudge.value }, p.text) }
        Box(
            Modifier.width(120.dp).height(72.dp)
                .graphicsLayer { val s = playScale * pulse.value; scaleX = s; scaleY = s }
                .clip(RoundedCornerShape(corner)).background(p.accent)
                .clickable(interactionSource = playSrc, indication = null) { scope.launch { pulse.snapTo(1.07f); pulse.animateTo(1f, spring(0.5f, 420f)) }; onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(playing, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.82f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.82f)) }, label = "playPauseIcon") { on ->
                AppIcon(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (on) "Pause" else "Play", Modifier.size(36.dp), p.onAccent)
            }
        }
        Box(
            Modifier.size(56.dp).graphicsLayer { scaleX = nextScale; scaleY = nextScale }.clip(CircleShape).background(p.surface2)
                .clickable(interactionSource = nextSrc, indication = null) { scope.launch { nextNudge.snapTo(10f); nextNudge.animateTo(0f, fast) }; onNext() },
            contentAlignment = Alignment.Center,
        ) { AppIcon(Icons.Rounded.SkipNext, "Next ayah", Modifier.size(30.dp).graphicsLayer { translationX = nextNudge.value }, p.text) }
    }
}
