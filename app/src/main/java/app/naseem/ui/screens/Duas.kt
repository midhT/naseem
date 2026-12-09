package app.naseem.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.DuaLibrary
import app.naseem.data.LibDua
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar

internal fun copyToClipboard(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

internal fun shareText(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    runCatching { ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** A rounded search field in the app's style, shared by the Dua and Hadith libraries. */
@Composable
internal fun LibrarySearch(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = p.text, fontSize = 16.sp), cursorBrush = SolidColor(p.accent),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
        decorationBox = { inner -> if (value.isEmpty()) Text(hint, color = p.muted, fontSize = 16.sp); inner() },
    )
}

private const val FAVOURITES = "Favourites"

private fun duaText(d: LibDua): String = buildString {
    append(d.arabic).append("\n\n")
    if (d.translit.isNotBlank()) append(d.translit).append("\n\n")
    append(d.meaning).append("\n\n").append(d.reference)
}

private fun LibDua.matches(q: String): Boolean = "$arabic $translit $meaning $reference $category".lowercase().contains(q)

/**
 * The Dua library, as in the web app: categories, search and favourites. Category list, then the duas in a category, then one dua in full.
 * Works offline from the bundled set; the public feed is checked when online.
 */
@Composable
fun DuaLibraryScreen(back: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val p = LocalPalette.current
    var duas by remember { mutableStateOf(DuaLibrary.load(ctx)) }
    var favs by remember { mutableStateOf(DuaLibrary.favourites(ctx)) }
    var feedNote by remember { mutableStateOf("Built-in duas work offline. Updates are checked when you are online.") }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val v = DuaLibrary.refresh(ctx)
        if (v != null) { duas = DuaLibrary.load(ctx); feedNote = "Dua library updated · content v$v." }
        else feedNote = "Offline: showing the saved Dua library."
    }
    BackHandler(enabled = openId != null) { openId = null }
    BackHandler(enabled = openId == null && category != null) { category = null }

    val open = duas.firstOrNull { it.id == openId }
    val onBack: () -> Unit = {
        if (openId != null) openId = null else if (category != null) category = null else back()
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (open != null) "Dua" else category ?: "Dua library", onBack)
        if (open != null) {
            val fav = open.id in favs
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Eyebrow(open.category)
                FlatCard(Modifier.fillMaxWidth()) {
                    Text(open.arabic, color = p.text, fontSize = 28.sp, lineHeight = 52.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                }
                if (open.translit.isNotBlank()) Text(open.translit, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
                Body(open.meaning, size = 16)
                Body(open.reference, muted = true, size = 13)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(if (fav) "♥ Saved" else "♡ Favourite", filled = fav) { favs = DuaLibrary.toggleFavourite(ctx, open.id) }
                    PillButton("Copy", filled = false) { copyToClipboard(ctx, "Dua", duaText(open)) }
                    PillButton("Share", filled = false) { shareText(ctx, duaText(open)) }
                }
            }
        } else {
        val q = query.trim().lowercase()
        val inCategory: List<LibDua>? = category?.let { c -> if (c == FAVOURITES) duas.filter { it.id in favs } else duas.filter { it.category == c } }
        val shown: List<LibDua>? = when {
            q.isNotEmpty() -> (inCategory ?: duas).filter { it.matches(q) }
            else -> inCategory
        }
        LibrarySearch(query, { query = it }, if (category == null) "Search all duas or meanings" else "Search in $category", Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
        if (shown == null) {
            val cats = remember(duas) { duas.map { it.category }.distinct() }
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "fav") { CategoryRow(FAVOURITES, "${favs.count { id -> duas.any { it.id == id } }} saved") { category = FAVOURITES } }
                items(cats, key = { it }) { c -> CategoryRow(c, "${duas.count { it.category == c }} duas") { category = c } }
                item(key = "note") { Body(feedNote, Modifier.padding(top = 6.dp), muted = true, size = 12) }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (shown.isEmpty()) item(key = "none") {
                    Body(if (category == FAVOURITES && q.isEmpty()) "No favourites yet. Tap ♡ on a dua to keep it here." else "No matching duas.", muted = true)
                }
                items(shown, key = { it.id }) { d ->
                    DuaCard(d, d.id in favs, onFav = { favs = DuaLibrary.toggleFavourite(ctx, d.id) }) { openId = d.id }
                }
            }
        }
        }
    }
}

@Composable
private fun CategoryRow(title: String, sub: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    FlatCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Body(sub, muted = true, size = 13)
            }
            Text("›", color = p.muted, fontSize = 24.sp)
        }
    }
}

@Composable
private fun DuaCard(d: LibDua, fav: Boolean, onFav: () -> Unit, onClick: () -> Unit) {
    val p = LocalPalette.current
    FlatCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Eyebrow(d.category, Modifier.weight(1f))
                Text(if (fav) "♥" else "♡", color = if (fav) p.accent else p.muted, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onFav).padding(6.dp))
            }
            Text(d.arabic, color = p.text, fontSize = 22.sp, lineHeight = 40.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.End, maxLines = 3, modifier = Modifier.fillMaxWidth())
            Body(d.meaning, muted = true, size = 14)
            Body(d.reference, muted = true, size = 12)
        }
    }
}
