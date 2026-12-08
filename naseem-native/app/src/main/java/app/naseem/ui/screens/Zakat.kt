package app.naseem.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.GlassCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar

private val fields = listOf(
    "cash" to "Cash and savings",
    "gold" to "Gold (value)",
    "silver" to "Silver (value)",
    "investments" to "Investments and shares",
    "inventory" to "Business stock",
    "receivable" to "Money owed to you",
)

/** The web app's estimate, unchanged: 2.5% of (assets minus debts) when that reaches the nisab and a lunar year has passed. Not a full fiqh engine. */
@Composable
fun ZakatScreen(s: UserSettings, back: () -> Unit) {
    val p = LocalPalette.current
    val values = remember { mutableStateMapOf<String, String>() }
    var haul by remember { mutableStateOf(true) }
    fun num(k: String): Double = values[k]?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: 0.0
    val assets = fields.sumOf { num(it.first) }
    val debts = num("debts")
    val net = (assets - debts).coerceAtLeast(0.0)
    val nisab = num("nisab")
    val meets = nisab > 0 && net >= nisab
    val due = if (meets && haul) net * 0.025 else 0.0

    Column(Modifier.fillMaxSize()) {
        TopBar("Zakat calculator", back)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Body("Enter amounts in your own currency. Nothing leaves this phone.", muted = true, size = 13)
            (fields + ("debts" to "Debts you owe now") + ("nisab" to "Nisab in your currency")).forEach { (k, label) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Eyebrow(label)
                    BasicTextField(
                        value = values[k] ?: "", onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' }) values[k] = v }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(p.accent),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(BorderStroke(1.dp, p.line), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            Body("The nisab is the value of 85 g of gold or 595 g of silver at today's price. Look up the current price yourself and enter it; many scholars use the silver figure.", muted = true, size = 12)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("A full lunar year has passed", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Switch(checked = haul, onCheckedChange = { haul = it })
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row { Body("Assets", Modifier.weight(1f), muted = true); Body("%,.2f".format(assets)) }
                    Row { Body("Debts", Modifier.weight(1f), muted = true); Body("%,.2f".format(debts)) }
                    Row { Body("Net", Modifier.weight(1f), muted = true); Body("%,.2f".format(net)) }
                    Eyebrow("Zakat due (2.5%)")
                    Text("%,.2f".format(due), color = p.accent, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Body(
                        when {
                            nisab <= 0 -> "Enter the nisab to see whether zakat is due."
                            !meets -> "Your net wealth is below the nisab, so zakat is not due."
                            !haul -> "Zakat becomes due once a lunar year has passed over this wealth."
                            else -> "Zakat is due on this amount."
                        }, muted = true, size = 13,
                    )
                }
            }
            Body("This is an estimate for guidance. For jewellery, business, debts and special cases, ask a qualified scholar.", muted = true, size = 12)
        }
    }
}
