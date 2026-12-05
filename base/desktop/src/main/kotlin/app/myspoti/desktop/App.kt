// The window's layout follows Spotifast's (https://github.com/crmne/spotifast, Copyright Carmine
// Paolino, MIT licence; ideas only, no code: it is written in Rust): the library down the side
// bar, the way back and the search over the page, the queue at the right, the player across the
// bottom. The look is the phone app's Immersive one (Theme.kt).
// Parts adapted from Kotify (https://github.com/dzirbel/kotify), Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.myspoti.api.LibraryItem
import app.myspoti.api.MediaKind
import kotlinx.coroutines.delay

/** The height of the bar over the page: back, forward and the search. */
internal val TOP_BAR = 64.dp

/** Room under a page's last row. */
internal val UNDER_CAPSULE = 40.dp

/** The player across the bottom of the window. */
private val PLAYER_BAR = 92.dp

private val SIDEBAR_EXPANDED = 304.dp
private val SIDEBAR_COLLAPSED = 80.dp

/**
 * The window once signed in: the side bar (the pages and the library), the page with its bar,
 * Now Playing at the right when it is open, and the player across the bottom. The parts sit side
 * by side on the black page, a step lighter, split by a thin line.
 */
@Composable
fun App(model: Model) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Theme.window)) {
        val window = maxWidth
        // Folded by default on a narrow window, then as the user leaves it.
        val collapsed = model.sidebarCollapsed ?: (window < 1100.dp)
        val nowPlayingWidth = (window * 0.25f).coerceIn(320.dp, 420.dp)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Sidebar(model, collapsed) { model.sidebarCollapsed = !collapsed }
                VerticalLine()
                PagePanel(model, Modifier.weight(1f).fillMaxHeight())
                if (model.side != Side.NONE) {
                    VerticalLine()
                    NowPlayingPanel(model, Modifier.width(nowPlayingWidth).fillMaxHeight())
                }
            }
            Divider()
            PlayerBar(model, Modifier.fillMaxWidth().height(PLAYER_BAR))
        }
    }
}

@Composable
private fun VerticalLine() = Box(Modifier.fillMaxHeight().width(Dimens.divider).background(Theme.divider))

/** The page, with the bar over it, the extension's questions and the notices. */
@Composable
private fun PagePanel(model: Model, modifier: Modifier) {
    Box(modifier.background(Theme.window)) {
        // Each page its own scroll: back on a page finds it at the top, as it was opened.
        val list = remember(model.screen) { LazyListState() }
        when (val s = model.screen) {
            Screen.Home -> HomePage(model, list)
            Screen.Search -> SearchPage(model, list)
            Screen.Library -> LibraryPage(model, list)
            is Screen.Collection -> CollectionPage(model, s, list)
            is Screen.Artist -> ArtistPage(model, s, list)
            Screen.Extensions -> ExtensionsPage(model, list)
        }
        ScrollbarFor(list, Modifier.align(Alignment.CenterEnd).padding(top = TOP_BAR, bottom = Dimens.space2))
        TopBar(model, list)
        Box(Modifier.align(Alignment.Center)) { ExtensionQuestion(model) }
        model.notice?.let { text ->
            LaunchedEffect(text) { delay(3_500); if (model.notice == text) model.notice = null }
            Text(
                text, style = Type.body2.copy(fontWeight = FontWeight.Medium), color = Color.Black,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).clip(RoundedCornerShape(50))
                    .background(Theme.text).padding(horizontal = Dimens.space4, vertical = Dimens.space3),
            )
        }
    }
}

/**
 * Back, forward and the search field over the page (Spotifast's bar): typing searches from any
 * page. Clear over the top of a page, the page's black once it is scrolled under.
 */
