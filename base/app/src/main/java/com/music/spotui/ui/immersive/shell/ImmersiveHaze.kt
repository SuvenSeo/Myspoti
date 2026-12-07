/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/components/OptimizedHaze.kt at edc1e6f.
 * Modified for Myspoti, 2026-10.
 */
package com.music.spotui.ui.immersive.shell

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.music.spotui.data.preferences.GlassIntensityPref
import com.music.spotui.data.preferences.SolidSurfacesPref
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.shell.backdrop.backdrops.LayerBackdrop
import com.music.spotui.ui.immersive.shell.backdrop.backdrops.layerBackdrop
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * The app's own page, provided once by the host while the Immersive look is on: the identity a
 * surface is checked against to tell "the page behind me" from a Haze state of the caller's own.
 * The page itself is recorded by [immersiveHazeSource] into [LocalImmersiveBackdrop] (or
 * [LocalImmersiveFrostPage]), not into this state.
 *
 * Null (the default) means no page is being sampled: the bars then fall back to a plain
 * translucent fill.
 */
val LocalImmersiveHaze = compositionLocalOf<HazeState?> { null }

/**
 * The page recording the frost samples instead of Haze: provided by the host on Android 12+
 * while Liquid Glass is off. It is the same recording as the Liquid Glass one, which follows a
 * page or tab transition frame by frame (slide and fade); Haze's sampling kept showing the old
 * page until the transition ended. Null below Android 12, where Haze does not blur anyway.
 */
val LocalImmersiveFrostPage = compositionLocalOf<LayerBackdrop?> { null }

/** A [HazeState] kept for the lifetime of the calling composition. */
@Composable
fun rememberImmersiveHazeState(): HazeState = remember { HazeState() }

/**
 * Marks this content as what the frosted bars blur. Put it on the NavHost (or the screen's
 * scrolling content), not on the bars themselves. No-op when no [LocalImmersiveHaze] is provided.
 *
 * It records the content once, into the one page recording the bars and the glass read
 * ([LocalImmersiveBackdrop], or [LocalImmersiveFrostPage] while the frost is on). It no longer
 * records a second copy for Haze: every surface that could sample one already samples the page
 * recording through [immersiveFrost], so the Haze layer was a full extra pass over the whole page
 * on every frame of every scroll that nothing read (see [hazeFrost], the only Haze reader, which
 * only runs when no page recording exists at all).
 */
@Composable
fun Modifier.immersiveHazeSource(
    backdrop: LayerBackdrop? = LocalImmersiveBackdrop.current,
    frost: LayerBackdrop? = LocalImmersiveFrostPage.current,
): Modifier {
    val page = backdrop ?: frost
    return if (page == null) this else this.layerBackdrop(page)
}

/**
 * Keeps Haze's visual style while sampling at a third of the resolution: a blur this wide hides
 * the missing pixels, and the bars are redrawn on every frame of every scroll. Over the app's own
 * page ([LocalImmersiveHaze]) with [LocalImmersiveFrostPage] provided, the same frost is drawn
 * from that recording instead ([immersivePageFrost]). The "Glass" setting scales the tint's alpha
 * and the blur here, so the frost follows the same steps as the Liquid Glass.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
internal fun Modifier.immersiveFrost(
    state: HazeState,
    tint: Color = Immersive.GlassFill.copy(alpha = 0.55f),
    blur: Float = 24f,
): Modifier {
    if (SolidSurfacesPref.on) return this.immersiveSolidPlate(tint)
    val intensity = GlassIntensityPref.level
    val body = tint.copy(alpha = (tint.alpha * intensity.bodyScale).coerceIn(0f, 1f))
    val radius = blur * intensity.diffusionScale
    val page = LocalImmersiveFrostPage.current
    if (page != null && state === LocalImmersiveHaze.current) return this.immersivePageFrost(page, body, radius)
    return hazeFrost(state, body, radius)
}

@OptIn(ExperimentalHazeApi::class)
private fun Modifier.hazeFrost(state: HazeState, tint: Color, blur: Float): Modifier = hazeEffect(state) {
    inputScale = HazeInputScale.Fixed(0.33f)
    backgroundColor = Immersive.Page
    tints = listOf(HazeTint(tint))
    blurRadius = blur.dp
    noiseFactor = 0f
}

/**
 * The glass of the floating bars: [shape]-clipped frost over the page when one is provided,
 * the material without its sample when nothing can be blurred, and the hairline edge in both
 * cases.
 *
 * With Liquid Glass on (Settings > Display, Android 12+, see [rememberLiquidGlassActive]) and
 * [state] the app's own page ([LocalImmersiveHaze], the default), the same call draws real glass
 * instead: the page refracted through a lens, a rim of light and a soft shadow
 * ([immersiveLiquidGlass]). A [state] of your own keeps its frost; null draws the fallback.
 *
 * Below Android 12 nothing can blur the page live, so every surface gets [immersiveFlatGlass]:
 * the same body and rim and shadow, sampled from the page's own colour. It is the same material
 * to look at, which is what Android 10 and 11 need not to look like a different app.
 *
 * @param interactionSource the surface's own press source: it scales a little under the finger
 * and springs back, and the glass lens bulges (iOS 26). Null for a surface that is not tapped.
 * @param liquid false keeps the frost even while Liquid Glass is on (a surface that would cost
 * too much, or that must stay flat).
 * @param tint null takes the material's own body for each path; [GlassClearTint] is a clear plate.
 */
