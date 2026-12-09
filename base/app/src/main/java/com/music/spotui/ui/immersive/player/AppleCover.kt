package com.music.spotui.ui.immersive.player

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.MeshPalette

/**
 * One shared portrait cover layout for every portrait player variant.
 *
 * Decisions recorded in the audit folder before this code was written:
 * share 0.60 of page height, solid colour sampled from the cover, fade inside
 * the cover box only, Canvas only inside the top cover area, light appearance
 * uses the lightest sampled colour with dark text.
 */
const val APPLE_COVER_SHARE = 0.60f

/** White text reads on a colour of at most this luminance. */
private const val APPLE_DARK_MAX_LUMINANCE = 0.14f

/** Dark text reads on a colour of at least this luminance. */
private const val APPLE_LIGHT_MIN_LUMINANCE = 0.85f

/** Fallback solid when the palette has no colour yet. */
private val APPLE_DARK_FALLBACK = Color(0xFF2A2A2A)

/**
 * One solid colour sampled from the cover for the area below the fade.
 * Dark appearance: the darkest palette colour, darkened until white text
 * reads on it. Light appearance: the lightest palette colour, lightened
 * until the existing dark text tokens read on it. No new image decode:
 * the palette already read at 128 px is the source.
 */
fun appleCoverSolid(palette: MeshPalette): Color {
    val colors = palette.colors
    if (colors.isEmpty()) return if (Immersive.light) Immersive.Page else APPLE_DARK_FALLBACK
    return if (Immersive.light) {
        val lightest = colors.maxByOrNull { it.luminance() } ?: return Immersive.Page
        var out = lightest
        var t = 0f
        while (out.luminance() < APPLE_LIGHT_MIN_LUMINANCE && t < 0.9f) {
            t += 0.05f
            out = lerp(lightest, Color.White, t)
        }
        out
    } else {
        val darkest = colors.minByOrNull { it.luminance() } ?: return APPLE_DARK_FALLBACK
        var out = darkest
        var t = 0f
        while (out.luminance() > APPLE_DARK_MAX_LUMINANCE && t < 0.9f) {
            t += 0.05f
            out = lerp(darkest, Color.Black, t)
        }
        out
    }
}

/**
 * The fade at the foot of the top cover: transparent over the cover, then
 * into the solid colour, with middle stops so the transition never reads
 * as a hard line. Applied inside the cover box only, so it never darkens
 * the credits below.
 */
fun Modifier.appleCoverFade(solid: Color): Modifier = background(
    Brush.verticalGradient(
        0.52f to Color.Transparent,
        0.72f to solid.copy(alpha = 0.55f),
        0.88f to solid.copy(alpha = 0.92f),
        1.00f to solid,
    ),
)

/** The sleeve decode size the player uses, kept here so the preload matches it. */
private const val APPLE_SLEEVE_PRELOAD_PX = 2048

/** Preload the 2048 px sleeve for [url] on a background thread. */
fun preloadAppleSleeve(context: android.content.Context, url: String) {
    if (url.isBlank()) return
    com.bumptech.glide.Glide.with(context.applicationContext)
        .load(url)
        .override(APPLE_SLEEVE_PRELOAD_PX, APPLE_SLEEVE_PRELOAD_PX)
        .preload()
}
