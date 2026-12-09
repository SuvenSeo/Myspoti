/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.myspoti.engine.R
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.rememberReduceMotion

private const val UP_MS = 350
private const val DOWN_MS = 260
private const val SETBACK = 0.94f
private const val DIM = 0.42f
private const val PULL_SHARE = 0.25f

/**
 * The old Full Bleed queue motion, scoped to the portrait queue. Queue contents stay mounted until
 * the slide finishes. The player's own controls, artwork, and lyric overlay remain in one tree.
 */
@Composable
internal fun FullBleedQueueHost(
    open: Boolean,
    onClose: () -> Unit,
    queue: @Composable () -> Unit,
    player: @Composable () -> Unit,
) {
    val reduce = rememberReduceMotion()
    val reduceNow by rememberUpdatedState(reduce)
    val close by rememberUpdatedState(onClose)
    val flingPx = with(LocalDensity.current) { 400.dp.toPx() }
    val flingNow by rememberUpdatedState(flingPx)
    val shown = remember { Animatable(if (open) 1f else 0f) }
    var mounted by remember { mutableStateOf(open) }
    var heightPx by remember { mutableIntStateOf(0) }
    var pullPx by remember { mutableFloatStateOf(0f) }
    var pullRevision by remember { mutableIntStateOf(0) }
    val acceptsPull by rememberUpdatedState(open)

    LaunchedEffect(open, reduce) {
        if (open) {
            mounted = true
            if (reduce) shown.snapTo(1f)
            else shown.animateTo(1f, tween(UP_MS, easing = FastOutSlowInEasing))
        } else if (mounted) {
            if (reduce) shown.snapTo(0f)
            else shown.animateTo(0f, tween(DOWN_MS, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
            mounted = false
        }
        pullPx = 0f
    }

    fun canPull() = !reduceNow && acceptsPull && shown.value == 1f && heightPx > 0
    fun pullBy(dy: Float): Float {
        if (!canPull()) return 0f
        val before = pullPx
        pullPx = (before + dy).coerceIn(0f, heightPx.toFloat())
        if (pullPx != before) pullRevision++
        return pullPx - before
    }

    // Scroll the queue first. Only downward motion still unconsumed at the top drags the sheet.
    // When reversing the pull, return the sheet home before the list starts scrolling again.
    val settle = remember { Animatable(0f) }
    suspend fun release(velocityY: Float) {
        if (!canPull() || pullPx <= 0f) return
        if (pullPx > heightPx * PULL_SHARE || velocityY > flingNow) {
            close()
        } else {
            val revision = pullRevision
            settle.snapTo(pullPx)
            settle.animateTo(0f, tween(DOWN_MS, easing = FastOutSlowInEasing)) {
                if (canPull() && pullRevision == revision) pullPx = value
            }
        }
    }

    val drag = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y < 0f) Offset(0f, pullBy(available.y)) else Offset.Zero

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y > 0f) Offset(0f, pullBy(available.y)) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!canPull() || pullPx <= 0f) return Velocity.Zero
                release(available.y)
                return Velocity(0f, available.y)
            }
        }
    }

    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { heightPx = it.height }) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val back = if (reduce) 1f else 1f - (1f - SETBACK) * shown.value
            scaleX = back
            scaleY = back
        }) { player() }
        if (!mounted) return@Box

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = DIM * shown.value }.background(Color.Black))
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    translationY = if (reduce) 0f else (1f - shown.value) * heightPx + pullPx
                }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Immersive.Page.copy(alpha = 0.94f))
                .nestedScroll(drag)
                // Take hits in empty areas without exposing an empty click action to TalkBack.
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        ) {
            queue()
            Box(
                Modifier.fillMaxWidth().statusBarsPadding().draggable(
                    state = rememberDraggableState { pullBy(it) },
                    orientation = Orientation.Vertical,
                    enabled = open && !reduce,
                    onDragStopped = { release(it) },
                ),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.immersive_player_queue_close),
                        tint = Immersive.Text,
                    )
                }
            }
        }
    }
}
