package app.naseem.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tajweed rule classes as Quran.com marks them, with the colour and name used in the legend. */
private class Rule(val cls: String, val name: String, val dark: Color, val light: Color)

private val RULES = listOf(
    Rule("ham_wasl", "Hamzat wasl", Color(0xFFAAAAAA), Color(0xFF888888)),
    Rule("slnt", "Silent letter", Color(0xFFAAAAAA), Color(0xFF888888)),
    Rule("laam_shamsiyah", "Lam shamsiyyah", Color(0xFFAAAAAA), Color(0xFF888888)),
    Rule("madda_normal", "Madd (2)", Color(0xFFFF9B54), Color(0xFFD9772B)),
    Rule("madda_permissible", "Madd (2, 4, 6)", Color(0xFFFFB946), Color(0xFFD98F10)),
    Rule("madda_necessary", "Madd (6)", Color(0xFFFF5A4D), Color(0xFFC4281B)),
    Rule("madda_obligatory", "Madd (4-5)", Color(0xFFFF6B8A), Color(0xFFC72F55)),
    Rule("qalaqah", "Qalqalah", Color(0xFF52C7F0), Color(0xFF1B8DB8)),
    Rule("ikhfa_shafawi", "Ikhfa shafawi", Color(0xFFD97CE0), Color(0xFFA03EA8)),
    Rule("ikhfa", "Ikhfa", Color(0xFFD97CE0), Color(0xFFA03EA8)),
    Rule("idgham_shafawi", "Idgham shafawi", Color(0xFF6FD58B), Color(0xFF2E9E50)),
    Rule("iqlab", "Iqlab", Color(0xFF7C8BFF), Color(0xFF3D4DD0)),
    Rule("idgham_ghunnah", "Idgham with ghunnah", Color(0xFF6FD58B), Color(0xFF2E9E50)),
    Rule("idgham_wo_ghunnah", "Idgham without ghunnah", Color(0xFF8AD0A0), Color(0xFF3E8E5A)),
    Rule("idgham_mutajanisayn", "Idgham mutajanisayn", Color(0xFF8AD0A0), Color(0xFF3E8E5A)),
    Rule("idgham_mutaqaribayn", "Idgham mutaqaribayn", Color(0xFF8AD0A0), Color(0xFF3E8E5A)),
    Rule("ghunnah", "Ghunnah", Color(0xFF55D6A8), Color(0xFF1B9E78)),
)

private val TAG = Regex("<tajweed\\s+class=\"?([a-z_]+)\"?[^>]*>(.*?)</tajweed>", RegexOption.DOT_MATCHES_ALL)
private val ANY_TAG = Regex("<[^>]+>")

/** Turns Quran.com's tajweed markup into coloured text. Unknown classes and the verse-end span are left in the base colour. */
fun tajweedAnnotated(markup: String, base: Color, dark: Boolean): AnnotatedString = buildAnnotatedString {
    var at = 0
    // drop the verse-end sign the API embeds; the reader draws its own
    val src = markup.replace(Regex("<span[^>]*class=\"?end\"?[^>]*>.*?</span>", RegexOption.DOT_MATCHES_ALL), "")
    for (m in TAG.findAll(src)) {
        append(ANY_TAG.replace(src.substring(at, m.range.first), ""))
        val rule = RULES.firstOrNull { it.cls == m.groupValues[1] }
        val inner = ANY_TAG.replace(m.groupValues[2], "")
        if (rule == null) append(inner) else withStyle(SpanStyle(color = if (dark) rule.dark else rule.light)) { append(inner) }
        at = m.range.last + 1
    }
    append(ANY_TAG.replace(src.substring(at), ""))
}.let { it }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TajweedLegend(dark: Boolean, textColor: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RULES.distinctBy { it.name }.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(10.dp).background(if (dark) r.dark else r.light, CircleShape))
                Text(r.name, color = textColor, fontSize = 11.sp)
            }
        }
    }
}
