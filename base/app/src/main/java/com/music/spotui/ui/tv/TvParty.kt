/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.myspoti.engine.R
import com.google.zxing.common.BitMatrix
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.preferences.PartyPref
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer
import com.music.spotui.party.PartyHost
import com.music.spotui.party.PartyQueueRow
import com.music.spotui.ui.immersive.player.ImmersivePlayerActions
import com.music.spotui.ui.immersive.player.rememberImmersivePlayer
import com.music.spotui.ui.look.MeshGradientBackground
import com.music.spotui.ui.look.rememberArtworkColors
import com.music.spotui.ui.screens.rememberLyricsState
import com.music.spotui.ui.viewmodel.LyricsViewModel
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.floor

/** The stage goes quiet after this long with no remote and no guest asking for anything. */
private const val AMBIENT_AFTER_MS = 3 * 60_000L

/**
 * The party on the TV: the music as the stage, the room's join code and QR, the words of the
 * song sung, and the queue the guests built. The server lives only while this screen is drawn
 * ([PartyHost.start] here, [PartyHost.stop] when it leaves), and the host's own controls open
 * over it: who is here, who to remove, and the skip the room asked for.
 */
@Composable
internal fun TvParty() {
    val enabled = PartyPref.on
    DisposableEffect(enabled, PartyPref.port) {
        if (enabled) PartyHost.start(PartyPref.port) else PartyHost.stop()
        onDispose { PartyHost.stop() }
    }
    if (!enabled) {
        TvPartyOff()
        return
    }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var ambient by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(false) }
    val title = Graph.currentSongState.title.value
    val palette = rememberArtworkColors(Graph.currentSongState.coverUri.value.ifBlank { null })
    val actions = rememberImmersivePlayer(rememberNavController()).actions
    // A guest's request is company too: it brings the stage back from idle.
    LaunchedEffect(PartyHost.activity) { lastTouch = System.currentTimeMillis(); ambient = false }
    LaunchedEffect(panel) {
        while (isActive) {
            delay(5_000)
            if (!panel && System.currentTimeMillis() - lastTouch > AMBIENT_AFTER_MS) ambient = true
        }
    }
    BackHandler(enabled = panel) { panel = false }

    Box(
        Modifier.fillMaxSize().background(Color.Black).onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown) {
                lastTouch = System.currentTimeMillis()
                if (ambient) { ambient = false; return@onPreviewKeyEvent true }
                if (panel) { panel = false; return@onPreviewKeyEvent true }
            }
            false
        },
    ) {
        MeshGradientBackground(palette, Modifier.fillMaxSize(), trackKey = title, driftMillis = 16_000)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x40000000), 1f to Color(0xCC000000))))
        // Idle, the clock and the cover are all the stage keeps.
        if (ambient) {
            TvClock(Modifier.align(Alignment.TopStart))
            PartyAmbient(title)
        } else PartyStage(actions, onOpenPanel = { panel = true })
        PartyJoin(Modifier.align(Alignment.TopEnd))
        if (PartyHost.error != null) Text(
            stringResource(R.string.party_unavailable), color = Color(0xFFFF8A8A), fontSize = 15.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
        )
        if (panel) PartyHostPanel(Modifier.fillMaxSize(), onClose = { panel = false })
    }
}

/** The screen with the party turned off in the settings: one line that says where it is. */
@Composable
private fun TvPartyOff() {
    Box(Modifier.fillMaxSize().background(TvBg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.party_title), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.party_off), color = TvSubtle, fontSize = 16.sp)
        }
    }
}

@Composable
private fun PartyStage(actions: ImmersivePlayerActions, onOpenPanel: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 24.dp, bottom = 20.dp)) {
        // Clear of the join code in the corner above.
        Row(Modifier.fillMaxWidth().padding(end = 210.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.party_title), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(16.dp))
            Text(stringResource(R.string.party_guests, PartyHost.guests.size), color = TvSubtle, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            TvIconButton(Icons.Default.Settings, stringResource(R.string.party_controls), size = 40.dp,
                tint = Color.White.copy(alpha = 0.7f), onClick = onOpenPanel)
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            PartyNowPlaying(actions, Modifier.width(340.dp).fillMaxHeight())
            PartyLyrics(Modifier.weight(1f).fillMaxHeight())
        }
        PartyNextStrip(Modifier.padding(top = 12.dp))
    }
}

