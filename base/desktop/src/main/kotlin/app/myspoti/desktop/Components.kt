// Parts adapted from Kotify (https://github.com/dzirbel/kotify), Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.onClick
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.roundToInt

// --- Icons ---------------------------------------------------------------------------------------

/** The window's icons, drawn on a 24-unit square: no icon font to ship or to be missing. */
enum class Glyph { PLAY, PAUSE, NEXT, PREVIOUS, SHUFFLE, REPEAT, REPEAT_ONE, VOLUME, VOLUME_OFF, QUEUE, LYRICS, HOME, SEARCH, LIBRARY, EXTENSIONS, HEART, HEART_FILLED, BACK, FORWARD, SIDEBAR, CLOCK, PLUS, CLOSE, PLAYING, NOTE }

@Composable
fun Icon(glyph: Glyph, size: Dp = Dimens.iconSmall, tint: Color = LocalContentColor.current, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { scale(this.size.width / 24f, pivot = Offset.Zero) { drawGlyph(glyph, tint) } }
}

private fun DrawScope.drawGlyph(g: Glyph, c: Color) {
    val line = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun path(vararg points: Float, close: Boolean = false) = Path().apply {
        moveTo(points[0], points[1]); var i = 2
        while (i < points.size) { lineTo(points[i], points[i + 1]); i += 2 }
        if (close) close()
    }
    fun stroke(vararg points: Float) = drawPath(path(*points), c, style = line)
    fun fill(vararg points: Float) = drawPath(path(*points, close = true), c)
    fun bar(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(c, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(1f))
    when (g) {
        Glyph.PLAY -> fill(7f, 4.5f, 19.5f, 12f, 7f, 19.5f)
        Glyph.PAUSE -> { bar(6f, 5f, 4f, 14f); bar(14f, 5f, 4f, 14f) }
        Glyph.NEXT -> { fill(5f, 5f, 15.5f, 12f, 5f, 19f); bar(16.5f, 5f, 2.5f, 14f) }
        Glyph.PREVIOUS -> { fill(19f, 5f, 8.5f, 12f, 19f, 19f); bar(5f, 5f, 2.5f, 14f) }
        Glyph.SHUFFLE -> {
            stroke(3f, 7f, 7.5f, 7f, 16f, 17f, 20.5f, 17f); stroke(3f, 17f, 7.5f, 17f, 16f, 7f, 20.5f, 7f)
            stroke(18f, 4.5f, 20.5f, 7f, 18f, 9.5f); stroke(18f, 14.5f, 20.5f, 17f, 18f, 19.5f)
        }
        Glyph.REPEAT, Glyph.REPEAT_ONE -> {
            drawPath(Path().apply { moveTo(17.5f, 7f); lineTo(8f, 7f); quadraticTo(4f, 7f, 4f, 11f); lineTo(4f, 12.5f) }, c, style = line)
            drawPath(Path().apply { moveTo(6.5f, 17f); lineTo(16f, 17f); quadraticTo(20f, 17f, 20f, 13f); lineTo(20f, 11.5f) }, c, style = line)
            stroke(15f, 4.5f, 17.5f, 7f, 15f, 9.5f); stroke(9f, 14.5f, 6.5f, 17f, 9f, 19.5f)
            if (g == Glyph.REPEAT_ONE) stroke(11f, 10.5f, 12.5f, 9.5f, 12.5f, 14.5f)
        }
        Glyph.VOLUME, Glyph.VOLUME_OFF -> {
            fill(3f, 9f, 7f, 9f, 12f, 4.5f, 12f, 19.5f, 7f, 15f, 3f, 15f)
            if (g == Glyph.VOLUME) {
                drawArc(c, -50f, 100f, false, Offset(10f, 8f), Size(8f, 8f), style = line)
                drawArc(c, -55f, 110f, false, Offset(8f, 4.5f), Size(15f, 15f), style = line)
            } else { stroke(15.5f, 9f, 21.5f, 15f); stroke(21.5f, 9f, 15.5f, 15f) }
        }
        Glyph.QUEUE -> { stroke(3f, 6f, 16f, 6f); stroke(3f, 11f, 16f, 11f); stroke(3f, 16f, 10f, 16f); fill(14f, 13f, 21f, 16.75f, 14f, 20.5f) }
        Glyph.LYRICS -> {
            drawRoundRect(c, Offset(9f, 2.5f), Size(6f, 11.5f), androidx.compose.ui.geometry.CornerRadius(3f), style = line)
            drawArc(c, 0f, 180f, false, Offset(5.5f, 6.5f), Size(13f, 11f), style = line)
            stroke(12f, 17.5f, 12f, 21f)
        }
        Glyph.HOME -> { stroke(3f, 11f, 12f, 3.5f, 21f, 11f); stroke(5.5f, 9.5f, 5.5f, 20f, 18.5f, 20f, 18.5f, 9.5f); stroke(10f, 20f, 10f, 14.5f, 14f, 14.5f, 14f, 20f) }
        Glyph.SEARCH -> { drawCircle(c, 6.5f, Offset(10.5f, 10.5f), style = line); stroke(15.5f, 15.5f, 20.5f, 20.5f) }
        Glyph.LIBRARY -> { stroke(5f, 4f, 5f, 20f); stroke(10f, 4f, 10f, 20f); stroke(14.5f, 4.8f, 19.5f, 19.2f) }
        Glyph.EXTENSIONS -> {
            val r = androidx.compose.ui.geometry.CornerRadius(1.8f)
            for ((x, y) in listOf(3.5f to 3.5f, 13.5f to 3.5f, 3.5f to 13.5f)) drawRoundRect(c, Offset(x, y), Size(7f, 7f), r, style = line)
            drawRoundRect(c, Offset(13.5f, 13.5f), Size(7f, 7f), r)
        }
        Glyph.HEART, Glyph.HEART_FILLED -> {
            val heart = Path().apply {
                moveTo(12f, 20.5f)
                cubicTo(6f, 16f, 2.5f, 12.5f, 2.5f, 8.5f); cubicTo(2.5f, 5.5f, 4.8f, 3.5f, 7.5f, 3.5f)
                cubicTo(9.4f, 3.5f, 11f, 4.6f, 12f, 6.2f); cubicTo(13f, 4.6f, 14.6f, 3.5f, 16.5f, 3.5f)
                cubicTo(19.2f, 3.5f, 21.5f, 5.5f, 21.5f, 8.5f); cubicTo(21.5f, 12.5f, 18f, 16f, 12f, 20.5f); close()
            }
            if (g == Glyph.HEART_FILLED) drawPath(heart, c) else drawPath(heart, c, style = line)
        }
        Glyph.BACK -> stroke(15f, 5f, 8f, 12f, 15f, 19f)
        Glyph.FORWARD -> stroke(9f, 5f, 16f, 12f, 9f, 19f)
        Glyph.SIDEBAR -> {
            drawRoundRect(c, Offset(3.5f, 4.5f), Size(17f, 15f), androidx.compose.ui.geometry.CornerRadius(2.5f), style = line)
            stroke(9.5f, 4.5f, 9.5f, 19.5f)
        }
        Glyph.CLOCK -> { drawCircle(c, 8.5f, Offset(12f, 12f), style = line); stroke(12f, 7f, 12f, 12f, 15.5f, 14f) }
        Glyph.PLUS -> { stroke(12f, 5f, 12f, 19f); stroke(5f, 12f, 19f, 12f) }
        Glyph.CLOSE -> { stroke(6f, 6f, 18f, 18f); stroke(18f, 6f, 6f, 18f) }
        Glyph.PLAYING -> { bar(4f, 9f, 3.5f, 11f); bar(10.25f, 4f, 3.5f, 16f); bar(16.5f, 12f, 3.5f, 8f) }
        Glyph.NOTE -> { stroke(9f, 17f, 9f, 4.5f, 19f, 3f, 19f, 15f); drawCircle(c, 3f, Offset(6.5f, 17.5f)); drawCircle(c, 3f, Offset(16.5f, 15.5f)) }
    }
}

// --- Buttons -------------------------------------------------------------------------------------

/** A round icon button; [highlight] puts its icon in the accent (shuffle, repeat, a side panel open). */
@Composable
fun IconButton(
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.iconSmall,
    enabled: Boolean = true,
    highlight: Boolean = false,
    tint: Color? = null,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier.size(size + 16.dp).clip(CircleShape).hoverable(hover).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            glyph, size,
            tint = when {
                !enabled -> Theme.disabled
                tint != null -> tint
                highlight -> Theme.accent
                hovered -> Theme.text
                else -> Theme.muted
            },
        )
        // A dot under a toggle that is on, as the desktop players show it.
        if (highlight) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(4.dp).clip(CircleShape).background(Theme.accent))
    }
}

