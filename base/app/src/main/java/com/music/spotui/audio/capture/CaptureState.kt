package com.music.spotui.audio.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the capture is running, as the screens and the self-test read it. The session itself
 * lives in the service ([CaptureService]); this holder is the one place both sides look, and it is
 * cleared when the service is destroyed so a dead session is never drawn from.
 */
object CaptureState {
    sealed interface Phase {
        /** Nothing has been started (or everything was released). */
        object Idle : Phase

        /** Consent was given and the recorder is being built. */
        object Starting : Phase

        /** Sound is being captured since [sinceMillis] (elapsed real time). */
        data class Running(val sinceMillis: Long) : Phase

        /** The capture ended; [verdict] says why, for the self-test and for the live status line. */
        data class Ended(val verdict: CaptureVerdict) : Phase
    }

    private val _phase = MutableStateFlow<Phase>(Phase.Idle)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    @Volatile
    var session: CaptureSession? = null
        private set

    val running: Boolean get() = _phase.value is Phase.Running

    internal fun starting() {
        _phase.value = Phase.Starting
    }

    internal fun running(session: CaptureSession) {
        this.session = session
        _phase.value = Phase.Running(android.os.SystemClock.elapsedRealtime())
    }

    internal fun ended(verdict: CaptureVerdict) {
        session = null
        _phase.value = Phase.Ended(verdict)
    }

    internal fun idle() {
        session = null
        _phase.value = Phase.Idle
    }
}