@Composable
private fun TopBar(model: Model, list: LazyListState) {
    // Read through derived state: scrolling recomposes the bar only when it crosses the line.
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 24 } }
    Row(
        Modifier.fillMaxWidth().height(TOP_BAR).background(if (scrolled) Theme.window.copy(alpha = 0.94f) else Color.Transparent)
            .padding(horizontal = Dimens.space4),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        DiscButton(Glyph.BACK, { model.back() }, enabled = model.canGoBack, label = S.back)
        DiscButton(Glyph.FORWARD, { model.forward() }, enabled = model.canGoForward, label = S.forward)
        Spacer(Modifier.width(Dimens.space2))
        SearchField(model, Modifier.widthIn(max = 440.dp).weight(1f, fill = false))
    }
}

@Composable
private fun SearchField(model: Model, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model.searchFocus) { if (model.searchFocus > 0) runCatching { focus.requestFocus() } }
    val query = model.searchQuery
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50)).hoverable(hover)
            .background(if (hovered) Theme.surfaceHigh else Theme.surface).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2 + 2.dp),
    ) {
        Icon(Glyph.SEARCH, Dimens.iconSmall, tint = Theme.muted)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(S.searchHint, color = Theme.muted, style = Type.body1, maxLines = 1)
            BasicTextField(
                query,
                {
                    model.searchQuery = it
                    if (it.isNotBlank() && model.screen != Screen.Search) model.open(Screen.Search)
                },
                singleLine = true, textStyle = Type.body1.copy(color = Theme.text), cursorBrush = SolidColor(Theme.accent),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) Box(Modifier.clip(CircleShape).clickable { model.searchQuery = "" }) { Icon(Glyph.CLOSE, Dimens.iconSmall, tint = Theme.muted) }
    }
}

// --- Side bar ------------------------------------------------------------------------------------

/** The library's kinds, for its chips. */
private enum class Shelf(val kinds: Set<MediaKind>) {
    PLAYLISTS(setOf(MediaKind.PLAYLIST, MediaKind.COLLECTION)), ARTISTS(setOf(MediaKind.ARTIST)), ALBUMS(setOf(MediaKind.ALBUM));
    val label: String get() = when (this) { PLAYLISTS -> S.playlists; ARTISTS -> S.artists; ALBUMS -> S.albums }
}

/**
 * The side bar: the app's mark, its pages, then "Your Library" (its header opens the Library
 * page; its chips, search and order filter it) with everything the account keeps below. It folds
 * to a strip of icons and covers.
 */