/** The cover and its words on the left, the song's length under them, and the two controls a stage needs. */
@Composable
private fun PartyNowPlaying(actions: ImmersivePlayerActions, modifier: Modifier) {
    val title = Graph.currentSongState.title.value
    val artist = Graph.currentSongState.singer.value
    val cover = Graph.currentSongState.coverUri.value
    var position by remember { mutableLongStateOf(0L) }
    val duration = SongPlayer.getDuration().coerceAtLeast(0L)
    LaunchedEffect(title) { while (isActive) { position = SongPlayer.getCurrentPosition(); delay(500) } }
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        TvCover(cover, Modifier.size(280.dp), RoundedCornerShape(20.dp))
        Text(title.ifBlank { stringResource(R.string.party_nothing) }, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
        Text(artist, color = TvAccent, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0x44FFFFFF), RoundedCornerShape(2.dp))) {
                val f = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Color.White, RoundedCornerShape(2.dp)))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(position), color = TvSubtle, fontSize = 12.sp)
                Text(formatMs(duration), color = TvSubtle, fontSize = 12.sp)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val playing = Graph.currentSongState.playingState.value
            TvIconButton(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                stringResource(if (playing) R.string.immersive_player_pause else R.string.immersive_player_play),
                size = 56.dp, tint = Color.Black, base = Color.White, onClick = actions.playPause)
            TvIconButton(Icons.Default.SkipNext, stringResource(R.string.immersive_player_next), size = 48.dp, onClick = actions.next)
        }
    }
}

