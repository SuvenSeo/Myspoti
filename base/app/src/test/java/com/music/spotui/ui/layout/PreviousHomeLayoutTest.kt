/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import app.myspoti.engine.R
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.HomeFeedModel
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.HomeSection
import com.music.spotui.data.preferences.PreviousHomeLayoutPref
import com.music.spotui.ui.immersive.pages.ImmersiveSettingsScreen
import com.music.spotui.ui.immersive.screens.FrontRowSession
import com.music.spotui.ui.immersive.screens.ImmersiveHomeContent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class PreviousHomeLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun displaySwitchRestoresOldHomeAndCanSwitchBack() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(PreviousHomeLayoutPref.read(context))
        val settings = mutableStateOf(false)
        val album = HomeItem.Album("fixture", "Night Drive", "", "Fixture artist")
        val recents = listOf(HomeItem.Album("recent", "Recently played album", "", "Fixture artist"))
        val lead = HomeItem.Album("discovery", "Afterglow", "", "Fixture artist")
        val feed = Response.Success(HomeFeedModel("Good evening", listOf(
            HomeSection("", listOf(album)),
            HomeSection("Made for you", listOf(lead)),
        )))
        val session = FrontRowSession("spotify:track:fixture", "One More Time", "Daft Punk", "", false)
        val opening = context.getString(R.string.settings_section_display)
        val switch = context.getString(R.string.settings_previous_home_layout_title)
        val title = context.getString(R.string.app_name)
        val front = context.getString(R.string.spotless_home_front_row)
        rule.setContent {
            val nav = rememberNavController()
            LayoutChecks.host {
                if (settings.value) ImmersiveSettingsScreen(nav)
                else ImmersiveHomeContent(nav, feed, "", session, recents, {}, {})
            }
        }

        fun openDisplay() {
            rule.runOnIdle { settings.value = true }
            rule.onNodeWithText(opening).performClick()
        }
        fun goHome() = rule.runOnIdle { settings.value = false }

        try {
            rule.onNodeWithText(title).assertIsDisplayed()
            rule.onNodeWithText(front).assertIsDisplayed()
            rule.onNodeWithText("Good evening").assertDoesNotExist()

            openDisplay()
            rule.onNodeWithText(switch).assertIsOff().performClick()
            rule.onNodeWithText(switch).assertIsOn()
            rule.runOnIdle { assertTrue(PreviousHomeLayoutPref.read(context)) }

            goHome()
            rule.onNodeWithText("Good evening").assertIsDisplayed()
            rule.onNodeWithText("One More Time").assertIsDisplayed()
            rule.onNodeWithText("Recently played album").assertIsDisplayed()
            rule.onNodeWithText(front).assertDoesNotExist()

            openDisplay()
            rule.onNodeWithText(switch).assertIsOn().performClick()
            rule.onNodeWithText(switch).assertIsOff()
            rule.runOnIdle { assertFalse(PreviousHomeLayoutPref.read(context)) }

            goHome()
            rule.onNodeWithText(title).assertIsDisplayed()
            rule.onNodeWithText(front).assertIsDisplayed()
            rule.onNodeWithText("Good evening").assertDoesNotExist()
        } finally {
            rule.runOnIdle { PreviousHomeLayoutPref.set(context, false) }
        }
    }
}
