// Adapted from SimpMusic's DesktopFrameGovernor (https://github.com/maxrave-dev/SimpMusic), GPL-3.0.
package app.myspoti.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.awaitApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.awt.AWTEvent
import java.awt.EventQueue
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.ComponentEvent
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.nanoseconds

/**
 * How often the window may draw. Vsync caps every frame at the screen's rate; what it does not do
 * is stop drawing out of sight, nor slow the animations that never end:
 *  - the window has focus: as fast as vsync lets it;
 *  - on screen without focus: those animations at [UNFOCUSED_FPS];
 *  - minimized or hidden: they wait, and the window's content is hidden so nothing draws at all
 *    (a minimized window still counts as shown, and went on drawing at full speed).
 *
 * Compose asks the [InfiniteAnimationPolicy] of the composition's context before every frame of an
 * animation that never ends; every window takes its context from [governedApplication].
 */
object FrameGovernor : InfiniteAnimationPolicy {
    private const val UNFOCUSED_FPS = 30
    private const val NANOS_PER_SECOND = 1_000_000_000L

    private sealed interface Mode {
        /** [frameIntervalNanos] 0: no pacing of our own, vsync caps it. */
        data class OnScreen(val frameIntervalNanos: Long) : Mode
        data object OffScreen : Mode
    }

    // On screen and unfocused until the first window event says otherwise: a missed event costs
    // 30 fps, where starting off screen would freeze every animation.
    private val mode = MutableStateFlow<Mode>(Mode.OnScreen(NANOS_PER_SECOND / UNFOCUSED_FPS))

    /** False while no window of the app is on screen: the player's own clocks may slow down. */
    val onScreen: Boolean get() = mode.value != Mode.OffScreen

    override suspend fun <R> onInfiniteOperation(block: suspend () -> R): R {
        val interval = mode.filterIsInstance<Mode.OnScreen>().first().frameIntervalNanos
        // A grid every animation shares, so they all land in one frame instead of each asking for its own.
        if (interval > 0) delay((interval - System.nanoTime() % interval).nanoseconds)
        return block()
    }

    /** Before the first window opens: it learns about windows from their AWT events. */
    fun install() {
        Toolkit.getDefaultToolkit().addAWTEventListener(
            { event ->
                if (event.source is Window && event.id != ComponentEvent.COMPONENT_RESIZED) EventQueue.invokeLater(::update)
            },
            AWTEvent.WINDOW_EVENT_MASK or AWTEvent.WINDOW_STATE_EVENT_MASK or AWTEvent.WINDOW_FOCUS_EVENT_MASK or AWTEvent.COMPONENT_EVENT_MASK,
        )
    }

    private fun update() {
        val anyOnScreen = Window.getWindows().any { w -> w.isShowing && !(w is Frame && (w.extendedState and Frame.ICONIFIED) != 0) }
        val active = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        mode.value = when {
            !anyOnScreen -> Mode.OffScreen
            active != null -> Mode.OnScreen(0L)
            else -> Mode.OnScreen(NANOS_PER_SECOND / UNFOCUSED_FPS)
        }
        // Skiko stops drawing a window only once its layer is not showing, and AWT counts a
        // minimized frame as showing: hiding the content while minimized skips every frame.
        for (window in Window.getWindows()) {
            if (window !is ComposeWindow) continue
            val minimized = (window.extendedState and Frame.ICONIFIED) != 0
            if (window.contentPane.isVisible == minimized) window.contentPane.isVisible = !minimized
        }
    }
}

/** `application`, with every window it opens paced by [FrameGovernor]. */
fun governedApplication(content: @Composable ApplicationScope.() -> Unit) {
    FrameGovernor.install()
    runBlocking(FrameGovernor) { awaitApplication(content = content) }
    exitProcess(0)
}
