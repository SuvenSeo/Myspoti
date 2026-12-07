/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.entity.HomeFeedModel
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.HomeSection
import com.music.spotui.data.entity.LibraryEntry
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.PlayerStyle
import com.music.spotui.data.preferences.PlayerStylePref
import com.music.spotui.data.preferences.cacheLibraryEntries
import com.music.spotui.ui.immersive.player.ImmersivePlayer
import com.music.spotui.ui.immersive.player.ImmersivePlayerActions
import com.music.spotui.ui.immersive.player.ImmersivePlayerState
import com.music.spotui.ui.immersive.player.ImmersiveRepeat
import com.music.spotui.ui.immersive.screens.ImmersiveHomeScreen
import com.music.spotui.ui.immersive.screens.ImmersiveSearchScreen
import com.music.spotui.ui.immersive.screens.ImmersiveLibraryScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pictures of the screens, drawn on this machine at phone size with made-up data and no network
 * (covers stay placeholders). Run with
 * `./gradlew :app:testDebugUnitTest --tests '*ScreenShots*'`; the images land in
 * app/build/outputs/roborazzi/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class ScreenShotsTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var nav: NavHostController

    @Before fun seed() {
        val context = RuntimeEnvironment.getApplication()
        fun mixes(prefix: String, n: Int) = List(n) { HomeItem.Playlist("$prefix ${it + 1}", "", "Mix of the week", id = "pl$prefix$it") }
        com.music.spotui.data.api.Api.HomeCache.home = HomeFeedModel(
            greeting = "Good evening",
            sections = listOf(
                HomeSection("", mixes("Daily Mix", 6)),
                HomeSection("Made for you", mixes("Discover", 8)),
                HomeSection("Recently played", mixes("Radio", 8)),
            ),
        )
        cacheLibraryEntries(
            context,
            listOf(
                LibraryEntry("libdrive", "Night Drive", "Myspoti", "", isPlaylist = true, uri = "spotify:playlist:libdrive"),
                LibraryEntry("album1", "Currents", "Tame Impala", "", isPlaylist = false, uri = "spotify:album:album1"),
                LibraryEntry("album2", "AM", "Arctic Monkeys", "", isPlaylist = false, uri = "spotify:album:album2"),
            ),
        )
        nav = NavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { LayoutChecks.host(content) }
        rule.mainClock.advanceTimeBy(1_200)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/shot-$name.png")
    }

    private val player = ImmersivePlayerState(
        title = "Breathe Deeper", artist = "Tame Impala", album = "The Slow Rush", trackId = "1",
        playing = true, positionMs = { 74_000L }, durationMs = 372_000L, liked = true, shuffle = true,
        repeatMode = ImmersiveRepeat.ALL, contextName = "The Slow Rush", explicit = false,
        song = SongsModel(1, "Breathe Deeper", "The Slow Rush", "Tame Impala", "", "spotify:track:1", durationMs = 372_000),
    )

    @Test fun home() = shoot("home") { ImmersiveHomeScreen(nav) }

    @Test fun search() = shoot("search") { ImmersiveSearchScreen(nav) }

    @Test fun library() = shoot("library") { ImmersiveLibraryScreen(nav) }

    @Test fun playerOriginal() {
        PlayerStylePref.set(RuntimeEnvironment.getApplication(), PlayerStyle.ORIGINAL)
        shoot("player-original") { ImmersivePlayer(player, ImmersivePlayerActions()) }
    }

    @Test fun playerFullBleed() {
        PlayerStylePref.set(RuntimeEnvironment.getApplication(), PlayerStyle.FULL_BLEED)
        shoot("player-fullbleed") { ImmersivePlayer(player, ImmersivePlayerActions()) }
    }

    @Test fun playerGlass() {
        PlayerStylePref.set(RuntimeEnvironment.getApplication(), PlayerStyle.GLASS)
        shoot("player-glass") { ImmersivePlayer(player, ImmersivePlayerActions()) }
    }
}
