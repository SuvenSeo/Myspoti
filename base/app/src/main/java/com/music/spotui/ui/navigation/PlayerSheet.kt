package com.music.spotui.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.navigation.NavController
import com.music.spotui.ui.screens.PlayerScreen
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first

/**
 * The full player, shown over the pages instead of being one of them, like the official
 * app: pulled down, it uncovers the page it was opened from, with the mini player and the
 * tabs already in place, and closing it leaves them there.
 */
object PlayerSheet {
    val open = mutableStateOf(false)

    fun show() { open.value = true }
    fun close() { open.value = false }

    /**
     * How far the player is out (0 down, 1 open), in one place so everything that moves with it
     * reads the same number: the player itself, and the capsule it grows out of and back into.
     */
    val progress = Animatable(0f, Float.VectorConverter)

    /** The mini player's top edge in the window (px), where the player rises from and goes back to. */
    var miniTop by mutableFloatStateOf(0f)

    /**
     * The capsule's artwork in the window (px): the one thing the player grows out of and back
     * into, so opening and closing are the same movement. Empty while the capsule is off screen.
     */
    var miniArt by mutableStateOf(Rect.Zero)

    /**
     * How far down the player already is when a pull closed it (px). The close starts from here
     * instead of from the top, so the sheet carries on from the finger rather than jumping.
     */
    var pullDown by mutableFloatStateOf(0f)

    /**
     * The place the sheet comes to rest when it closes (px down). Worked out once, when the player
     * opens: the mini player's edge if it is on screen, else the foot of the window. Closing
     * returns to that same place, so opening and closing are one movement.
     */
    var restPx by mutableFloatStateOf(0f)
}

/**
 * Keeps [PlayerSheet.miniTop] on the mini player's own top edge while it is composed, and clears
 * it when the bar leaves the screen: a close must never sink into a bar that is no longer there.
 */
fun Modifier.miniPlayerAnchor(): Modifier = composed {
    DisposableEffect(Unit) { onDispose { PlayerSheet.miniTop = 0f } }
    onGloballyPositioned { PlayerSheet.miniTop = it.boundsInWindow().top }
}

/**
 * Keeps [PlayerSheet.miniArt] on the capsule's artwork while it is composed, and clears it when the
 * bar leaves the screen: the player must not grow out of, or sink into, a thumbnail that is gone.
 */
fun Modifier.miniPlayerArtAnchor(): Modifier = composed {
    DisposableEffect(Unit) { onDispose { PlayerSheet.miniArt = Rect.Zero } }
    onGloballyPositioned { PlayerSheet.miniArt = it.boundsInWindow() }
}

/**
 * How far the player's content has come in while it opens (0 .. 1), read in draw lambdas: the
 * cover, the titles and the controls fade in once the sheet is under way, after its background.
 */
val LocalPlayerReveal = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 1f } }

/*
 * Opening, as the official app: the player grows out of the mini player. Its background rises
 * from the mini player's top edge and fades in over the first part of the way, then the cover,
 * titles and controls fade in and settle a few dp up. Closing plays it backwards: the content
 * fades first, then the sheet sinks into the mini player and fades into it. No dimming of the
 * page behind: darker than the player's own background, it made the screen blink dark then light
 * on the first and last frames (measured on a recording, reported).
 *
 * It replaces a cover flown between the two players (a copy that ran out of step with the real
 * one: a ghost square during the slide, a lone cover crossing the page on the way down) and a
 * slide whose clock started on the frame that built the whole player (its first frames lost
 * to that work: the "jump" at the start).
 */
private const val OPEN_MS = 380
private const val CLOSE_MS = 300
/** The sheet's background is fully there by this share of the way. */
private const val SHEET_FADE = 0.3f
private val CloseEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

@Composable
fun PlayerOverlay(navController: NavController) {
    // Any navigation from the player (album, artist, playlist…) lands on that page.
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.drop(1).collect { PlayerSheet.close() }
    }
    val open = PlayerSheet.open.value
    val progress = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val settled = remember { mutableStateOf(false) }
    var heightPx by remember { mutableIntStateOf(0) }
    // "Remove animations": the player is there, or gone, at once.
    val reduce = com.music.spotui.ui.look.rememberReduceMotion()
    LaunchedEffect(open) {
        if (open) {
            val wasShown = shown
            shown = true
            settled.value = false
            if (!wasShown) {
                // Laid out first: the rest place is the mini player's edge, known only once the
                // window has a height. Snapped here and kept, so closing returns to the same place
                // even if the bar moves or disappears in between.
                snapshotFlow { heightPx }.first { it > 0 }
                PlayerSheet.restPx = PlayerSheet.miniTop.takeIf { it > 0f && it < heightPx } ?: heightPx.toFloat()
                PlayerSheet.pullDown = 0f
                progress.snapTo(0f)
                withFrameNanos { }
            }
            if (reduce) progress.snapTo(1f) else progress.animateTo(1f, tween(OPEN_MS, easing = Decelerate))
            settled.value = true
        } else if (shown) {
            settled.value = false
            // A pull that closed the player: the sheet continues from where the finger let go
            // rather than snapping back to the top first.
            val rest = PlayerSheet.restPx
            val pulled = PlayerSheet.pullDown
            PlayerSheet.pullDown = 0f
            if (rest > 0f && pulled > 0f) progress.snapTo((1f - pulled / rest).coerceIn(0f, 1f))
            if (reduce) progress.snapTo(0f) else progress.animateTo(0f, tween(CLOSE_MS, easing = CloseEasing))
            // A closed sheet is exactly closed, whatever a cancelled animation left behind.
            progress.snapTo(0f)
            shown = false
        }
    }
    if (!shown) return
    BackHandler(enabled = open) { PlayerSheet.close() }
    val reveal = remember { { ((progress.value - 0.25f) / 0.6f).coerceIn(0f, 1f) } }
    Box(
        Modifier.fillMaxSize().onSizeChanged { heightPx = it.height }.graphicsLayer {
            val p = progress.value
            val from = PlayerSheet.restPx.takeIf { it > 0f } ?: heightPx.toFloat()
            translationY = (1f - p) * from
            // A layer alpha only over the first part of the way: the open player draws plain.
            alpha = (p / SHEET_FADE).coerceIn(0f, 1f)
        },
    ) {
        CompositionLocalProvider(LocalPageSettled provides settled, LocalPlayerReveal provides reveal) {
            // A podcast episode gets the podcast player (±15 s, speed, sleep timer, no shuffle);
            // everything else keeps the music player.
            // The player's bare texts use the body style as it is (no app-wide letter spacing).
            androidx.compose.material3.ProvideTextStyle(com.music.spotui.ui.theme.Typography.bodyLarge) {
                if (com.music.spotui.di.SongPlayer.isEpisode) {
                    com.music.spotui.ui.screens.PodcastPlayerScreen(navController)
                } else {
                    PlayerScreen(navController)
                }
            }
        }
    }
}
