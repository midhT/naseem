package app.naseem

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import app.naseem.data.Keys
import app.naseem.ui.FullPlayer
import app.naseem.ui.MiniPlayer
import app.naseem.ui.LocalPalette
import app.naseem.ui.NaseemTheme
import app.naseem.ui.shell.LiquidNavigationBar
import app.naseem.ui.shell.LiquidTabsBar
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import app.naseem.ui.shell.LiquidNavigationItem
import app.naseem.ui.shell.LiquidNavigationPill
import app.naseem.ui.shell.LiquidTabsPill
import app.naseem.ui.shell.collapsedNavPill
import app.naseem.ui.shell.collapsingNavBar
import app.naseem.ui.shell.rememberChromeCollapseState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.CompositionLocalProvider
import app.naseem.ui.LocalBottomInset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import app.naseem.ui.screens.AdhkarScreen
import app.naseem.ui.screens.CalendarScreen
import app.naseem.ui.screens.FastingScreen
import app.naseem.ui.screens.HomeScreen
import app.naseem.ui.screens.MoreScreen
import app.naseem.ui.screens.ZakatScreen
import app.naseem.ui.screens.DuaLibraryScreen
import app.naseem.ui.screens.HadithScreen
import app.naseem.ui.Onboarding
import app.naseem.ui.screens.QiblaScreen
import app.naseem.ui.screens.QuotesScreen
import app.naseem.ui.screens.QuranScreen
import app.naseem.ui.screens.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Root() }
    }
}

private val navItems = listOf(
    LiquidNavigationItem("Prayer", Icons.Rounded.Home),
    LiquidNavigationItem("Quran", Icons.Rounded.MenuBook),
    LiquidNavigationItem("Adhkar", Icons.Rounded.Spa),
    LiquidNavigationItem("Qibla", Icons.Rounded.Explore),
    LiquidNavigationItem("More", Icons.Rounded.Apps),
)

@Composable
fun Root(vm: AppVm = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val st = s
    if (st == null) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF111314)))
        return
    }
    NaseemTheme(st.theme, st.accent, st.amoled, st.accentHue, st.iosUi, st.performanceMode) {
        val p = LocalPalette.current
        if (!st.onboarded) {
            Onboarding(vm, st) { vm.edit { it[Keys.ONBOARDED] = true } }
            return@NaseemTheme
        }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var sub by rememberSaveable { mutableStateOf<String?>(null) }
        BackHandler(enabled = sub != null) { sub = null }
        BackHandler(enabled = sub == null && tab != 0) { tab = 0 }

        var fullPlayer by rememberSaveable { mutableStateOf(false) }
        val player = vm.player
        LaunchedEffect(player.active) { if (!player.active) fullPlayer = false }
        BackHandler(enabled = fullPlayer) { fullPlayer = false }

        // LastWave's chrome: the page is the glass source, the nav bar / pill / mini player sample it, and scrolling collapses them.
        val liquidState = rememberLiquidState()
        // iOS style swaps the nav bar for LastWave's Liquid Tabs (a Kyant backdrop glass capsule with a lens droplet); that bar does not collapse on scroll
        val iosTabs = st.liquidTabs || st.iosUi
        val tabsBackdrop = rememberLayerBackdrop()
        val collapse = rememberChromeCollapseState(enabled = !fullPlayer)
        LaunchedEffect(tab, sub) { collapse.expand() }
        val navBlock = 80.dp
        val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val reserve = navBlock + navInset + if (player.active) 76.dp else 0.dp

        Box(Modifier.fillMaxSize().background(p.bg)) {
            Box(Modifier.fillMaxSize().imePadding().liquefiable(liquidState).then(if (iosTabs && !st.performanceMode) Modifier.layerBackdrop(tabsBackdrop) else Modifier).background(p.bg).nestedScroll(collapse.connection)) {
                CompositionLocalProvider(LocalBottomInset provides reserve) {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AnimatedContent(
                            targetState = (sub ?: "") + "|" + tab,
                            transitionSpec = { (fadeIn(tween(240)) + slideInVertically(tween(280)) { it / 28 }) togetherWith fadeOut(tween(120)) },
                            label = "screen",
                        ) { key ->
                            val open = key.substringBefore('|').ifEmpty { null }
                            val shownTab = key.substringAfter('|').toIntOrNull() ?: 0
                            Box(Modifier.fillMaxSize()) {
                                                if (open != null) {
                            when (open) {
                                "settings" -> SettingsScreen(vm, st) { sub = null }
                                "calendar" -> CalendarScreen(st) { sub = null }
                                "fasting" -> FastingScreen(vm, st) { sub = null }
                                "quotes" -> QuotesScreen { sub = null }
                                "zakat" -> ZakatScreen(st) { sub = null }
                                "duas" -> DuaLibraryScreen { sub = null }
                                "hadith" -> HadithScreen { sub = null }
                                else -> sub = null
                            }
                        } else when (shownTab) {
                            0 -> HomeScreen(vm, st, openSub = { sub = it }, openSettings = { sub = "settings" }, openProfile = { sub = "settings" })
                            1 -> QuranScreen(vm, st)
                            2 -> AdhkarScreen(st.haptics)
                            3 -> QiblaScreen(st) { sub = "settings" }
                            else -> MoreScreen { sub = it }
                        }
                            }
                        }
                    }
                }
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (player.active) {
                    MiniPlayer(player, liquidState, onOpen = { fullPlayer = true }, lift = navBlock + 4.dp, collapse = collapse.progress, modifier = Modifier.align(Alignment.BottomCenter))
                }
                val select: (Int) -> Unit = { i -> tab = i; sub = null }
                if (iosTabs) {
                    LiquidTabsBar(navItems, tab, onSelect = select, onScrubSelect = select, backdrop = tabsBackdrop, modifier = Modifier.align(Alignment.BottomCenter).collapsingNavBar(collapse.progress))
                    LiquidTabsPill(navItems[tab], tabsBackdrop, onClick = { collapse.expand() }, modifier = Modifier.align(Alignment.BottomStart).collapsedNavPill(collapse.progress))
                } else {
                    LiquidNavigationBar(
                        liquidState, navItems, tab, onSelect = select, onScrubSelect = select,
                        modifier = Modifier.align(Alignment.BottomCenter).collapsingNavBar(collapse.progress),
                    )
                    LiquidNavigationPill(
                        liquidState, navItems[tab], onClick = { collapse.expand() },
                        modifier = Modifier.align(Alignment.BottomStart).collapsedNavPill(collapse.progress),
                    )
                }
            }
            AnimatedVisibility(
                visible = fullPlayer && player.active,
                enter = slideInVertically(tween(380)) { it } + fadeIn(tween(240)),
                exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(200)),
            ) {
                val recs by vm.reciters.collectAsState()
                FullPlayer(player, recs, onClose = { fullPlayer = false }, onReciter = { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; player.changeReciter(r) })
            }
        }
    }
}
