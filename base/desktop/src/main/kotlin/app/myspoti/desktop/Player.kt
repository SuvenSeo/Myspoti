// The player bar and the panel at the right follow Spotifast's layout (https://github.com/crmne/spotifast,
// Copyright (c) 2026 Carmine Paolino, MIT licence; ideas only, no code). The big lyrics, the sung
// line lit and the others dimmed, are adapted from SimpMusic's desktop lyrics view
// (https://github.com/maxrave-dev/SimpMusic), GPL-3.0.
// Parts adapted from Kotify (https://github.com/dzirbel/kotify), Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.api.ItemKind
import app.myspoti.api.NowPlaying
import app.myspoti.api.PlayerState
import app.myspoti.api.Repeat
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/**
 * The song's position as a clock: a state that moves every [stepMs] while the song plays and not at
 * all while it does not. Read it where it is drawn (a draw lambda, a derived state) so its ticks
 * redraw or recompose only what needs them.
 */
@Composable
private fun positionClock(state: PlayerState?, stepMs: Long): State<Long> {
    val clock = remember { mutableLongStateOf(state?.positionAt(System.currentTimeMillis()) ?: 0L) }
    val moving = state != null && !state.isPaused && !state.isBuffering
    LaunchedEffect(state, moving) {
        clock.longValue = state?.positionAt(System.currentTimeMillis()) ?: 0L
        // Out of sight (minimized, hidden), nothing is drawn: a slow tick keeps the clock right for when it shows.
        while (moving) { delay(if (FrameGovernor.onScreen) stepMs else 2_000L); clock.longValue = state!!.positionAt(System.currentTimeMillis()) }
    }
    return clock
}

// --- The player bar ------------------------------------------------------------------------------

/**
 * The player across the bottom of the window: the song at the left (its cover opens Now Playing),
 * the transport and the progress in the middle, lyrics, queue and volume at the right.
 */
@Composable
fun PlayerBar(model: Model, modifier: Modifier = Modifier) {
    val state by model.state.collectAsState()
    val item = state?.item
    BoxWithConstraints(modifier.background(Theme.panel).padding(horizontal = Dimens.space4)) {
        val compact = maxWidth < 980.dp
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // The song.
            Row(Modifier.weight(0.3f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = item != null) { model.side = if (model.side == Side.NONE) Side.QUEUE else Side.NONE }) {
                    Cover(item?.imageUrl, 60.dp, corner = 6.dp)
                }
                Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Line(item?.name ?: S.nothingPlaying, style = Type.subtitle2, color = if (item == null) Theme.muted else Theme.text)
                    if (item != null) ArtistLinks(model, item.artists, Type.caption, Theme.muted)
                }
                if (item != null && item.uri.startsWith("spotify:track:")) ToggleSaveButton(model, item.uri)
            }
            // The transport and the progress.
            Column(Modifier.weight(0.4f).widthIn(max = 720.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Transport(model, state, compact)
                Progress(model, state, Modifier.fillMaxWidth())
            }
            // The panels and the volume.
            Row(Modifier.weight(0.3f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                Tooltip(S.lyrics) { IconButton(Glyph.LYRICS, { model.side = if (model.side == Side.LYRICS) Side.NONE else Side.LYRICS }, highlight = model.side == Side.LYRICS) }
                Tooltip(S.queue) { IconButton(Glyph.QUEUE, { model.side = if (model.side == Side.QUEUE) Side.NONE else Side.QUEUE }, highlight = model.side == Side.QUEUE) }
                if (!compact) Volume(model)
            }
        }
    }
}

