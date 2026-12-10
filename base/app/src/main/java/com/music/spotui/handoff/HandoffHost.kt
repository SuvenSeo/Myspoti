/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.myspoti.handoff.HandoffAction
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.handoff.HandoffQueueItem
import app.myspoti.handoff.HandoffResumePoint
import app.myspoti.handoff.HandoffSession
import com.music.spotui.data.preferences.HandoffPref
import com.music.spotui.party.PartyNet

/**
 * The handoff on this phone: the session, its HTTP listener and its mDNS advert, alive only while
 * the feature is on. The screen owns the switch; [sync] re-arms it when the screen opens after the
 * preference was left on.
 */
object HandoffHost {
    private val main = Handler(Looper.getMainLooper())

    val session: HandoffSession by lazy { HandoffSession(HandoffPref.deviceId, HandoffPref.deviceName) }

    var running by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var port by mutableIntStateOf(HandoffProtocol.DEFAULT_PORT)
        private set
    var code by mutableStateOf("")
        private set
    /** The other phone's name while it owns playback here ("playing on <device>"). */
    var remoteOwner by mutableStateOf("")
        private set
    var nowTitle by mutableStateOf("")
        private set
    var nowArtist by mutableStateOf("")
        private set

    private var server: HandoffServer? = null

    /** Re-arms the listener if the user left the feature on. Main thread. */
    fun sync(context: Context) {
        if (HandoffPref.on && !running) start(context)
    }

    fun setEnabled(context: Context, on: Boolean) {
        HandoffPref.set(context, on)
        if (on) start(context) else stop()
    }

    @Synchronized
    fun start(context: Context): Boolean {
        if (server != null) return true
        session.setEnabled(true)
        val address = PartyNet.lanAddress()
        if (address == null) {
            error = "no-network"
            running = false
            return false
        }
        val s = HandoffServer(session, ::publishNow, ::paired, ::takenOver, ::applyControl)
        s.listen(address, HandoffProtocol.DEFAULT_PORT)
        server = s
        port = s.port
        code = session.code
        running = true
        error = null
        remoteOwner = ""
        HandoffNsd.advertise(
            context,
            "Spotless ${HandoffPref.deviceName}",
            s.port,
            HandoffPref.deviceId,
            HandoffPref.deviceName,
        )
        publishNow()
        return true
    }

    @Synchronized
    fun stop() {
        server?.stop()
        server = null
        HandoffNsd.stopAdvertising()
        session.setEnabled(false)
        running = false
        code = ""
        remoteOwner = ""
        error = null
    }

    fun refreshCode() {
        session.newCode()
        code = session.code
    }

    /** Writes what is playing now as the resume point the other device will receive. */
    fun publishNow(): HandoffResumePoint {
        val point = HandoffRuntime.resumePoint()
        session.publish(point)
        nowTitle = point.title
        nowArtist = point.artist
        return point
    }

    /** Keeps the card honest: the published song, and an owner token that has expired. */
    fun tick() {
        if (!running) return
        if (session.isRemote) {
            session.snapshot()
            if (!session.isRemote) remoteOwner = ""
        }
        if (!session.isRemote) publishNow()
    }

    /** Bring the music back from the other device. */
    fun takeBack() {
        if (!session.isRemote) return
        session.takeBack()
        remoteOwner = ""
        HandoffRuntime.play()
        publishNow()
    }

    private fun paired() = main.post { code = session.code }

    private fun takenOver() {
        HandoffRuntime.pause()
        main.post { remoteOwner = session.ownerDeviceName }
    }

    private fun applyControl(action: HandoffAction, positionMs: Long?, queue: List<HandoffQueueItem>) {
        when (action) {
            HandoffAction.PAUSE -> HandoffRuntime.pause()
            HandoffAction.PLAY -> HandoffRuntime.play()
            HandoffAction.SEEK -> positionMs?.let { HandoffRuntime.seek(it) }
            HandoffAction.QUEUE -> HandoffRuntime.queue(queue)
        }
    }
}
