package app.myspoti.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The paths every session takes: a cold start to Home, a scroll down Home, and the player opened
 * from the mini player. Run on a phone that is signed in, so Home has content:
 * ./gradlew -Pbaselineprofile :baselineprofile:connectedBenchmarkAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class StartupProfile {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun startHomeAndPlayer() = rule.collect(packageName = TARGET, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        // Home: one fling down and back, so the list's rows and covers are in the profile.
        device.findObject(By.scrollable(true))?.let { list ->
            list.fling(Direction.DOWN)
            device.waitForIdle()
            list.fling(Direction.UP)
        }
        // The full player, if a song is loaded: the mini player opens it.
        device.findObject(By.desc("Now playing"))?.click()
        device.wait(Until.hasObject(By.pkg(TARGET)), 2_000)
        device.waitForIdle()
        device.pressBack()
    }

    private companion object {
        /** The benchmark build keeps the stable app's id. */
        const val TARGET = "app.spotless.music"
    }
}
