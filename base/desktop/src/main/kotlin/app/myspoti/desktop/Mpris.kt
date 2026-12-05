package app.myspoti.desktop

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.Channels
import java.nio.channels.SocketChannel

/**
 * What plays, told to the Linux desktop as an MPRIS player (`org.mpris.MediaPlayer2.myspoti` on
 * the session bus): the media keys, the panel's player and the lock screen show the song and send
 * play, pause, next, previous and seek back; what reads the session (a chat app's "listening to"
 * status) has the title, artists, album, cover, length, position and the song's address. Written
 * straight on the bus's socket (the D-Bus wire format, little-endian), with no library: a few
 * messages each way. Nothing happens off Linux or without a session bus.
 */
class Mpris(private val controls: Controls) : AutoCloseable {
    /** What the bus asks the app to do. */
    interface Controls {
        fun playPause(); fun play(); fun pause(); fun next(); fun previous()
        fun seekBy(deltaUs: Long); fun seekTo(positionUs: Long)
        fun positionUs(): Long
    }

    /** The song shown ([title] empty: nothing). */
    data class Track(val id: String, val title: String, val artists: List<String>, val album: String, val lengthUs: Long, val artUrl: String?, val url: String? = null)

    @Volatile private var track: Track? = null
    @Volatile private var status = "Stopped"
    private var channel: SocketChannel? = null
    private var serial = 0
    private val writeLock = Any()

    /** Connects and takes the name; false off Linux or with no session bus. */
    fun start(): Boolean = runCatching {
        val path = sessionBusPath() ?: return false
        val ch = SocketChannel.open(StandardProtocolFamily.UNIX).apply { connect(UnixDomainSocketAddress.of(path)) }
        channel = ch
        val input = DataInputStream(Channels.newInputStream(ch).buffered())
        val out = Channels.newOutputStream(ch)
        // Authentication: who we are, as the bus sees our socket (EXTERNAL, by uid).
        out.write(0)
        out.write("AUTH EXTERNAL ${uid().toString().encodeToByteArray().joinToString("") { "%02x".format(it) }}\r\n".encodeToByteArray())
        out.flush()
        val answer = readLine(input)
        if (!answer.startsWith("OK")) return false
        out.write("BEGIN\r\n".encodeToByteArray()); out.flush()
        call("/org/freedesktop/DBus", "org.freedesktop.DBus", "Hello", "org.freedesktop.DBus", "", byteArrayOf())
        call("/org/freedesktop/DBus", "org.freedesktop.DBus", "RequestName", "org.freedesktop.DBus", "su",
            Writer().apply { string(NAME); uint32(4) }.bytes())
        Thread({ runCatching { while (true) handle(read(input)) } }, "mpris").apply { isDaemon = true }.start()
        true
    }.getOrDefault(false)

    /** Tells the desktop the song and whether it plays. */
    fun update(track: Track?, playing: Boolean, buffering: Boolean = false) {
        val newStatus = when { track == null -> "Stopped"; playing || buffering -> "Playing"; else -> "Paused" }
        val changed = track != this.track || newStatus != status
        this.track = track; status = newStatus
        if (changed) signalChanged(listOf("PlaybackStatus", "Metadata", "CanGoNext", "CanGoPrevious", "CanPlay", "CanPause", "CanSeek"))
    }

    /** A jump the desktop should know of (its own position moves on with the playback status). */
    fun seeked(positionUs: Long) = runCatching {
        send(SIGNAL, OBJECT, PLAYER, "Seeked", null, "x", Writer().apply { int64(positionUs) }.bytes())
    }

    override fun close() { runCatching { channel?.close() } }

    // --- The bus --------------------------------------------------------------------------------

    private class Message(val type: Int, val serial: Int, val path: String?, val iface: String?, val member: String?, val sender: String?, val signature: String, val body: ByteArray)

