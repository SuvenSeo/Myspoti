// Parts adapted from Kotify (https://github.com/dzirbel/kotify), Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.derivedStateOf
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.myspoti.api.Album
import app.myspoti.api.MediaKind
import app.myspoti.api.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// --- Shared parts of the pages -------------------------------------------------------------------

/** What [block] gives for [key], read off the UI thread; null while it is read. */
@Composable
fun <T> load(key: Any?, block: suspend () -> T): State<Result<T>?> =
    produceState<Result<T>?>(null, key) { value = withContext(Dispatchers.IO) { runCatching { block() } } }

/** The average colour of the cover at [url], darkened, for a heading's background; null until it is read. */
@Composable
private fun coverTint(url: String?): Color? {
    val tint by produceState<Color?>(null, url) {
        // A small copy is enough for an average, and costs nothing to read.
        val bitmap = url?.let { Images.cached(it, 64) ?: Images.load(it, 64) } ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val px = bitmap.toPixelMap()
            var r = 0f; var g = 0f; var b = 0f; var n = 0
            val step = (minOf(px.width, px.height) / 24).coerceAtLeast(1)
            for (y in 0 until px.height step step) for (x in 0 until px.width step step) { val c = px[x, y]; r += c.red; g += c.green; b += c.blue; n++ }
            if (n == 0) null else Color(r / n * 0.6f, g / n * 0.6f, b / n * 0.6f)
        }
    }
    return tint
}

/** The heading of a page with no cover: its title under the bar. */
private fun LazyListScope.simpleHeader(title: String, extra: (@Composable () -> Unit)? = null) = item(key = "header") {
    Column(Modifier.padding(start = Dimens.pagePadding, end = Dimens.pagePadding, top = TOP_BAR + Dimens.space2, bottom = Dimens.space3), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        Text(title, style = Type.h4, maxLines = 1, overflow = TextOverflow.Ellipsis)
        extra?.invoke()
    }
}

/**
 * The cover, what it is, its title, a line of facts and the play button, over the cover's colour
 * fading into the page: the heading's own height only, it scrolls away with it.
 */
@Composable
private fun PageHeader(kind: String, title: String, image: String?, round: Boolean = false, liked: Boolean = false, onPlay: () -> Unit, facts: @Composable RowScope.() -> Unit) {
    val tint = coverTint(image) ?: if (liked) Color(0xFF5A1F38) else Theme.surface
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.30f).compositeOver(Theme.window), Theme.window)))) {
        Row(
            Modifier.padding(start = Dimens.pagePadding, end = Dimens.pagePadding, top = TOP_BAR + Dimens.space3),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Dimens.space5 - 4.dp),
        ) {
            if (liked) LikedCover(Dimens.contentImage) else Cover(image, Dimens.contentImage, round = round, corner = 14.dp)
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Text(kind, style = Type.body2.copy(fontWeight = FontWeight.SemiBold))
                Text(title, style = if (title.length > 28) Type.h4 else Type.h3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides Type.body1) { facts() }
                }
            }
        }
        Row(Modifier.padding(horizontal = Dimens.pagePadding, vertical = Dimens.space4 + 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayButton(onPlay, size = 60.dp)
        }
    }
}

private fun Color.compositeOver(under: Color): Color {
    val a = alpha
    return Color(red * a + under.red * (1 - a), green * a + under.green * (1 - a), blue * a + under.blue * (1 - a))
}

@Composable
private fun Hint(text: String) = Text(text, color = Theme.muted, style = Type.body1, modifier = Modifier.padding(horizontal = Dimens.pagePadding, vertical = Dimens.space4))

@Composable
private fun Section(title: String, modifier: Modifier = Modifier) =
    Text(title, style = Type.h5, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)

/** How many cards of at least [Dimens.gridCell] fit a page [width] wide, the cards' margins reaching into the page's. */
private fun columnsFor(width: Dp): Int = ((width - Dimens.pagePadding * 2 + CELL_INSET * 2) / Dimens.gridCell).toInt().coerceAtLeast(2)

/**
 * [count] cards in rows of [columns], each row its own item of the page's list: only the rows on
 * screen are composed, where one item holding the whole grid composed every card at once.
 */