/** Shuffle, previous, play or pause, next, repeat. */
@Composable
private fun Transport(model: Model, state: PlayerState?, compact: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        if (!compact) Tooltip(S.shuffle) { IconButton(Glyph.SHUFFLE, { model.shuffle(state?.shuffle != true) }, highlight = state?.shuffle == true, enabled = state != null) }
        Tooltip(S.previous) { IconButton(Glyph.PREVIOUS, { model.previous() }, enabled = state?.item != null, tint = Theme.text) }
        val paused = state?.isPaused != false
        Tooltip(if (paused) S.play else S.pause) {
            Box(
                Modifier.padding(horizontal = Dimens.space2).size(42.dp).clip(CircleShape).background(Theme.text).clickable { model.toggle() },
                contentAlignment = Alignment.Center,
            ) { Icon(if (paused) Glyph.PLAY else Glyph.PAUSE, 20.dp, tint = Color.Black) }
        }
        Tooltip(S.next) { IconButton(Glyph.NEXT, { model.next() }, enabled = state?.item != null, tint = Theme.text) }
        if (!compact) {
            val repeat = state?.repeat ?: Repeat.OFF
            Tooltip(if (repeat == Repeat.TRACK) S.repeatOne else S.repeat) {
                IconButton(
                    if (repeat == Repeat.TRACK) Glyph.REPEAT_ONE else Glyph.REPEAT, highlight = repeat != Repeat.OFF, enabled = state != null,
                    onClick = { model.repeat(when (repeat) { Repeat.OFF -> Repeat.CONTEXT; Repeat.CONTEXT -> Repeat.TRACK; Repeat.TRACK -> Repeat.OFF }) },
                )
            }
        }
    }
}

/** The elapsed time, the bar (a click or a drag seeks) and the length; the bar is drawn from the clock and recomposes nothing. */
@Composable
private fun Progress(model: Model, state: PlayerState?, modifier: Modifier) {
    val length = state?.item?.durationMs ?: 0L
    val clock = positionClock(state, 250)
    // A drag under way, from 0 to 1; NaN when there is none.
    var dragging by remember { mutableFloatStateOf(Float.NaN) }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val time = Type.caption.copy(fontFeatureSettings = "tnum")
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterEnd) {
            val shown by remember(state) { derivedStateOf { clock.value / 1000 } }
            Text(if (length > 0) duration(if (!dragging.isNaN()) (dragging * length).toLong() else shown * 1000) else "", style = time, color = Theme.muted)
        }
        Box(
            Modifier.weight(1f).height(16.dp).hoverable(hover)
                .pointerInput(length) {
                    if (length <= 0) return@pointerInput
                    detectTapGestures { o -> model.seek((o.x / size.width * length).toLong().coerceIn(0, length)) }
                }
                .pointerInput(length) {
                    if (length <= 0) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { o -> dragging = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { val f = dragging; dragging = Float.NaN; if (!f.isNaN()) model.seek((f * length).toLong()) },
                        onDragCancel = { dragging = Float.NaN },
                    ) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) }
                }
                .drawBehind {
                    val lit = hovered || !dragging.isNaN()
                    val h = 4.dp.toPx()
                    val y = (size.height - h) / 2
                    val f = if (!dragging.isNaN()) dragging else if (length > 0) (clock.value.toFloat() / length).coerceIn(0f, 1f) else 0f
                    drawRoundRect(Theme.text.copy(alpha = 0.22f), Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
                    drawRoundRect(if (lit) Theme.accent else Theme.text, Offset(0f, y), Size(size.width * f, h), CornerRadius(h / 2))
                    if (lit && length > 0) drawCircle(Theme.text, 6.dp.toPx(), Offset(size.width * f, size.height / 2))
                },
        )
        Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterStart) {
            Text(if (length > 0) duration(length) else "", style = time, color = Theme.muted)
        }
    }
}

/** The heart, filled in the accent while the song is in the library. */
@Composable
private fun ToggleSaveButton(model: Model, uri: String) {
    val saved by load(uri) { model.api.library.contains(listOf(uri)).firstOrNull() == true }
    var mine by remember(uri) { mutableStateOf<Boolean?>(null) }
    val on = mine ?: saved?.getOrNull() ?: false
    Tooltip(if (on) S.unlike else S.like) {
        IconButton(
            if (on) Glyph.HEART_FILLED else Glyph.HEART, tint = if (on) Theme.accent else null,
            onClick = { mine = !on; model.like(uri, !on) { mine = it } },
        )
    }
}

/** The mute button and the volume's bar. */
@Composable
private fun Volume(model: Model) {
    val read by load(Unit) { model.api.player.volume().toFloat() }
    var volume by remember { mutableStateOf<Float?>(null) }
    // The level before the mute button was pressed; null while not muted.
    var unmuted by remember { mutableStateOf<Float?>(null) }
    val level = volume ?: read?.getOrNull()
    Tooltip(S.mute) {
        IconButton(
            if (level == 0f) Glyph.VOLUME_OFF else Glyph.VOLUME, enabled = level != null,
            onClick = {
                val before = unmuted
                if (before == null) { unmuted = level; volume = 0f; model.volume(0.0) } else { unmuted = null; volume = before; model.volume(before.toDouble()) }
            },
        )
    }
    SeekableSlider(progress = { level }, sliderWidth = 112.dp, onSeek = { f -> unmuted = null; volume = f; model.volume(f.toDouble()) })
}