/** The round accent button that plays a page or a card: Immersive's pink disc, a white glyph. */
@Composable
fun PlayButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = Dimens.iconLarge, playing: Boolean = false) {
    Box(
        modifier.size(size).clip(CircleShape).background(Theme.accent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(if (playing) Glyph.PAUSE else Glyph.PLAY, size * 0.46f, tint = Color.White) }
}

/** A round button on a dark disc: the bar's back and forward, a shelf's arrows. */
@Composable
fun DiscButton(glyph: Glyph, onClick: () -> Unit, enabled: Boolean = true, size: Dp = Dimens.iconMedium, label: String? = null) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val disc = @Composable {
        Box(
            Modifier.size(size).clip(CircleShape).hoverable(hover).background(if (hovered && enabled) Theme.surfaceHigh else Theme.surface)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(glyph, size * 0.55f, tint = if (enabled) Theme.text else Theme.disabled) }
    }
    if (label == null) disc() else Tooltip(label) { disc() }
}

/** [content] with [text] in a small dark box under the pointer, after a moment. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tooltip(text: String, content: @Composable () -> Unit) = androidx.compose.foundation.TooltipArea(
    tooltip = {
        Text(
            text, style = Type.caption, color = Theme.text,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Theme.surfaceHigh).padding(horizontal = 8.dp, vertical = 5.dp),
        )
    },
    delayMillis = 500,
    content = content,
)

/** A pill: Kotify's `Pill`, clickable, filled with the accent when [filled]. */
@Composable
fun Pill(label: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        label, maxLines = 1, style = Type.subtitle2,
        color = Theme.text,
        modifier = modifier.clip(RoundedCornerShape(50)).background(if (filled) Theme.accent else Theme.surface)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

/** Kotify's `ToggleButtonGroup`: one choice among [elements], the chosen one filled. */
@Composable
fun <T> ToggleButtonGroup(elements: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        for (e in elements) {
            val on = e == selected
            Text(
                label(e), style = Type.body2.copy(fontWeight = FontWeight.Medium), maxLines = 1, color = if (on) Color.Black else Theme.text,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Theme.text else Theme.surface)
                    .clickable { onSelect(e) }.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** A dot between the parts of a line (Kotify's `Interpunct`). */
@Composable
fun Interpunct() = Text("•", color = Theme.muted, style = Type.body2)

/** A thin line between parts (Kotify's divider). */
@Composable
fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(Dimens.divider).background(Theme.divider))

// --- Slider --------------------------------------------------------------------------------------

/**
 * Kotify's `SeekableSlider`: a horizontal bar showing [progress], sought by a click or a drag;
 * under the pointer it turns to the accent and shows its handle.
 *
 * [progress] is null to show no progress; [onSeek] gets where the user went, from 0 to 1.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SeekableSlider(
    progress: () -> Float?,
    modifier: Modifier = Modifier,
    sliderWidth: Dp = Dp.Unspecified,
    sliderHeight: Dp = 4.dp,
    seekTargetSize: Dp = 12.dp,
    leftLabel: (@Composable () -> Unit)? = null,
    rightLabel: (@Composable () -> Unit)? = null,
    onSeek: (seekPercent: Float) -> Unit = { },
) {
    val hoverInteractionSource = remember { MutableInteractionSource() }
    val hovering = hoverInteractionSource.collectIsHoveredAsState().value
    // The pointer's x on the bar, the drag under way, and the bar's width: all in pixels.
    val hoverLocation = remember { floatArrayOf(0f) }
    val drag = remember { mutableFloatStateOf(0f) }
    val barWidth = remember { intArrayOf(0) }

    fun seek() {
        val maxWidth = barWidth[0].takeIf { it != 0 } ?: return
        onSeek(hoverLocation[0].coerceIn(0f, maxWidth.toFloat()) / maxWidth)
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        leftLabel?.invoke()
        val padding = Dimens.space3
        val paddingPx = with(LocalDensity.current) { padding.toPx() }
        Box(
            Modifier
                .hoverable(hoverInteractionSource)
                // Raw pointer moves: a move while dragging counts too.
                .onPointerEvent(PointerEventType.Move) { event -> event.changes.firstOrNull()?.let { hoverLocation[0] = it.position.x - paddingPx } }
                .onClick { seek() }
                .padding(vertical = padding)
                .let { if (sliderWidth.isSpecified) it.width(sliderWidth) else it.weight(1f) }
                .height(sliderHeight),
        ) {
            val shape = RoundedCornerShape(sliderHeight / 2)
            Box(Modifier.matchParentSize().background(Theme.text.copy(alpha = 0.25f), shape))
            Layout(
                content = {
                    Box(Modifier.clip(shape).background(Theme.highlighted(hovering)))
                    if (hovering) Box(
                        Modifier.size(seekTargetSize).clip(CircleShape).background(Theme.text).draggable(
                            state = rememberDraggableState { drag.floatValue += it },
                            orientation = Orientation.Horizontal,
                            startDragImmediately = true,
                            onDragStopped = { drag.floatValue = 0f; seek() },
                        ),
                    )
                },
                measurePolicy = { measurables, constraints ->
                    val height = constraints.maxHeight
                    val width = constraints.maxWidth
                    barWidth[0] = width
                    val bar = progress()?.let { p ->
                        val w = ((width * p) + drag.floatValue).roundToInt().coerceIn(0, width)
                        measurables[0].measure(Constraints.fixed(w, height))
                    }
                    val target = measurables.getOrNull(1)?.measure(Constraints())
                    layout(width, height) {
                        bar?.place(0, 0)
                        if (target != null && bar != null) target.place(bar.width - target.width / 2, height / 2 - target.height / 2)
                    }
                },
            )
        }
        rightLabel?.invoke()
    }
}

/**
 * A card of a shelf or a grid (after Kotify's `AlbumCell`): the cover over the whole card, its
 * title and subtitle under it; under the pointer, its background lights up and its play button
 * shows over the cover. The card's own margin is [CELL_INSET] all round, so that cards side by
 * side leave twice that between their covers.
 */
@Composable
fun MediaCell(
    title: String,
    subtitle: String?,
    image: String?,
    round: Boolean,
    onClick: () -> Unit,
    onPlay: (() -> Unit)?,
    modifier: Modifier = Modifier,
    liked: Boolean = false,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).hoverable(hover)
            .background(if (hovered) Theme.hoverBackground else Color.Transparent)
            .clickable(onClick = onClick).padding(CELL_INSET),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (liked) LikedCover(maxWidth) else Cover(image, maxWidth, round = round, corner = 10.dp)
            if (hovered && onPlay != null) PlayButton(onPlay, Modifier.align(Alignment.BottomEnd).padding(Dimens.space2), size = 48.dp)
        }
        Spacer(Modifier.height(Dimens.space2 + 2.dp))
        Text(title, style = Type.subtitle2, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (round) androidx.compose.ui.text.style.TextAlign.Center else null, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(2.dp))
        Text(subtitle.orEmpty(), style = Type.caption, color = Theme.muted, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (round) androidx.compose.ui.text.style.TextAlign.Center else null, modifier = Modifier.fillMaxWidth())
    }
}