    private fun handle(m: Message) {
        if (m.type != METHOD_CALL) return
        val r = Reader(m.body)
        fun reply(signature: String = "", body: ByteArray = byteArrayOf()) = send(METHOD_RETURN, null, null, null, m.sender, signature, body, replyTo = m.serial)
        fun error(name: String) = send(ERROR, null, null, null, m.sender, "s", Writer().apply { string(name) }.bytes(), replyTo = m.serial, errorName = name)
        when ("${m.iface}.${m.member}") {
            "org.freedesktop.DBus.Peer.Ping" -> reply()
            "org.freedesktop.DBus.Introspectable.Introspect" -> reply("s", Writer().apply { string(INTROSPECTION) }.bytes())
            "org.freedesktop.DBus.Properties.Get" -> {
                val iface = r.string(); val name = r.string()
                val w = Writer(); if (!variant(w, iface, name)) return error("org.freedesktop.DBus.Error.UnknownProperty")
                reply("v", w.bytes())
            }
            "org.freedesktop.DBus.Properties.GetAll" -> reply("a{sv}", Writer().apply { properties(this, r.string()) }.bytes())
            "org.freedesktop.DBus.Properties.Set" -> error("org.freedesktop.DBus.Error.PropertyReadOnly")
            "$ROOT.Raise", "$ROOT.Quit" -> reply()
            "$PLAYER.PlayPause" -> { controls.playPause(); reply() }
            "$PLAYER.Play" -> { controls.play(); reply() }
            "$PLAYER.Pause", "$PLAYER.Stop" -> { controls.pause(); reply() }
            "$PLAYER.Next" -> { controls.next(); reply() }
            "$PLAYER.Previous" -> { controls.previous(); reply() }
            "$PLAYER.Seek" -> { controls.seekBy(r.int64()); reply() }
            // A position for another song than this one is stale (the spec's rule): passed over.
            "$PLAYER.SetPosition" -> { val id = r.string(); val at = r.int64(); if (track?.let(::trackPath) == id && at >= 0) controls.seekTo(at); reply() }
            "$PLAYER.OpenUri" -> error("org.freedesktop.DBus.Error.NotSupported")
            else -> error("org.freedesktop.DBus.Error.UnknownMethod")
        }
    }

    private fun names(iface: String) = when (iface) {
        ROOT -> listOf("Identity", "DesktopEntry", "CanQuit", "CanRaise", "HasTrackList", "SupportedUriSchemes", "SupportedMimeTypes")
        PLAYER -> listOf("PlaybackStatus", "Rate", "MinimumRate", "MaximumRate", "Metadata", "Position", "Volume",
            "CanGoNext", "CanGoPrevious", "CanPlay", "CanPause", "CanSeek", "CanControl")
        else -> emptyList()
    }

    private fun properties(w: Writer, iface: String, only: List<String> = names(iface)) = w.array(8) {
        for (n in only) { w.align(8); w.string(n); variant(w, iface, n) }
    }

    /** The property [name] of [iface] as a variant; false when there is none. */
    private fun variant(w: Writer, iface: String, name: String): Boolean {
        val t = track
        when ("$iface.$name") {
            "$ROOT.Identity" -> w.variant("s") { string(S.appName) }
            "$ROOT.DesktopEntry" -> w.variant("s") { string("myspoti") }
            "$ROOT.CanQuit", "$ROOT.CanRaise", "$ROOT.HasTrackList" -> w.variant("b") { bool(false) }
            "$ROOT.SupportedUriSchemes", "$ROOT.SupportedMimeTypes" -> w.variant("as") { array(4) {} }
            "$PLAYER.PlaybackStatus" -> w.variant("s") { string(status) }
            "$PLAYER.Rate", "$PLAYER.MinimumRate", "$PLAYER.MaximumRate", "$PLAYER.Volume" -> w.variant("d") { double(1.0) }
            "$PLAYER.Position" -> w.variant("x") { int64(runCatching { controls.positionUs() }.getOrDefault(0)) }
            "$PLAYER.CanGoNext", "$PLAYER.CanGoPrevious", "$PLAYER.CanPlay", "$PLAYER.CanPause", "$PLAYER.CanSeek" -> w.variant("b") { bool(t != null) }
            "$PLAYER.CanControl" -> w.variant("b") { bool(true) }
            "$PLAYER.Metadata" -> w.variant("a{sv}") {
                array(8) {
                    if (t != null) {
                        align(8); string("mpris:trackid"); variant("o") { string(trackPath(t)) }
                        align(8); string("mpris:length"); variant("x") { int64(t.lengthUs) }
                        align(8); string("xesam:title"); variant("s") { string(t.title) }
                        align(8); string("xesam:artist"); variant("as") { array(4) { t.artists.forEach { string(it) } } }
                        align(8); string("xesam:album"); variant("s") { string(t.album) }
                        t.artUrl?.let { align(8); string("mpris:artUrl"); variant("s") { string(it) } }
                        t.url?.let { align(8); string("xesam:url"); variant("s") { string(it) } }
                    }
                }
            }
            else -> return false
        }
        return true
    }

    private fun trackPath(t: Track) = "/app/myspoti/track/" + t.id.filter { it.isLetterOrDigit() }.ifEmpty { "none" }

