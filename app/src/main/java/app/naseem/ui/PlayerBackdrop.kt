package app.naseem.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The player's background in the iOS look: one flat surface in the theme's background colour, a fine geometric line pattern (assets/pattern.png,
 * generated with Python) tinted in the accent that drifts very slowly, and the surah's name in the app's banner calligraphy behind the lyrics.
 * Everything is a solid colour at low opacity, no gradients, so it follows light, dark, AMOLED and every accent.
 */
@Composable
fun PlayerBackdrop(surah: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val tile = remember { runCatching { ctx.assets.open("pattern.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull() }
    val banner = remember { FontFamily(Font("fonts/sura_names.ttf", ctx.assets)) }
    val perf = LocalPerf.current
    val drift = if (perf) 0f else rememberInfiniteTransition(label = "backdrop").animateFloat(0f, 1f, infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart), label = "drift").value
    Box(modifier.background(p.bg)) {
        if (tile != null) Canvas(Modifier.fillMaxSize()) {
            val t = 200.dp.toPx()
            val side = t.toInt().coerceAtLeast(1)
            val o = (drift * t) % t
            val tint = ColorFilter.tint(p.accent.copy(alpha = if (p.dark) 0.09f else 0.12f))
            var y = -t + o
            while (y < size.height) {
                var x = -t + o
                while (x < size.width) {
                    drawImage(tile, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(side, side), colorFilter = tint)
                    x += t
                }
                y += t
            }
        }
        if (surah in 1..114) Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val c = p.accent.copy(alpha = if (p.dark) 0.16f else 0.20f)
            // Arabic reads right to left: the name sits on the left and the word "surah" on its right
            Text(surah.toString().padStart(3, '0'), fontFamily = banner, fontSize = 64.sp, color = c)
            Text("surah", fontFamily = banner, fontSize = 64.sp, color = c)
        }
    }
}
