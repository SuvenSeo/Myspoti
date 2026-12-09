package com.music.spotui.ui.immersive.screens

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.music.spotui.data.api.Api
import com.music.spotui.data.entity.HomeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ImmersiveHomeCardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun onlyCardsWhosePlayingFlagChangesRecompose() {
        val context = mutableStateOf("")
        val observations = mutableMapOf<String, Pair<Int, Boolean>>()

        compose.setContent {
            for (uri in listOf("spotify:album:a", "spotify:playlist:b", "spotify:album:c", "")) {
                PlayingProbe(uri, context) { active ->
                    observations[uri] = ((observations[uri]?.first ?: 0) + 1) to active
                }
            }
        }

        val albumA = "spotify:album:a"
        val playlistB = "spotify:playlist:b"
        val albumC = "spotify:album:c"
        val before = compose.runOnIdle {
            observations.toMap().also { context.value = albumA }
        }
        val playingA = compose.runOnIdle {
            assertTrue(observations.getValue(albumA).second)
            assertTrue(observations.getValue(albumA).first > before.getValue(albumA).first)
            for (uri in listOf(playlistB, albumC, "")) assertEquals(before[uri], observations[uri])
            observations.toMap().also { context.value = playlistB }
        }
        compose.runOnIdle {
            assertEquals(false, observations.getValue(albumA).second)
            assertTrue(observations.getValue(playlistB).second)
            assertTrue(observations.getValue(albumA).first > playingA.getValue(albumA).first)
            assertTrue(observations.getValue(playlistB).first > playingA.getValue(playlistB).first)
            assertEquals(playingA[albumC], observations[albumC])
            assertEquals(playingA[""], observations[""])
        }
    }

    @Test fun prefetchUsesKindAndIdNotNamesAndPreservesPriority() {
        val album = HomeItem.Album(id = "same-id", name = "Daily mix", imageUrl = "", subtitle = "")
        val playlist = HomeItem.Playlist(id = "same-id", name = "Daily mix", imageUrl = "", subtitle = "")
        val liked = playlist.copy(id = Api.HomeCache.LIKED_SONGS_ID)
        val artist = HomeItem.Artist(name = "Daily mix", imageUrl = "", id = "artist")
        val show = HomeItem.Show(id = "show", name = "Daily mix", imageUrl = "", subtitle = "", isEpisode = false)

        assertEquals(listOf("album" to "same-id", "playlist" to "same-id", "liked" to ""),
            homePrefetchTargets(listOf(album, album.copy(name = "New album title"), artist, show, playlist, liked, playlist.copy(id = ""))))
        assertEquals(listOf("album" to "other-id"), homePrefetchTargets(listOf(album.copy(id = "other-id"))))
        assertEquals(homePrefetchTargets(listOf(album)), homePrefetchTargets(listOf(album.copy(name = "a new title"))))
    }
}

@Composable
private fun PlayingProbe(uri: String, context: State<String>, observed: (Boolean) -> Unit) {
    val playing = rememberHomeCardPlaying(uri, context).value
    SideEffect { observed(playing) }
}