/** The margin of a [MediaCell] inside its card. */
val CELL_INSET = 10.dp

// --- Table ---------------------------------------------------------------------------------------

/** How a column of a [TableRow] takes its width (Kotify's `ColumnWidth`). */
sealed interface ColumnWidth {
    data class Fixed(val width: Dp) : ColumnWidth
    data class Weighted(val weight: Float) : ColumnWidth
}

/** A column of a track table (Kotify's table `Column`): its header and how wide it is. */
class TableColumn(val header: @Composable () -> Unit, val width: ColumnWidth, val alignment: Alignment.Horizontal = Alignment.Start)

/** One row of a table: each column's cell at its column's width, so rows and the header line up. */
@Composable
fun TableRow(columns: List<TableColumn>, modifier: Modifier = Modifier, cell: @Composable BoxScope.(Int) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        columns.forEachIndexed { i, c ->
            val m = when (val w = c.width) {
                is ColumnWidth.Fixed -> Modifier.width(w.width)
                is ColumnWidth.Weighted -> Modifier.weight(w.weight)
            }
            Box(m, contentAlignment = if (c.alignment == Alignment.End) Alignment.CenterEnd else if (c.alignment == Alignment.CenterHorizontally) Alignment.Center else Alignment.CenterStart) { cell(i) }
        }
    }
}

