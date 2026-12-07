/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import app.myspoti.engine.R
import com.music.spotui.data.api.ScreenCache
import com.music.spotui.data.entity.ContextPageModel
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.Graph
import com.music.spotui.ui.immersive.screens.ImmersiveArtistScreen
import com.music.spotui.ui.immersive.screens.ImmersiveContextScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The two pages built from fetched data — an album/playlist page and an artist page — laid out
 * off-device and read back as a tree. The playlist page is handed a page the app itself keeps for
 * a list fetched ahead ([ScreenCache]), so it draws its real header and rows with no request; the
 * artist page has no cache to prime and is covered in its skeleton, which is what a cold open shows.
 *
 * A class of its own (not beside the Library test) because opening the library asks for the first
 * lists ahead of time and the playlist page then joins that look-up rather than its own copy.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class PageLayoutCheckTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var nav: NavHostController

    private val playlistId = "nightdrive"
    private val playlistName = "Night Drive"

    private fun song(i: Int, title: String, artist: String) =
        SongsModel(i, title, "Album", artist, "", "spotify:track:$i", spotifyTrackId = "track$i", durationMs = 180_000 + i * 7_000)

    private val songs = listOf(
        song(1, "Midnight City", "M83"),
        song(2, "Breathe Deeper", "Tame Impala"),
        song(3, "Nightcall", "Kavinsky"),
        song(4, "Instant Crush", "Daft Punk"),
        song(5, "Electric Feel", "MGMT"),
        song(6, "Redbone", "Childish Gambino"),
    )

    @Before fun seed() {
        val context = RuntimeEnvironment.getApplication()
        ScreenCache.page(playlistId).write(
            ContextPageModel(
                uri = "spotify:playlist:$playlistId",
                type = "playlist",
                name = playlistName,
                coverUri = "",
                ownerName = "Myspoti",
                metaLine = "${songs.size} songs · 23 min",
                tracks = songs,
            ),
        )
        val deadline = System.currentTimeMillis() + 5_000
        while (ScreenCache.page(playlistId).read() == null && System.currentTimeMillis() < deadline) Thread.sleep(20)

        Graph.currentSongState.updateSongState("", "Breathe Deeper", "Tame Impala", true, 2, 1, "The Slow Rush")
        nav = NavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
    }

    /**
     * Composes [content] and waits for [awaitText] — the page reads its copy off the main thread —
     * by moving the clock and the main looper by hand rather than sleeping on a wall clock.
     */
    private fun render(name: String, awaitText: String? = null, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { LayoutChecks.host { content() } }
        rule.mainClock.advanceTimeBy(1_000)
        if (awaitText != null) {
            var shown = false
            var tries = 0
            // Generous on purpose: the copy is read on an IO thread and its result is posted to the
            // main looper, and a CI runner with two cores took longer than a local run to get there.
            // Every pass drains the looper by hand and moves the clock, so nothing sleeps on the
            // animation clock.
            while (!shown && tries++ < 1_500) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                rule.mainClock.advanceTimeBy(50)
                rule.waitForIdle()
                shown = rule.onAllNodes(
                    androidx.compose.ui.test.hasText(awaitText, substring = true),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes().isNotEmpty()
                if (!shown) Thread.sleep(10)
            }
            if (!shown) org.junit.Assert.fail("\"$awaitText\" never reached the page: its cached copy was not read")
        }
        LayoutChecks.check(rule, name)
    }

    private fun back() = LayoutChecks.assertShowsControl(rule, RuntimeEnvironment.getApplication().getString(R.string.immersive_shell_back))

    @Test fun playlistPage() {
        render("playlist/411x891", awaitText = playlistName) { ImmersiveContextScreen(nav, "playlist", playlistId) }
        LayoutChecks.assertShowsText(rule, playlistName)
        LayoutChecks.assertShowsText(rule, "Midnight City")
        back()
    }

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun playlistPageNarrow() {
        render("playlist/320x700", awaitText = playlistName) { ImmersiveContextScreen(nav, "playlist", playlistId) }
        LayoutChecks.assertShowsText(rule, playlistName)
        LayoutChecks.assertShowsText(rule, "Midnight City")
    }

    @Test fun artistPage() {
        render("artist/411x891") { ImmersiveArtistScreen(nav, "Tame Impala", "artist1") }
        back()
        LayoutChecks.assertShowsText(rule, "Tame Impala")
    }

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun artistPageNarrow() {
        render("artist/320x700") { ImmersiveArtistScreen(nav, "Tame Impala", "artist1") }
        back()
    }
}
