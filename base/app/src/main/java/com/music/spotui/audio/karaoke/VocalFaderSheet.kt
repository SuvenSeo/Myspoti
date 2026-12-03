package com.music.spotui.audio.karaoke

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.engine.R
import com.music.spotui.data.preferences.VocalFaderPref
import com.music.spotui.ui.components.LookSheet
import com.music.spotui.ui.immersive.Immersive

/**
 * The vocal fader's controls, opened from the track menu: the switch, the strength of the
 * suppression, and whether this track keeps its own setting. The note under them says what the
 * stage is — a filter on the stereo mix, not a separated voice — because the difference is the
 * one thing a listener will otherwise assume wrong.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocalFaderSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    LookSheet(
        onDismissRequest = onDismiss,
        containerColor = Immersive.Raised,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(stringResource(R.string.karaoke_fader_title), color = Immersive.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.karaoke_fader_subtitle),
                color = Immersive.TextSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.karaoke_fader_title), color = Immersive.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = VocalFaderPref.enabled,
                    onCheckedChange = { VocalFaderPref.setEnabled(context, it) },
                )
            }
            Text(
                stringResource(R.string.karaoke_fader_amount),
                color = Immersive.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
            Slider(
                value = VocalFaderPref.amount,
                onValueChange = { VocalFaderPref.setAmount(context, it, save = false) },
                onValueChangeFinished = { VocalFaderPref.setAmount(context, VocalFaderPref.amount, save = true) },
                valueRange = CenterSuppressor.MIN_AMOUNT..CenterSuppressor.MAX_AMOUNT,
                enabled = VocalFaderPref.enabled,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.karaoke_fader_remember),
                    color = Immersive.Text,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = VocalFaderPref.isRemembered(),
                    onCheckedChange = { VocalFaderPref.setRemembered(context, it) },
                    enabled = VocalFaderPref.enabled && VocalFaderPref.trackKey.isNotBlank(),
                )
            }
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.karaoke_fader_note), color = Immersive.TextSecondary, fontSize = 13.sp)
                Text(stringResource(R.string.karaoke_fader_scope), color = Immersive.TextTertiary, fontSize = 12.sp)
            }
        }
    }
}