@Composable
private fun Sidebar(model: Model, collapsed: Boolean, onToggle: () -> Unit) {
    val width by animateDpAsState(if (collapsed) SIDEBAR_COLLAPSED else SIDEBAR_EXPANDED, label = "sidebar")
    LaunchedEffect(Unit) { model.loadLibrary() }
    val playingContext by model.playingContext.collectAsState()
    var shelf by remember { mutableStateOf<Shelf?>(null) }
    var alphabetical by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val all = model.library?.getOrNull().orEmpty().filter { it.name.isNotBlank() }
    val kinds = remember(all) { Shelf.entries.filter { s -> all.any { it.kind in s.kinds } } }
    val active = if (collapsed) "" else query.trim()
    val shown = remember(all, shelf, alphabetical, active) {
        all.filter { (shelf == null || it.kind in shelf!!.kinds) && it.name.contains(active, ignoreCase = true) }
            .let { l -> if (alphabetical) l.sortedBy { it.name.lowercase() } else l }
    }
    val inset = if (collapsed) 14.dp else Dimens.space3
    Column(Modifier.width(width).fillMaxHeight().background(Theme.panel)) {
        // The app's mark, then the pages.
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
            modifier = Modifier.height(TOP_BAR).padding(start = if (collapsed) 24.dp else Dimens.space4),
        ) {
            @Suppress("DEPRECATION")
            Image(androidx.compose.ui.res.painterResource("myspoti.png"), null, Modifier.size(32.dp))
            if (!collapsed) Text(S.appName, style = Type.h6.copy(fontSize = Type.h5.fontSize))
        }
        for ((label, target, glyph) in listOf(
            Triple(S.home, Screen.Home, Glyph.HOME), Triple(S.search, Screen.Search, Glyph.SEARCH), Triple(S.extensions, Screen.Extensions, Glyph.EXTENSIONS),
        )) NavRow(label, glyph, selected = model.screen == target, collapsed = collapsed) {
            model.root(target)
            if (target == Screen.Search) model.searchFocus++
        }
        Divider(Modifier.padding(horizontal = Dimens.space4, vertical = Dimens.space3))
        // "Your Library": its header opens the page; the buttons search it and fold the bar.
        Row(Modifier.fillMaxWidth().padding(start = inset, end = Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
            val onLibrary = model.screen == Screen.Library
            Row(
                Modifier.weight(1f, fill = !collapsed).height(44.dp).clip(RoundedCornerShape(22.dp))
                    .clickable { if (collapsed) onToggle() else model.root(Screen.Library) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
            ) {
                Icon(Glyph.LIBRARY, 22.dp, tint = if (onLibrary) Theme.text else Theme.muted)
                if (!collapsed) Text(S.yourLibrary, style = Type.subtitle1.copy(fontWeight = FontWeight.Bold), color = if (onLibrary) Theme.text else Theme.muted)
            }
            if (!collapsed) {
                Tooltip(S.searchLibrary) { IconButton(Glyph.SEARCH, { searching = !searching; if (!searching) query = "" }, size = Dimens.iconSmall - 2.dp, highlight = searching) }
                Tooltip(S.collapse) { IconButton(Glyph.SIDEBAR, onToggle, size = Dimens.iconSmall - 2.dp) }
            }
        }
        if (!collapsed) {
            if (kinds.size > 1) Row(
                Modifier.padding(horizontal = Dimens.space4, vertical = Dimens.space2), horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) { for (k in kinds) Chip(k.label, shelf == k) { shelf = if (shelf == k) null else k } }
            if (searching) Row(
                Modifier.padding(horizontal = Dimens.space4, vertical = Dimens.space1).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp))
                    .background(Theme.surface).padding(horizontal = Dimens.space3),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
            ) {
                Icon(Glyph.SEARCH, Dimens.iconTiny, tint = Theme.muted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(S.searchLibrary, color = Theme.muted, style = Type.body2, maxLines = 1)
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = Type.body2.copy(color = Theme.text), cursorBrush = SolidColor(Theme.accent), modifier = Modifier.fillMaxWidth())
                }
            }
            // The order, at the right under the chips.
            Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.space3), horizontalArrangement = Arrangement.End) {
                Text(
                    if (alphabetical) S.alphabetical else S.recents, style = Type.caption.copy(fontWeight = FontWeight.Medium), color = Theme.muted, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { alphabetical = !alphabetical }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        val scroll = rememberLazyListState()
        Box(Modifier.weight(1f)) {
            LazyColumn(state = scroll, contentPadding = PaddingValues(top = Dimens.space1, bottom = Dimens.space3)) {
                if (active.isEmpty() && (shelf == null || shelf == Shelf.PLAYLISTS) && all.none { it.kind == MediaKind.COLLECTION }) item(key = "liked") {
                    LibraryRow(S.liked, S.kindPlaylist, null, round = false, liked = true, collapsed = collapsed,
                        selected = (model.screen as? Screen.Collection)?.uri == Screen.LIKED, playing = playingContext == Screen.LIKED,
                    ) { model.root(Screen.Collection(Screen.LIKED, S.liked)) }
                }
                items(shown, key = { it.uri }) { item -> LibraryEntry(model, item, collapsed, playingContext) }
            }
            ScrollbarFor(scroll, Modifier.align(Alignment.CenterEnd))
        }
        if (model.library == null && !collapsed) Text(S.loading, style = Type.caption, color = Theme.muted, modifier = Modifier.padding(Dimens.space4))
    }
}

