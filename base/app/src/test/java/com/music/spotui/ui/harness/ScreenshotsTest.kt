/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.harness

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bumptech.glide.Glide
import androidx.palette.graphics.Palette
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.entity.ContextPageModel
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.ApplePagesPref
import com.music.spotui.data.preferences.PlayerStyle
import com.music.spotui.data.preferences.PlayerStylePref
import com.music.spotui.di.Graph
import com.music.spotui.ui.components.LocalPlayingSourceLabel
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.components.ImmersiveCover
import com.music.spotui.ui.immersive.components.ImmersiveRowDividerInset
import com.music.spotui.ui.immersive.components.ImmersiveSongRow
import com.music.spotui.ui.immersive.components.formatDuration
import com.music.spotui.ui.immersive.player.ImmersiveMiniPlayer
import com.music.spotui.ui.immersive.player.ImmersivePlayer
import com.music.spotui.ui.immersive.player.ImmersivePlayerActions
import com.music.spotui.ui.immersive.player.ImmersivePlayerState
import com.music.spotui.ui.immersive.screens.AlbumBackdrop
import com.music.spotui.ui.immersive.screens.AppleContextHeader
import com.music.spotui.ui.immersive.screens.AppleFloatingBar
import com.music.spotui.ui.immersive.screens.ApplePageWash
import com.music.spotui.ui.immersive.screens.AppleTrackRow
import com.music.spotui.ui.immersive.screens.ContextHeader
import com.music.spotui.ui.immersive.screens.ImmersiveArtworkBar
import com.music.spotui.ui.immersive.screens.ImmersiveRowDivider
import com.music.spotui.ui.immersive.screens.albumSleeve
import com.music.spotui.ui.immersive.screens.applePagePage
import com.music.spotui.ui.immersive.screens.appleSleeve
import com.music.spotui.ui.immersive.screens.rememberImmersiveArtworkCollapse
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetHeader
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetShape
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetNote
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetRow
import com.music.spotui.ui.immersive.sheets.ImmersiveSheetTitle
import com.music.spotui.ui.immersive.shell.immersiveGlassSurface
import com.music.spotui.ui.immersive.components.rememberImmersiveOverscrollFactory
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.clip
import com.music.spotui.ui.theme.SpotuiTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The Immersive look's screens drawn on the computer: 1080×2340 px at density 2.625, a dark theme
 * (the app is dark only), made-up data, and no network, no Spotify session, no device.
 *
 * Every PNG lands in `app/build/screenshots/`; `tools/screenshots.sh` runs this class and
 * `tools/screenshot-metrics.py` reads what an image measures. The cover is the real 1200 px file
 * in `src/test/resources/cover.jpg`, loaded by the app's own Glide path.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7Pro, application = Application::class)
class ScreenshotsTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var app: Application
    private lateinit var coverFile: File
    private lateinit var coverUri: String
    private var tint: Color = Color.Unspecified

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        // The look's preferences read the application; the engine (the Spotify page) is not started.
        Graph.attachForTests(app)
        coverFile = File(app.cacheDir, "harness/cover.jpg").apply { parentFile?.mkdirs() }
        if (!coverFile.exists()) {
            javaClass.classLoader!!.getResourceAsStream("cover.jpg")!!.use { input ->
                coverFile.outputStream().use { input.copyTo(it) }
            }
        }
        coverUri = "file://${coverFile.absolutePath}"
        tint = BitmapFactory.decodeFile(coverFile.absolutePath).let { bmp ->
            Color(Palette.from(bmp).maximumColorCount(24).generate().getDominantColor(0xFF3A3A3A.toInt()))
        }
        // The sleeve lookup is answered from the app's own on-disk answer, so nothing is asked of
        // the catalogues (data/art/Artwork keeps one answer per track in filesDir).
        seedSleeveAnswer()
        prewarmCover()
    }

    /**
     * The page a test frames: 1080×2340 px. The device's own window is a little larger (a
     * fractional dp width at 420 dpi cannot be an exact 1080 px), so the frame is measured by
     * itself and the capture is of the frame, not of the window.
     */
    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        val px = LocalDensity.current.density
        Box(
            Modifier
                .testTag(FRAME)
                .size((1080f / px).dp, (2340f / px).dp)
                .background(Color.Black),
        ) {
            SpotuiTheme {
                CompositionLocalProvider(LocalPlayingSourceLabel provides SOURCE_LINE) {
                    content()
                }
            }
        }
    }

    /** Fails loudly rather than writing a blank PNG: the screen has to carry what it is of. */
    private fun expectText(text: String) {
        val found = rule.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes()
        check(found.isNotEmpty()) { "no node carries \"$text\": the screen did not draw what it is of" }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        // The player never idles (its clock, the marquee): time is moved by hand.
        rule.mainClock.autoAdvance = false
        rule.setContent { Frame(content) }
        rule.mainClock.advanceTimeBy(1_000)
        settle()
        rule.onNodeWithTag(FRAME).captureRoboImage("build/screenshots/$name.png")
    }

    /**
     * Lets the covers and the artwork colours arrive: Glide decodes on its own threads and posts
     * the result back to the main thread, which the test has to drain by hand.
     */
    private fun settle() {
        val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        repeat(10) {
            // Real time for Glide's own decode threads; the two clocks for the fades that follow.
            looper.idle()
            Thread.sleep(40)
            looper.idleFor(java.time.Duration.ofMillis(150))
            rule.mainClock.advanceTimeBy(150)
        }
        rule.waitForIdle()
        looper.idle()
    }

    /** Decodes the cover once at the sizes the player and the rows ask for, before anything draws. */
    private fun prewarmCover() {
        listOf(2048, 640, 128).forEach { size ->
            runCatching {
                Glide.with(app).asBitmap().load(coverUri).override(size, size).disallowHardwareConfig()
                    .submit().get()
            }
        }
    }

    @Test
    fun fullBleedPlayer() {
        PlayerStylePref.set(app, PlayerStyle.FULL_BLEED)
        shoot("player-fullbleed") { ImmersivePlayer(state = playerState(), actions = ImmersivePlayerActions()) }
        expectText(TITLE)
        expectText(ARTIST)
        expectText(SOURCE_LINE)
    }

    @Test
    fun originalPlayer() {
        PlayerStylePref.set(app, PlayerStyle.ORIGINAL)
        shoot("player-original") { ImmersivePlayer(state = playerState(), actions = ImmersivePlayerActions()) }
        expectText(TITLE)
        expectText(ARTIST)
        expectText(SOURCE_LINE)
    }

    @Test
    fun playlistPageApple() {
        ApplePagesPref.set(app, true)
        shoot("collection-playlist-apple") { CollectionPage(page = playlistPage(), apple = true) }
        expectText("Night Drive")
    }

    @Test
    fun playlistPagePlain() {
        ApplePagesPref.set(app, false)
        shoot("collection-playlist-plain") { CollectionPage(page = playlistPage(), apple = false) }
        expectText("Night Drive")
    }

    @Test
    fun albumPageApple() {
        ApplePagesPref.set(app, true)
        shoot("collection-album-apple") { CollectionPage(page = albumPage(), apple = true) }
        expectText(ALBUM)
    }

    @Test
    fun albumPagePlain() {
        ApplePagesPref.set(app, false)
        shoot("collection-album-plain") { CollectionPage(page = albumPage(), apple = false) }
        expectText(ALBUM)
    }

    @Test
    fun miniPlayer() {
        Graph.currentSongState.updateSongState(
            coverUri = coverUri, title = TITLE, singer = ARTIST, playingState = true,
            songId = 1, songIndex = 0, album = ALBUM,
        )
        shoot("mini-player") {
            // The capsule prints the now-playing state the engine would have published.
            CollectionPage(page = playlistPage(), apple = false)
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp)) {
                    ImmersiveMiniPlayer()
                }
            }
        }
    }

    /**
     * A sheet: the song's menu on the look's glass, over the sleeve it is about. Composed at the
     * foot of the frame rather than opened as a modal window: Material's sheet lives in a second
     * window, and Robolectric's window cannot be 1080 px wide at density 2.625 (a fractional
     * 411.43 dp). Everything inside is the sheet's own material and rows.
     */
    @Test
    fun songSheet() {
        shoot("sheet-song-options") {
            Box(Modifier.fillMaxSize()) {
                ImmersiveCover(coverUri, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), border = false)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
                CompositionLocalProvider(LocalOverscrollFactory provides rememberImmersiveOverscrollFactory()) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .immersiveGlassSurface(ImmersiveSheetShape),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(width = 34.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(Immersive.Text.copy(alpha = 0.35f)),
                            )
                        }
                        ImmersiveSheetHeader(title = TITLE, subtitle = "$ARTIST · $ALBUM", coverUrl = coverUri)
                        ImmersiveSheetTitle(title = "Song options")
                        ImmersiveSheetRow(Icons.Rounded.PlayArrow, "Play", onClick = {})
                        ImmersiveSheetRow(Icons.Rounded.QueueMusic, "Play next", onClick = {})
                        ImmersiveSheetRow(Icons.Rounded.Add, "Add to queue", onClick = {})
                        ImmersiveSheetRow(Icons.Rounded.FavoriteBorder, "Like", onClick = {})
                        ImmersiveSheetRow(Icons.Rounded.Shuffle, "Go to radio", onClick = {})
                        ImmersiveSheetRow(Icons.Rounded.Info, "Song info", value = "AAC 256", onClick = {})
                        ImmersiveSheetNote("Like the song to pick it up in Liked Songs and the Home page.")
                    }
                }
            }
        }
        expectText("Song options")
        expectText("Add to queue")
    }

    /**
     * The collection page as `ImmersiveContextContent` lays it out, without its view model: the
     * header, the wash behind it, the rows under it and the bar over it are the page's own
     * composables (header, wash, rows, bar); only the network-backed parts (the page's own model,
     * the recommended shelf) are left out.
     */
    @Composable
    private fun CollectionPage(page: ContextPageModel, apple: Boolean) {
        val nav = remember { NavHostController(app) }
        val listState = rememberLazyListState()
        val titleTop = remember { mutableFloatStateOf(Float.NaN) }
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxSize().background(if (apple) applePagePage(tint) else Immersive.Page),
        ) {
            val art = if (apple) appleSleeve(maxWidth, maxHeight) else albumSleeve(maxWidth, maxHeight)
            if (apple) ApplePageWash(page.coverUri, isLiked = false, tint = tint, modifier = Modifier.matchParentSize())
            else AlbumBackdrop(coverUrl = page.coverUri, tint = tint, isLiked = false, artHeight = art, listState = listState, modifier = Modifier.matchParentSize())
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = Immersive.BottomChrome),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "header") {
                    if (apple) AppleContextHeader(
                        navController = nav, p = page, art = art, titleTop = titleTop,
                        isLiked = false, isThisContext = false, playing = false, saved = false,
                        smart = false, shuffled = false, onPlay = {}, onShuffle = {},
                        onToggleSaved = {}, onToggleSmart = {}, onAskRemoveDownloads = {},
                        onFind = {}, onSort = {},
                    ) else ContextHeader(
                        navController = nav, p = page, artHeight = art, titleTop = titleTop,
                        isThisContext = false, playing = false, saved = false, smart = false,
                        shuffled = false, onPlay = {}, onShuffle = {}, onToggleSaved = {},
                        onToggleSmart = {}, onAskRemoveDownloads = {},
                    )
                }
                itemsIndexed(page.tracks, key = { _, song -> song.id }) { index, song ->
                    val numbered = page.type == "album"
                    if (apple) AppleTrackRow(
                        song = song, playing = false, current = false, onClick = {}, onMore = {},
                        trackNumber = if (numbered) index + 1 else null,
                        duration = if (numbered && song.durationMs > 0) formatDuration(song.durationMs) else null,
                    ) else {
                        ImmersiveSongRow(
                            song = song, playing = false, current = false, onClick = {}, onMore = {},
                            trackNumber = if (numbered) index + 1 else null,
                            showDuration = numbered, showAlbum = !numbered,
                        )
                        if (index < page.tracks.lastIndex) ImmersiveRowDivider(ImmersiveRowDividerInset)
                    }
                }
            }
            val collapse = rememberImmersiveArtworkCollapse(titleTop)
            if (apple) AppleFloatingBar(title = page.name, collapse = collapse, onBack = {}, onShare = {}, onMore = {})
            else ImmersiveArtworkBar(
                title = page.name, collapse = collapse, onBack = {},
                cover = { ImmersiveCover(page.coverUri, Modifier.size(30.dp), RoundedCornerShape(6.dp), border = false) },
            )
            // The bottom chrome the page reserves room for.
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp))
            }
        }
    }

    private fun playerState() = ImmersivePlayerState(
        title = TITLE,
        artist = ARTIST,
        album = ALBUM,
        // The sleeve lookup's answer is this same file (see seedSleeveAnswer): drawn from the
        // largest size the catalogue "found", which is the bundled cover.
        coverUrl = coverUri,
        playing = true,
        positionMs = { 96_000L },
        durationMs = 268_000L,
        liked = true,
        contextName = "Night Drive",
    )

    private fun playlistPage(): ContextPageModel {
        val songs = listOf(
            song(1, "Everything in Its Right Place", TITLE.substringAfter(" (").substringBefore(")")),
            song(2, "Breathe Deeper", "Breathe Deeper (Live)"),
            song(3, "Nightcall", "Nightcall"),
            song(4, "Instant Crush", "Instant Crush"),
            song(5, "Electric Feel", "Electric Feel"),
            song(6, "Redbone", "Redbone"),
            song(7, "The Less I Know the Better", "Currents"),
            song(8, "Midnight City", "Hurry Up, We're Dreaming"),
            song(9, "Genesis", "Cross"),
        )
        return ContextPageModel(
            uri = "spotify:playlist:37i9dQZF1DX0XUsuxWHRQd",
            type = "playlist",
            name = "Night Drive",
            coverUri = coverUri,
            description = "Late-night synths, slow burners and the long way home. Made for the hours after everyone else has gone to bed.",
            ownerName = "Suven",
            metaLine = "47 songs, 3 hr 12 min",
            tracks = songs,
        )
    }

    private fun albumPage(): ContextPageModel {
        val songs = listOf(
            song(1, "Tidal Waves", null),
            song(2, "Everything in Its Right Place", null),
            song(3, "Harbour Lights", null),
            song(4, "The Long Way Home", null),
            song(5, "Alexandra Palace (Reprise)", null),
            song(6, "After Hours, Still", null),
        )
        return ContextPageModel(
            uri = "spotify:album:41MnTivkwTO3UUJ8DrqEJJ",
            type = "album",
            name = ALBUM,
            coverUri = coverUri,
            description = "Recorded live over three nights in North London, this is the band at their most patient.",
            ownerName = ARTIST,
            ownerUri = "spotify:artist:tame-impala",
            metaLine = "Tame Impala · 2026 · 6 songs, 24 min",
            tracks = songs,
        )
    }

    private fun song(id: Int, title: String, album: String?): SongsModel =
        SongsModel(id, title, album ?: ALBUM, ARTIST, "", "spotify:track:screenshot$id", durationMs = 188_000 + id * 11_000)

    /**
     * The catalogue's answer for this recording, as `data/art/Artwork` keeps it: one line of JSON
     * keyed the way a lookup without a Spotify id is (`n:` + the three names, normalised).
     */
    private fun seedSleeveAnswer() {
        fun normalized(name: String): String =
            java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
                .replace(Regex(" (explicit|clean)$"), "")
        val key = "n:${normalized(TITLE)}|${normalized(ARTIST)}|${normalized(ALBUM)}"
        File(app.filesDir, "artwork_lookup.json").writeText("{\"$key\":\"$coverUri\"}")
    }

    private companion object {
        const val FRAME = "screenshot-frame"
        const val TITLE = "Tidal Waves Over the Silent Harbour Lights (Live at Alexandra Palace, London)"
        const val ARTIST = "Tame Impala, Haim"
        const val ALBUM = "Tidal Waves"
        const val SOURCE_LINE = "Spotify · AAC · 160 kbit/s"
    }
}
