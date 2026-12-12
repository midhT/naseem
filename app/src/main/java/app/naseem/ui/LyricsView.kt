package app.naseem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The surah verse by verse, like the web app's Lyrics view: the verse being recited is highlighted (with the current word lit) and kept
 * near the middle of the list, and tapping a verse recites from it. [verses] is (ayah number, Arabic text).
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
    val state = rememberLazyListState()
    LaunchedEffect(current, verses.size) {
        val idx = verses.indexOfFirst { it.first == current }
        if (idx >= 0) {
            val vh = state.layoutInfo.viewportSize.height
            val itemH = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }?.size ?: 0
            val offset = if (vh > 0) -(vh / 2 - itemH / 2).coerceAtLeast(0) else 0
            state.animateScrollToItem(idx, offset)
        }
    }
    if (verses.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Loading verses…", color = p.muted, fontSize = 14.sp) }
        return
    }
    LazyColumn(state = state, modifier = modifier, contentPadding = PaddingValues(vertical = 60.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(verses, key = { _, v -> v.first }) { _, v ->
            val on = v.first == current
            val shape = RoundedCornerShape(16.dp)
            Box(
                Modifier.fillMaxWidth().clip(shape)
                    .background(if (on) p.surface2 else p.bg)
                    .border(BorderStroke(1.dp, if (on) p.accent else p.line), shape)
                    .clickable { onTap(v.first) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (on && !currentWords.isNullOrEmpty()) {
                    ReciteText(v.second, currentWords, word, p.text, p.accent, 24, Modifier.fillMaxWidth(), TextAlign.Center)
                } else {
                    Text(
                        v.second, color = if (on) p.accent else p.muted, fontSize = 24.sp, lineHeight = 44.sp, fontFamily = FontFamily.Serif,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center,
                        style = TextStyle(textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}
