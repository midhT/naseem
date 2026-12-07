package app.naseem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Content
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar

/** Today's quote on top, then the whole collection. Every quote carries its source and grade. */
@Composable
fun QuotesScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val all = remember { Content.quotes(ctx) }
    val today = remember { Content.quoteOfDay(ctx) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Daily quotes", back)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp).let { PaddingValues(it.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), it.calculateTopPadding(), it.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), 20.dp + app.naseem.ui.LocalBottomInset.current) }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow("Today")
                        Text("“${today.text}”", color = p.text, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
                        Body("${today.author} · ${today.source}", muted = true, size = 13)
                    }
                }
            }
            item { Eyebrow("All quotes · ${all.size}") }
            itemsIndexed(all, key = { _, q -> q.id }) { _, q ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Body("“${q.text}”")
                        Row { Body("${q.author} · ${q.source}${if (q.grade.isNotBlank()) " · ${q.grade}" else ""}", muted = true, size = 12) }
                    }
                }
            }
        }
    }
}
