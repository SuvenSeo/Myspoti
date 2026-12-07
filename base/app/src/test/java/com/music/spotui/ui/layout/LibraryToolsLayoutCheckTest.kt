/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.myspoti.engine.R
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.ui.immersive.pages.ImmersiveAskLibraryScreen
import com.music.spotui.ui.immersive.pages.ImmersivePlaylistDoctorScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The two library-tools pages rendered off-device at a phone's size: the field, the examples and
 * the note of "Ask your library", and the title, intro and tools of the Playlist doctor. The
 * images land in app/build/outputs/roborazzi/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class LibraryToolsLayoutCheckTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var nav: NavHostController

    @Before fun seed() {
        nav = NavHostController(RuntimeEnvironment.getApplication()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
        }
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { LayoutChecks.host(content) }
        rule.mainClock.advanceTimeBy(1_000)
        LayoutChecks.check(rule, name)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun askLibrary() {
        render("library-tools/ask/411x891") { ImmersiveAskLibraryScreen(nav) }
        val context = RuntimeEnvironment.getApplication()
        LayoutChecks.assertShowsText(rule, context.getString(R.string.ask_library_title))
        LayoutChecks.assertShowsText(rule, context.getString(R.string.ask_library_example_artist))
    }

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun askLibraryNarrow() {
        render("library-tools/ask/320x700") { ImmersiveAskLibraryScreen(nav) }
        LayoutChecks.assertShowsText(rule, RuntimeEnvironment.getApplication().getString(R.string.ask_library_example_artist))
    }

    @Test fun playlistDoctor() {
        render("library-tools/doctor/411x891") { ImmersivePlaylistDoctorScreen(nav) }
        LayoutChecks.assertShowsText(rule, RuntimeEnvironment.getApplication().getString(R.string.playlist_doctor_title))
    }

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun playlistDoctorNarrow() {
        render("library-tools/doctor/320x700") { ImmersivePlaylistDoctorScreen(nav) }
        LayoutChecks.assertShowsText(rule, RuntimeEnvironment.getApplication().getString(R.string.doctor_intro))
    }
}
