package com.music.spotui.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.myspoti.engine.R
import app.myspoti.extensions.Action

/**
 * Settings > Playback's Sources block, in both looks: the order songs play in today (one row to
 * where it is changed). Sources themselves are installed from Extensions: nothing of one ships in
 * the app.
 */
@Composable
internal fun SourcesSetupBlock(look: SourceLook, onOpenOrder: () -> Unit) {
    val order = sourceLineSummary(Action.AUDIO_SOURCE)
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenOrder).padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sources_audio_title), style = look.name)
                Text(order ?: stringResource(R.string.sources_order_spotify), style = look.line, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.sources_setup_open_order), tint = look.muted, modifier = Modifier.size(20.dp))
        }
        Text(stringResource(R.string.sources_setup_footer), style = look.line, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
    }
}