private fun LazyListScope.gridRows(key: String, count: Int, columns: Int, maxRows: Int = Int.MAX_VALUE, cell: @Composable (Int) -> Unit) {
    val rows = minOf((count + columns - 1) / columns, maxRows)
    for (r in 0 until rows) item(key = "$key-row-$r-$columns") {
        Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.pagePadding - CELL_INSET)) {
            for (c in 0 until columns) {
                val i = r * columns + c
                Box(Modifier.weight(1f)) { if (i < count) cell(i) }
            }
        }
    }
}

/**
 * A shelf: its title, the arrows that turn it a page at a time, and its cards in one row as wide
 * as the page, the cards sized so a whole number of them fills it; the others scroll in from the
 * right (no empty room at the end of a row, however many cards the shelf has). The row is lazy:
 * only the cards on screen are composed.
 */
private fun <T> LazyListScope.shelf(key: String, title: String?, items: List<T>, card: @Composable (T, Modifier) -> Unit) = item(key = key) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = Dimens.space4)) {
        val available = maxWidth - Dimens.pagePadding * 2 + CELL_INSET * 2
        // A short shelf takes the whole width too, its cards larger (300 dp at most).
        val columns = columnsFor(maxWidth).let { c -> if (items.size >= c) c else maxOf(items.size, kotlin.math.ceil(available / 300.dp).toInt()) }
        val width = available / columns
        val row = rememberLazyListState()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val more = items.size > columns
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.pagePadding).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Section(title.orEmpty(), Modifier.weight(1f))
                if (more) {
                    val atStart by remember(row) { derivedStateOf { row.firstVisibleItemIndex == 0 && row.firstVisibleItemScrollOffset == 0 } }
                    val atEnd by remember(row) { derivedStateOf { !row.canScrollForward } }
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        DiscButton(Glyph.BACK, { scope.launch { row.animateScrollToItem((row.firstVisibleItemIndex - columns).coerceAtLeast(0)) } }, enabled = !atStart, size = 32.dp, label = S.back)
                        DiscButton(Glyph.FORWARD, { scope.launch { row.animateScrollToItem((row.firstVisibleItemIndex + columns).coerceAtMost(items.size - 1)) } }, enabled = !atEnd, size = 32.dp, label = S.forward)
                    }
                }
            }
            LazyRow(state = row, contentPadding = PaddingValues(horizontal = Dimens.pagePadding - CELL_INSET)) {
                itemsIndexed(items) { _, it -> card(it, Modifier.width(width)) }
            }
        }
    }
}

private fun playable(kind: MediaKind) = kind == MediaKind.PLAYLIST || kind == MediaKind.ALBUM || kind == MediaKind.ARTIST || kind == MediaKind.COLLECTION

private fun Model.playCard(uri: String, kind: MediaKind) = when (kind) {
    MediaKind.COLLECTION -> playAll(Screen.LIKED)
    MediaKind.TRACK, MediaKind.EPISODE -> play(uri)
    else -> playAll(uri)
}

@Composable
private fun AlbumCard(model: Model, a: Album, modifier: Modifier) = MediaCell(
    a.name, listOfNotNull(a.releaseDate?.take(4), a.artists.joinToString { it.name }.ifBlank { null }).joinToString(" • "),
    a.images.urlFor(Dimens.gridCell), round = false, onClick = { model.open(a.uri, MediaKind.ALBUM, a.name) }, onPlay = { model.playAll(a.uri) }, modifier = modifier,
)

/** A page's list, knowing its width (for the grids' columns). */
@Composable
private fun PageList(list: LazyListState, content: LazyListScope.(columns: Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = columnsFor(maxWidth)
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = UNDER_CAPSULE)) { content(columns) }
    }
}

// --- Pages ---------------------------------------------------------------------------------------

