package com.music.spotui.ui.immersive.player

import android.content.ContentValues
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.music.spotui.data.local.LocalTrack
import com.music.spotui.data.preferences.ImmersiveGlassRefreshPref
import com.music.spotui.data.preferences.Look
import com.music.spotui.data.preferences.LookPref
import com.music.spotui.data.preferences.PlayerStyle
import com.music.spotui.data.preferences.PlayerStylePref
import com.music.spotui.di.LocalPlayer
import com.music.spotui.ui.navigation.PlayerSheet
import com.music.spotui.ui.theme.SpotuiTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A temporary, no-account verification of the released player with a licensed local MP3. */
@RunWith(AndroidJUnit4::class)
class RealAlbumPreviewTest {
    @Test fun realAlbumPlayingWithBothAppearances() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext
        fun asset(name: String) = File(app.cacheDir, name).also { file ->
            inst.context.assets.open(name).use { input -> file.outputStream().use { input.copyTo(it) } }
        }
        // Gradle removes the test app and its private directory after execution. Save this
        // scratch emulator's evidence to its own public Downloads subfolder before that happens.
        fun export(name: String, mime: String, write: (java.io.OutputStream) -> Unit) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/SonnetAlbumPreview")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = app.contentResolver
            val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            checkNotNull(resolver.openOutputStream(uri)).use(write)
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
        val audio = asset("real-track.mp3")
        val cover = asset("real-cover.jpg")
        val track = MediaMetadataRetriever().use { source ->
            source.setDataSource(audio.absolutePath)
            fun tag(key: Int) = checkNotNull(source.extractMetadata(key))
            LocalTrack(
                id = 110101L,
                uri = Uri.fromFile(audio),
                title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = tag(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = tag(MediaMetadataRetriever.METADATA_KEY_DURATION).toLong(),
                artUri = Uri.fromFile(cover),
            )
        }
        check(track.title == "Something Elated" && track.album == "Something EP" && track.artist == "Broke For Free")
        ActivityScenario.launch(ComponentActivity::class.java).use { screen ->
            screen.onActivity { activity ->
                LookPref.set(app, Look.IMMERSIVE)
                PlayerStylePref.set(app, PlayerStyle.FULL_BLEED)
                ImmersiveGlassRefreshPref.set(app, false)
                WindowCompat.setDecorFitsSystemWindows(activity.window, false)
                activity.setContent { SpotuiTheme { ImmersivePlayerOverlay(rememberNavController()) } }
                LocalPlayer.play(listOf(track), 0)
                PlayerSheet.show()
            }
            var readyAt = 0L
            repeat(50) {
                if (readyAt == 0L) {
                    SystemClock.sleep(200)
                    screen.onActivity {
                        if (LocalPlayer.playbackState() == "ready" && LocalPlayer.playWhenReady() &&
                            LocalPlayer.current()?.title == track.title) readyAt = LocalPlayer.position()
                    }
                }
            }
            assertTrue("Media3 did not play the licensed track", readyAt > 0L)
            // Allow the cover, full-screen entrance and tint to settle before capturing either arm.
            SystemClock.sleep(1800)
            fun capture(name: String) {
                val screenshot = checkNotNull(inst.uiAutomation.takeScreenshot())
                export(name, "image/png") { check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                screenshot.recycle()
            }
            var before = 0L
            screen.onActivity { before = LocalPlayer.position() }
            capture("real-album-off.png")
            screen.onActivity { ImmersiveGlassRefreshPref.set(app, true) }
            SystemClock.sleep(2000)
            capture("real-album-on.png")
            var after = 0L
            screen.onActivity {
                check(LocalPlayer.playbackState() == "ready" && LocalPlayer.playWhenReady())
                after = LocalPlayer.position()
                LocalPlayer.stop()
                PlayerSheet.close()
                ImmersiveGlassRefreshPref.set(app, false)
            }
            assertTrue("Playback must progress while switching the appearance", after - before >= 1200)
            export("real-album-proof.txt", "text/plain") {
                it.write(("${track.title} | ${track.artist} | ${track.album}\n" +
                    "Media3 ready and playing; position off=$before ms, on=$after ms\n").toByteArray())
            }
        }
    }
}
