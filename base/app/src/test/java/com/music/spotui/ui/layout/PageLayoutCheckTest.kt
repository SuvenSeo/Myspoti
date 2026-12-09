/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import app.myspoti.engine.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.ContextPageModel
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.Graph
import com.music.spotui.ui.immersive.screens.ImmersiveArtistScreen
import com.music.spotui.ui.immersive.screens.ImmersiveContextPage
import com.music.spotui.ui.screens.ContextViewModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real context page is given a settled fixture so asynchronously clearing a signed-out
 * account's cache cannot race the test. The artist tests still cover their real cold screen. */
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

    private val playlist = ContextPageModel(
        uri = "spotify:playlist:$playlistId",
        type = "playlist",
        name = playlistName,
        coverUri = "",
        ownerName = "Myspoti",
        metaLine = "${songs.size} songs · 23 min",
        tracks = songs,
    )

    @Before fun seed() {
        val context = RuntimeEnvironment.getApplication()
        Graph.currentSongState.updateSongState("", "Breathe Deeper", "Tame Impala", true, 2, 1, "The Slow Rush")
        nav = NavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
    }

    @Composable
    private fun Playlist() {
        val vm: ContextViewModel = viewModel()
        ImmersiveContextPage(nav, vm, Response.Success(playlist))
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { LayoutChecks.host { content() } }
        rule.mainClock.advanceTimeBy(1_000)
        LayoutChecks.check(rule, name)
    }

    private fun back() = LayoutChecks.assertShowsControl(rule, RuntimeEnvironment.getApplication().getString(R.string.immersive_shell_back))

    @Test fun playlistPage() {
        render("playlist/411x891") { Playlist() }
        LayoutChecks.assertShowsText(rule, playlistName)
        LayoutChecks.assertShowsText(rule, "Midnight City")
        back()
    }

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun playlistPageNarrow() {
        render("playlist/320x700") { Playlist() }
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
