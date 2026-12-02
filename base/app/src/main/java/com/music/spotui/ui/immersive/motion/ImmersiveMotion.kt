package com.music.spotui.ui.immersive.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.music.spotui.ui.look.rememberReduceMotion
import com.music.spotui.ui.navigation.Routes

/**
 * The motion constants of the Immersive look in one place, so screens share one feel instead of
 * each picking numbers. The springs are BitChord's (medium-low stiffness for moving things,
 * high for press feedback); pages push like a navigation stack, the old page sliding a third of
 * the way as the new one covers it.
 */
object ImmersiveMotion {
    /** Placement of rows in a list (reorder, insert, filter). */
    fun <T> placementSpring() = spring<T>(stiffness = Spring.StiffnessMediumLow)

    /**
     * The floating chrome folding and unfolding (the tab bar minimizing to a pill, the top bar's
     * controls shrinking): a soft spring with a hint of overshoot. Snaps under "reduce motion".
     */
    fun <T> chromeSpring(reduce: Boolean = false): androidx.compose.animation.core.FiniteAnimationSpec<T> =
        if (reduce) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /**
     * The one set of durations and springs of the Immersive look (iOS 26 feel): everything that
     * moves on a finger uses a spring, everything that fades uses these. Screens pick from here
     * instead of writing their own numbers.
     */
    const val FADE_MS = 150
    const val MEDIUM_MS = 320
    const val LONG_MS = 420
    const val TINT_MS = 600

    /** A sheet warming into its cover's colours the first time it is seen: quicker than the player's [TINT_MS], as a sheet is brief. */
    const val SHEET_TINT_MS = 400

    /** Press feedback (scale under the finger): stiff and fully damped, it never wobbles. */
    fun <T> pressSpring() = spring<T>(stiffness = 900f)

    /**
     * Glass objects that travel (the tab selection pill, a lens): one soft pass beyond the mark,
     * then settled. Damping 0.72, stiffness 320.
     */
    fun <T> glassSpring() = spring<T>(dampingRatio = 0.72f, stiffness = 320f)

    /** Release of a glass surface after a press: a touch of overshoot. */
    fun <T> releaseSpring() = spring<T>(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)

