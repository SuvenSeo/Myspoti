/*
 * Background method adapted from Laya (https://github.com/impin2rex/Laya), GPL 3.0.
 * Source files: app/src/main/java/com/music/laya/ui/components/ArtworkBackdrop.kt
 * and sharedUi/src/commonMain/kotlin/com/music/laya/ui/theme/ArtworkPalette.kt.
 * Only the background method is adapted: the flat palette background, the blurred
 * wash and the gradient that dissolves the wash into the solid colour. No Laya
 * player, lyrics, queue, controls or other screen is copied. This file stays
 * under the GPL 3.0, as does Myspoti, and Laya is listed in THIRD_PARTY_NOTICES.md.
 *
 * V4 fade, 2026 12 09: one continuous fade, not two. The cover fade and the wash
 * fade use the same eased stops in page coordinates, starting at 0.78 of the
 * cover, ending fully solid at the cover foot, 0.60 of the page. The solid is
 * sampled from the bottom band of the cover, not from the whole palette, so the
 * colour at the fade end matches the cover bottom. Laya TopFadeBlur is the
 * model for the eased stops: 12 stops there, 16 stops here, EaseOutCubic.
 * V3 started the fade at 0.35 and washed out the cover. V4 keeps the cover
 * sharp down to 0.78 and fades only in the last 0.22 of the cover.
 * V5 frosted glass, 2026 12 09: the area below the cover is no longer a flat
 * solid. The blurred wash now runs the full page, and the tint over it ends
 * at 0.70 at the cover foot and rises gently to 0.85 at the page foot, so the
 * blurred artwork shows through as frosted glass and white text still reads.
 * Laya has no frosted layer below the cover in its phone player: its phone
 * player keeps the mesh, its full artwork blur is for tablets and for lyrics
 * and queue. This frosted layer is built from the same blurred wash with a
 * tint laid over the blur, the order Laya TopFadeBlur uses for its scrim.
 */
package com.music.spotui.ui.immersive.player

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import app.myspoti.engine.R
import com.bumptech.glide.Glide
import com.bumptech.glide.integration.compose.CrossFade
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.music.spotui.di.COVER_DECODE_PX
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.MeshPalette
import com.music.spotui.ui.look.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One shared portrait cover layout for every portrait player variant.
 *
 * Decisions recorded in the audit folder before this code was written:
 * share 0.60 of full page height, background by the Laya method in this file,
 * fade inside the cover box only, Canvas only inside the top cover area,
 * light appearance uses the lightest sampled colour with dark text.
 */
const val APPLE_COVER_SHARE = 0.60f

/** The one fade starts here, as a fraction of the cover height. */
const val COVER_FADE_START = 0.78f

/** Eased fade stops, more than the 12 stops in Laya TopFadeBlur. */
const val COVER_FADE_STOPS = 16

/** The bottom band of the cover, as fractions of its height, top to bottom. */
const val BOTTOM_BAND_TOP = 0.82f
const val BOTTOM_BAND_BOTTOM = 0.98f

/** Tint alpha of the bottom band solid at the cover foot, where the frosted glass starts. */
const val FROST_TINT_FOOT = 0.70f

/** Tint alpha of the bottom band solid at the page foot, after the gentle darkening below the cover. */
const val FROST_TINT_BOTTOM = 0.85f

/** Tint alpha at 0.80 of the page, on the gentle rise from the foot to the bottom. */
const val FROST_TINT_MID = 0.78f

/** The wash blur, exactly as in Laya ArtworkBackdrop. */
private val LAYA_WASH_BLUR = 72.dp

/** The wash scale on both axes, exactly as in Laya ArtworkBackdrop. */
private const val LAYA_WASH_SCALE = 1.4f

/** Fallback solid when the palette has no colour yet. */
private val APPLE_DARK_FALLBACK = Color(0xFF2A2A2A)

/**
 * Spread between the strongest and weakest channel, colour you can see,
 * unlike HSL saturation. Laya uses this chroma check at 0.08.
 */
fun layaChroma(color: Color): Float =
    maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)

/** Below this a swatch is black, white or grey to the eye, whatever hue HSL assigns it. */
private const val LAYA_MIN_CHROMA = 0.08f