// --- Now Playing ---------------------------------------------------------------------------------

/**
 * The panel at the right (Spotifast's queue panel): its two tabs, then the queue (where it plays
 * from, the song, what comes next with each length) or the lyrics, big, the sung line lit.
 */
@Composable
fun NowPlayingPanel(model: Model, modifier: Modifier) {
    val state by model.state.collectAsState()
    Column(modifier.background(Theme.panel)) {
        Row(
            Modifier.fillMaxWidth().height(TOP_BAR).padding(start = Dimens.space4, end = Dimens.space3),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
        ) {
            Tab(S.queue, model.side == Side.QUEUE) { model.side = Side.QUEUE }
            Tab(S.lyrics, model.side == Side.LYRICS) { model.side = Side.LYRICS }
            Spacer(Modifier.weight(1f))
            Tooltip(S.close) { IconButton(Glyph.CLOSE, { model.side = Side.NONE }, size = Dimens.iconSmall - 2.dp) }
        }
        Box(Modifier.weight(1f)) { if (model.side == Side.QUEUE) QueuePanel(model, state) else LyricsPanel(model, state) }
    }
}

@Composable
private fun Tab(label: String, on: Boolean, onClick: () -> Unit) = Text(
    label, style = Type.body2.copy(fontWeight = FontWeight.SemiBold), color = if (on) Color.Black else Theme.text,
    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Theme.text else Theme.surface)
        .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
)

