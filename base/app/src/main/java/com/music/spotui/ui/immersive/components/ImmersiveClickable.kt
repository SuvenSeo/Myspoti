/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/components/Common.kt (SignInBanner's press spring) at edc1e6f.
 * Modified for Myspoti, 2026-10.
 */
package com.music.spotui.ui.immersive.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.music.spotui.ui.components.PressScaleIndication
import com.music.spotui.ui.components.secondaryClick
import com.music.spotui.ui.immersive.motion.ImmersiveMotion

/** One indication per scale, shared by every row: clickable compares it by value. */
private val defaultPress = PressScaleIndication(0.97f) { ImmersiveMotion.pressSpring() }

/**
 * Tap and long-press for cards, buttons and rows of the Immersive look: no ripple, the element
 * shrinks to [pressedScale] under the finger and springs back. The long press gives a haptic tick
 * (combinedClickable's own, which this used to add a second time).
 *
 * A plain modifier chain, not `composed {}`: the shrink is a Modifier.Node made the first time the
 * element is pressed, so a list of rows sets up nothing per row until a finger lands on one.
 */
fun Modifier.immersiveClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
    role: Role? = Role.Button,
): Modifier = this
    // A mouse's right click opens the same menu as the long press (DeX, tablets).
    .secondaryClick(if (enabled) onLongClick else null)
    .combinedClickable(
        interactionSource = null,
        indication = if (pressedScale == 0.97f) defaultPress else PressScaleIndication(pressedScale) { ImmersiveMotion.pressSpring() },
        enabled = enabled,
        role = role,
        onLongClick = onLongClick,
        onClick = onClick,
    )
