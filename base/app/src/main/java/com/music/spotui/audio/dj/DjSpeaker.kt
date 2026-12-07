package com.music.spotui.audio.dj

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlin.math.max

/**
 * The DJ's voice: Android's own [TextToSpeech], the offline voice of the phone's language when it
 * has one. The music is held down through the app's own volume path for as long as the line lasts
 * ([MusicDuck]) and put back exactly where it was when the line ends — or as soon as anything
 * cancels it, which is how a skip during a line never leaves the volume down.
 *
 * Nothing here is a network call: the voice is the phone's, and no line is ever sent anywhere.
 * The engine is made on first use (or when the DJ is turned on, [warm]) and released with the app.
 */
object DjSpeaker {
    private const val TAG = "DjSpeaker"

    /** The line being said, or about to be: the disc on the player lights while this is true. */
    var speaking by mutableStateOf(false)
        private set

    /** The phone has a voice: false while it is being made, and for good if it cannot be. */
    var ready by mutableStateOf(false)
        private set

    /** Every engine callback is checked against this: a line cancelled mid-flight never ducks (or restores) a later one. */
    private var generation = 0
    private var engine: TextToSpeech? = null
    private var pending: String? = null
    private var currentId: String? = null
    private var watchdog: Runnable? = null
    private val main = Handler(Looper.getMainLooper())

    /** Makes the engine now, so the first line has no wait; [Context.getApplicationContext] is kept. */
    fun warm(context: Context) {
        if (engine != null) return
        val app = context.applicationContext
        val made = TextToSpeech(app) { status -> onInit(app, status) }
        engine = made
    }

    private fun onInit(context: Context, status: Int) {
        main.post {
            val tts = engine
            if (status != TextToSpeech.SUCCESS || tts == null) {
                Log.w(TAG, "no voice on this phone (status $status)")
                ready = false
                pending = null
                return@post
            }
            val locale = speechLocale(context)
            // The offline voice of that language, when the phone carries one: a line between songs
            // must not wait on a network, and may play where there is none.
            val offline = runCatching { tts.voices?.firstOrNull { it.locale.language == locale.language && !it.isNetworkConnectionRequired } }.getOrNull()
            runCatching { if (offline != null) tts.voice = offline else tts.language = locale }
            runCatching { tts.setSpeechRate(1.02f) }
            runCatching {
                tts.setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
            }
            tts.setOnUtteranceProgressListener(listener)
            ready = true
            pending?.let { text -> pending = null; say(text) }
        }
    }

    /** The phone's own language where the app speaks it, else the app's first language, else US English. */
    private fun speechLocale(context: Context): Locale {
        val app = context.resources.configuration.locales[0]
        val want = Locale.forLanguageTag(app.toLanguageTag())
        // A language this phone has no voice for would leave the engine silent: English catches it.
        val has = runCatching { engine?.let { it.isLanguageAvailable(want) } }.getOrNull() ?: TextToSpeech.LANG_NOT_SUPPORTED
        return if (has >= TextToSpeech.LANG_AVAILABLE) want else Locale.US
    }

    /**
     * Says [text] under the music. Returns false when there is no voice to say it with (the caller
     * then says nothing); the engine warming up still returns true — the line goes out when it is
     * ready, if nothing cancelled it meanwhile.
     */
    fun announce(context: Context, text: String): Boolean {
        if (text.isBlank()) return false
        if (engine == null) warm(context)
        if (!ready) {
            // A phone with no voice answers onInit at once; this only waits while the engine starts.
            if (engine == null) return false
            pending = text
            return true
        }
        return say(text)
    }

    private fun say(text: String): Boolean {
        val tts = engine ?: return false
        if (ready.not()) return false
        // A line already going is cut, and its duck ends with it: one voice at a time.
        cancel()
        generation++
        val id = "dj-$generation"
        currentId = id
        speaking = true
        MusicDuck.duck()
        val params = Bundle().apply { putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, id) }
        val result = runCatching { tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, id) }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            Log.w(TAG, "the voice refused the line")
            finish()
            return false
        }
        // Some engines never call onDone (an old Samsung one did): the music comes back on time anyway.
        val estimate = max(2_000L, 78L * text.length + 600L)
        val guard = Runnable { main.post { if (currentId == id) finish() } }
        watchdog = guard
        main.postDelayed(guard, estimate)
        return true
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        // Only the line that is current ends anything: a late callback of a cut line must not
        // bring the music up under the one spoken now.
        override fun onDone(utteranceId: String?) { end(utteranceId) }
        @Deprecated("The old callback some engines still use")
        override fun onError(utteranceId: String?) { end(utteranceId) }
        override fun onError(utteranceId: String?, errorCode: Int) { end(utteranceId) }
        override fun onStop(utteranceId: String?, interrupted: Boolean) { end(utteranceId) }
    }

    private fun end(utteranceId: String?) {
        main.post { if (utteranceId == null || utteranceId == currentId) finish() }
    }

    /** The line ended (said, stopped, refused, or its watchdog): the music goes back exactly as it was. */
    private fun finish() {
        watchdog?.let(main::removeCallbacks)
        watchdog = null
        currentId = null
        if (!speaking) return
        speaking = false
        MusicDuck.restore()
    }

    /** Stops the line now and puts the music back; used by a skip, a pause, the job ending, and a newer line. */
    fun cancel() {
        generation++
        pending = null
        currentId = null
        watchdog?.let(main::removeCallbacks)
        watchdog = null
        runCatching { engine?.stop() }
        if (speaking) {
            speaking = false
            MusicDuck.restore()
        }
    }

    /** The app is closing: the voice is the phone's engine, and is let go with the app. */
    fun shutdown() {
        cancel()
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
    }

    /** Whether a line may be said at all: the setting is on and the phone has a voice. */
    val available: Boolean get() = ready || engine != null
}
