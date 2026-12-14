package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import app.naseem.ui.LocalPalette
import kotlinx.coroutines.delay

/** The colour of the word whose own clip is playing (the recitation highlight uses the accent). */
val WordTapColor = androidx.compose.ui.graphics.Color(0xFF3B9EE0)

/** What a held word shows: its translation ("tr") or transliteration ("tl"), falling back to the other if one is missing. */
fun wordTipText(hold: String, gloss: String, translit: String): String =
    (if (hold == "tl") translit.ifBlank { gloss } else gloss.ifBlank { translit })

/** Places the tooltip centred above the word it belongs to (below it if there is no room), kept on screen. */
private val aboveWord = object : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(8, (windowSize.width - popupContentSize.width - 8).coerceAtLeast(8))
        val above = anchorBounds.top - popupContentSize.height - 8
        return IntOffset(x, if (above >= 0) above else anchorBounds.bottom + 8)
    }
}

@Composable
private fun TipBubble(text: String) {
    val p = LocalPalette.current
    Text(
        text.ifBlank { "No meaning available" }, color = p.text, fontSize = 15.sp,
        modifier = Modifier.background(p.surface, RoundedCornerShape(12.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** The small bubble shown while a word is held. Call it inside the word's own layout so it anchors to it. */
@Composable
fun WordTip(text: String, onDismiss: () -> Unit) {
    LaunchedEffect(text) { delay(2600); onDismiss() }
    Popup(popupPositionProvider = aboveWord, onDismissRequest = onDismiss) { TipBubble(text) }
}

/** The same bubble at a given point inside the parent layout (for text drawn as one block, where there is no per-word layout to anchor to). */
@Composable
fun WordTipAt(text: String, offset: IntOffset, onDismiss: () -> Unit) {
    LaunchedEffect(text, offset) { delay(2600); onDismiss() }
    Popup(alignment = androidx.compose.ui.Alignment.TopStart, offset = offset, onDismissRequest = onDismiss) { TipBubble(text) }
}
