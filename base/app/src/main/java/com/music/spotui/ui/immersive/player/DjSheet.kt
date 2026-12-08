package com.music.spotui.ui.immersive.player

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.myspoti.engine.R
import com.music.spotui.audio.dj.DjHost
import com.music.spotui.audio.dj.DjSpeaker
import com.music.spotui.data.dj.DjStrength
import com.music.spotui.data.preferences.DjPref
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.components.immersiveClickable
import com.music.spotui.ui.immersive.pages.ImmersiveSwitchRow
import com.music.spotui.ui.immersive.sheets.ImmersiveSheet
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetNote
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetOption
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetTitle
import com.music.spotui.ui.look.rememberReduceMotion

/**
 * The DJ's disc on the player's foot row: a small circle under the transport. Quiet while the DJ
 * is off, lit while it is on, and breathing while a line is being said — the same beat as the
 * voice, so the player shows who is talking.
 */
@Composable
internal fun DjFootDisc(onClick: () -> Unit) {
    val on = DjPref.strength != DjStrength.OFF
    val speaking = DjSpeaker.speaking
    val reduce = rememberReduceMotion()
    val glow = djBeat(speaking && !reduce)
    val description = stringResource(if (on) R.string.dj_disc_description_on else R.string.dj_disc_description)
    Box(
        modifier = Modifier
            .size(40.dp)
            // Read in the layer: a breath redraws the disc without recomposing it.
            .graphicsLayer {
                scaleX = glow.value
                scaleY = glow.value
            }
            .clip(CircleShape)
            .background(Immersive.OnArtwork.copy(alpha = if (speaking) 0.30f else if (on) 0.20f else 0.10f))
            .immersiveClickable(pressedScale = 0.9f, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = when {
                speaking -> Immersive.Accent
                on -> Immersive.OnArtwork
                else -> Immersive.OnArtwork.copy(alpha = 0.6f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * The disc's breath while a line is being said. With nothing to say there is no transition at
 * all: one left running held the frame clock awake at every vsync for a value that never moved.
 */
@Composable
private fun djBeat(beating: Boolean): State<Float> {
    if (!beating) return remember { mutableFloatStateOf(1f) }
    val pulse = rememberInfiniteTransition(label = "dj")
    return pulse.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "dj glow",
    )
}

/**
 * What the disc and the settings row open: the three strengths, the headphones rule, and a note
 * that nothing leaves the phone. Every change is saved at once (the DJ can start on the next song).
 */
@Composable
fun DjSettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // The engine is made while the sheet is open, so leaving it on a strength starts with a voice ready.
    androidx.compose.runtime.LaunchedEffect(Unit) { DjSpeaker.warm(context) }
    var strength by remember { mutableStateOf(DjPref.strength) }
    var headphonesOnly by remember { mutableStateOf(DjPref.headphonesOnly) }
    fun choose(value: DjStrength) {
        strength = value
        DjPref.setStrength(context, value)
        DjHost.onStrengthChanged()
    }
    ImmersiveSheet(onDismiss = onDismiss) {
        ImmersiveSheetTitle(stringResource(R.string.dj_sheet_title))
        ImmersiveSheetOption(
            label = stringResource(R.string.dj_off),
            selected = strength == DjStrength.OFF,
        ) { choose(DjStrength.OFF) }
        ImmersiveSheetOption(
            label = stringResource(R.string.dj_introductions),
            detail = stringResource(R.string.dj_introductions_detail),
            selected = strength == DjStrength.INTRODUCTIONS,
        ) { choose(DjStrength.INTRODUCTIONS) }
        ImmersiveSheetOption(
            label = stringResource(R.string.dj_history),
            detail = stringResource(R.string.dj_history_detail),
            selected = strength == DjStrength.HISTORY,
        ) { choose(DjStrength.HISTORY) }
        Row(Modifier.padding(horizontal = 12.dp)) {
            ImmersiveSwitchRow(
                title = stringResource(R.string.dj_headphones),
                detail = stringResource(R.string.dj_headphones_detail),
                checked = headphonesOnly,
                onChecked = {
                    headphonesOnly = it
                    DjPref.setHeadphonesOnly(context, it)
                },
            )
        }
        ImmersiveSheetNote(stringResource(if (DjSpeaker.ready) R.string.dj_note else R.string.dj_no_voice))
    }
}
