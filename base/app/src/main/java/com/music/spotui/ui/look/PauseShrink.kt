package com.music.spotui.ui.look

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State

/** How far the Immersive artwork steps back while the music is paused. */
const val PAUSED_ARTWORK_SCALE = 0.86f

/**
 * The Immersive artwork's scale: it steps back to [PAUSED_ARTWORK_SCALE] on pause and comes
 * forward again with a slight bounce when the music resumes. Read it in a graphics layer so
 * the spring only redraws. With animations off it snaps, like every other spring.
 */
@Composable
fun rememberPauseScale(playing: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (playing) 1f else PAUSED_ARTWORK_SCALE,
    // One soft overshoot of about 2%, settled by 380 ms. The low-bouncy spring this replaces
    // wobbled twice over ~570 ms on a full-width sleeve, which read as a toy next to the
    // critically damped chrome around it.
    animationSpec = if (rememberReduceMotion()) snap()
    else spring(dampingRatio = 0.82f, stiffness = 224f), // response 0.42 s
    label = "pauseScale",
)
