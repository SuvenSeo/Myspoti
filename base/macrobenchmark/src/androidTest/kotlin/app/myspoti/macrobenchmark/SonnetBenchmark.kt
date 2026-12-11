package app.myspoti.macrobenchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMacrobenchmarkApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMacrobenchmarkApi::class)
@RunWith(AndroidJUnit4::class)
class SonnetBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    private val target: String
        get() = (InstrumentationRegistry.getArguments().getString("sonnetPackage")
            ?: "app.spotless.music.beta.dev").also {
            require(it == "app.spotless.music.beta.dev" || it == "app.spotless.music")
        }

    @Test fun coldLaunch() = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Ignore(),
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }

    @Test fun homeScroll() = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Ignore(),
        iterations = 10,
        setupBlock = {
            startActivityAndWait()
            val home = checkNotNull(device.wait(Until.findObject(By.res(HOME)), 20_000)) {
                "Open Immersive Home with a populated test feed before running this benchmark."
            }
            // Restore one end of the same long feed outside the measured window.
            home.setGestureMargin(device.displayWidth / 12)
            check(home.fling(androidx.test.uiautomator.Direction.UP, 5_000) || home.isScrollable)
            device.waitForIdle()
        },
    ) {
        val home = checkNotNull(device.findObject(By.res(HOME)))
        val bounds = home.visibleBounds
        val x = bounds.centerX()
        val low = bounds.top + bounds.height() * 7 / 10
        val high = bounds.top + bounds.height() * 3 / 10
        repeat(3) {
            check(device.swipe(x, low, x, high, 24))
            check(device.swipe(x, high, x, low, 24))
        }
    }

    private companion object {
        const val HOME = "sonnet_home_scroll"
    }
}