/**
 * Keeps neutral artwork neutral instead of inventing a hue for it, exactly
 * as in Laya adaptedArtworkSaturation. A saturation below 0.12 is kept as is,
 * so a grey cover stays grey and a near black cover stays near black without
 * turning pink or brown. Above 0.12 the saturation is coerced to the range.
 */
fun adaptedArtworkSaturation(source: Float, minimum: Float, maximum: Float): Float {
    val saturation = source.coerceIn(0f, 1f)
    return if (saturation < 0.12f) saturation else saturation.coerceIn(minimum, maximum)
}

/**
 * The Laya palette background, adapted to the Myspoti MeshPalette.
 *
 * Laya reads a seed of dominant and vibrant colours from the artwork.
 * Myspoti MeshPalette holds four colours from the same 128 px decode, with
 * artworkMeshColors sorted by population descending, so the first colour is
 * the dominant colour, the most populous swatch. Vibrant in Laya is the
 * colour with the highest saturation weighted by population. Myspoti
 * MeshPalette carries no population, so the most chromatic colour, the
 * largest channel spread, is used as the vibrant proxy. A raw saturation
 * pick alone can land on a tiny dark pixel, so chroma is the safer proxy.
 * If the dominant colour has no real chroma, the vibrant colour is used
 * instead when it does, as in Laya playerTint, so a mostly black cover
 * with a coloured detail does not give a grey page when the cover itself
 * is coloured.
 *
 * Dark mode, as in Laya Seed toPalette: saturation coerced to 0.20 to 0.62,
 * lightness fixed at 0.13, so the background is near black but keeps its hue.
 * Light mode: saturation coerced to 0.14 to 0.50, lightness fixed at 0.91,
 * so the background is pale but keeps its hue. No new image decode: the
 * palette already read at 128 px is the source.
 */
fun layaPaletteBackground(palette: MeshPalette): Color {
    val colors = palette.colors
    if (colors.isEmpty()) return if (Immersive.light) Immersive.Page else APPLE_DARK_FALLBACK
    val dominant = colors.first()
    val vibrant = colors.maxByOrNull { color -> layaChroma(color) }
    val source = if (layaChroma(dominant) >= LAYA_MIN_CHROMA) {
        dominant
    } else if (vibrant != null && layaChroma(vibrant) >= LAYA_MIN_CHROMA) {
        vibrant
    } else {
        dominant
    }
    return layaDarkLight(source)
}

/** The Laya dark and light rule, shared by the palette solid and the bottom band solid. */
fun layaDarkLight(source: Color): Color {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(source.toArgb(), it) }
    return if (Immersive.light) {
        hsl[1] = adaptedArtworkSaturation(hsl[1], 0.14f, 0.50f)
        hsl[2] = 0.91f
        Color(ColorUtils.HSLToColor(hsl))
    } else {
        hsl[1] = adaptedArtworkSaturation(hsl[1], 0.20f, 0.62f)
        hsl[2] = 0.13f
        Color(ColorUtils.HSLToColor(hsl))
    }
}

/**
 * Mean colour of the bottom band of a cover bitmap, rows 0.82 to 0.98 of its
 * height, columns 0.05 to 0.95 of its width, sampled every 2 px on the small
 * 128 px copy the palette already uses. The bottom band is what the eye sees
 * at the cover foot, so the solid must match this band, not the whole cover.
 * For Starboy, measured on the phone screenshot, the bottom band mean is
 * RGB 51 11 41, hex 330b29, and the Laya rule below turns it into RGB 53 12 43,
 * hex 350c2b, a difference of 2 1 2, near zero. The old whole palette solid
 * for Starboy was red dominant, about RGB 53 13 13, off by 28 in blue, which
 * is the seam the eye found at the cover foot.
 */