    private fun signalChanged(props: List<String>) = runCatching {
        val w = Writer().apply { string(PLAYER); properties(this, PLAYER, props); array(4) {} }
        send(SIGNAL, OBJECT, "org.freedesktop.DBus.Properties", "PropertiesChanged", null, "sa{sv}as", w.bytes())
    }

    private fun call(path: String, iface: String, member: String, destination: String, signature: String, body: ByteArray) =
        send(METHOD_CALL, path, iface, member, destination, signature, body)

    private fun send(type: Int, path: String?, iface: String?, member: String?, destination: String?, signature: String, body: ByteArray,
                     replyTo: Int? = null, errorName: String? = null) {
        val ch = channel ?: return
        synchronized(writeLock) {
            val h = Writer()
            // No flags: the bus's replies to our two calls come back and are passed over.
            h.byte('l'.code); h.byte(type); h.byte(0)
            h.byte(1); h.uint32(body.size); h.uint32(++serial)
            h.array(8) {
                fun field(code: Int, sig: String, value: Writer.() -> Unit) { align(8); byte(code); variant(sig, value) }
                path?.let { field(1, "o") { string(it) } }
                iface?.let { field(2, "s") { string(it) } }
                member?.let { field(3, "s") { string(it) } }
                errorName?.let { field(4, "s") { string(it) } }
                replyTo?.let { field(5, "u") { uint32(it) } }
                destination?.let { field(6, "s") { string(it) } }
                if (signature.isNotEmpty()) field(8, "g") { signature(signature) }
            }
            h.align(8)
            val frame = h.bytes() + body
            val buf = ByteBuffer.wrap(frame)
            while (buf.hasRemaining()) ch.write(buf)
        }
    }

    private fun read(input: DataInputStream): Message {
        val fixed = ByteArray(16).also(input::readFully)
        val b = ByteBuffer.wrap(fixed).order(ByteOrder.LITTLE_ENDIAN)
        require(fixed[0] == 'l'.code.toByte()) { "big-endian message" }
        val type = fixed[1].toInt()
        val bodyLength = b.getInt(4); val serial = b.getInt(8); val fieldsLength = b.getInt(12)
        val fields = ByteArray(fieldsLength).also(input::readFully)
        val pad = (8 - (16 + fieldsLength) % 8) % 8
        input.skipNBytes(pad.toLong())
        val body = ByteArray(bodyLength).also(input::readFully)
        // The header fields: the whole header (with the 16 fixed bytes) sets the alignment.
        val r = Reader(fixed + fields, start = 16)
        var path: String? = null; var iface: String? = null; var member: String? = null; var sender: String? = null; var signature = ""
        while (r.pos < 16 + fieldsLength) {
            r.align(8)
            if (r.pos >= 16 + fieldsLength) break
            val code = r.byte()
            val sig = r.signature()
            val value: Any = when (sig) { "s", "o" -> r.string(); "g" -> r.signature(); "u" -> r.uint32(); else -> error("header field $sig") }
            when (code) { 1 -> path = value as String; 2 -> iface = value as String; 3 -> member = value as String; 7 -> sender = value as String; 8 -> signature = value as String }
        }
        return Message(type, serial, path, iface, member, sender, signature, body)
    }

