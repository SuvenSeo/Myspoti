package com.music.spotui.ui.recap

import android.graphics.Bitmap
import com.music.spotui.data.local.ListenHistory
import com.music.spotui.data.local.RecapPeriod
import com.music.spotui.data.local.RecapStats
import com.music.spotui.ui.components.MonthPoster
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar
import java.util.TimeZone

/**
 * The month's poster drawn on the computer from made-up listens and no network, so its layout can
 * be looked at without a phone. Run with
 * `./gradlew :app:testDebugUnitTest --tests '*RecapVisualTest*'`; the image lands in
 * app/build/outputs/recap/poster.png.
 *
 * The reel's cards are Compose and read the app's theme, which needs the app's own graph; they are
 * checked by the aggregation tests behind them and by reading, not here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class RecapVisualTest {
    private val zone = TimeZone.getTimeZone("Asia/Colombo")

    private fun at(d: Int, h: Int = 20) =
        Calendar.getInstance(zone).apply { clear(); set(2026, Calendar.DECEMBER, d, h, 0) }.timeInMillis

    private fun play(d: Int, key: String, title: String, artist: String, album: String, minutes: Long) = ListenHistory.Listen(
        at(d), key, title, artist, album, "", minutes * 60_000, ListenHistory.Source.SPOTIFY,
        listOf(artist), durationMs = minutes * 60_000, online = true,
    )

    private fun stats(): RecapStats {
        val listens = listOf(
            play(1, "k1", "Midnight City", "M83", "Hurry Up, We're Dreaming", 4),
            play(2, "k1", "Midnight City", "M83", "Hurry Up, We're Dreaming", 4),
            play(3, "k2", "Breathe Deeper", "Tame Impala", "The Slow Rush", 6),
            play(4, "k1", "Midnight City", "M83", "Hurry Up, We're Dreaming", 5),
            play(5, "k3", "Nightcall", "Kavinsky", "OutRun", 3),
            play(6, "k2", "Breathe Deeper", "Tame Impala", "The Slow Rush", 6),
            play(7, "k1", "Midnight City", "M83", "Hurry Up, We're Dreaming", 5),
            play(8, "k4", "Instant Crush", "Daft Punk", "Random Access Memories", 5),
        )
        return RecapStats.build(listens, RecapPeriod.MONTH, at(12, 21), 0, zone)
    }

    @Test fun posterIsDrawnAtItsOwnSize() {
        val app = RuntimeEnvironment.getApplication()
        val bitmap: Bitmap = MonthPoster.bitmap(stats(), app)
        val out = File("build/outputs/recap/poster.png").apply { parentFile?.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 0)
    }
}
