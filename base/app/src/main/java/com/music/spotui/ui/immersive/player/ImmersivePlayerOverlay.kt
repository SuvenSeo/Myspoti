/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * app/src/main/java/com/music/bitchord/ui/player/PlayerSheetMotion.kt and
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/player/PlayerDock.kt at edc1e6f.
 * Modified for Myspoti, 2026-10.
 *
 * Changes: only the player's motion is kept: it opens and closes on one critically damped spring
 * (stiffness 195) and a pull down carries the finger's speed into it. The Material sheet window and
 * the window animations are left out; the player grows out of the capsule's artwork and back into
 * it instead of sliding over it, which the dock's own copy could not do.
 */
package com.music.spotui.ui.immersive.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.navigation.NavController
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.immersive.shell.LocalImmersiveBackdrop
import com.music.spotui.ui.immersive.shell.LocalImmersiveFrostPage
import com.music.spotui.ui.immersive.shell.backdrop.backdrops.LocalBackdropSourceAlpha
import com.music.spotui.ui.immersive.shell.backdrop.backdrops.layerBackdrop
import com.music.spotui.ui.immersive.shell.backdrop.backdrops.rememberLayerBackdrop
import com.music.spotui.ui.navigation.LocalPageSettled
import com.music.spotui.ui.navigation.PlayerSheet
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A release faster than this (px/s) decides the player on its own, either way. */
private const val FLING_VELOCITY = 1_000f

/** The smallest the player may start: a share of the window, for when there is no artwork to come out of. */
private const val MORPH_FROM_MIN = 0.04f

/** The share of the opening over which the player fades in, there in the artwork before it grows. */
private const val MORPH_FADE = 0.18f

/**
 * The capsule's artwork in the window (px): the square the player grows out of and sinks back
 * into. With no capsule on screen — the player opened from a notification or a link — the player
 * comes up from the foot of the screen instead, as it did before there was a morph.
 */
internal fun artRect(width: Float, height: Float, art: Rect = PlayerSheet.miniArt): Rect {
    if (art.width > 0f && art.height > 0f) return art
    val side = width * 0.10f
    return Rect(width / 2f - side / 2f, height - side * 2f, width / 2f + side / 2f, height - side)
}

/** The player's layer as it comes out of the capsule's artwork: uniform scale, the same corner. */
internal data class PlayerMorph(val scale: Float, val x: Float, val y: Float)

/**
 * How much of the window the player covers, and where its top-left corner is, at [p] (0 in the
 * capsule's artwork, 1 the whole screen). The player's own top-left corner is its sleeve, so the
 * artwork travels from the thumbnail to the screen on this one scale and this one corner.
 */
internal fun playerMorph(p: Float, art: Rect, width: Float): PlayerMorph {
    val from = (art.width / width.coerceAtLeast(1f)).coerceIn(MORPH_FROM_MIN, 1f)
    return PlayerMorph(scale = from + (1f - from) * p, x = art.left * (1f - p), y = art.top * (1f - p))
}

private fun slideSpec(reduce: Boolean) = com.music.spotui.ui.immersive.motion.ImmersiveMotion.slideSpring(reduce)

/**
 * The Immersive look's player over the pages, a drop-in for [com.music.spotui.ui.navigation.PlayerOverlay]:
 * driven by [PlayerSheet] (`open`, `show()`, `close()`), it grows out of the mini player's artwork
 * on a spring when opened and back into it when closed, follows a pull down and closes with the
 * finger's speed, closes on the back button and on any navigation. A podcast episode gets
 * [ImmersivePodcastPlayer].
 */