@Composable
private fun LibraryEntry(model: Model, item: LibraryItem, collapsed: Boolean, playingContext: String?) {
    val liked = item.kind == MediaKind.COLLECTION
    val uri = if (liked) Screen.LIKED else item.uri
    val kind = when (item.kind) { MediaKind.ARTIST -> S.kindArtist; MediaKind.ALBUM -> S.kindAlbum; else -> S.kindPlaylist }
    val selected = when (val s = model.screen) { is Screen.Collection -> s.uri == uri; is Screen.Artist -> s.uri == uri; else -> false }
    LibraryRow(
        // The account's own line ("Playlist • alex") when it gives one, else what it is.
        if (liked) S.liked else item.name, item.subtitle?.takeIf { it.isNotBlank() } ?: kind,
        item.images.urlFor(52.dp), round = item.kind == MediaKind.ARTIST, liked = liked && item.images.isEmpty(), collapsed = collapsed,
        selected = selected, playing = playingContext == uri,
    ) { model.root(if (item.kind == MediaKind.ARTIST) Screen.Artist(item.uri, item.name) else Screen.Collection(uri, if (liked) S.liked else item.name)) }
}

/** A row of the library: its cover, its name and what it is; only the cover once the bar is folded. */
@Composable
private fun LibraryRow(
    title: String, subtitle: String, image: String?, round: Boolean, liked: Boolean, collapsed: Boolean,
    selected: Boolean, playing: Boolean, onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val row = @Composable {
        Row(
            Modifier.padding(horizontal = Dimens.space2).fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverable(hover)
                .background(when { selected -> Theme.selectedBackground; hovered -> Theme.hoverBackground; else -> Color.Transparent })
                .clickable(onClick = onClick).padding(horizontal = if (collapsed) 6.dp else 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
        ) {
            if (liked) LikedCover(52.dp) else Cover(image, 52.dp, round = round, corner = 6.dp)
            if (!collapsed) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Line(title, style = Type.body1.copy(fontWeight = FontWeight.Medium), color = if (playing) Theme.accent else Theme.text)
                    Line(subtitle, style = Type.caption, color = Theme.muted)
                }
                if (playing) Icon(Glyph.PLAYING, Dimens.iconTiny, tint = Theme.accent)
            }
        }
    }
    if (collapsed) Tooltip(title) { row() } else row()
}

/** A page of the side bar: its icon and name, lit when it is the one open. */
@Composable
private fun NavRow(label: String, glyph: Glyph, selected: Boolean, collapsed: Boolean, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val row = @Composable {
        Row(
            Modifier.padding(horizontal = if (collapsed) 14.dp else Dimens.space2, vertical = 2.dp)
                .then(if (collapsed) Modifier.size(52.dp) else Modifier.fillMaxWidth().height(48.dp))
                .clip(RoundedCornerShape(12.dp)).hoverable(hover)
                .background(when { selected -> Theme.selectedBackground; hovered -> Theme.hoverBackground; else -> Color.Transparent })
                .clickable(onClick = onClick).padding(horizontal = if (collapsed) 0.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.spacedBy(Dimens.space3 + 2.dp),
        ) {
            Icon(glyph, 22.dp, tint = if (selected) Theme.accent else if (hovered) Theme.text else Theme.muted)
            if (!collapsed) Text(label, style = Type.subtitle1, color = if (selected || hovered) Theme.text else Theme.muted)
        }
    }
    if (collapsed) Tooltip(label) { row() } else row()
}

/** A filter chip of the library: filled while it is the one picked. */
@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) = Text(
    label, style = Type.body2.copy(fontWeight = FontWeight.Medium), maxLines = 1, color = if (on) Color.Black else Theme.text,
    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Theme.text else Theme.surface)
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
)

/** Liked Songs' cover: no image of its own, the heart on Immersive's pink. */
@Composable
fun LikedCover(size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(if (size > 120.dp) 10.dp else 6.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFF4F7B), Color(0xFF7B2FF7)))),
        contentAlignment = Alignment.Center,
    ) { Icon(Glyph.HEART_FILLED, size * 0.42f, tint = Color.White) }
}
