package com.music.spotui.ui.immersive.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.preferences.Look
import com.music.spotui.ui.look.LocalLook
import com.music.spotui.ui.look.LocalReduceMotion
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.page
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class AlbumArtworkNavigationTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tappedCoverSeedsOnlyItsAlbumAndReturnsToHome() {
        val id = "Album123"
        val cover = "https://fixture.invalid/cover.webp"
        val route = "${Routes.Album.route}/$id"
        rule.setContent {
            CompositionLocalProvider(LocalLook provides Look.IMMERSIVE, LocalReduceMotion provides false) {
                val nav = rememberNavController()
                ImmersiveAlbumCoverHost(enabled = true) {
                    NavHost(
                        nav, startDestination = Routes.Home.route, modifier = Modifier.fillMaxSize(),
                        enterTransition = ImmersiveMotion.Pages.enter(false), exitTransition = ImmersiveMotion.Pages.exit(false),
                        popEnterTransition = ImmersiveMotion.Pages.popEnter(false), popExitTransition = ImmersiveMotion.Pages.popExit(false),
                    ) {
                        page(Routes.Home.route) {
                            val motion = rememberImmersiveHomeAlbumCover(id, cover)
                            Box(Modifier.fillMaxSize().background(Color(0xff19282a))) {
                                Box(Modifier.offset(24.dp, 130.dp).size(112.dp).testTag("cover-home")
                                    .clickable { if (motion != null) motion.navigate(nav, route) else nav.navigate(route) }
                                    .then(motion?.artworkModifier() ?: Modifier)
                                    .background(Color(0xffb1754a), RoundedCornerShape(12.dp)))
                            }
                        }
                        page("${Routes.Album.route}/{albumId}", listOf(navArgument("albumId") { type = NavType.StringType })) { entry ->
                            val motion = rememberImmersiveAlbumDestinationCover(entry.arguments?.getString("albumId").orEmpty())
                            Box(Modifier.fillMaxSize().background(Color(0xff302524))) {
                                Box(Modifier.offset(15.dp, 66.dp).size(300.dp)
                                    .then(motion?.artworkModifier() ?: Modifier)
                                    .background(Color(0xffb1754a), RoundedCornerShape(12.dp)))
                                if (motion?.coverUrl == cover) Text("Album cover carried", Modifier.offset(20.dp, 390.dp), color = Color.White)
                                Text("Back", Modifier.offset(20.dp, 420.dp).clickable { nav.popBackStack() }, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/edition-cover-home.png")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("cover-home").performClick()
        rule.mainClock.advanceTimeBy(108)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/edition-cover-in-motion.png")
        rule.mainClock.advanceTimeBy(750)
        rule.onNodeWithText("Album cover carried").assertIsDisplayed()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/edition-cover-album.png")
        rule.onNodeWithText("Back").performClick()
        rule.mainClock.advanceTimeBy(750)
        rule.onNodeWithTag("cover-home").assertIsDisplayed()
    }
}