fun artworkBottomBandColor(bitmap: Bitmap): Color {
    val w = bitmap.width
    val h = bitmap.height
    val y0 = (h * BOTTOM_BAND_TOP).toInt().coerceIn(0, h - 1)
    val y1 = (h * BOTTOM_BAND_BOTTOM).toInt().coerceIn(y0, h - 1)
    val x0 = (w * 0.05f).toInt().coerceIn(0, w - 1)
    val x1 = (w * 0.95f).toInt().coerceIn(x0, w - 1)
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0L
    var y = y0
    while (y <= y1) {
        var x = x0
        while (x <= x1) {
            val c = bitmap.getPixel(x, y)
            r += android.graphics.Color.red(c)
            g += android.graphics.Color.green(c)
            b += android.graphics.Color.blue(c)
            n += 1
            x += 2
        }
        y += 2
    }
    if (n == 0L) return Color.Black
    return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
}

/** Bottom band mean passed through the Laya dark and light rule. */
fun bottomBandSolid(mean: Color): Color = layaDarkLight(mean)

/**
 * The solid for the area below the cover, sampled from the bottom band.
 * Loads the same 128 px bitmap the palette already reads, on a worker thread,
 * so Glide reuses the cached decode. Until it loads, and on a song change
 * until the new band is known, the last solid stays, so a song change never
 * flashes through a wrong colour. Falls back to the whole palette solid when
 * there is no image to read.
 */
@Composable
fun rememberBottomBandSolid(imageUrl: String?, palette: MeshPalette): Color {
    val context = LocalContext.current
    var solid by remember { mutableStateOf(layaPaletteBackground(palette)) }
    val scope = rememberCoroutineScope()
    DisposableEffect(imageUrl) {
        var target: CustomTarget<Bitmap>? = null
        var job: Job? = null
        if (!imageUrl.isNullOrBlank()) {
            target = Glide.with(context.applicationContext)
                .asBitmap()
                .load(imageUrl)
                .override(COVER_DECODE_PX, COVER_DECODE_PX)
                .disallowHardwareConfig()
                .into(object : CustomTarget<Bitmap>() {
                    override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                        job = scope.launch(Dispatchers.Default) {
                            val next = bottomBandSolid(artworkBottomBandColor(resource))
                            withContext(Dispatchers.Main) { solid = next }
                        }
                    }
                    override fun onLoadCleared(placeholder: Drawable?) = Unit
                })
        }
        onDispose { job?.cancel(); target?.let { Glide.with(context.applicationContext).clear(it) } }
    }
    return solid
}

/**
 * The solid colour for the area below the cover. This is the bottom band
 * solid, not the whole palette solid. Kept under its old name so the two
 * player variants need no other change except passing the cover url.
 */
@Composable
fun appleCoverSolid(palette: MeshPalette, imageUrl: String?): Color =
    rememberBottomBandSolid(imageUrl, palette)

/**
 * Eased fade alpha, as in Laya TopFadeBlur: EaseOutCubic, slope 0 at the
 * end, so the fade arrives at solid with no kink and no line at its foot.
 */
fun coverFadeAlpha(t: Float): Float = EaseOutCubic.transform(t.coerceIn(0f, 1f))

/**
 * The 16 eased fade stops inside the cover box, fractions 0.78 to 1.00.
 * The alpha ends at the frosted tint, not at full solid, so the sharp cover
 * dissolves into the frosted blur below it with no hard edge at its foot.
 */
fun appleCoverFadeStops(solid: Color): List<Pair<Float, Color>> =
    (0 until COVER_FADE_STOPS).map { i ->
        val t = i / (COVER_FADE_STOPS - 1f)
        val fraction = COVER_FADE_START + (1f - COVER_FADE_START) * t
        fraction to solid.copy(alpha = coverFadeAlpha(t) * FROST_TINT_FOOT)
    }

/**
 * The fade at the foot of the top cover, one continuous eased fade, 16 stops,
 * starting at 0.78 of the cover, ending at the frosted tint at its foot.
 * Applied inside the cover box only, so it never darkens the credits below.
 * The V3 fade started at 0.35 and washed out the lower half of the cover.
 * The V4 fade keeps the cover sharp down to 0.78 and fades only in the last
 * 0.22, just above the title, as in the Apple references. V5 ends the fade
 * in frosted glass instead of flat solid, so the blur continues smoothly
 * through the cover foot into the area below.
 */