    private fun readLine(input: DataInputStream): String {
        val sb = StringBuilder()
        while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) sb.append(c.toChar()) }
        return sb.toString()
    }

    /** The D-Bus format, little-endian, each value at its alignment from the message's start. */
    private class Writer {
        private val out = ByteArrayOutputStream()
        fun bytes(): ByteArray = out.toByteArray()
        fun align(n: Int) { while (out.size() % n != 0) out.write(0) }
        fun byte(v: Int) = out.write(v)
        fun uint32(v: Int) { align(4); out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()) }
        fun int64(v: Long) { align(8); out.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array()) }
        fun double(v: Double) { align(8); out.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(v).array()) }
        fun bool(v: Boolean) = uint32(if (v) 1 else 0)
        fun string(v: String) { val b = v.encodeToByteArray(); uint32(b.size); out.write(b); out.write(0) }
        fun signature(v: String) { val b = v.encodeToByteArray(); out.write(b.size); out.write(b); out.write(0) }
        fun variant(sig: String, value: Writer.() -> Unit) { signature(sig); value() }
        /** An array whose elements align to [elementAlign]; its length counts from its first element. */
        fun array(elementAlign: Int, elements: Writer.() -> Unit) {
            uint32(0)
            val at = out.size() - 4
            align(elementAlign)
            val start = out.size()
            elements()
            val length = out.size() - start
            val all = out.toByteArray()
            ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN).putInt(at, length)
            out.reset(); out.write(all)
        }
    }

    private class Reader(private val b: ByteArray, start: Int = 0) {
        var pos = start
        private val buf = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        fun align(n: Int) { while (pos % n != 0) pos++ }
        fun byte(): Int = b[pos++].toInt() and 0xff
        fun uint32(): Int { align(4); return buf.getInt(pos).also { pos += 4 } }
        fun int64(): Long { align(8); return buf.getLong(pos).also { pos += 8 } }
        fun string(): String { val n = uint32(); return String(b, pos, n, Charsets.UTF_8).also { pos += n + 1 } }
        fun signature(): String { val n = byte(); return String(b, pos, n, Charsets.UTF_8).also { pos += n + 1 } }
    }

    companion object {
        const val NAME = "org.mpris.MediaPlayer2.myspoti"
        private const val OBJECT = "/org/mpris/MediaPlayer2"
        private const val ROOT = "org.mpris.MediaPlayer2"
        private const val PLAYER = "org.mpris.MediaPlayer2.Player"
        private const val METHOD_CALL = 1; private const val METHOD_RETURN = 2; private const val ERROR = 3; private const val SIGNAL = 4

        /** The session bus's socket: `unix:path=…` of DBUS_SESSION_BUS_ADDRESS, else the usual one of the user. */
        fun sessionBusPath(env: (String) -> String? = System::getenv): String? {
            val address = env("DBUS_SESSION_BUS_ADDRESS")
            address?.split(';')?.firstNotNullOfOrNull { a ->
                a.takeIf { it.startsWith("unix:") }?.removePrefix("unix:")?.split(',')?.firstOrNull { it.startsWith("path=") }?.removePrefix("path=")
            }?.let { return it }
            return env("XDG_RUNTIME_DIR")?.let { File(it, "bus") }?.takeIf { it.exists() }?.path
        }

        private fun uid(): Long = runCatching {
            File("/proc/self/status").readLines().first { it.startsWith("Uid:") }.split(Regex("\\s+"))[1].toLong()
        }.getOrDefault(1000)

        private val INTROSPECTION = """<!DOCTYPE node PUBLIC "-//freedesktop//DTD D-BUS Object Introspection 1.0//EN" "http://www.freedesktop.org/standards/dbus/1.0/introspect.dtd">
<node><interface name="org.mpris.MediaPlayer2"><method name="Raise"/><method name="Quit"/>
<property name="Identity" type="s" access="read"/><property name="DesktopEntry" type="s" access="read"/><property name="CanQuit" type="b" access="read"/>
<property name="CanRaise" type="b" access="read"/><property name="HasTrackList" type="b" access="read"/>
<property name="SupportedUriSchemes" type="as" access="read"/><property name="SupportedMimeTypes" type="as" access="read"/></interface>
<interface name="org.mpris.MediaPlayer2.Player"><method name="Next"/><method name="Previous"/><method name="Pause"/><method name="PlayPause"/>
<method name="Stop"/><method name="Play"/><method name="Seek"><arg direction="in" name="Offset" type="x"/></method>
<method name="SetPosition"><arg direction="in" name="TrackId" type="o"/><arg direction="in" name="Position" type="x"/></method>
<method name="OpenUri"><arg direction="in" name="Uri" type="s"/></method><signal name="Seeked"><arg name="Position" type="x"/></signal>
<property name="PlaybackStatus" type="s" access="read"/><property name="Rate" type="d" access="read"/><property name="Metadata" type="a{sv}" access="read"/>
<property name="Volume" type="d" access="read"/><property name="Position" type="x" access="read"/><property name="MinimumRate" type="d" access="read"/>
<property name="MaximumRate" type="d" access="read"/><property name="CanGoNext" type="b" access="read"/><property name="CanGoPrevious" type="b" access="read"/>
<property name="CanPlay" type="b" access="read"/><property name="CanPause" type="b" access="read"/><property name="CanSeek" type="b" access="read"/>
<property name="CanControl" type="b" access="read"/></interface>
<interface name="org.freedesktop.DBus.Properties"><method name="Get"><arg direction="in" type="s"/><arg direction="in" type="s"/><arg direction="out" type="v"/></method>
<method name="GetAll"><arg direction="in" type="s"/><arg direction="out" type="a{sv}"/></method>
<signal name="PropertiesChanged"><arg type="s"/><arg type="a{sv}"/><arg type="as"/></signal></interface></node>"""
    }
}