/** The song's words on the right: the line being sung word by word, the one before and the one after faint. */
@Composable
private fun PartyLyrics(modifier: Modifier) {
    val vm: LyricsViewModel = viewModel()
    val title = Graph.currentSongState.title.value
    val artist = Graph.currentSongState.singer.value
    val state = rememberLyricsState(vm, title, artist)
    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (isActive) { position = SongPlayer.getCurrentPosition(); delay(60) } }
    val lines = (state as? LyricsViewModel.State.Loaded)?.lyrics?.lines.orEmpty()
    val active = lines.indexOfLast { it.timeMs <= position }
    Column(modifier, verticalArrangement = Arrangement.Center) {
        when {
            lines.isEmpty() -> Text(stringResource(R.string.party_no_lyrics), color = TvSubtle, fontSize = 16.sp)
            active < 0 -> Unit
            else -> {
                lines.getOrNull(active - 1)?.let {
                    Text(it.text, color = Color.White.copy(alpha = 0.35f), fontSize = 22.sp, fontWeight = FontWeight.Medium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 14.dp))
                }
                val line = lines[active]
                Text(partyLineText(line, position), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 42.sp)
                lines.getOrNull(active + 1)?.let {
                    Text(it.text, color = Color.White.copy(alpha = 0.35f), fontSize = 22.sp, fontWeight = FontWeight.Medium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
    }
}

/** [line] with the words already sung bright: the karaoke sweep where the source gives word timings. */
private fun partyLineText(line: LyricLine, position: Long) = buildAnnotatedString {
    val words = line.words
    if (words.isNullOrEmpty()) {
        withStyle(SpanStyle(color = Color.White)) { append(line.text) }
        return@buildAnnotatedString
    }
    for (word in words) {
        val sung = position >= word.startMs
        withStyle(SpanStyle(color = if (sung) Color.White else Color.White.copy(alpha = 0.3f))) { append(word.text) }
    }
}

/** The queue as a strip of small covers; the ones a guest asked for have their name under them. */
@Composable
private fun PartyNextStrip(modifier: Modifier = Modifier) {
    val rows = PartyHost.rows(12)
    Column(modifier.fillMaxWidth()) {
        Text(stringResource(R.string.party_up_next), color = TvSubtle, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        if (rows.isEmpty()) {
            Text(stringResource(R.string.party_queue_empty), color = Color.White.copy(alpha = 0.4f), fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(end = 8.dp)) {
                itemsIndexed(rows, key = { i, r -> "$i:${r.uri}" }) { _, row -> PartyQueueCard(row) }
            }
        }
    }
}

@Composable
private fun PartyQueueCard(row: PartyQueueRow) {
    Row(Modifier.width(210.dp).background(Color(0x1FFFFFFF), RoundedCornerShape(12.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TvCover(row.cover, Modifier.size(52.dp), RoundedCornerShape(8.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(row.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.guestName ?: row.artist, color = if (row.guestName != null) TvAccent else TvSubtle, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (row.votes > 0) Text(pluralStringResource(R.plurals.party_votes_n, row.votes, row.votes),
                color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** The rest state: the cover as the background, what plays and the code, nothing else. */
@Composable
private fun PartyAmbient(title: String) {
    val cover = Graph.currentSongState.coverUri.value
    Box(Modifier.fillMaxSize()) {
        TvCover(cover, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), 0.5f to Color(0x99000000), 1f to Color(0xE6000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 72.dp, bottom = 64.dp)) {
            Text(stringResource(R.string.party_now_playing), color = TvAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(title.ifBlank { stringResource(R.string.party_nothing) }, color = Color.White, fontSize = 44.sp,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
            Text(Graph.currentSongState.singer.value, color = Color.White.copy(alpha = 0.75f), fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** The join code and its QR, top right, whatever the stage is doing. */
@Composable
private fun PartyJoin(modifier: Modifier) {
    val url = PartyHost.joinUrl
    Column(modifier.padding(end = 40.dp, top = 20.dp), horizontalAlignment = Alignment.End) {
        Text(stringResource(R.string.party_join), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(PartyHost.code.chunked(3).joinToString(" "), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 6.sp, fontFamily = FontFamily.Monospace)
        if (url != null) PartyQr(url, Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun PartyQr(url: String, modifier: Modifier) {
    val matrix: BitMatrix = remember(url) { TvQr.modules(url) }
    Box(modifier.size(132.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(6.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val quiet = 1
            val cell = floor(size.minDimension / (matrix.width + 2 * quiet))
            val origin = (size.minDimension - cell * matrix.width) / 2
            for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                if (matrix[x, y]) drawRect(Color.Black, Offset(origin + x * cell, origin + y * cell), Size(cell, cell))
            }
        }
    }
}

/** The host's screen: who is in the room, who to remove, the queue to clear, the room's skip to answer. */
@Composable
private fun PartyHostPanel(modifier: Modifier, onClose: () -> Unit) {
    Box(modifier.background(Color(0xF20B0B0D)), contentAlignment = Alignment.Center) {
        Column(Modifier.width(720.dp).fillMaxHeight().padding(vertical = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.party_host), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(PartyHost.joinUrl ?: stringResource(R.string.party_unavailable), color = TvSubtle, fontSize = 13.sp)
                }
                TvPillButton(Icons.Default.Close, stringResource(R.string.party_close), filled = false, onClick = onClose)
            }
            if (PartyHost.skipWaiting) Row(
                Modifier.fillMaxWidth().padding(16.dp).background(Color(0x33FF2D78), RoundedCornerShape(12.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.party_skip_asked, PartyHost.skipVotes), color = Color.White, fontSize = 16.sp,
                    modifier = Modifier.weight(1f))
                TvPillButton(Icons.Default.SkipNext, stringResource(R.string.party_allow), filled = true, onClick = { PartyHost.approveSkip() })
                Spacer(Modifier.width(10.dp))
                TvPillButton(Icons.Default.Close, stringResource(R.string.party_deny), filled = false, onClick = { PartyHost.denySkip() })
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvPillButton(Icons.Default.Delete, stringResource(R.string.party_clear_queue), filled = false, onClick = { PartyHost.clearQueue() })
                TvPillButton(Icons.Default.Refresh, stringResource(R.string.party_clear_votes), filled = false, onClick = { PartyHost.clearVotes() })
                TvPillButton(Icons.Default.SkipNext, stringResource(R.string.party_skip_song), filled = false, onClick = { PartyHost.skipNow() })
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val locked = PartyHost.locked
                TvPillButton(Icons.Default.Lock, stringResource(if (locked) R.string.party_locked else R.string.party_lock),
                    filled = locked, onClick = { PartyHost.lockQueue(!locked) })
                val trust = PartyHost.trustGuests
                TvPillButton(Icons.Default.Check, stringResource(if (trust) R.string.party_trust_on else R.string.party_trust_off),
                    filled = trust, onClick = { PartyHost.setTrust(!trust) })
                val order = PartyHost.autoOrder
                TvPillButton(Icons.Default.ThumbUp, stringResource(if (order) R.string.party_order_on else R.string.party_order_off),
                    filled = order, onClick = { PartyHost.orderByVotes(!order) })
            }
            Text(stringResource(R.string.party_trust_detail), color = TvSubtle, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            Text(stringResource(R.string.party_lock_detail), color = TvSubtle, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(PartyHost.guests, key = { _, g -> g.id }) { _, guest ->
                    Row(Modifier.fillMaxWidth().background(Color(0x14FFFFFF), RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(guest.name, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TvPillButton(Icons.Default.Close, stringResource(R.string.party_kick), filled = false, onClick = { PartyHost.kick(guest.id) })
                    }
                }
                if (PartyHost.guests.isEmpty()) item("empty") {
                    Text(stringResource(R.string.party_no_guests), color = TvSubtle, fontSize = 15.sp, modifier = Modifier.padding(8.dp))
                }
            }
            Text(stringResource(R.string.party_host_hint), color = TvSubtle, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

/** The time of day in the stage's corner: the one thing that says the screen has not frozen. */
@Composable
private fun TvClock(modifier: Modifier) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
        while (isActive) { text = fmt.format(java.util.Date()); delay(1_000) }
    }
    Text(text, modifier.padding(start = 40.dp, top = 20.dp), color = Color(0x99FFFFFF), fontSize = 15.sp)
}