fun Modifier.appleCoverFade(solid: Color): Modifier = background(
    Brush.verticalGradient(*appleCoverFadeStops(solid).toTypedArray()),
)

/**
 * The same eased fade in page coordinates, for the wash behind the cover.
 * Start page is 0.78 times the 0.60 cover share, 0.468 of the page, end page
 * is the cover foot, 0.60 of the page. The cover fade and the wash fade are
 * the same function of page height, so at any height the solid alpha over
 * the sharp cover and over the blurred wash agree, and there is no second
 * seam at 0.72, where the old wash ended. Below the cover foot the tint
 * rises gently, 0.70 at 0.60, 0.78 at 0.80, 0.85 at 1.00, so the blurred
 * artwork keeps showing through as frosted glass while the page darkens
 * gently toward the bottom and white text stays readable.
 */
fun washFadeStops(solid: Color): List<Pair<Float, Color>> {
    val startPage = COVER_FADE_START * APPLE_COVER_SHARE
    val endPage = APPLE_COVER_SHARE
    val stops = mutableListOf<Pair<Float, Color>>()
    stops += 0f to solid.copy(alpha = 0f)
    for (i in 0 until COVER_FADE_STOPS) {
        val t = i / (COVER_FADE_STOPS - 1f)
        val fraction = startPage + (endPage - startPage) * t
        stops += fraction to solid.copy(alpha = coverFadeAlpha(t) * FROST_TINT_FOOT)
    }
    stops += 0.80f to solid.copy(alpha = FROST_TINT_MID)
    stops += 1.00f to solid.copy(alpha = FROST_TINT_BOTTOM)
    return stops
}

/** The wash decode size: the 640 px size the list already has in cache. */
private const val LAYA_WASH_DECODE_PX = 640

/** Hoisted wash request, so a fresh lambda per composition never reruns it. */
private val WashRequest:
    com.bumptech.glide.integration.compose.RequestBuilderTransform<android.graphics.drawable.Drawable> =
    { it.override(LAYA_WASH_DECODE_PX) }

/**
 * The Laya background, adapted to Myspoti Glide image loading and the
 * Myspoti palette code. No new image library is added for this.
 *
 * Stack, from Laya ArtworkBackdrop, with the V5 frosted glass below the
 * cover: one flat bottom band solid as the base, then a blurred copy of the
 * artwork filling the whole page, scaled 1.4 on both axes so blur edges
 * never show, blurred 72 dp, then the one unified eased fade over the blur,
 * the same stops as the cover fade, ending at the frosted tint at the cover
 * foot and rising gently to the page foot, so the blur shows through below
 * the cover as frosted glass, with no flat opaque layer and no hard line.
 * Below API 31, and when reduce motion is on, the flat tint carries the
 * page on its own. Myspoti has no reduce dynamic blur setting, so reduce
 * motion is the gate, as in ImmersiveLyricsPanel.
 *
 * The sharp Apple cover sits on top of this background, covering its top
 * 0.60, so the wash shows only through the cover fade, as the sharp texture
 * dissolves into the blurred texture, then into the frosted glass, in one
 * ramp. Only AppleMusicPlayer, the Full bleed portrait player, uses this
 * background, so Original and the podcast players are untouched by it.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun AppleCoverBackground(
    palette: MeshPalette,
    imageUrl: String?,
    modifier: Modifier = Modifier,
) {
    val background = rememberBottomBandSolid(imageUrl, palette)
    val reduceMotion = rememberReduceMotion()
    val canBlur = !reduceMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(modifier.background(background)) {
        if (canBlur && !imageUrl.isNullOrBlank()) {
            GlideImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                transition = CrossFade,
                loading = placeholder(R.drawable.placeholder),
                failure = placeholder(R.drawable.placeholder),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(1.0f)
                    .graphicsLayer {
                        scaleX = LAYA_WASH_SCALE
                        scaleY = LAYA_WASH_SCALE
                    }
                    .blur(LAYA_WASH_BLUR, BlurredEdgeTreatment.Unbounded),
                requestBuilderTransform = WashRequest,
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(*washFadeStops(background).toTypedArray()),
                ),
        )
    }
}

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