@Composable
fun ImmersivePlayerOverlay(navController: NavController) {
    // Any navigation from the player (album, artist, playlist…) lands on that page.
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.drop(1).collect { PlayerSheet.close() }
    }
    val open = PlayerSheet.open.value
    val scope = rememberCoroutineScope()
    val reduce = com.music.spotui.ui.look.rememberReduceMotion()
    var heightPx by remember { mutableIntStateOf(0) }
    // How far out the player is (PlayerSheet.progress): 0 in the capsule's artwork, 1 the whole
    // screen. The capsule reads the same number, so opening is one movement and not two.
    val progress = PlayerSheet.progress
    // How far a pull down has to go before it is the whole way back: the capsule's top edge,
    // recorded once as the player opens (PlayerSheet.restPx) so the finger's travel keeps its
    // meaning even if the bar moves or goes away while the player is up.
    fun restPx(): Float = PlayerSheet.restPx.takeIf { it > 0f } ?: heightPx.toFloat()
    var shown by remember { mutableStateOf(false) }
    // Invisible until it has been put in the capsule's artwork: no frame of it at rest before the rise.
    var primed by remember { mutableStateOf(false) }
    // The finger's hold on the player, as the progress it has pulled it back to, or NaN when none.
    var held by remember { mutableFloatStateOf(Float.NaN) }
    var closeVelocity by remember { mutableFloatStateOf(0f) }
    val settled = remember { mutableStateOf(false) }

    LaunchedEffect(open) {
        if (open) {
            val wasShown = shown
            shown = true
            if (!wasShown) {
                settled.value = false
                snapshotFlow { heightPx }.first { it > 0 }
                PlayerSheet.restPx = PlayerSheet.miniTop.takeIf { it > 0f && it < heightPx } ?: heightPx.toFloat()
                progress.snapTo(0f)
                primed = true
            }
            progress.animateTo(1f, slideSpec(reduce))
            settled.value = true
        } else if (shown) {
            settled.value = false
            val velocity = closeVelocity.coerceAtLeast(0f)
            closeVelocity = 0f
            progress.animateTo(0f, slideSpec(reduce), initialVelocity = velocity)
            // A closed player is exactly closed, whatever a finger or a cancelled animation left.
            progress.snapTo(0f)
            shown = false
            primed = false
            held = Float.NaN
        }
    }
    if (!shown) return
    BackHandler(enabled = open) { PlayerSheet.close() }
    // Compose's clickable asks the view for the system "click" sound on every tap; the Classic player
    // is silent, so the window's sound effects are off while this player is up (haptics are separate).
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val was = view.isSoundEffectsEnabled
        view.isSoundEffectsEnabled = false
        onDispose { view.isSoundEffectsEnabled = was }
    }

    val sheetDrag = remember {
        object : PlayerSheetDrag {
            override fun drag(delta: Float) {
                if (!PlayerSheet.open.value) return
                if (held.isNaN()) held = progress.value
                // Down to the capsule and no further: past it the player would be smaller than the
                // artwork it came out of.
                held = (held - delta / restPx()).coerceIn(0f, 1f)
            }

            override fun release(velocity: Float) {
                if (held.isNaN()) return
                val from = held
                // A pull is a close when it is shrinking fast (down is positive, so a shrinking
                // player is a negative speed), or has gone most of the way.
                val speed = -velocity / restPx()
                val close = when {
                    velocity >= FLING_VELOCITY -> true
                    velocity <= -FLING_VELOCITY -> false
                    else -> from < 0.5f
                }
                scope.launch {
                    progress.snapTo(from)
                    held = Float.NaN
                    if (close) {
                        // The finger's own speed goes into the spring: the player carries on as it was moving.
                        closeVelocity = speed
                        PlayerSheet.close()
                    } else {
                        progress.animateTo(1f, slideSpec(reduce), initialVelocity = speed)
                    }
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { heightPx = it.height }
            .graphicsLayer {
                val p = if (held.isNaN()) progress.value else held
                // Out of the capsule's artwork and back into it, with nothing sliding over anything.
                val morph = playerMorph(p, artRect(size.width, size.height), size.width)
                scaleX = morph.scale
                scaleY = morph.scale
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = morph.x
                translationY = morph.y
                // Invisible until it is in the artwork, then faded in there: no frame of the player
                // at rest, and the thumbnail's cover is not swapped for the sleeve's crop in one frame.
                alpha = if (!primed) 0f else (p / MORPH_FADE).coerceIn(0f, 1f)
            }
            // Nothing under the player may take a touch the player leaves alone.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        // The glass sheets opened from the player (sound quality, devices…) sample the player, not
        // the page under it: the player records itself and stands in for the page recording.
        // Nothing recorded while neither Liquid Glass nor the recorded frost reads it.
        val outerGlass = LocalImmersiveBackdrop.current
        val outerFrost = LocalImmersiveFrostPage.current
        val playerPage = if (outerGlass != null || outerFrost != null) rememberLayerBackdrop() else null
        CompositionLocalProvider(
            LocalPageSettled provides settled,
            LocalPlayerSheetDrag provides sheetDrag,
            LocalImmersiveBackdrop provides outerGlass?.let { playerPage },
            LocalImmersiveFrostPage provides outerFrost?.let { playerPage },
            // Hidden until primed, like the player itself: no frame of it at rest in the glass.
            LocalBackdropSourceAlpha provides { if (primed) 1f else 0f },
        ) {
            Box(Modifier.fillMaxSize().then(if (playerPage != null) Modifier.layerBackdrop(playerPage) else Modifier)) {
                // A podcast episode gets the podcast player (15 s skips, speed); everything else the music one.
                if (SongPlayer.isEpisode) {
                    ImmersivePodcastPlayer(navController)
                } else {
                    val bridge = rememberImmersivePlayer(navController)
                    ImmersivePlayer(bridge.state, bridge.actions, navController = navController)
                }
            }
        }
    }
}
