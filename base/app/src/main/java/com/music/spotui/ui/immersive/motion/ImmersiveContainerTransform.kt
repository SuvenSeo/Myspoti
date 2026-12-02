package com.music.spotui.ui.immersive.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * The card-to-page transform of the Immersive look: the artwork a finger lands on grows out of its
 * card into the header of the page it opens, while that page's other content fades in under it.
 *
 * It is a shared element, not an animation of our own: the card's artwork and the page's header are
 * one composable as far as `SharedTransitionLayout` is concerned, because both answer to the same
 * key. That is the only way the two agree on where the artwork is at every frame without either
 * page knowing the other's layout — the header is drawn behind the list (`AlbumBackdrop`), not in
 * it, so no measure of the page can say where it is.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
object ImmersiveCoverFlight {
    /**
     * The cover the last tap carried, or null before any card is tapped: it tells the nav host that
     * this page change is the transform rather than a push ([ImmersiveMotion.Pages]).
     *
     * It is deliberately not cleared on arrival: the pop back reads it again, so the artwork
     * returns into its card instead of the page sliding off it.
     */
    var cover: String? by mutableStateOf(null)
        private set

    fun launch(cover: String) {
        this.cover = cover
    }

    /**
     * The key of a collection's artwork, by what it is (`spotify:album:…`) rather than by the route
     * that opened it: the same album reached from Home, a search result and "More like this" is one
     * thing, and its page can name it without knowing which card was tapped.
     */
    fun key(uri: String): String = "immersive-cover:$uri"
}

/**
 * What a page needs to share an element with the page it is replacing: the layout holding both,
 * and this page's own `AnimatedVisibilityScope`, which is what tells the layout when the page
 * arrives and leaves. Null outside a page that can be navigated from, in the Classic look, and
 * under "reduce motion" — everywhere the artwork does not fly.
 */
@Immutable
class ImmersiveCoverScene(
    val layout: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
)

/** Provided by the nav host around each Immersive page (null when no flight is possible). */
val LocalImmersiveCoverScene = staticCompositionLocalOf<ImmersiveCoverScene?> { null }

/** The layout shared elements live in, provided around the whole nav host. */
val LocalSharedTransitionLayout = staticCompositionLocalOf<SharedTransitionScope?> { null }

/**
 * Tags a card's artwork, or the header artwork of the page that card opens, as a cover that can
 * fly. Both ends call this with the same key — a card with the uri of what it opens, a page with
 * its own cover's uri ([ImmersiveCoverFlight.key]) — and the layout does the rest: on a page change
 * that finds one of each, the artwork is one object from the tap until the page has landed.
 *
 * Cards are tagged whether or not they are the one being tapped, and that is not laziness: a shared
 * element *added* on the frame the transition starts has no bounds to fly from, and the artwork
 * snaps to the page instead of growing into it (measured, see ImmersiveContainerTransformTest).
 * Tagging the card while it sits on the screen costs a layout modifier that does nothing until a
 * transition finds it.
 *
 * The pages that draw their artwork somewhere this modifier cannot reach are the remaining half of
 * the transform — `ImmersiveContextScreen` draws the sleeve in `AlbumBackdrop`, behind the list, and
 * the Apple layout draws it as its own `ImmersiveCover`. They need this modifier on that layer:
 *
 * ```
 * // AlbumBackdrop's image, wearing the key of the page's own cover
 * GlideImage(model = model, …, modifier = Modifier.matchParentSize().immersiveCoverFlight(
 *     ImmersiveCoverFlight.key(p.uri),
 * ))
 * ```
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.immersiveCoverFlight(key: String?): Modifier {
    val scene = LocalImmersiveCoverScene.current ?: return this
    if (key == null) return this
    return with(scene.layout) {
        this@immersiveCoverFlight.sharedElement(
            rememberSharedContentState(key),
            animatedVisibilityScope = scene.visibility,
            boundsTransform = ImmersiveMotion.coverBounds(),
        )
    }
}
