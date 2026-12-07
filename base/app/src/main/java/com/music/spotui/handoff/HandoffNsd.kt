/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf
import app.myspoti.handoff.HandoffPeer
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.host.android.Logbook
import com.music.spotui.party.PartyNet
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Advertising the handoff service, and finding the other phones that advertise it, over
 * NsdManager (no permission). Both ends use [HandoffProtocol.SERVICE_TYPE], so a client finds
 * its peers without an IP typed by hand. Discovery runs only while the handoff screen is open;
 * advertising runs while the feature is on.
 */
object HandoffNsd {
    /** The devices found (main thread, newest last). */
    val devices = mutableStateListOf<HandoffPeer>()

    private val main = Handler(Looper.getMainLooper())
    private var advertiseNsd: NsdManager? = null
    private var registration: NsdManager.RegistrationListener? = null

    private var discoverNsd: NsdManager? = null
    private var listener: NsdManager.DiscoveryListener? = null
    private var users = 0
    private var selfId = ""
    private val waiting = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun advertise(context: Context, serviceName: String, port: Int, deviceId: String, deviceName: String): Boolean {
        stopAdvertising()
        val m = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return false
        val info = NsdServiceInfo().apply {
            this.serviceName = serviceName.take(60)
            serviceType = HandoffProtocol.SERVICE_TYPE
            this.port = port
            setAttribute(HandoffProtocol.TXT_DEVICE_ID, deviceId)
            setAttribute("n", deviceName)
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = log("advertised as ${info.serviceName}")
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) = log("advertising failed (error $errorCode)")
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }
        advertiseNsd = m
        registration = l
        return runCatching { m.registerService(info, NsdManager.PROTOCOL_DNS_SD, l); true }.getOrDefault(false)
    }

    fun stopAdvertising() {
        registration?.let { r -> runCatching { advertiseNsd?.unregisterService(r) } }
        registration = null
        advertiseNsd = null
    }

    /** One start wants one [stop]. Main thread. */
    fun startDiscovering(context: Context, deviceId: String) {
        selfId = deviceId
        if (users++ > 0) return
        val m = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: run { users = 0; return }
        discoverNsd = m
        look()
    }

    fun stopDiscovering() {
        if (users == 0 || --users > 0) return
        listener?.let { l -> runCatching { discoverNsd?.stopServiceDiscovery(l) } }
        listener = null
        discoverNsd = null
        waiting.clear()
        resolving = false
    }

    private fun look(attempt: Int = 0) {
        val m = discoverNsd ?: return
        devices.clear()
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = log("looking for handoff devices")
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = main.post {
                if (listener !== this) return@post
                listener = null
                if (attempt < 2) main.postDelayed({ if (users > 0 && listener == null) look(attempt + 1) }, 500)
                else users = 0
            }.let { }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceFound(info: NsdServiceInfo) = main.post { waiting.addLast(info); next() }.let { }
            override fun onServiceLost(info: NsdServiceInfo) = main.post {
                devices.removeAll { it.deviceName == info.serviceName || it.host == info.host?.hostAddress }
            }.let { }
        }
        listener = l
        runCatching { m.discoverServices(HandoffProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l) }
            .onFailure { log("discovery not available: ${it.javaClass.simpleName}"); listener = null; users = 0 }
    }

    @Suppress("DEPRECATION")
    private fun next() {
        if (resolving || listener == null) return
        val info = waiting.removeFirstOrNull() ?: return
        val m = discoverNsd ?: return
        resolving = true
        val done = { main.post { resolving = false; next() }; Unit }
        runCatching {
            m.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = done()
                override fun onServiceResolved(s: NsdServiceInfo) { found(s); done() }
            })
        }.onFailure { done() }
    }

    @Suppress("DEPRECATION")
    private fun found(s: NsdServiceInfo) {
        val all = if (Build.VERSION.SDK_INT >= 34) s.hostAddresses else listOfNotNull(s.host)
        val host = all.filterIsInstance<InetAddress>().filter { PartyNet.isPrivate(it) }
            .let { a -> a.firstOrNull { it is Inet4Address } ?: a.firstOrNull() } ?: return
        val id = s.attributes[HandoffProtocol.TXT_DEVICE_ID]?.toString(Charsets.UTF_8).orEmpty()
        if (id.isNotBlank() && id == selfId) return
        val name = s.attributes["n"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() } ?: s.serviceName
        val peer = HandoffPeer(id, name, host.hostAddress?.substringBefore('%') ?: return, s.port)
        main.post {
            devices.removeAll { it.deviceId == peer.deviceId && peer.deviceId.isNotBlank() }
            if (devices.none { it.host == peer.host && it.port == peer.port }) devices += peer
        }
    }

    private fun log(line: String) = Logbook.log("handoff: $line")
}