@Composable
fun HomePage(model: Model, list: LazyListState) {
    val feed by load(Unit) { model.api.home.feed() }
    val shelves = feed?.getOrNull()?.shelves?.filter { it.items.isNotEmpty() }
    PageList(list) { _ ->
        simpleHeader(feed?.getOrNull()?.greeting?.ifBlank { null } ?: S.home)
        when {
            feed == null -> item { Hint(S.loading) }
            shelves.isNullOrEmpty() -> item { Hint(feed?.exceptionOrNull()?.message ?: S.empty) }
            else -> {
                // The first shelf as shortcuts, the desktop players' way: wide tiles, up to eight.
                val first = shelves.first().items.take(8)
                item(key = "shortcuts") {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Dimens.pagePadding)) {
                        val gap = Dimens.space3
                        val columns = ((maxWidth + gap) / (300.dp + gap)).toInt().coerceIn(2, 4)
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            for (r in 0 until (first.size + columns - 1) / columns) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                for (c in 0 until columns) Box(Modifier.weight(1f)) {
                                    first.getOrNull(r * columns + c)?.let { card ->
                                        Shortcut(card.title, card.images.urlFor(72.dp), onClick = { model.open(card.uri, card.kind, card.title) },
                                            onPlay = if (playable(card.kind)) ({ model.playCard(card.uri, card.kind) }) else null)
                                    }
                                }
                            }
                        }
                    }
                }
                shelves.drop(1).forEachIndexed { s, shelf ->
                    shelf("shelf-$s", shelf.title, shelf.items) { c, m ->
                        MediaCell(
                            c.title, c.subtitle, c.images.urlFor(Dimens.gridCell), round = c.kind == MediaKind.ARTIST, modifier = m,
                            onClick = { model.open(c.uri, c.kind, c.title) }, onPlay = if (playable(c.kind)) ({ model.playCard(c.uri, c.kind) }) else null,
                        )
                    }
                }
            }
        }
    }
}

/** A wide tile of the home page's first shelf: the cover at its left, the title, the play button under the pointer. */
@Composable
private fun Shortcut(title: String, image: String?, onClick: () -> Unit, onPlay: (() -> Unit)?) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp)).hoverable(hover)
            .background(if (hovered) Theme.surfaceHigh else Theme.surface).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3 + 2.dp),
    ) {
        Cover(image, 72.dp, corner = 0.dp)
        Text(title, style = Type.subtitle1.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (hovered && onPlay != null) PlayButton(onPlay, Modifier.padding(end = Dimens.space3), size = 40.dp)
    }
}

@Composable
fun SearchPage(model: Model, list: LazyListState) {
    val query = model.searchQuery
    // Asked once the typing rests: a request per key pressed made the answers race each other.
    val results by produceState<Result<app.myspoti.api.SearchResults>?>(null, query) {
        value = null
        if (query.isBlank()) return@produceState
        delay(300)
        value = withContext(Dispatchers.IO) { runCatching { model.api.search.all(query.trim(), limit = 10) } }
    }
    val r = results?.getOrNull()
    PageList(list) { _ ->
        // The field is the bar's, over every page.
        simpleHeader(if (query.isBlank()) S.search else query.trim())
        when {
            query.isBlank() -> item { Hint(S.searchHint) }
            results == null -> item { Hint(S.loading) }
            r == null -> item { Hint(results?.exceptionOrNull()?.message ?: S.failed) }
            else -> {
                if (r.tracks.items.isNotEmpty()) {
                    item(key = "songs") { Section(S.songs, Modifier.padding(horizontal = Dimens.pagePadding, vertical = Dimens.space3)) }
                    trackTable(model, r.tracks.items, contextUri = null, numbered = false, header = false)
                }
                if (r.artists.items.isNotEmpty()) shelf("artists", S.artists, r.artists.items) { a, m ->
                    MediaCell(a.name, S.kindArtist, a.images.urlFor(Dimens.gridCell), round = true, modifier = m, onClick = { model.open(a.uri, MediaKind.ARTIST, a.name) }, onPlay = { model.playAll(a.uri) })
                }
                if (r.albums.items.isNotEmpty()) shelf("albums", S.albums, r.albums.items) { a, m -> AlbumCard(model, a, m) }
                if (r.playlists.items.isNotEmpty()) shelf("playlists", S.playlists, r.playlists.items) { p, m ->
                    MediaCell(p.name, p.owner, p.images.urlFor(Dimens.gridCell), round = false, modifier = m, onClick = { model.open(p.uri, MediaKind.PLAYLIST, p.name) }, onPlay = { model.playAll(p.uri) })
                }
            }
        }
    }
}

