package com.music.spotui.ui.components

import com.music.spotui.ui.theme.LookText
import com.music.spotui.ui.theme.LookMuted
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.engine.R
import com.music.spotui.data.preferences.AutoEq
import com.music.spotui.data.preferences.EqProfiles
import com.music.spotui.di.EqBands
import com.music.spotui.ui.screens.dbText
import com.music.spotui.ui.theme.AppAccent
import com.music.spotui.ui.theme.AppMuted
import com.music.spotui.ui.theme.AppText
import com.music.spotui.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AutoEq profiles for the equalizer: import a headphone correction, see how it lands on the ten
 * bands before it is applied, and keep it per headphone model.
 *
 * The curve is AutoEq's (github.com/jaakkopasanen/AutoEq): a measurement of one model's response
 * inverted. It is mapped to this equalizer's octave bands by sampling the filters at each band
 * centre (see [AutoEq]); where that cannot be faithful (a narrow resonance, a filter above
 * 16 kHz) the sheet says so instead of hiding it, and the preamp is always the headroom the
 * mapped curve needs, so the correction cannot clip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoEqSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles = EqProfiles.saved
    var model by remember { mutableStateOf(EqProfiles.suggestedModel(ctx)) }
    var text by remember { mutableStateOf("") }
    var unreadable by remember { mutableStateOf(false) }
    val mapping = remember(text) { text.trim().takeIf { it.isNotEmpty() }?.let { AutoEq.parse(it) } }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { s -> s.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            }
            unreadable = read == null
            if (read != null) text = read
        }
    }

    LookSheet(onDismissRequest = onDismiss, containerColor = tone(0xFF282828), sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.eq_autoeq_title), color = LookText, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(20.dp, 8.dp))
            Text(stringResource(R.string.eq_autoeq_detail, EqProfiles.outputName(EqProfiles.outputKey(ctx))), color = LookMuted, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp))

            if (profiles.isNotEmpty()) {
                Text(stringResource(R.string.eq_autoeq_saved), color = LookMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 4.dp))
                profiles.forEach { saved ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.weight(1f).clickable { EqProfiles.apply(ctx, saved); onDismiss() }.padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Text(saved.model, color = LookText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(curveText(saved.gains), color = LookMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { EqProfiles.forget(ctx, saved.model) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.eq_autoeq_forget), tint = LookMuted, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            } else {
                Text(stringResource(R.string.eq_autoeq_none), color = LookMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }

            Text(stringResource(R.string.eq_autoeq_import), color = LookMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 4.dp))
            OutlinedTextField(
                value = model, onValueChange = { model = it }, singleLine = true,
                label = { Text(stringResource(R.string.eq_autoeq_model)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )
            OutlinedTextField(
                value = text, onValueChange = { text = it; unreadable = false }, maxLines = 7,
                label = { Text(stringResource(R.string.eq_autoeq_text)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                TextButton(onClick = { pickFile.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }) {
                    Text(stringResource(R.string.eq_autoeq_file), color = AppAccent)
                }
                if (unreadable) Text(stringResource(R.string.eq_autoeq_unreadable), color = WarningColour, fontSize = 12.sp)
            }

            if (mapping != null) {
                Text(stringResource(R.string.eq_autoeq_mapped), color = LookMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(20.dp, 8.dp, 20.dp, 4.dp))
                BandBars(mapping.gains)
                Text(
                    stringResource(R.string.eq_autoeq_headroom, dbText(mapping.preamp)),
                    color = LookText, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                mapping.notes.forEach { note ->
                    Text("• $note", color = LookMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    enabled = model.isNotBlank() && !AutoEq.clips(mapping.gains, mapping.preamp),
                    onClick = { EqProfiles.save(ctx, EqProfiles.Saved(model.trim(), mapping.gains, mapping.preamp)); onDismiss() },
                ) {
                    Text(stringResource(R.string.eq_autoeq_apply, model.trim()), color = AppAccent)
                }
            }
        }
    }
}

/** The row the equalizer screens open the sheet from. */
@Composable
internal fun AutoEqRow(onClick: () -> Unit) {
    val current = EqProfiles.currentModel
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.eq_autoeq_row), color = LookText, fontSize = 16.sp)
        Text(
            if (current != null) stringResource(R.string.eq_autoeq_row_current, current) else stringResource(R.string.eq_autoeq_row_detail),
            color = LookMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** The ten gains as short bars above and below a centre line. */
@Composable
private fun BandBars(gains: FloatArray) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        for (gain in gains) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height((14 * (gain.coerceAtLeast(0f) / EqBands.MAX_DB)).dp + 1.dp)
                    .clip(RoundedCornerShape(1.dp)).background(AppAccent))
                Box(Modifier.fillMaxWidth().height(1.dp).background(LookMuted.copy(alpha = 0.4f)))
                Box(Modifier.fillMaxWidth().height((14 * (-gain).coerceAtLeast(0f) / EqBands.MAX_DB).dp + 1.dp)
                    .clip(RoundedCornerShape(1.dp)).background(LookMuted))
                Text(dbText(gain), color = LookMuted, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}

/** "+3 -1.5 0 …": a saved curve in one line. */
private fun curveText(gains: FloatArray): String = gains.joinToString(" ") { dbText(it) }

/** The colour of a caution, as the extension screens show one. */
private val WarningColour = androidx.compose.ui.graphics.Color(0xFFFFA42B)
