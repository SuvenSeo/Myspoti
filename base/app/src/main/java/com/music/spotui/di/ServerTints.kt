package com.music.spotui.di

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import java.util.Collections

/**
 * A cover's two tint colours. [first] carries white text and icons (the player's gradient, the
 * mini player); [second] is the page's own background tint.
 */
data class Tint(val first: Color, val second: Color)

/**
 * The tints the server gives, for every place the app tints by a cover.
 *
 * The Web Player asks Spotify for a cover's colours (`fetchExtractedColors`, and the now-playing
 * palette of `getDynamicColorsByUris`) instead of reading the image itself, and so does this app
 * now: the extractor knows what the page will look like under a dark theme, where a local sample
 * can pick a pale yellow that white text vanishes on. The local palette in [Palette] is the
 * fallback, used only when the call fails (offline, the page not ready) or is still on its way:
 * the cover is drawn at once with the local colour and repainted when the server's arrives, so a
 * slow answer never leaves a screen uncoloured.
 */
object ServerTints {
    private const val CAPACITY = 200

    private val cache = Collections.synchronizedMap(object : LinkedHashMap<String, Tint>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Tint>?) = size > CAPACITY
    })

    /** Addresses the server said it has no colours for: the local palette is final, never re-asked. */
    private val failed = Collections.synchronizedSet(mutableSetOf<String>())
    private val inFlight = Collections.synchronizedSet(mutableSetOf<String>())

    private val main = Handler(Looper.getMainLooper())
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun cached(imageUrl: String): Tint? = imageUrl.takeIf { it.isNotBlank() }?.let { cache[it] }

    /** What the local palette should settle for: the server has already answered with nothing. */
    fun known(imageUrl: String): Boolean = cache.containsKey(imageUrl) || failed.contains(imageUrl)

    /**
     * [imageUrl]'s colours from the server, asked once. [onResult] runs on the main thread with
     * the tint, or null when the call failed (then [known] is true and the local colour stands).
     */
    fun request(imageUrl: String, onResult: (Tint?) -> Unit) {
        if (imageUrl.isBlank()) { onResult(null); return }
        cache[imageUrl]?.let { onResult(it); return }
        if (failed.contains(imageUrl)) { onResult(null); return }
        if (!inFlight.add(imageUrl)) { onResult(null); return }
        scope.launch {
            val tint = runCatching { fetch(imageUrl) }.getOrNull()
            inFlight.remove(imageUrl)
            if (tint == null) failed += imageUrl else cache[imageUrl] = tint
            main.post { onResult(tint) }
        }
    }

    /** Forgets everything (a signed-out account's colours are not another's). */
    fun clear() {
        cache.clear(); failed.clear()
    }

    private suspend fun fetch(imageUrl: String): Tint? {
        val colors = app.myspoti.host.android.MyspotiRuntime.api.extras.colors(listOf(imageUrl)).firstOrNull() ?: return null
        // The header's dark sample is what a dark page paints behind its title; the now-playing
        // palette's dark background is deeper. Either one is a colour white text reads on.
        val first = hex(colors.dark) ?: hex(colors.raw) ?: hex(colors.light) ?: return null
        val second = hex(colors.raw) ?: hex(colors.light) ?: first
        return Tint(Palette.readableUnderWhite(first), second)
    }

    private fun hex(v: String?): Color? = v?.removePrefix("#")?.takeIf { it.length == 6 }
        ?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }
}

/**
 * Who wins a tint: the server's colour or the one read from the cover locally.
 *
 * The local colour paints first (a screen never waits), and the server's replaces it whenever it
 * arrives. A failed call settles on the local one; a local read that lands after the server's is
 * dropped. Pure, so the fallback path is tested without a network or a WebView.
 */
internal class TintResolver {
    private var settled = false

    /** The server answered (null: it failed). Returns the colour to paint, if any. */
    fun onServer(color: Color?): Color? {
        settled = true
        if (color == null) return null
        return color
    }

    /** The local read finished. Returns the colour to paint, or null when the server already won. */
    fun onLocal(color: Color?): Color? = if (settled) null else color

    /** Nothing more will arrive: what is painted stays. */
    val isSettled: Boolean get() = settled
}
