package com.music.spotui.audio.karaoke

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.engine.R
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.immersive.Immersive
import kotlinx.coroutines.delay

/** One word being timed: its text and when it was tapped, -1 while it has no time. */
private class EditWord(val text: String, var startMs: Long = -1L)

/** One line being timed: its words, in order, and where it sits in the song. */
private class EditRow(val text: String, val words: MutableList<EditWord>, var startMs: Long)

/**
 * The word-timing editor: a list of the song's lines where the next word to time is lit, and one
 * button — tapped along with the song — that stamps it at the player's position and moves on. It
 * works offline, on whatever lyrics are already on screen, and saves as LRC on the phone; the
 * karaoke stage then reads the authored timing instead of the fetched one, and Export hands the
 * same file to anything else that reads LRC.
 */
@Composable
fun LyricTimingEditor(
    trackKey: String,
    title: String,
    artist: String,
    seed: List<LyricLine>,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val rows = remember(seed) { mutableStateListOf<EditRow>().also { list -> seed.forEach { list += it.toEditRow() } } }
    var revision by remember { mutableIntStateOf(0) }
    var cursor by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(SongPlayer.getCurrentPosition()) }

    LaunchedEffect(Unit) {
        while (true) {
            position = SongPlayer.getCurrentPosition().coerceAtLeast(0L)
            delay(150)
        }
    }

    // Read so a tap (which edits a row in place) recomposes the list.
    @Suppress("UNUSED_VARIABLE") val version = revision
    val flat = rows.flatMapIndexed { line, row -> row.words.indices.map { line to it } }
    val named = { index: Int -> flat.getOrNull(index)?.let { (line, word) -> rows[line].words[word].text } }

    fun tap() {
        val next = flat.getOrNull(cursor) ?: return
        val word = rows[next.first].words[next.second]
        word.startMs = position
        rows[next.first].startMs = rows[next.first].words.firstOrNull { it.startMs >= 0 }?.startMs ?: position
        cursor++
        revision++
        saved = false
    }

    fun undo() {
        if (cursor <= 0) return
        cursor--
        val previous = flat.getOrNull(cursor) ?: return
        val word = rows[previous.first].words[previous.second]
        word.startMs = -1L
        rows[previous.first].startMs = rows[previous.first].words.firstOrNull { it.startMs >= 0 }?.startMs ?: -1L
        revision++
        saved = false
    }

    fun timedLines(): List<LyricLine> = rows.mapNotNull { row ->
        val starts = row.words.map { it.startMs }
        if (starts.all { it < 0 }) return@mapNotNull row.startMs.takeIf { it >= 0 }?.let { time -> LyricLine(time, row.text) }
        val first = starts.filter { it >= 0 }.minOrNull() ?: return@mapNotNull null
        val words = row.words.mapIndexed { index, word ->
            val next = starts.drop(index + 1).firstOrNull { it >= 0 }
            LyricWord(word.startMs.coerceAtLeast(0L), next ?: 0L, word.text)
        }.filter { it.startMs > 0L }
        LyricLine(first, row.text, words.takeIf { it.size == row.words.size })
    }.sortedBy { it.timeMs }

    fun save(close: Boolean) {
        val lines = timedLines()
        if (lines.isEmpty()) return
        KaraokeLyrics.save(trackKey, lines, title, artist)
        saved = true
        onSaved()
        if (close) onClose()
    }

    Column(modifier.fillMaxSize().background(Immersive.Page).padding(horizontal = Immersive.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(
                stringResource(R.string.karaoke_editor_title),
                style = Immersive.Subhead,
                color = Immersive.Text,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (saved) stringResource(R.string.karaoke_editor_saved) else "",
                style = Immersive.Caption,
                color = Immersive.Accent,
            )
            Icon(
                Icons.Rounded.Share,
                contentDescription = stringResource(R.string.karaoke_editor_export),
                tint = Immersive.TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp).clickable {
                    val text = Lrc.write(timedLines(), title, artist)
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.karaoke_export_chooser)))
                },
            )
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.karaoke_editor_done),
                tint = Immersive.TextSecondary,
                modifier = Modifier.clickable { if (!saved) save(false); onClose() },
            )
        }
        Text(
            stringResource(R.string.karaoke_editor_hint),
            style = Immersive.Caption,
            color = Immersive.TextSecondary,
        )
        if (rows.isEmpty()) {
            Text(
                stringResource(R.string.karaoke_editor_empty),
                style = Immersive.Body,
                color = Immersive.TextSecondary,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(rows.toList()) { line, row ->
                    val nextWord = flat.getOrNull(cursor)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(
                            Lrc.stamp(row.startMs.coerceAtLeast(0L)),
                            style = Immersive.Caption,
                            color = Immersive.TextTertiary,
                            modifier = Modifier.width(64.dp),
                        )
                        Box(Modifier.weight(1f)) {
                            // The line as it is being timed: each word its own span, the one under
                            // the button lit, the ones already stamped a little brighter.
                            wordsText(row, highlight = if (nextWord?.first == line) nextWord.second else -1)
                        }
                    }
                }
            }
        }
        Text(
            stringResource(R.string.karaoke_editor_line_hint),
            style = Immersive.Caption,
            color = Immersive.TextTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                textStyle = Immersive.Body.copy(color = Immersive.Text),
                cursorBrush = SolidColor(Immersive.Accent),
                modifier = Modifier.weight(1f).background(Immersive.Raised, RoundedCornerShape(10.dp)).padding(12.dp),
            )
            Text(
                stringResource(R.string.karaoke_editor_add_line),
                style = Immersive.Caption,
                color = Immersive.Accent,
                modifier = Modifier.padding(start = 12.dp).clickable {
                    val text = draft.trim()
                    if (text.isNotEmpty()) {
                        rows += EditRow(text, text.split(Regex("\\s+")).filter { it.isNotBlank() }.map { EditWord(it) }.toMutableList(), -1L)
                        draft = ""
                        revision++
                    }
                },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Text(Lrc.stamp(position), style = Immersive.Subhead, color = Immersive.Text)
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.karaoke_editor_undo),
                style = Immersive.Body,
                color = if (cursor > 0) Immersive.TextSecondary else Immersive.TextTertiary,
                modifier = Modifier.padding(end = 16.dp).clickable(enabled = cursor > 0) { undo() },
            )
            Text(
                stringResource(R.string.karaoke_editor_save),
                style = Immersive.Body,
                color = Immersive.Accent,
                modifier = Modifier.clickable { save(true) },
            )
        }
        val next = named(cursor)
        Text(
            if (next != null) stringResource(R.string.karaoke_editor_next, next) else stringResource(R.string.karaoke_editor_title),
            style = Immersive.Caption,
            color = Immersive.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
                .height(56.dp)
                .background(Immersive.Accent, RoundedCornerShape(28.dp))
                .clickable(enabled = cursor < flat.size) { tap() },
        ) {
            Text(
                stringResource(R.string.karaoke_editor_hint),
                style = Immersive.BodyStrong,
                color = androidx.compose.ui.graphics.Color.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** The line's words as one run of text, the word being timed on a lit pill. */
@Composable
private fun wordsText(row: EditRow, highlight: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        row.words.forEachIndexed { index, word ->
            Text(
                text = word.text,
                style = Immersive.Body,
                color = when {
                    word.startMs >= 0 -> Immersive.Text
                    else -> Immersive.TextSecondary
                },
                modifier = Modifier
                    .padding(end = 2.dp)
                    .then(
                        if (index == highlight) {
                            Modifier.background(Immersive.Accent.copy(alpha = 0.3f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp)
                        } else Modifier,
                    ),
                maxLines = 1,
            )
        }
    }
}

private fun LyricLine.toEditRow(): EditRow {
    val source = words.orEmpty().map { it.text.trim() }.filter { it.isNotEmpty() }
    val text = source.takeIf { it.isNotEmpty() }?.joinToString(" ") ?: this.text.trim()
    val tokens = source.ifEmpty { text.split(Regex("\\s+")).filter { it.isNotBlank() } }
    val starts = words.orEmpty().map { it.startMs }
    val editWords = tokens.mapIndexed { index, token -> EditWord(token, starts.getOrNull(index) ?: -1L) }.toMutableList()
    return EditRow(text, editWords, timeMs)
}
