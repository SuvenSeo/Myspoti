package com.music.spotui.ui.layout

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.preferences.PlayerStyle
import com.music.spotui.data.preferences.PlayerStylePref
import com.music.spotui.data.preferences.ThemeMode
import com.music.spotui.data.preferences.ThemeModePref
import com.music.spotui.di.Graph
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.components.ImmersiveSearchField
import com.music.spotui.ui.immersive.components.ImmersiveShelfCard
import com.music.spotui.ui.immersive.components.ImmersiveShelfRow
import com.music.spotui.ui.immersive.components.SectionHeader
import com.music.spotui.ui.immersive.pages.ImmersiveGroupRow
import com.music.spotui.ui.immersive.pages.ImmersiveSegmentedControl
import com.music.spotui.ui.immersive.pages.ImmersiveSwitchRow
import com.music.spotui.ui.immersive.player.ImmersivePlayer
import com.music.spotui.ui.immersive.player.ImmersivePlayerActions
import com.music.spotui.ui.immersive.player.ImmersivePlayerState
import com.music.spotui.ui.immersive.player.ImmersiveRepeat
import com.music.spotui.ui.immersive.shell.ImmersiveLargeTitle
import com.music.spotui.ui.immersive.shell.TabBarContent
import com.music.spotui.ui.navigation.Routes
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Immersive look's reachable surfaces drawn on the computer at phone size with made-up data
 * and no network: Home, Search and Library, and the three players, in both appearances. Run with
 * `./gradlew :app:testDebugUnitTest --tests '*ScreenShotsTest*'`; the images land in
 * app/build/outputs/roborazzi/ as `immersive-<surface>-<dark|light>.png`.
 *
 * The shots are for looking at, not for comparing against a stored golden: dark is the look as it
 * always was, and the light ones are there to catch white-on-white or black-on-black.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class ScreenShotsTest {
    @get:Rule val rule = createComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        // The players' bridge is built from the graph outside App.onCreate: give it an Application.
        Graph::class.java.getDeclaredField("app").apply { isAccessible = true }.set(Graph, app)
    }

    @After
    fun tearDown() {
        ThemeModePref.set(app, ThemeMode.DARK)
        PlayerStylePref.set(app, PlayerStyle.ORIGINAL)
    }

    private fun shoot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        ThemeModePref.set(app, mode)
        // Nothing idles on its own (the player's clock, the marquee): time is moved by hand.
        rule.mainClock.autoAdvance = false
        rule.setContent(content)
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/immersive-$name.png")
    }

    private fun dark(name: String, content: @Composable () -> Unit) = shoot("$name-dark", ThemeMode.DARK, content)

    private fun light(name: String, content: @Composable () -> Unit) = shoot("$name-light", ThemeMode.LIGHT, content)

    @Composable
    private fun page(content: @Composable BoxScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Immersive.Page), content = content)
    }

    @Composable
    private fun profileDisc() {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(Immersive.Accent.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Person, contentDescription = null, tint = Immersive.Accent, modifier = Modifier.size(20.dp)) }
    }

    @Composable
    private fun shelf(prefix: String) {
        ImmersiveShelfRow {
            items(6) { i -> ImmersiveShelfCard("$prefix ${i + 1}", "M83, Tame Impala", null, {}) }
        }
    }

    @Composable
    private fun homePage() = page {
        Column(Modifier.fillMaxSize()) {
            ImmersiveLargeTitle("Good evening", trailing = { profileDisc() })
            SectionHeader("Made for you", onSeeAll = {})
            shelf("Daily Mix")
            SectionHeader("Recently played")
            shelf("Night Drive")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Immersive.Gutter)
                    .clip(Immersive.Card).background(Immersive.Raised),
            ) {
                ImmersiveSwitchRow("Bubbly motion", checked = true, onChecked = {})
                ImmersiveSwitchRow("Radio in the bar", checked = false, onChecked = {}, detail = "Adds Radio to the tab bar")
            }
        }
        TabBarContent(Routes.Home.route, {}, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Immersive.Gutter).padding(bottom = 28.dp))
    }

    @Composable
    private fun searchPage() = page {
        Column(Modifier.fillMaxSize().padding(horizontal = Immersive.Gutter)) {
            Spacer(Modifier.height(28.dp))
            ImmersiveSearchField(query = "tame impala", onQueryChange = {}, onSubmit = {})
            Spacer(Modifier.height(18.dp))
            SectionHeader("Browse all")
            shelf("Made for you")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (i in 1..2) {
                    Box(
                        Modifier.weight(1f).height(78.dp).clip(Immersive.Card)
                            .background(if (i == 1) Immersive.Accent else Immersive.Raised),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(if (i == 1) "New Releases" else "Podcasts", style = Immersive.Headline, modifier = Modifier.padding(14.dp)) }
                }
            }
        }
        TabBarContent(Routes.Search.route, {}, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Immersive.Gutter).padding(bottom = 28.dp))
    }

    @Composable
    private fun libraryPage() = page {
        Column(Modifier.fillMaxSize().padding(horizontal = Immersive.Gutter)) {
            ImmersiveLargeTitle("Your Library")
            ImmersiveSegmentedControl(listOf("Playlists", "Albums", "Artists"), 0, {})
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().clip(Immersive.Card).background(Immersive.Raised)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Box(Modifier.size(52.dp).clip(Immersive.CoverSmall).background(Immersive.Accent.copy(alpha = 0.3f)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Night Drive", style = Immersive.Body)
                        Text("Myspoti · 42 songs", style = Immersive.Subhead)
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).padding(horizontal = 16.dp).background(Immersive.Separator))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Box(Modifier.size(52.dp).clip(Immersive.CoverSmall).background(Immersive.Raised))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Liked Songs", style = Immersive.Body)
                        Text("1,204 songs", style = Immersive.Subhead)
                    }
                }
            }
        }
        TabBarContent(Routes.Library.route, {}, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Immersive.Gutter).padding(bottom = 28.dp))
    }

    private fun songState() = ImmersivePlayerState(
        title = "Breathe Deeper", artist = "Tame Impala", album = "The Slow Rush",
        playing = true, positionMs = { 74_000L }, durationMs = 372_000L,
        shuffle = true, repeatMode = ImmersiveRepeat.ALL, liked = true, explicit = true,
    )

    @Composable
    private fun player(style: PlayerStyle) {
        PlayerStylePref.set(app, style)
        ImmersivePlayer(songState(), ImmersivePlayerActions(), Modifier.fillMaxSize())
    }

    /**
     * The pieces the pages are made of that a light page can lose: chips, a row whose title is in
     * the accent with a download badge, the round toggles, a grouped row and the bar over a page.
     */
    @Composable
    private fun controlsPage() = page {
        Column(Modifier.fillMaxSize().padding(horizontal = Immersive.Gutter)) {
            Spacer(Modifier.height(24.dp))
            com.music.spotui.ui.immersive.screens.ImmersiveChipRow(horizontalPadding = 0.dp) {
                com.music.spotui.ui.immersive.screens.ImmersiveChip("All", selected = true, onClick = {})
                com.music.spotui.ui.immersive.screens.ImmersiveChip("Made for you", selected = false, onClick = {})
            }
            com.music.spotui.ui.immersive.components.ImmersiveListRow(
                title = "Midnight City", subtitle = "M83 · Album", imageUrl = null, round = false,
                onClick = {}, playing = true,
                trailing = { com.music.spotui.ui.components.DownloadBadge(com.music.spotui.data.offline.OfflineStatus.Done) },
            )
            com.music.spotui.ui.immersive.components.ImmersiveListRow(
                title = "Nightcall", subtitle = "Kavinsky · Album", imageUrl = null, round = false,
                onClick = {},
                trailing = { com.music.spotui.ui.components.DownloadBadge(com.music.spotui.data.offline.OfflineStatus.Queued) },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                com.music.spotui.ui.immersive.components.ImmersiveToggleChip(
                    Icons.Rounded.Favorite, "Like", on = false, onClick = {},
                )
                com.music.spotui.ui.immersive.components.ImmersiveToggleChip(
                    Icons.Rounded.Favorite, "Liked", on = true, onClick = {},
                )
                com.music.spotui.ui.immersive.components.ImmersiveCircleButton(
                    Icons.Rounded.Person, "Follow", onClick = {},
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().clip(Immersive.Card).background(Immersive.Raised)) {
                com.music.spotui.ui.immersive.pages.ImmersiveGroupRow("Downloaded albums", value = "42", chevron = true, onClick = {})
                Box(Modifier.fillMaxWidth().height(0.5.dp).padding(horizontal = 16.dp).background(Immersive.Separator))
                com.music.spotui.ui.immersive.pages.ImmersiveGroupRow("Clear cache", value = "1.2 GB", onClick = {})
            }
        }
        com.music.spotui.ui.immersive.shell.ImmersiveTopBar(
            title = "Night Drive",
            collapse = { 1f },
            onBack = {},
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    @Test fun controlsDark() = dark("controls") { controlsPage() }
    @Test fun controlsLight() = light("controls") { controlsPage() }

    @Test fun homeDark() = dark("home") { homePage() }
    @Test fun homeLight() = light("home") { homePage() }
    @Test fun searchDark() = dark("search") { searchPage() }
    @Test fun searchLight() = light("search") { searchPage() }
    @Test fun libraryDark() = dark("library") { libraryPage() }
    @Test fun libraryLight() = light("library") { libraryPage() }
    @Test fun playerOriginalDark() = dark("player-original") { player(PlayerStyle.ORIGINAL) }
    @Test fun playerOriginalLight() = light("player-original") { player(PlayerStyle.ORIGINAL) }
    @Test fun playerFullBleedDark() = dark("player-fullbleed") { player(PlayerStyle.FULL_BLEED) }
    @Test fun playerFullBleedLight() = light("player-fullbleed") { player(PlayerStyle.FULL_BLEED) }
    @Test fun playerGlassDark() = dark("player-glass") { player(PlayerStyle.GLASS) }
    @Test fun playerGlassLight() = light("player-glass") { player(PlayerStyle.GLASS) }
}