    /** Content that resizes inside a floating container (controls opening in a pill). */
    fun <T> sizeSpring() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /**
     * The full player rising from the mini player and going back: critically damped with a long
     * soft landing. Snaps under "reduce motion".
     */
    fun slideSpring(reduce: Boolean = false): androidx.compose.animation.core.AnimationSpec<Float> =
        if (reduce) androidx.compose.animation.core.snap()
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 195f, visibilityThreshold = 0.5f)

    /** A page pushed or popped by the nav host. */
    private const val PAGE_MS = 380

    /**
     * How long the page under a flying cover takes to fade in, and the page it left to fade out:
     * shorter than a slide, since the cover is what the eye is following and the page is only
     * filling in around it.
     */
    private const val COVER_MS = 260
    private const val COVER_OUT_MS = 180

    /**
     * The cover growing out of its card into the page's header: a soft spring of about half a
     * second, damped enough to land without bouncing, which is the weight the artwork has when it
     * is the largest thing on the screen. Under "reduce motion" there is no flight at all (the
     * cover is never tagged, see `immersiveCoverFlight`), so no still version is needed here.
     */
    fun coverBounds(): BoundsTransform = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.85f, stiffness = 130f, visibilityThreshold = Rect(1f, 1f, 1f, 1f))
    }

    /**
     * The mini player's arrival over the tab bar and its departure: one beat for both, and for
     * the room it takes up, so the two never drift apart.
     */
    private const val MINI_PLAYER_MS = 250

    /** The one curve and length of the arrival and the departure: fade, travel and room agree. */
    private fun <T> miniPlayerSpec(): androidx.compose.animation.core.FiniteAnimationSpec<T> =
        tween(MINI_PLAYER_MS, easing = FastOutSlowInEasing)

    /**
     * The mini player arriving over the tab bar, and leaving it: a fade behind a rise (or sink)
     * of [risePx], with the height it occupies opening or closing on the same beat — the bar
     * underneath then glides instead of jumping the moment a song starts or stops. A cut under
     * "reduce motion".
     */
    fun miniPlayerEnter(reduce: Boolean, risePx: Int): EnterTransition =
        if (reduce) EnterTransition.None
        else fadeIn(miniPlayerSpec()) +
            slideInVertically(miniPlayerSpec()) { risePx } +
            expandVertically(miniPlayerSpec(), expandFrom = Alignment.Bottom)

    fun miniPlayerExit(reduce: Boolean, risePx: Int): ExitTransition =
        if (reduce) ExitTransition.None
        else fadeOut(miniPlayerSpec()) +
            slideOutVertically(miniPlayerSpec()) { risePx } +
            shrinkVertically(miniPlayerSpec(), shrinkTowards = Alignment.Bottom)

    /**
     * Enter/exit specs for `NavHost` in the Immersive look. Switching between the three tabs is
     * a short fade, as in Classic (tabs are siblings, not a stack): the tab arriving fades in
     * over the one leaving, which fades out on the same beat instead of vanishing between two
     * frames. With "reduce motion" a page change is a cut. Pass them as `enterTransition`,
     * `exitTransition`, `popEnterTransition`, `popExitTransition`.
     *
     * Page transitions: the slides here, the fades run by the page itself ([PageFade], see
     * MyNavHost's `page`), so the Liquid Glass sampling a page fades with it frame by frame
     * instead of jumping once the transition is over.
     *
     * A page a card opens is the exception: it does not slide in, its artwork arrives from the card
     * and the page fades in around it ([coverRoutes], `ImmersiveCoverFlight`).
     */
    object Pages {
        private val tabRoutes = setOf(Routes.Home.route, Routes.Search.route, Routes.Library.route)

        /**
         * The pages a card's artwork can land on, by the first segment of their route: a push into
         * one of them, or a pop out of one, is the container transform (a fade of the page around a
         * flying cover, [ImmersiveCoverFlight]) instead of a slide.
         *
         * A page belongs here once its header wears the artwork's key. The artist page does (its
         * backdrop's photo); the album, playlist and Liked Songs pages do not yet: their sleeve
         * is drawn by `AlbumBackdrop` inside ImmersiveContextScreen, and it needs one
         * `immersiveCoverFlight(ImmersiveCoverFlight.key(p.uri))` on that image (and, for the Apple
         * layout, on the `ImmersiveCover` sleeve) before they can join this set. Until then their
         * cards are tagged but no page takes them, and a tap keeps the push it always had.
         */
        private val coverRoutes = setOf(Routes.Artist.route, Routes.Album.route, Routes.Playlist.route, Routes.Liked.route)

        private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
            initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

        private fun NavBackStackEntry.opensCover() =
            destination.route?.substringBefore('/')?.substringBefore('?') in coverRoutes

        /**
         * A card is being carried into (or out of) a cover page: the pages around it have to get
         * out of the way so the artwork can cross from one to the other, instead of the card
         * being dragged across the screen under its own flying copy.
         *
         * [fromSource] reads the page being left (a pop out of a cover page) rather than the one
         * being entered: a pop's target is the tab underneath, which opens nothing.
         */
        private fun AnimatedContentTransitionScope<NavBackStackEntry>.isCoverFlight(fromSource: Boolean) =
            ImmersiveCoverFlight.cover != null &&
                if (fromSource) initialState.opensCover() else targetState.opensCover()

        fun enter(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            val still = reduce || isTabSwitch()
            val flight = !still && isCoverFlight(fromSource = false)
            PageFade.enterMs = when {
                still -> FADE_MS
                // The cover is already in the air; only what is under it has to arrive.
                flight -> COVER_MS
                else -> PAGE_MS / 2
            }
            when {
                flight -> fadeIn(tween(COVER_MS))
                // Tabs cross-fade over FADE_MS; without an enter transition, Compose detaches the
                // outgoing tab immediately (#172).
                still -> fadeIn(tween(FADE_MS))
                else -> slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset(1, 1))) { it }
            }
        }

        fun exit(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            val tab = isTabSwitch()
            val flight = !reduce && !tab && isCoverFlight(fromSource = false)
            PageFade.exitMs = when {
                reduce || tab -> FADE_MS
                flight -> COVER_OUT_MS
                else -> PAGE_MS
            }
            when {
                // "Remove animations": the page is gone in the same frame, as before.
                reduce -> ExitTransition.None
                flight -> fadeOut(tween(COVER_OUT_MS))
                // Tabs cross-fade: the outgoing one leaves over the same beat the incoming one
                // arrives on, instead of vanishing between two frames (#172, the other half).
                tab -> fadeOut(tween(FADE_MS))
                else -> slideOutHorizontally(tween(PAGE_MS)) { -it / 3 }
            }
        }

        fun popEnter(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            val still = reduce || isTabSwitch()
            val flight = !still && isCoverFlight(fromSource = true)
            PageFade.enterMs = when {
                still -> FADE_MS
                flight -> COVER_OUT_MS
                else -> PAGE_MS
            }
            when {
                flight -> fadeIn(tween(COVER_OUT_MS))
                // Tabs cross-fade over FADE_MS; without an enter transition, Compose detaches the
                // outgoing tab immediately (#172).
                still -> fadeIn(tween(FADE_MS))
                else -> slideInHorizontally(tween(PAGE_MS)) { -it / 3 }
            }
        }

        fun popExit(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            val tab = isTabSwitch()
            val flight = !reduce && !tab && isCoverFlight(fromSource = true)
            PageFade.exitMs = when {
                reduce || tab -> FADE_MS
                flight -> COVER_MS
                else -> PAGE_MS / 2
            }
            when {
                reduce -> ExitTransition.None
                flight -> fadeOut(tween(COVER_MS))
                tab -> fadeOut(tween(FADE_MS))
                else -> slideOutHorizontally(tween(PAGE_MS)) { it }
            }
        }
    }

    /**
     * How long the page coming in fades in, and the one leaving fades out, in the transition
     * starting: set by [Pages] when the navigation picks its transition, read by the pages.
     */
    object PageFade {
        @Volatile var enterMs: Int = PAGE_MS / 2
        @Volatile var exitMs: Int = PAGE_MS
    }
}

/**
 * Items of a lazy list glide to their new place (no cross-fade, the list stays readable), and
 * stay put under "reduce motion". Use on every row of an Immersive list.
 */
@Composable
fun LazyItemScope.immersiveItemPlacement(): Modifier {
    if (rememberReduceMotion()) return Modifier
    return Modifier.animateItem(
        fadeInSpec = null,
        fadeOutSpec = null,
        placementSpec = ImmersiveMotion.placementSpring(),
    )
}