@Composable
private fun QueuePanel(model: Model, state: PlayerState?) {
    val queue by model.queue.collectAsState()
    val q = queue
    val songs: (List<NowPlaying>) -> List<NowPlaying> = { l -> l.filter { it.kind != ItemKind.AD } }
    val queued = q?.queued?.let(songs).orEmpty()
    val nextUp = q?.nextUp?.let(songs).orEmpty()
    val current = state?.item
    // Rows keep their identity (the row's own id, else its song and place), so a queue reported
    // again in the same order moves nothing on screen.
    val list = rememberLazyListState()
    Box {
        LazyColumn(state = list, contentPadding = PaddingValues(start = Dimens.space2, end = Dimens.space2, bottom = Dimens.space4)) {
            state?.contextName?.takeIf { it.isNotBlank() }?.let { from ->
                item(key = "from") {
                    Row(Modifier.padding(horizontal = Dimens.space3, vertical = Dimens.space1), horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        Text(S.playingFrom, style = Type.body2, color = Theme.muted)
                        Line(from, style = Type.body2.copy(fontWeight = FontWeight.SemiBold), color = Theme.text)
                    }
                }
            }
            if (current != null) {
                item(key = "label-now") { Label(S.nowPlaying) }
                item(key = "now-${current.uri}") { QueueRow(current, playing = true, onClick = {}, onRemove = null) }
            }
            if (queued.isNotEmpty()) {
                item(key = "label-queued") { Label(S.nextInQueue) }
                itemsIndexed(queued, key = { i, it -> "q-${it.uid ?: "${it.uri}#$i"}" }) { _, it -> QueueRow(it, false, { model.skipTo(it) }) { model.removeFromQueue(it) } }
            }
            if (nextUp.isNotEmpty()) {
                item(key = "label-next") { Label(S.nextUp) }
                itemsIndexed(nextUp, key = { i, it -> "n-${it.uid ?: "${it.uri}#$i"}" }) { _, it -> QueueRow(it, false, { model.skipTo(it) }, null) }
            }
            if (queued.isEmpty() && nextUp.isEmpty()) item(key = "empty") { Text(S.queueEmpty, color = Theme.muted, style = Type.body2, modifier = Modifier.padding(Dimens.space3)) }
        }
        ScrollbarFor(list, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = Type.subtitle1.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(start = Dimens.space3, top = Dimens.space4, bottom = Dimens.space2))

@Composable
private fun QueueRow(item: NowPlaying, playing: Boolean, onClick: () -> Unit, onRemove: (() -> Unit)?) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverable(hover)
            .background(if (hovered) Theme.hoverBackground else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = Dimens.space2, vertical = 6.dp),
    ) {
        Cover(item.imageUrl, 48.dp, corner = 6.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Line(item.name, style = Type.body1.copy(fontWeight = FontWeight.Medium), color = if (playing) Theme.accent else Theme.text)
            Line(item.artists.joinToString { it.name }, style = Type.caption, color = Theme.muted)
        }
        if (onRemove != null && hovered) Tooltip(S.remove) { IconButton(Glyph.CLOSE, onRemove, size = Dimens.iconTiny) }
        else if (item.durationMs > 0) Text(duration(item.durationMs), style = Type.caption.copy(fontFeatureSettings = "tnum"), color = Theme.muted)
    }
}

/**
 * The lyrics: the song small at the top, then big bold lines, the one sung lit and the others
 * dimmed, kept a few lines from the top. The clock ticks often, but the panel recomposes only when
 * the line changes.
 */
@Composable
private fun LyricsPanel(model: Model, state: PlayerState?) {
    val item = state?.item
    val uri = item?.uri
    val lyrics by load(uri) { uri?.takeIf { it.startsWith("spotify:track:") }?.let { u ->
        // Word by word first, from the account or the open sources (no account needed); then the
        // account's line-timed ones, the extensions' and the open sources' line-timed or plain ones.
        kotlinx.coroutines.coroutineScope {
            val open = async { item.let { i -> runCatching { DesktopLyrics.open.find(u.substringAfterLast(':'), i.name, i.artists.firstOrNull()?.name.orEmpty(), i.album?.name, i.durationMs) }.getOrNull() } }
            val account = runCatching { model.api.extras.lyrics(u) }.getOrNull()?.takeIf { it.lines.isNotEmpty() }
            val o = open.await()
            when {
                account != null && account.lines.any { !it.words.isNullOrEmpty() } -> account
                o != null && o.wordSynced -> DesktopLyrics.toLyrics(o)
                account != null -> account
                else -> model.extensions.lyrics(item) ?: o?.let(DesktopLyrics::toLyrics)
            }
        }
    } }
    val l = lyrics?.getOrNull()
    Column {
        if (item != null) Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.space4, vertical = Dimens.space2),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
        ) {
            Cover(item.imageUrl, 56.dp, corner = 6.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Line(item.name, style = Type.subtitle2)
                ArtistLinks(model, item.artists, Type.caption, Theme.muted)
            }
        }
        when {
            uri == null -> Hint(S.nothingPlaying)
            lyrics == null -> Hint(S.loading)
            l == null || l.lines.isEmpty() -> Hint(S.noLyrics)
            else -> {
                val clock = positionClock(state, 100)
                val current by remember(l) { derivedStateOf { if (l.synced) l.lines.indexOfLast { it.startMs <= clock.value } else -1 } }
                // Opened on the line being sung, then following it.
                val list = rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))
                LaunchedEffect(current) { if (l.synced && current >= 0) list.animateScrollToItem((current - 2).coerceAtLeast(0)) }
                Box {
                    LazyColumn(state = list, contentPadding = PaddingValues(start = Dimens.space4, end = Dimens.space4, top = Dimens.space2, bottom = 240.dp)) {
                        itemsIndexed(l.lines) { i, line ->
                            val lit = !l.synced || i == current
                            Text(
                                line.text.ifBlank { "♪" }, style = Type.lyric,
                                color = if (lit) Theme.text else Theme.text.copy(alpha = if (i < current) 0.28f else 0.42f),
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(enabled = l.synced) { model.seek(line.startMs) }.padding(vertical = 8.dp),
                            )
                        }
                    }
                    ScrollbarFor(list, Modifier.align(Alignment.CenterEnd))
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, color = Theme.muted, style = Type.body1, modifier = Modifier.padding(Dimens.space4))

/** The open lyrics sources (AMLL, NetEase, LRCLIB) for the window, as the account's lyrics are shown. */
object DesktopLyrics {
    val open by lazy {
        app.myspoti.catalog.OpenLyrics(app.myspoti.catalog.HttpFetch(okhttp3.OkHttpClient(), "Myspoti/1.0", 0))
    }

    fun toLyrics(t: app.myspoti.catalog.TimedLyrics) = app.myspoti.api.Lyrics(
        t.lines.mapIndexed { i, l -> app.myspoti.api.LyricsLine(l.startMs, t.lines.getOrNull(i + 1)?.startMs, l.text, l.words?.map { app.myspoti.api.LyricsWord(it.startMs, it.text) }) },
        t.synced, null, t.provider, null, null, null,
    )
}
