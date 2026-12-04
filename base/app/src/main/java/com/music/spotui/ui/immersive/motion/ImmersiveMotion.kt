package com.music.spotui.ui.immersive.motion

import androidx.compose.animation.AnimatedContentTransitionScope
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
     */
    object Pages {
        private val tabOrder = listOf(Routes.Home.route, Routes.Search.route, Routes.Library.route)
        private val tabRoutes = tabOrder.toSet()

        private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
            initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

        /**
         * Which way the tabs moved: +1 when the new one sits after the old in the bar (it comes in
         * from the right, the old one leaves to the left), -1 the other way, 0 for the same tab.
         * The bar's pill slides with the finger, so the page behind it now moves with it instead of
         * dissolving under it.
         */
        private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabStep(): Int {
            val from = tabOrder.indexOf(initialState.destination.route)
            val to = tabOrder.indexOf(targetState.destination.route)
            return if (from < 0 || to < 0 || from == to) 0 else if (to > from) 1 else -1
        }

        /**
         * A tab switch: one sheet of pages moving together, [TAB_MOVE_MS] on the Standard curve and
         * no fade at all. Both pages stay opaque and move the same short step, so the new one slides
         * in over the old — a cross-fade under a sliding pill read as a dissolve, which is what was
         * there before (and, with the fade finishing early, as nothing at all).
         */
        private const val TAB_MOVE_MS = 300
        private const val TAB_SHIFT = 0.20f
        private val Standard = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)

        private fun tabIn(step: Int): EnterTransition =
            slideInHorizontally(tween(TAB_MOVE_MS, easing = Standard)) { (it * TAB_SHIFT * step).toInt() }

        private fun tabOut(step: Int): ExitTransition =
            slideOutHorizontally(tween(TAB_MOVE_MS, easing = Standard)) { (-it * TAB_SHIFT * step).toInt() }

        fun enter(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            val tab = isTabSwitch()
            // A tab move is a slide, not a fade: the page stays opaque for the whole of it.
            PageFade.enterMs = if (reduce) FADE_MS else if (tab) 1 else PAGE_MS / 2
            when {
                // "Remove animations": nothing moves.
                reduce -> fadeIn(tween(FADE_MS))
                // Tabs: the page moves with the bar. Without an enter transition Compose detaches
                // the outgoing tab immediately (#172), so there is always one.
                tab -> tabStep().let { step -> if (step == 0) fadeIn(tween(FADE_MS)) else tabIn(step) }
                else -> slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset(1, 1))) { it }
            }
        }

        fun exit(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            val tab = isTabSwitch()
            PageFade.exitMs = if (reduce) FADE_MS else if (tab) 1 else PAGE_MS
            when {
                reduce -> ExitTransition.None
                tab -> tabStep().let { step -> if (step == 0) fadeOut(tween(FADE_MS)) else tabOut(step) }
                else -> slideOutHorizontally(tween(PAGE_MS)) { -it / 3 }
            }
        }

        fun popEnter(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            val tab = isTabSwitch()
            PageFade.enterMs = if (reduce) FADE_MS else if (tab) 1 else PAGE_MS
            when {
                reduce -> fadeIn(tween(FADE_MS))
                tab -> tabStep().let { step -> if (step == 0) fadeIn(tween(FADE_MS)) else tabIn(step) }
                else -> slideInHorizontally(tween(PAGE_MS)) { -it / 3 }
            }
        }

        fun popExit(reduce: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            val tab = isTabSwitch()
            PageFade.exitMs = if (reduce) FADE_MS else if (tab) 1 else PAGE_MS / 2
            when {
                reduce -> ExitTransition.None
                tab -> tabStep().let { step -> if (step == 0) fadeOut(tween(FADE_MS)) else tabOut(step) }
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
