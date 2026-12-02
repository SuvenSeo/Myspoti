/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * app/src/main/java/com/music/bitchord/ui/screens/DetailScreen.kt (the header's action pills,
 * the circle buttons, the About block, the section card) at edc1e6f. Modified for Myspoti, 2026-10.
 */
package com.music.spotui.ui.immersive.screens

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.myspoti.engine.R
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.immersive.Immersive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Text
import androidx.compose.runtime.FloatState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bumptech.glide.integration.compose.CrossFade
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.music.spotui.ui.components.spotifyImageUrl
import com.music.spotui.ui.components.titleMarquee
import com.music.spotui.ui.components.wideClickable
import com.music.spotui.ui.immersive.shell.ImmersiveTopBarContentHeight
import com.music.spotui.ui.immersive.shell.immersiveGlassSurface
import com.music.spotui.ui.immersive.shell.immersiveTopBarHeight
import androidx.compose.foundation.layout.offset

/** How long a greyed track is given to start before the app says why it did not. */
private const val UNAVAILABLE_CHECK_MS = 4_000L

/**
 * Taps on song rows. A greyed (unavailable) row is still tried, as on the Classic pages: the
 * catalogue's playability flag is per market and can be wrong. If the player has not moved to it
 * a few seconds later, the reason is said — a tap that appears to do nothing makes the app look broken.
 */
