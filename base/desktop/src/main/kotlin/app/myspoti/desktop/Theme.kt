// Myspoti's desktop look: the phone app's "Immersive" look (its black page, Inter, large bold
// titles, rounded covers, translucent raised parts and pink accent), for a mouse and a big screen.
// The spacing scale and the names of the type scale come from Kotify (https://github.com/dzirbel/kotify),
// Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The window's colours: the Immersive look's (`ui/immersive/ImmersiveTheme.kt` of the phone app). */
object Theme {
    /** The page: black, as the phone's Immersive pages. */
    val window = Color(0xFF000000)
    val background = window
    /** The side bar, the panel at the right and the player bar, a step over the page. */
    val panel = Color(0xFF0E0E10)
    /** Raised parts (Immersive's `Raised`): a field, a tile, a button's disc. */
    val surface = Color(0xFF1C1C1E)
    /** A part raised over a raised one, a tile under the pointer. */
    val surfaceHigh = Color(0xFF2C2C30)
    val text = Color.White
    /** Immersive's `TextSecondary`, opaque over the dark parts. */
    val muted = Color(0xFFA0A0A6)
    /** Immersive's `TextTertiary`. */
    val disabled = Color(0xFF616166)
    /** Immersive's own pink: what plays, what is on, the play buttons. */
    val accent = Color(0xFFFF4F7B)
    /** Immersive's `Separator`. */
    val divider = Color.White.copy(alpha = 0.10f)
    val imagePlaceholder = Color(0xFF1C1C1E)
    val selectedBackground = Color.White.copy(alpha = 0.10f)
    val hoverBackground = Color.White.copy(alpha = 0.06f)
    /** Immersive's glass: a translucent bar or capsule and its edge. */
    val glass = Color(0xFF2C2C34).copy(alpha = 0.94f)
    val glassEdge = Color.White.copy(alpha = 0.12f)

    /** The accent when [highlight], else [otherwise]. */
    fun highlighted(highlight: Boolean, otherwise: Color = text): Color = if (highlight) accent else otherwise
}

/** The spacing scale: every gap between elements is one of these. */
object Dimens {
    val space1 = 4.dp
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 20.dp
    val space5 = 32.dp

    val iconTiny = 16.dp
    val iconSmall = 20.dp
    val iconMedium = 36.dp
    val iconLarge = 48.dp

    val cornerSize = 6.dp
    val divider = 1.dp

    /** A page's cover. */
    val contentImage = 232.dp
    /** A card of a shelf or a grid at its narrowest, its margins included. */
    val gridCell = 188.dp

    /** The pages' side margin (Immersive's gutter, for a wide window). */
    val pagePadding = 28.dp
}

/** Inter, the Immersive look's typeface (the phone's `res/font/inter.ttf`, copied in at build time), at its text and display optical sizes. */
object Fonts {
    private fun inter(weight: Int, opticalSize: Float) = Font(
        "fonts/inter.ttf", FontWeight(weight), FontStyle.Normal,
        FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", opticalSize)),
    )
    private val weights = listOf(400, 500, 600, 700, 800)
    /** Null when the font cannot be read: the system's then. */
    val text: FontFamily = runCatching { FontFamily(weights.map { inter(it, 14f) }) }.getOrDefault(FontFamily.Default)
    val display: FontFamily = runCatching { FontFamily(weights.map { inter(it, 32f) }) }.getOrDefault(FontFamily.Default)
}

/** The type scale, Immersive's sizes for a desktop: titles bold in Inter Display, the rest Inter. */
object Type {
    private val base = TextStyle(fontFamily = Fonts.text)
    private val shown = TextStyle(fontFamily = Fonts.display)
    val h3 = shown.copy(fontSize = 48.sp, lineHeight = 56.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
    val h4 = shown.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val h5 = shown.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
    val h6 = shown.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
    val subtitle1 = base.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val subtitle2 = base.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val body1 = base.copy(fontSize = 15.sp, lineHeight = 21.sp)
    val body2 = base.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val caption = base.copy(fontSize = 13.sp, lineHeight = 18.sp)
    val overline = base.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold)
    val lyric = shown.copy(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp)
}

/** The window's theme, density and background, around whatever it shows. */
@Composable
fun DesktopWindow(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Theme.accent, onPrimary = Color.White, background = Theme.background, surface = Theme.surface,
        onBackground = Theme.text, onSurface = Theme.text, surfaceVariant = Theme.surfaceHigh, onSurfaceVariant = Theme.muted,
        outline = Theme.divider,
    )) {
        // A fractional desktop scale Java could not take whole (DisplayScale), and the covers asked at the pixels they fill.
        val awt = LocalDensity.current
        val density = if (DisplayScale.extra == 1f) awt else Density(awt.density * DisplayScale.extra, awt.fontScale)
        Images.density = density.density
        CompositionLocalProvider(LocalDensity provides density, LocalTextStyle provides Type.body2, LocalContentColor provides Theme.text) {
            Box(Modifier.fillMaxSize().background(Theme.window)) { content() }
        }
    }
}
