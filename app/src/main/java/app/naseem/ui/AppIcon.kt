package app.naseem.ui

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import app.naseem.R

/**
 * iOS-look icons: with iOS style on, a Material symbol is swapped for the matching Cupertino line icon (res/drawable/ic_cupertino_*, copied from
 * LastWave, which adapted them from Rapleify). Symbols without a match keep the Material glyph, so nothing ever goes missing.
 */
@DrawableRes
private fun cupertino(name: String): Int? = when (name) {
    "ArrowBack" -> R.drawable.ic_cupertino_back
    "SkipPrevious" -> R.drawable.ic_cupertino_play_back
    "SkipNext" -> R.drawable.ic_cupertino_play_forward
    "PlayArrow" -> R.drawable.ic_cupertino_play
    "Pause" -> R.drawable.ic_cupertino_pause_bars
    "Close" -> R.drawable.ic_cupertino_close_outline
    "KeyboardArrowDown" -> R.drawable.ic_cupertino_chevron_down_outline
    "Home" -> R.drawable.ic_cupertino_home
    "Explore" -> R.drawable.ic_cupertino_compass_outline
    "Apps" -> R.drawable.ic_cupertino_apps_outline
    "DarkMode" -> R.drawable.ic_cupertino_moon
    "LightMode" -> R.drawable.ic_cupertino_sunny_outline
    "MenuBook" -> R.drawable.ic_cupertino_library_outline
    "Spa" -> R.drawable.ic_cupertino_sparkles_outline
    else -> null
}

@Composable
fun AppIcon(imageVector: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    val res = if (LocalIos.current) cupertino(imageVector.name.substringAfterLast('.')) else null
    if (res == null) Icon(imageVector, contentDescription, modifier, tint)
    else Icon(painterResource(res), contentDescription, modifier, tint)
}
