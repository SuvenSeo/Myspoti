/*
 * The lyrics and the queue over the player, as the Apple Music app opens them: the panel slides up
 * from the foot of the screen over 350 ms while the player behind it draws back a little and dims,
 * and a pull down on the panel (or a flick) closes it. Under "remove animations" the panel is there
 * or gone in one frame and there is nothing to pull.
 *
 * It is a host rather than part of the player's layout so the panel motion can be read, and
 * changed, on its own: the player is its content, unchanged.
 */
package com.music.spotui.ui.immersive.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.rememberReduceMotion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How long the panel takes to come up, and to go back down. */
private const val UP_MS = 350
private const val DOWN_MS = 260

/** How far the player behind draws back under the panel, and how much darker it goes. */
private const val SETBACK = 0.94f
private const val DIM = 0.42f

/** The panel dragged down this share of the screen, or let go at this speed (px/s), closes it. */
private const val PULL_SHARE = 0.25f
private const val FLING_PX = 1_000f

/** The panel's top corners, as the player's own card has them: the page shows above it as it comes. */
private val PanelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Shows [panelContent] for the open [panel] over [player]: `panel` is 0 when none is open, and
 * [onClose] asks for it to close (a pull down on the panel, or a flick). The panel is drawn only
 * while one is open or on its way out, and keeps the last one it was given on the way down, so it
 * slides away whole rather than emptying first.
 *
 * The player keeps its own composition throughout (it is only drawn back a little), so opening
 * the lyrics or the queue costs nothing of the player's state.
 */
@Composable
fun ImmersivePanelHost(
    panel: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    panelContent: @Composable (Int) -> Unit,
    player: @Composable () -> Unit,
) {
    val reduce = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    // 0 with the panel down, 1 with it home at the top.
    val up = remember { Animatable(0f) }
    // How far the finger has pulled it down from home (px), on the look's own spring when let go.
    val pull = remember { Animatable(0f) }
    var heightPx by remember { mutableIntStateOf(0) }
    // The panel drawn: the open one, and the one being closed until it is gone.
    var shown by remember { mutableIntStateOf(panel) }
    // Nothing of the panel is composed until one is opened.
    var composed by remember { mutableStateOf(false) }

    LaunchedEffect(panel) {
        if (panel != 0) {
            val wasUp = composed
            shown = panel
            if (!wasUp) {
                // Laid out first: the panel starts its slide from the foot of a screen it has
                // already measured, not from a height it learned a frame late.
                composed = true
                snapshotFlow { heightPx }.first { it > 0 }
                pull.snapTo(0f)
                up.snapTo(0f)
            }
            if (reduce) up.snapTo(1f) else up.animateTo(1f, tween(UP_MS, easing = FastOutSlowInEasing))
        } else if (composed) {
            if (reduce) up.snapTo(0f) else up.animateTo(0f, tween(DOWN_MS, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
            // Gone exactly, whatever a cancelled animation or a finger left behind.
            up.snapTo(0f)
            composed = false
            pull.snapTo(0f)
        }
    }

    // A pull down is the panel's to take once it is home: what a list cannot scroll (it is at its
    // top) moves the panel, and pushing back up first undoes the pull before the list scrolls.
    val drag = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (reduce || pull.value <= 0f || available.y >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                val used = maxOf(available.y, -pull.value)
                scope.launch { pull.snapTo((pull.value + used).coerceAtLeast(0f)) }
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (reduce || pull.value >= heightPx || available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                scope.launch { pull.snapTo((pull.value + available.y).coerceIn(0f, heightPx.toFloat())) }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (reduce || pull.value <= 0f) return Velocity.Zero
                if (pull.value > heightPx * PULL_SHARE || available.y > FLING_PX) {
                    onClose()
                } else {
                    pull.animateTo(0f, tween(DOWN_MS, easing = FastOutSlowInEasing))
                }
                return available
            }
        }
    }

    Box(modifier.fillMaxSize().background(Color.Black).onSizeChanged { heightPx = it.height }) {
        // The player, drawn back a little while a panel is over it. It is the same composition as
        // with no panel: the setback is a layer, not a different tree.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val back = 1f - (1f - SETBACK) * up.value
                scaleX = back
                scaleY = back
            },
        ) { player() }
        if (!composed) return@Box
        // Darker under the panel, so the player reads as behind it rather than beside it.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = DIM * up.value)))
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = (1f - up.value) * heightPx + pull.value }
                .clip(PanelShape)
                .background(Immersive.Page.copy(alpha = 0.94f))
                .nestedScroll(drag)
                // Nothing of the player takes a touch through the panel.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Crossfade(targetState = shown, animationSpec = tween(250), label = "panelContents") { state ->
                if (state == 0) Box(Modifier.fillMaxSize()) else Box(Modifier.fillMaxSize()) { panelContent(state) }
            }
        }
    }
}
