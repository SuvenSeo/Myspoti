package com.music.spotui.ui.screens

import com.music.spotui.ui.components.animatedRow
import com.music.spotui.ui.theme.AppText

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import android.os.SystemClock
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.CrossFade
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import app.myspoti.engine.R
import com.music.spotui.di.Haptics
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.immersive.lyrics.QueueDragMath
import com.music.spotui.ui.theme.AppPalette
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The "play queue" — the track that's playing now plus everything coming up
 * (Spotify's Queue view). Tapping an upcoming track jumps straight to it; dragging its handle
 * reorders it, within its section or up into the queue; swiping a row removes it, and the
 * queue's own tracks are cleared at once.
 */
@OptIn(ExperimentalGlideComposeApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(navController: NavController) {
    // Spotify's real queue, pushed by the engine.
    val q by SongPlayer.engineQueue

    // An order just dropped stays on screen until the engine reports exactly it (or the report is
    // given up on): Spotify reports a move late and in steps, and drawing those showed the song
    // back where it was before it reached the place it was dropped at.
    var pending by remember { mutableStateOf<QueueDragMath.Pending<QueueRow>?>(null) }
    LaunchedEffect(q, pending) {
        val p = pending ?: return@LaunchedEffect
        val now = SystemClock.elapsedRealtime()
        val verdict = p.report(q.queued.map { it.uri }, q.nextUp.map { it.uri }, q.current?.url, now)
        if (verdict is QueueDragMath.Verdict.Drop) pending = null
    }
    LaunchedEffect(pending) {
        val p = pending ?: return@LaunchedEffect
        while (pending === p) {
            delay(250)
            if (p.expired(SystemClock.elapsedRealtime()) != null) pending = null
        }
    }
    val rows = shownRows(q, pending)

    // While a row is dragged, the order on screen: each row or heading it passes swaps with it
    // (sh.calvin.reorderable), and the engine's reports wait for the drop.
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    var dragStart by remember { mutableStateOf<List<String>>(emptyList()) }
    var dragRows by remember { mutableStateOf<Map<String, QueueRow>>(emptyMap()) }
    val order = dragOrder ?: flatOrder(rows)
    val byKey = if (dragOrder != null) dragRows else rows.associateBy { it.key }
    // The queue's own tracks can leave it for "next up" only when the app plays them itself
    // (Spotify has no such move); nothing crosses the autoplay line (see [QueueDragMath.swap]).
    val blockOf: (String) -> Int = { k -> if (dragRows[k]?.item?.provider == AUTOPLAY) 1 else 0 }

    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val o = dragOrder ?: return@rememberReorderableLazyListState
        val f = from.key as? String ?: return@rememberReorderableLazyListState
        val t = to.key as? String ?: return@rememberReorderableLazyListState
        val row = dragRows[f] ?: return@rememberReorderableLazyListState
        QueueDragMath.swap(o, f, t, HEADING_NEXT, canLeaveQueue = row.item.provider == SongPlayer.LOCAL, block = blockOf)
            ?.let { dragOrder = it }
    }
    val onDragStarted: (String) -> Unit = { k ->
        dragStart = order
        dragRows = byKey
        dragOrder = order
        Haptics.click()
    }
    val onDragStopped: (String) -> Unit = stop@{ k ->
        val after = dragOrder ?: return@stop
        val start = dragStart
        val known = dragRows
        dragOrder = null
        val row = known[k] ?: return@stop
        val move = QueueDragMath.moveFor(start, after, k, HEADING_NEXT, blockOf)
        when (move) {
            QueueDragMath.Move.None -> return@stop
            is QueueDragMath.Move.IntoQueue -> {
                val target = move.target?.let { known[it]?.item }
                if (target == null) SongPlayer.moveToQueueFront(row.item) else SongPlayer.moveIntoQueue(row.item, target, move.after)
            }
            is QueueDragMath.Move.Beside -> {
                val target = known[move.target]?.item ?: return@stop
                SongPlayer.reorder(row.item, target, move.after)
            }
        }
        val queuedNew = QueueDragMath.queuedPart(after, HEADING_NEXT).mapNotNull { known[it]?.copy(queued = true) }
        val nextNew = QueueDragMath.nextPart(after, HEADING_NEXT).mapNotNull { known[it]?.copy(queued = false) }
        pending = QueueDragMath.Pending(
            queuedNew, nextNew,
            QueueDragMath.queuedPart(start, HEADING_NEXT).mapNotNull { known[it]?.item?.uri },
            QueueDragMath.nextPart(start, HEADING_NEXT).mapNotNull { known[it]?.item?.uri },
            queuedNew.map { it.item.uri }, nextNew.map { it.item.uri },
            row.item.uri, q.current?.url, SystemClock.elapsedRealtime(), pending?.detach(),
        )
        // The dropped order shows at once; the engine holds Spotify's reports until the move is done.
        SongPlayer.showQueueOrder(queuedNew.map { it.item }, nextNew.map { it.item })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(com.music.spotui.ui.theme.AppBackground)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp, 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.bottom_actions_close),
                tint = AppText,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { navController.navigateUp() }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(stringResource(R.string.action_queue_label), color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))
            // Drops the tracks the user queued; the context's own next ones are not the queue's to clear.
            if (rows.any { it.queued }) Text(
                stringResource(R.string.clear_queue),
                color = AppText.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { pending = null; Haptics.confirm(); SongPlayer.clearQueue() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        LazyColumn(
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            q.current?.let {
                item(key = "now") {
                    QueueHeader(stringResource(R.string.default_notification_channel_name))
                    QueueRow(song = it, highlight = true, onClick = {})
                }
            }
            if (rows.any { it.queued }) item(key = "heading-queued") {
                QueueHeader(stringResource(R.string.next_in_queue), animatedRow())
            }
            // The queued rows, then "Next up" and the context's rows, as one order: a row passing
            // the heading only changes places with it, and so changes section.
            items(order.size, key = { order[it] }) { i ->
                val k = order[i]
                if (k == HEADING_NEXT) {
                    // A place the dragged row swaps with (it then changes section), never dragged itself.
                    ReorderableItem(reorder, key = k, animateItemModifier = animatedRow()) {
                        QueueHeader(stringResource(R.string.next_up))
                    }
                    return@items
                }
                val row = byKey[k] ?: return@items
                // The gesture outlives this composition (keyed by the row's key): it calls the latest
                // of these, so the drop works on the rows as they are now, not as at its first frame.
                val onStartNow by rememberUpdatedState<(androidx.compose.ui.geometry.Offset) -> Unit>({ onDragStarted(k) })
                val onStopNow by rememberUpdatedState<() -> Unit>({ onDragStopped(k) })
                ReorderableItem(reorder, key = k, animateItemModifier = animatedRow()) { dragging ->
                    SwipeRemove(row.item, enabled = !dragging) {
                        QueueRow(
                            song = row.item.song,
                            highlight = false,
                            onClick = { SongPlayer.skipTo(row.item) },
                            handle = {
                                Icon(
                                    Icons.Default.DragHandle,
                                    contentDescription = stringResource(R.string.edit_playlist_items_move_chip),
                                    tint = AppText.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .draggableHandle(onDragStarted = onStartNow, onDragStopped = onStopNow)
                                        .size(40.dp)
                                        .padding(8.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/** One upcoming row of the page: the song, the queue row behind it, and the section it is in. */
private data class QueueRow(val key: String, val item: SongPlayer.QueueItem, val queued: Boolean)

/** The boundary between the queue's own tracks and the context's (and autoplay's). */
private const val HEADING_NEXT = "heading-next"

/** Spotify's own autoplay songs, which come after the context's under the same heading. */
private const val AUTOPLAY = "autoplay"

/** The page's flat order of keys: the queued rows, the heading, the context's rows. */
private fun flatOrder(rows: List<QueueRow>): List<String> {
    val next = rows.filter { !it.queued }.map { it.key }
    return rows.filter { it.queued }.map { it.key } + (if (next.isEmpty()) emptyList() else listOf(HEADING_NEXT)) + next
}

/**
 * The rows to draw: the order just dropped while the engine has not reported it, else the queue
 * as reported. Keyed by song and occurrence ("uri", then "uri~2"), never by the row id Spotify
 * gives: that changes with a move, and a changed key makes the row vanish and reappear.
 */
private fun shownRows(queue: SongPlayer.EngineQueue, pending: QueueDragMath.Pending<QueueRow>?): List<QueueRow> {
    val all = if (pending != null) {
        (pending.queued + pending.next).map { it.item to it.queued }
    } else {
        queue.queued.map { it to true } + queue.nextUp.map { it to false }
    }
    val seen = HashMap<String, Int>()
    return all.map { (item, queued) ->
        val count = seen.merge(item.uri, 1, Int::plus)!!
        QueueRow(if (count == 1) item.uri else "${item.uri}~$count", item, queued)
    }
}

@Composable
private fun QueueHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = AppText,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(16.dp, 18.dp, 16.dp, 6.dp)
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRemove(item: SongPlayer.QueueItem, enabled: Boolean = true, content: @Composable () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) {
                SongPlayer.removeFromQueue(item)
                true
            } else false
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        // No swipe while the row is carried: the drag owns the finger.
        gesturesEnabled = enabled,
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF7A1F1F))
                    .padding(horizontal = 24.dp),
            ) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.aligned_curation_first_save_default_row_remove_action_description), tint = AppText)
            }
        },
        content = { content() }
    )
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun QueueRow(
    song: com.music.spotui.data.entity.SongsModel,
    highlight: Boolean,
    onClick: () -> Unit,
    handle: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .background(com.music.spotui.ui.theme.AppBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() }
            .padding(16.dp, 8.dp)
    ) {
        GlideImage(
            transition = CrossFade,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp)),
            model = song.coverUri,
            contentScale = ContentScale.Crop,
            loading = placeholder(R.drawable.placeholder),
            failure = placeholder(R.drawable.placeholder),
            contentDescription = ""
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (highlight) Color(AppPalette.toArgb()) else AppText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.singer,
                color = Color.Gray,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        handle?.invoke()
    }
}