/** The library's filters: everything, or one kind. */
private enum class LibraryShown { ALL, PLAYLISTS, ARTISTS, ALBUMS }

@Composable
fun LibraryPage(model: Model, list: LazyListState) {
    LaunchedEffect(Unit) { model.loadLibrary() }
    var shown by remember { mutableStateOf(LibraryShown.ALL) }
    val items = model.library
    val all = items?.getOrNull()
    val visible = all?.filter {
        when (shown) {
            LibraryShown.ALL -> true
            LibraryShown.PLAYLISTS -> it.kind == MediaKind.PLAYLIST || it.kind == MediaKind.COLLECTION
            LibraryShown.ARTISTS -> it.kind == MediaKind.ARTIST
            LibraryShown.ALBUMS -> it.kind == MediaKind.ALBUM
        }
    }
    PageList(list) { columns ->
        simpleHeader(S.library) {
            ToggleButtonGroup(LibraryShown.entries, shown, { shown = it }, label = {
                when (it) { LibraryShown.ALL -> S.all; LibraryShown.PLAYLISTS -> S.playlists; LibraryShown.ARTISTS -> S.artists; LibraryShown.ALBUMS -> S.albums }
            })
        }
        when {
            items == null -> item { Hint(S.loading) }
            all.isNullOrEmpty() -> item { Hint(items.exceptionOrNull()?.message ?: S.empty) }
            visible.isNullOrEmpty() -> item { Hint(S.empty) }
            else -> gridRows("library-$shown", visible.size, columns) { i ->
                val item = visible[i]
                if (item.kind == MediaKind.COLLECTION && item.images.isEmpty()) {
                    MediaCell(S.liked, item.subtitle, null, round = false, liked = true, onClick = { model.open(item.uri, item.kind, S.liked) }, onPlay = { model.playAll(Screen.LIKED) })
                } else {
                    // The liked songs in the window's language, as in the side bar, cover or not.
                    val name = if (item.kind == MediaKind.COLLECTION) S.liked else item.name
                    MediaCell(
                        name, item.subtitle, item.images.urlFor(Dimens.gridCell), round = item.kind == MediaKind.ARTIST,
                        onClick = { model.open(item.uri, item.kind, name) }, onPlay = if (playable(item.kind)) ({ model.playCard(item.uri, item.kind) }) else null,
                    )
                }
            }
        }
    }
}

/** A list's heading: what it is, by whom, how many songs. */
private data class Heading(val title: String, val subtitle: String?, val image: String?, val total: Int)

@Composable
fun CollectionPage(model: Model, screen: Screen.Collection, list: LazyListState) {
    val uri = screen.uri
    val album = uri.startsWith("spotify:album:")
    val heading by load(uri) {
        when {
            uri == Screen.LIKED -> Heading(S.liked, null, null, 0)
            album -> model.api.catalog.album(uri).let { Heading(it.name, it.artists.joinToString { a -> a.name }, it.images.urlFor(Dimens.contentImage), it.trackCount) }
            else -> model.api.playlists.playlist(uri).let { Heading(it.name, it.owner, it.images.urlFor(Dimens.contentImage), it.trackCount) }
        }
    }
    // The songs come page after page and are only ever added at the end: the list on screen never
    // starts over while one reads it or plays from it.
    val tracks = remember(uri) { mutableStateListOf<Track>() }
    var done by remember(uri) { mutableStateOf(false) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(uri) {
        var offset: Int? = 0
        while (offset != null) {
            val at = offset
            val page = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        uri == Screen.LIKED -> model.api.library.likedTracks(at, 50).let { p -> p.items.map { it.track } to p.nextOffset }
                        album -> model.api.catalog.albumTracks(uri, at, 50).let { it.items to it.nextOffset }
                        else -> model.api.playlists.tracks(uri, at, 100).let { it.items to it.nextOffset }
                    }
                }
            }.getOrElse { error = it.message ?: S.failed; null } ?: break
            tracks.addAll(page.first)
            offset = page.second?.takeIf { it > at }
        }
        done = true
    }
    val h = heading?.getOrNull()
    PageList(list) {
        item(key = "header") {
            PageHeader(
                kind = if (album) S.kindAlbum else S.kindPlaylist, title = h?.title ?: screen.title, image = h?.image,
                liked = uri == Screen.LIKED, onPlay = { model.playAll(uri) },
            ) {
                h?.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, fontWeight = FontWeight.SemiBold); Interpunct() }
                Text(S.songCount(maxOf(h?.total ?: 0, tracks.size)), color = Theme.text.copy(alpha = 0.8f))
                if (done && tracks.isNotEmpty()) { Interpunct(); Text(S.length(tracks.sumOf { it.durationMs } / 60_000), color = Theme.text.copy(alpha = 0.8f)) }
            }
        }
        trackTable(model, tracks, contextUri = uri, numbered = true, covers = !album, showAlbum = !album)
        if (!done) item { Hint(S.loading) }
        error?.let { item { Hint(it) } }
        if (done && tracks.isEmpty() && error == null) item { Hint(S.empty) }
    }
}

