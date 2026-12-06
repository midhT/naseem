package app.naseem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.naseem.ui.LocalPalette
import app.naseem.ui.NaseemTheme
import app.naseem.ui.screens.AdhkarScreen
import app.naseem.ui.screens.CalendarScreen
import app.naseem.ui.screens.FastingScreen
import app.naseem.ui.screens.HomeScreen
import app.naseem.ui.screens.MoreScreen
import app.naseem.ui.screens.QiblaScreen
import app.naseem.ui.screens.QuotesScreen
import app.naseem.ui.screens.QuranScreen
import app.naseem.ui.screens.SettingsScreen
import app.naseem.ui.screens.TasbeehScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Root() }
    }
}

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Prayer", Icons.Rounded.Home),
    Tab("Quran", Icons.Rounded.MenuBook),
    Tab("Adhkar", Icons.Rounded.Spa),
    Tab("Qibla", Icons.Rounded.Explore),
    Tab("More", Icons.Rounded.Apps),
)

@Composable
fun Root(vm: AppVm = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val st = s
    if (st == null) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF111314)))
        return
    }
    NaseemTheme(st.theme, st.accent) {
        val p = LocalPalette.current
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var sub by rememberSaveable { mutableStateOf<String?>(null) }
        BackHandler(enabled = sub != null) { sub = null }
        BackHandler(enabled = sub == null && tab != 0) { tab = 0 }

        Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val open = sub
                if (open != null) {
                    when (open) {
                        "settings" -> SettingsScreen(vm, st) { sub = null }
                        "tasbeeh" -> TasbeehScreen(vm, st) { sub = null }
                        "calendar" -> CalendarScreen(st) { sub = null }
                        "fasting" -> FastingScreen(vm, st) { sub = null }
                        "quotes" -> QuotesScreen { sub = null }
                        else -> sub = null
                    }
                } else when (tab) {
                    0 -> HomeScreen(vm, st, openSub = { sub = it }, openSettings = { sub = "settings" })
                    1 -> QuranScreen(vm, st)
                    2 -> AdhkarScreen()
                    3 -> QiblaScreen(st) { sub = "settings" }
                    else -> MoreScreen { sub = it }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                tabs.forEachIndexed { i, t ->
                    val on = tab == i && sub == null
                    Column(
                        Modifier.weight(1f).clickable { tab = i; sub = null }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon, contentDescription = t.label, tint = if (on) p.accent else p.muted)
                        Text(t.label, color = if (on) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
