package app.naseem.ui.screens

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Keys
import app.naseem.data.Mushaf
import app.naseem.data.MushafPrefs
import app.naseem.data.QuranRepo
import app.naseem.data.QuranTranslations
import app.naseem.data.TranslationsPicker
import app.naseem.data.Reciters
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.ReciterDialog
import app.naseem.ui.TajweedLegend
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/** Arabic text size 1..10 <-> the stored size in sp (20..42). */
private fun fontOf(level: Int) = 20 + (level - 1) * 5 / 2
private fun levelOf(font: Int) = (((font - 20) * 2f / 5f).roundToInt() + 1).coerceIn(1, 10)

/**
 * The reading settings, laid out like Quran.com's: a bottom sheet with three tabs (Arabic, Translation, Word by word). Used by the verse-by-verse
 * reader, the flowing Reading view and the printed pages, so a change made in one is seen in all. [onEdition] (printed pages only) is told
 * when the script or line count changes so the page can be re-fetched; [onChanged] fires after any other change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSheet(vm: AppVm, s: UserSettings, repo: QuranRepo, onEdition: ((Mushaf) -> Unit)? = null, onChanged: () -> Unit = {}, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val reciters by vm.reciters.collectAsState()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }   // forces a re-read of the choices that are not in MushafPrefs
    val rev = MushafPrefs.rev.intValue              // any change to MushafPrefs, from any screen
    fun changed() { tick++; onChanged() }

    val ed = remember(tick, rev) { MushafPrefs.edition(ctx) }
    val tj = remember(tick, rev) { MushafPrefs.tajweed(ctx) }
    val printed = remember(tick, rev) { MushafPrefs.printed(ctx) }
    val level = levelOf(s.quranFont)
    val indoFont = remember { try { FontFamily(Typeface.createFromAsset(ctx.assets, "fonts/indopak_nastaleeq.ttf")) } catch (e: Exception) { FontFamily.Serif } }

    var showTr by remember { mutableStateOf(false) }
    var showMulti by remember { mutableStateOf(false) }
    var showRec by remember { mutableStateOf(false) }
    var trName by remember { mutableStateOf("") }
    LaunchedEffect(s.quranTranslationId) {
        trName = if (s.quranTranslationId == 20) "Saheeh International" else "Translation #${s.quranTranslationId}"
        try { repo.translations().firstOrNull { it.id == s.quranTranslationId }?.let { trName = it.name } } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    if (showTr) TranslationPicker(repo, s.quranTranslationId, { o -> vm.edit { it[Keys.QURAN_TRANSLATION_ID] = o.id }; changed() }) { showTr = false }
    if (showMulti) TranslationsPicker(repo) { showMulti = false; changed() }
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    if (showRec) ReciterDialog(reciters, reciter.id, { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; if (vm.player.active) vm.player.changeReciter(r); changed() }) { showRec = false }

    fun setEdition(m: Mushaf) { MushafPrefs.setEdition(ctx, m); if (onEdition != null && m != ed) onEdition(m) else changed() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = p.surface, contentColor = p.text) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth()) {
                listOf("Arabic", "Translation", "Word by word").forEachIndexed { i, t ->
                    Column(Modifier.weight(1f).clickable { tab = i }.padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t, color = if (tab == i) p.accent else p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
                        Box(Modifier.fillMaxWidth().height(if (tab == i) 2.dp else 1.dp).background(if (tab == i) p.accent else p.line))
                    }
                }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (tab) {
                    0 -> {
                        // live preview of the chosen script and size
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface2).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Preview", color = p.muted, fontSize = 12.sp)
                            Text(
                                "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.text, fontSize = s.quranFont.sp, lineHeight = (s.quranFont * 1.9f).sp, textAlign = TextAlign.Right,
                                style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = if (ed.indopak) indoFont else FontFamily.Serif, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Segmented(listOf("Uthmani", "IndoPak", "Tajweed"), if (ed.indopak) 1 else if (tj) 2 else 0) { i ->
                            when (i) {
                                0 -> { MushafPrefs.setTajweed(ctx, false); setEdition(Mushaf.MADANI) }
                                1 -> { MushafPrefs.setTajweed(ctx, false); setEdition(if (ed.indopak) ed else Mushaf.INDOPAK) }
                                else -> { MushafPrefs.setTajweed(ctx, true); setEdition(Mushaf.MADANI) }
                            }
                        }
                        if (tj && !ed.indopak) {
                            TajweedLegend(p.dark, p.text)
                            Body("Tajweed colours show in verse by verse. Reading and printed pages stay plain.", muted = true, size = 12)
                        }
                        Text("Reading layout", color = p.text, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Flowing text", !printed) { MushafPrefs.setPrinted(ctx, false); changed() }
                            Chip("Printed pages", printed) { MushafPrefs.setPrinted(ctx, true); changed() }
                        }
                        if (printed && ed.indopak) {
                            Text("Lines", color = p.text, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("604 pages", ed == Mushaf.INDOPAK) { setEdition(Mushaf.INDOPAK) }
                                Chip("15 lines", ed == Mushaf.INDOPAK15) { setEdition(Mushaf.INDOPAK15) }
                                Chip("16 lines", ed == Mushaf.INDOPAK16) { setEdition(Mushaf.INDOPAK16) }
                            }
                        }
                        if (printed) {
                            Text("Page layout", color = p.text, fontWeight = FontWeight.SemiBold)
                            val ayahMode = remember(tick, rev) { MushafPrefs.ayahMode(ctx) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Printed lines", !ayahMode) { MushafPrefs.setAyahMode(ctx, false); changed() }
                                Chip("Ayah per line", ayahMode) { MushafPrefs.setAyahMode(ctx, true); changed() }
                            }
                            val zoom = remember(tick, rev) { MushafPrefs.zoom(ctx) }
                            Stepper("Page zoom", ((zoom - 1f) / 0.25f).roundToInt() + 1, max = 9) { v -> MushafPrefs.setZoom(ctx, 1f + (v - 1) * 0.25f); changed() }
                        }
                        Stepper("Font size", level) { v -> vm.edit { it[Keys.QURAN_FONT] = fontOf(v) }; changed() }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface2).clickable { showRec = true }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Selected reciter", color = p.muted, fontSize = 12.sp)
                                Text(reciter.name, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            Text("›", color = p.muted, fontSize = 24.sp)
                        }
                    }
                    1 -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Show translation", color = p.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Switch(checked = s.quranTr, onCheckedChange = { v -> vm.edit { it[Keys.QURAN_TR] = v }; changed() })
                        }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface2).clickable { showTr = true }.padding(16.dp)) {
                            Text("Selected translation", color = p.muted, fontSize = 12.sp)
                            Text(trName, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Chip("Add more translations", false) { showMulti = true }
                        val size = remember(tick, rev) { QuranTranslations.size(ctx) }
                        Stepper("Font size", ((size - 0.85f) / 0.05f).roundToInt() + 1) { v -> QuranTranslations.setSize(ctx, 0.85f + (v - 1) * 0.05f); changed() }
                        Text("Translation layout", color = p.text, fontWeight = FontWeight.SemiBold)
                        val lay = remember(tick, rev) { MushafPrefs.trLayout(ctx) }
                        Choice("Line by line", "Start each verse in its own card", lay == "line") { MushafPrefs.setTrLayout(ctx, "line"); changed() }
                        Choice("Text", "Read verses as flowing text", lay == "text") { MushafPrefs.setTrLayout(ctx, "text"); changed() }
                        Choice("Justified", "Align text evenly on both sides", lay == "just") { MushafPrefs.setTrLayout(ctx, "just"); changed() }
                    }
                    else -> {
                        Body("Word by word meaning from Quran.com. It needs internet the first time for each surah.", muted = true, size = 13)
                        Text("On click", color = p.text, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Recitation", true) { } }
                        Text("On hold", color = p.text, fontWeight = FontWeight.SemiBold)
                        val hold = remember(tick, rev) { MushafPrefs.wordHold(ctx) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Translation", hold == "tr") { MushafPrefs.setWordHold(ctx, "tr"); changed() }
                            Chip("Transliteration", hold == "tl") { MushafPrefs.setWordHold(ctx, "tl"); changed() }
                        }
                        Text("Below each word", color = p.text, fontWeight = FontWeight.SemiBold)
                        val below = remember(tick, rev) { MushafPrefs.wordBelow(ctx) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Off", below == "off") { MushafPrefs.setWordBelow(ctx, "off"); vm.edit { it[Keys.QURAN_WBW] = false }; changed() }
                            Chip("Translation", below == "tr") { MushafPrefs.setWordBelow(ctx, "tr"); vm.edit { it[Keys.QURAN_WBW] = true }; changed() }
                            Chip("Transliteration", below == "tl") { MushafPrefs.setWordBelow(ctx, "tl"); vm.edit { it[Keys.QURAN_WBW] = true }; changed() }
                        }
                        Body("Under-word meanings show in verse by verse.", muted = true, size = 12)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Reset", color = p.muted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        MushafPrefs.setTajweed(ctx, false); MushafPrefs.setPrinted(ctx, false); MushafPrefs.setAyahMode(ctx, false); MushafPrefs.setZoom(ctx, 1f); MushafPrefs.setWordHold(ctx, "tr"); MushafPrefs.setWordBelow(ctx, "off"); MushafPrefs.setTrLayout(ctx, "line")
                        QuranTranslations.setSize(ctx, 1f)
                        vm.edit { it[Keys.QURAN_FONT] = 28; it[Keys.QURAN_WBW] = false }
                        setEdition(Mushaf.MADANI)
                    }.padding(10.dp),
                )
                Box(Modifier.weight(1f))
                PillButton("Done") { onDismiss() }
            }
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val ios = app.naseem.ui.LocalIos.current
    if (ios) { app.naseem.ui.IosSegmented(options, selected, onSelect); return }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.surface2).padding(if (ios) 3.dp else 4.dp)) {
        options.forEachIndexed { i, t ->
            val thumb = if (ios) (if (p.dark) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.White) else p.bg
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (i == selected) thumb else androidx.compose.ui.graphics.Color.Transparent).clickable { onSelect(i) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, color = if (i == selected) p.text else p.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, max: Int = 10, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("–", color = p.text, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { if (value > 1) onChange(value - 1) }.padding(horizontal = 18.dp, vertical = 4.dp))
        Text("$value", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
        Text("+", color = p.text, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { if (value < max) onChange(value + 1) }.padding(horizontal = 18.dp, vertical = 4.dp))
    }
}

@Composable
private fun Choice(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(BorderStroke(if (on) 1.5.dp else 1.dp, if (on) p.accent else p.line), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(sub, color = p.muted, fontSize = 13.sp)
        }
        Box(Modifier.size(22.dp).clip(RoundedCornerShape(50)).border(BorderStroke(2.dp, if (on) p.accent else p.line), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            if (on) Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(p.accent))
        }
    }
}