@Composable
fun ArtistPage(model: Model, screen: Screen.Artist, list: LazyListState) {
    val page by load(screen.uri) { model.api.catalog.artistPage(screen.uri) }
    val p = page?.getOrNull()
    PageList(list) { columns ->
        item(key = "header") {
            PageHeader(S.kindArtist, p?.artist?.name ?: screen.title, p?.artist?.images?.urlFor(Dimens.contentImage), round = true, onPlay = { model.playAll(screen.uri) }) {
                p?.artist?.monthlyListeners?.let { Text(S.monthlyListeners(it), color = Theme.text.copy(alpha = 0.8f)) }
            }
            if (page == null) Hint(S.loading)
            page?.exceptionOrNull()?.let { Hint(it.message ?: S.failed) }
        }
        if (p != null) {
            if (p.topTracks.isNotEmpty()) {
                item(key = "popular") { Section(S.popular, Modifier.padding(start = Dimens.pagePadding, end = Dimens.pagePadding, top = Dimens.space4, bottom = Dimens.space3)) }
                trackTable(model, p.topTracks.map { it.track }, contextUri = screen.uri, numbered = true, plays = p.topTracks.map { it.playcount }, header = false)
            }
            if (p.popularReleases.isNotEmpty()) shelf("releases", S.releases, p.popularReleases) { a, m -> AlbumCard(model, a, m) }
        }
    }
}

// --- The track table -----------------------------------------------------------------------------