/** The table's header: the columns' titles, small and muted, over a divider. */
@Composable
fun TableHeader(columns: List<TableColumn>, modifier: Modifier = Modifier) {
    Column(modifier) {
        CompositionLocalProvider(LocalContentColor provides Theme.muted, androidx.compose.material3.LocalTextStyle provides Type.caption.copy(fontWeight = FontWeight.Medium, letterSpacing = Type.overline.letterSpacing)) {
            TableRow(columns, Modifier.padding(horizontal = Dimens.space3, vertical = Dimens.space2)) { columns[it].header() }
        }
        Divider()
    }
}

/** A text header for a [TableColumn]. */
fun textHeader(text: String): @Composable () -> Unit = { Text(text, maxLines = 1) }

// --- Scrolling -----------------------------------------------------------------------------------

/** A page's list with Kotify's desktop scroll bar along its right edge. */
@Composable
fun ScrollbarFor(state: LazyListState, modifier: Modifier = Modifier) {
    CompositionLocalProvider(
        LocalScrollbarStyle provides ScrollbarStyle(
            minimalHeight = 40.dp, thickness = 10.dp, shape = RoundedCornerShape(5.dp), hoverDurationMillis = 300,
            unhoverColor = Theme.text.copy(alpha = 0.16f), hoverColor = Theme.text.copy(alpha = 0.36f),
        ),
    ) {
        VerticalScrollbar(rememberScrollbarAdapter(state), modifier.fillMaxHeight().padding(vertical = 2.dp, horizontal = 2.dp))
    }
}

/** Text of a given [style] and [color], on one line, cut with an ellipsis. */
@Composable
fun Line(text: String, style: TextStyle = Type.body2, color: Color = Color.Unspecified, modifier: Modifier = Modifier, weight: FontWeight? = null) =
    Text(text, modifier, color = color, style = style, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
