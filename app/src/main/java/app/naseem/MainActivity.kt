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
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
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
        val navBlock = if (iosTabs) 92.dp else 80.dp
        val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val reserve = navBlock + navInset + if (player.active) 76.dp else 0.dp

        Box(Modifier.fillMaxSize().background(p.bg)) {
            Box(Modifier.fillMaxSize().imePadding().then(if (iosTabs) (if (st.performanceMode) Modifier else Modifier.layerBackdrop(tabsBackdrop)) else Modifier.liquefiable(liquidState)).background(p.bg).nestedScroll(collapse.connection)) {
                CompositionLocalProvider(LocalBottomInset provides reserve) {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        // Tabs stay composed once visited (LastWave keeps its pager pages the same way), so switching only fades and never composes on the animation frames.
                        // Quran, Adhkar and More are warmed a moment after launch. Qibla holds the compass sensors, so it is composed only while shown.
                        val warmed = remember { mutableStateListOf(true, false, false, false, false) }
                        LaunchedEffect(Unit) { delay(700); warmed[1] = true; delay(500); warmed[4] = true; delay(500); warmed[2] = true }
                        LaunchedEffect(tab) { warmed[tab] = true }
                        for (i in 0..4) {
                            if (i == 3 && tab != 3) continue
                            if (!warmed[i]) continue
                            val shown = sub == null && tab == i
                            val a by animateFloatAsState(if (shown) 1f else 0f, tween(170), label = "tab$i")
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .layout { m, c ->
                                        if (a <= 0f) layout(0, 0) {} else { val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(0, 0) } }
                                    }
                                    .graphicsLayer { alpha = a },
                            ) {
                                when (i) {
                                    0 -> HomeScreen(vm, st, openSub = { sub = it }, openSettings = { tab = 4 }, openProfile = { tab = 4 })
                                    1 -> QuranScreen(vm, st)
                                    2 -> AdhkarScreen(st.haptics)
                                    3 -> QiblaScreen(st) { sub = "settings/loc" }
                                    else -> MoreScreen(vm, st) { sub = it }
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = sub ?: "",
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                            label = "sub",
                        ) { open ->
                            if (open.isEmpty()) Box(Modifier.fillMaxSize()) else Box(Modifier.fillMaxSize().background(p.bg)) {
                                when (open) {
                                                                        "calendar" -> CalendarScreen(st) { sub = null }
                                    "fasting" -> FastingScreen(vm, st) { sub = null }
                                    "quotes" -> QuotesScreen { sub = null }
                                    "zakat" -> ZakatScreen(st) { sub = null }
                                    "duas" -> DuaLibraryScreen { sub = null }
                                    "hadith" -> HadithScreen { sub = null }
                                    else -> if (open.startsWith("settings")) SettingsScreen(vm, st, open.substringAfter('/', "")) { sub = null } else sub = null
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
                enter = slideInVertically(spring(0.90f, 480f, androidx.compose.ui.unit.IntOffset.VisibilityThreshold)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(spring(0.94f, 340f, androidx.compose.ui.unit.IntOffset.VisibilityThreshold)) { it } + fadeOut(tween(160)),
            ) {
                val recs by vm.reciters.collectAsState()
                FullPlayer(player, recs, onClose = { fullPlayer = false }, onReciter = { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; player.changeReciter(r) })
            }
        }
    }
}