/**
 * [tracks] as a track table: the number (the song playing marked, a play sign under the pointer),
 * the title with its cover and artists, the album, the plays, the queue button and the length,
 * every row's columns lined up with the header's. A row follows only whether its own song plays.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.trackTable(
    model: Model, tracks: List<Track>, contextUri: String?, numbered: Boolean,
    covers: Boolean = true, showAlbum: Boolean = true, plays: List<Long?>? = null, header: Boolean = true,
) {
    val columns = buildList {
        if (numbered) add(TableColumn(textHeader("#"), ColumnWidth.Fixed(28.dp), Alignment.End))
        add(TableColumn(textHeader(S.title.uppercase()), ColumnWidth.Weighted(1f)))
        if (showAlbum) add(TableColumn(textHeader(S.album.uppercase()), ColumnWidth.Weighted(0.7f)))
        if (plays != null) add(TableColumn(textHeader(S.plays.uppercase()), ColumnWidth.Fixed(110.dp), Alignment.End))
        add(TableColumn({}, ColumnWidth.Fixed(28.dp), Alignment.CenterHorizontally))
        add(TableColumn({ Icon(Glyph.CLOCK, Dimens.iconTiny, tint = Theme.muted) }, ColumnWidth.Fixed(48.dp), Alignment.End))
    }
    if (header) item(key = "table-header-$contextUri") { TableHeader(columns, Modifier.padding(horizontal = TABLE_INSET).padding(bottom = Dimens.space2)) }
    itemsIndexed(tracks, key = { i, t -> t.uid ?: "${t.uri}#$i" }) { i, t ->
        val playingUri by model.playingUri.collectAsState()
        val playing = playingUri == t.uri
        val hover = remember { MutableInteractionSource() }
        val hovered by hover.collectIsHoveredAsState()
        TableRow(
            columns,
            Modifier.padding(horizontal = TABLE_INSET).fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverable(hover)
                .background(if (hovered) Theme.hoverBackground else Color.Transparent)
                .clickable(enabled = t.playable) { model.playList(tracks, i, contextUri) }
                .padding(horizontal = Dimens.space3, vertical = if (covers) 6.dp else Dimens.space3),
        ) { col ->
            var c = col
            if (numbered) {
                if (c == 0) {
                    when {
                        hovered && t.playable -> Icon(Glyph.PLAY, Dimens.iconTiny, tint = Theme.text)
                        playing -> Icon(Glyph.PLAYING, Dimens.iconTiny, tint = Theme.accent)
                        else -> Text("${i + 1}", style = Type.body1, color = Theme.muted)
                    }
                    return@TableRow
                }
                c--
            }
            if (c == 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                    if (covers) Cover(t.album?.images?.urlFor(44.dp), 44.dp, corner = 6.dp)
                    Column {
                        Line(t.name, style = Type.body1.copy(fontWeight = FontWeight.Medium), color = when { playing -> Theme.accent; t.playable -> Theme.text; else -> Theme.disabled })
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1 + 2.dp)) {
                            if (t.explicit) ExplicitBadge()
                            ArtistLinks(model, t.artists, Type.caption, color = if (hovered) Theme.text else Theme.muted)
                        }
                    }
                }
                return@TableRow
            }
            c--
            if (showAlbum) {
                if (c == 0) {
                    t.album?.let { a -> Link(a.name, Type.body2, if (hovered) Theme.text else Theme.muted) { model.open(Screen.Collection(a.uri, a.name)) } }
                    return@TableRow
                }
                c--
            }
            if (plays != null) {
                if (c == 0) { plays.getOrNull(i)?.let { Text(S.number(it), style = Type.body2, color = Theme.muted) }; return@TableRow }
                c--
            }
            if (c == 0) {
                if (hovered) TooltipArea(
                    tooltip = { Text(S.addToQueue, style = Type.caption, modifier = Modifier.clip(RoundedCornerShape(Dimens.cornerSize)).background(Theme.surfaceHigh).padding(Dimens.space2)) },
                ) { Box(Modifier.clip(CircleShape).clickable { model.queue(t) }.padding(2.dp)) { Icon(Glyph.PLUS, Dimens.iconSmall, tint = Theme.text) } }
                return@TableRow
            }
            Text(duration(t.durationMs), style = Type.body2, color = Theme.muted)
        }
    }
}

/** The table's rows start a little inside the page's margin, so a row's highlight frames its text. */
private val TABLE_INSET = Dimens.pagePadding - Dimens.space3

@Composable
private fun ExplicitBadge() = Text(
    "E", style = Type.overline, fontWeight = FontWeight.Bold, color = Theme.background,
    modifier = Modifier.clip(RoundedCornerShape(2.dp)).background(Theme.muted).padding(horizontal = 4.dp),
)

/** A name that opens its page: underlined under the pointer. */
@Composable
fun Link(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Text(
        text, style = style, color = if (hovered) Theme.text else color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textDecoration = if (hovered) TextDecoration.Underline else null,
        modifier = modifier.hoverable(hover).clickable(onClick = onClick),
    )
}

/** A song's artists, each opening its own page: separate texts, so a click lands on the name under it. */
@Composable
fun ArtistLinks(model: Model, artists: List<app.myspoti.api.ArtistRef>, style: TextStyle = Type.caption, color: Color = Theme.muted) {
    Row(horizontalArrangement = Arrangement.Start) {
        artists.forEachIndexed { i, a ->
            Row(Modifier.weight(1f, fill = false)) {
                if (a.uri.isNotBlank()) Link(a.name, style, color) { model.open(Screen.Artist(a.uri, a.name)) }
                else Text(a.name, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (i < artists.lastIndex) Text(", ", style = style, color = color)
            }
        }
    }
}

fun duration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