@Composable
internal fun Modifier.immersiveGlassSurface(
    shape: Shape,
    state: HazeState? = LocalImmersiveHaze.current,
    liquid: Boolean = true,
    interactionSource: androidx.compose.foundation.interaction.InteractionSource? = null,
    tint: Color? = null,
): Modifier {
    val page = LocalImmersiveBackdrop.current
    val press = rememberGlassPress(interactionSource)
    // "Solid surfaces": no sample and no lens, the flat material opaque (see [immersiveFlatGlass]).
    if (SolidSurfacesPref.on) {
        val pressed = if (press == null) this else this.graphicsLayer {
            val s = 1f - 0.04f * press()
            scaleX = s
            scaleY = s
        }
        return pressed.immersiveFlatGlass(shape, tint ?: GlassTint, solid = true)
    }
    if (liquid && page != null && state != null && state === LocalImmersiveHaze.current) {
        // Not clipped here: the glass clips itself, and its shadow falls outside the shape.
        return this.immersiveLiquidGlass(shape, page, tint = tint ?: GlassTint, press = press)
    }
    val pressed = if (press == null) this else this.graphicsLayer {
        val s = 1f - 0.04f * press()
        scaleX = s
        scaleY = s
    }
    if (state != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return pressed
            .clip(shape)
            .then(if (tint == null) Modifier.immersiveFrost(state) else Modifier.immersiveFrost(state, tint))
            .border(1.dp, Immersive.GlassEdge, shape)
    }
    return pressed.immersiveFlatGlass(shape, tint ?: GlassTint)
}

/**
 * The rim of a surface with nothing to sample: light from above, as the Liquid Glass highlight
 * reads. On the light palette a light rim would vanish, so it is drawn as a soft dark one.
 */
private val FlatGlassRim: Brush get() = if (Immersive.light) Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.14f),
    0.55f to Color.Black.copy(alpha = 0.04f),
    1f to Color.Black.copy(alpha = 0.08f),
) else Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.26f),
    0.55f to Color.White.copy(alpha = 0.07f),
    1f to Color.White.copy(alpha = 0.14f),
)

/** How much of the page's colour goes into a fallback body, so the bar belongs to the page under it. */
private const val FLAT_PAGE_MIX = 0.35f

/** The fallback's shadow, as far and as soft as the Liquid Glass one. */
private val FLAT_SHADOW = 18.dp

/**
 * The body under "Solid surfaces": the app's raised fill, the material's own tint laid over it at
 * that tint's weight, and opaque whatever the tint was — the translucency is what the setting
 * turns off. It is a known colour, so the text on it has a floor: white is about 15:1 and
 * [Immersive.TextSecondary] about 7:1, both over the 4.5:1 body text needs. Opaque is the point;
 * this is the contrast floor, not a look.
 */
private fun solidBody(tint: Color): Color =
    lerp(Immersive.Raised, tint.copy(alpha = 1f), tint.alpha).copy(alpha = 1f)

/** The body of a surface under "Solid surfaces"; the rim and shadow come from the caller, as for the frost. */
internal fun Modifier.immersiveSolidPlate(tint: Color): Modifier = drawBehind {
    drawRect(solidBody(tint))
}

/**
 * The material with nothing to sample (Android 10/11, and any glass the app cannot blur): the
 * body in the page's own colour at the weight this size takes, the specular rim and the soft
 * shadow the Liquid Glass casts. No CPU snapshot blur: a static capture of the page went stale
 * as it scrolled. With [solid] ("Solid surfaces") the body is the raised material instead, opaque.
 */
@Composable
private fun Modifier.immersiveFlatGlass(shape: Shape, tint: Color, solid: Boolean = false): Modifier {
    val body = GlassIntensityPref.level.bodyScale
    return this
        .shadow(FLAT_SHADOW, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
        .clip(shape)
        .drawBehind {
            if (solid) {
                drawRect(solidBody(tint))
            } else {
                // The same weight the live glass gives this surface: the material's own tint follows
                // its size, a clear one stays clear.
                val alpha = glassBodyAlpha(size.minDimension / density, tint, adaptive = tint == GlassTint, body = body)
                drawRect(lerp(tint, Immersive.Page, FLAT_PAGE_MIX).copy(alpha = alpha))
            }
        }
        .border(0.75.dp, FlatGlassRim, shape)
}