internal class TrackTapper(private val scope: CoroutineScope, private val context: android.content.Context) {
    fun tap(song: SongsModel, play: () -> Unit) {
        play()
        if (song.playable) return
        scope.launch {
            delay(UNAVAILABLE_CHECK_MS)
            val playing = SongPlayer.nowPlaying.value.uri
            if (song.spotifyTrackId.isNotBlank() && !playing.endsWith(song.spotifyTrackId)) {
                Toast.makeText(context, R.string.track_unavailable_region, Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
internal fun rememberTrackTapper(): TrackTapper {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    return remember(scope, context) { TrackTapper(scope, context) }
}

/**
 * Swipe a song row sideways to add it to the queue: the row follows the finger over an accent
 * strip, ticks once past the threshold, and adds the song once on release before springing back.
 * The Classic pages' gesture, drawn in the Immersive look's colours.
 */
@Composable
internal fun ImmersiveSwipeToQueue(song: SongsModel, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    val maxDrag = threshold * 1.4f
    val offset = remember { Animatable(0f) }
    var armed by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (offset.value != 0f) {
            Box(
                contentAlignment = if (offset.value > 0) Alignment.CenterStart else Alignment.CenterEnd,
                modifier = Modifier
                    .matchParentSize()
                    .background(if (armed) Immersive.Accent else Immersive.Accent.copy(alpha = 0.6f)),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.add_to_queue_action_content_description),
                    tint = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp).size(26.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(Immersive.Page)
                .pointerInput(song.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (armed && song.spotifyTrackId.isNotBlank()) {
                                SongPlayer.addToQueue(song.spotifyTrackId)
                                Toast.makeText(context, context.getString(R.string.snackbar_added_to_queue), Toast.LENGTH_SHORT).show()
                            }
                            armed = false
                            scope.launch { offset.animateTo(0f, spring()) }
                        },
                        onDragCancel = {
                            armed = false
                            scope.launch { offset.animateTo(0f, spring()) }
                        },
                    ) { change, dx ->
                        change.consume()
                        val next = (offset.value + dx).coerceIn(-maxDrag, maxDrag)
                        scope.launch { offset.snapTo(next) }
                        val nowArmed = abs(next) >= threshold
                        if (nowArmed && !armed) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        armed = nowArmed
                    }
                },
        ) { content() }
    }
}

/**
 * "About" under an artist page: a title and a few lines of [text] that open on a tap, with a
 * More / Less link in the accent once the text has been seen to overflow. Whether there is
 * anything to expand is only known after layout at the collapsed line count, so the link waits
 * for that measurement — a two-line bio gets no toggle with nothing behind it.
 */
@Composable
internal fun ImmersiveAboutText(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 3,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            text = com.music.spotui.ui.components.rememberLinkedText(text, Immersive.Accent),
            style = Immersive.Body.copy(color = Immersive.TextSecondary),
            maxLines = if (expanded) Int.MAX_VALUE else maxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result -> if (!expanded) clipped = result.hasVisualOverflow },
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .let { m -> if (clipped || expanded) m.clickable { expanded = !expanded } else m },
        )
        if (clipped || expanded) {
            Text(
                text = stringResource(if (expanded) R.string.immersive_detail_less else R.string.immersive_detail_more),
                style = Immersive.Subhead.copy(color = Immersive.Accent),
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

/** A hairline between two rows, starting [inset] from the edge. */
@Composable
internal fun ImmersiveRowDivider(inset: Dp) {
    Box(
        Modifier
            .padding(start = inset)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(Immersive.Separator),
    )
}

/**
 * The cover of an album or playlist, full bleed up under the bar and dissolved into the page at
 * its foot. Drawn behind the list, as [ArtistBackdrop] is on the artist page, and following the
 * scroll rather than scrolling: the offset is read in layout, so a scroll moves it without
 * recomposing anything.
 *
 * A page with no cover of its own (Liked Songs, a new playlist) is drawn in colour: its gradient
 * or its tint fills the bleed, so the art never gives way to a plain strip.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun AlbumBackdrop(
    coverUrl: String?,
    tint: Color,
    isLiked: Boolean,
    artHeight: Dp,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val model = spotifyImageUrl(coverUrl)
    val artHeightPx = with(LocalDensity.current) { artHeight.toPx() }
    Box(modifier.clip(androidx.compose.ui.graphics.RectangleShape)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(artHeight)
                .offset { IntOffset(0, listState.headerTop(artHeightPx).roundToInt()) },
        ) {
            Box(
                Modifier.matchParentSize().background(
                    if (isLiked) Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)))
                    // The Apple Music page: the sleeve's colour held down the page, never black.
                    else if (com.music.spotui.data.preferences.ApplePagesPref.on)
                        Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.05f), applePagePage(tint), applePagePage(tint)))
                    else Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.1f), lerp(tint, Color.Black, 0.62f), Immersive.Page)),
                ),
            )
            when {
                isLiked -> Icon(
                    Icons.Rounded.Favorite, contentDescription = null, tint = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(artHeight * 0.28f),
                )
                model != null -> GlideImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    transition = CrossFade,
                    modifier = Modifier.matchParentSize(),
                )
            }
            // Dark over the status bar for the bar's controls, clear across the art, then the page
            // colour at full strength at the foot: no line where the artwork stops.
            val ground = if (com.music.spotui.data.preferences.ApplePagesPref.on) applePagePage(tint) else Immersive.Page
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.42f),
                        0.20f to Color.Transparent,
                        0.55f to ground.copy(alpha = 0.28f),
                        0.82f to ground.copy(alpha = 0.82f),
                        1.00f to ground,
                    ),
                ),
            )
        }
    }
}

/**
 * How far a page's bar has folded in: 0 while the large title is still below it, 1 once the title
 * has gone under it. [titleTop] is that title's top in window coordinates, written by its layout,
 * so a long title or a description under it moves the moment rather than a guessed height.
 */
/**
 * The ground of an Apple Music style page: the cover's colour, darkened only as far as the white
 * text on it needs. Never black, which is what the page behind the list used to fall to.
 */
internal fun applePagePage(tint: Color): Color = lerp(tint, Color.Black, 0.72f)

@Composable
internal fun rememberImmersiveArtworkCollapse(titleTop: FloatState, fade: Dp = 30.dp): () -> Float {
    val footPx = with(LocalDensity.current) { immersiveTopBarHeight().toPx() }
    val fadePx = with(LocalDensity.current) { fade.toPx() }
    return remember(titleTop, footPx, fadePx) {
        {
            val top = titleTop.floatValue
            if (top.isNaN()) 0f else ((footPx - top) / fadePx).coerceIn(0f, 1f)
        }
    }
}

/** Keeps a touch on the bar from reaching the page under it: being hit is what stops the page being hit. */
private fun Modifier.holdsPageTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent() }
}

/**
 * The top bar of a full-bleed page: the way back and the page's controls always on show, on glass
 * discs so they read over a bright cover, and — once the large title has gone under it — the bar's
 * own surface, a small copy of the cover and the title. [collapse] (0..1) is read while drawing,
 * so a scroll fades them in without recomposing the page.
 */
@Composable
internal fun ImmersiveArtworkBar(
    title: String,
    collapse: () -> Float,
    onBack: () -> Unit,
    cover: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth().holdsPageTouches()) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = collapse() }.background(Immersive.Page))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(ImmersiveTopBarContentHeight)
                .padding(start = Immersive.Gutter, end = Immersive.Gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    // Taps around the disc count too, out to the screen edge and the bar's height.
                    .wideClickable(horizontal = Immersive.Gutter, vertical = 12.dp, onClick = onBack)
                    .size(44.dp)
                    .immersiveGlassSurface(CircleShape),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.immersive_shell_back),
                    tint = Immersive.Text,
                    modifier = Modifier.size(28.dp),
                )
            }
            Box(Modifier.graphicsLayer { alpha = collapse() }.padding(start = 12.dp)) { cover() }
            Text(
                text = title,
                style = Immersive.Headline.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp)
                    .graphicsLayer { alpha = collapse() }
                    .titleMarquee(iterations = 3),
            )
            if (actions != null) Row(
                modifier = Modifier.immersiveGlassSurface(CircleShape),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}
