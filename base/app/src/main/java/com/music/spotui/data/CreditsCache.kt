package com.music.spotui.data

import android.content.Context
import app.myspoti.api.ArtistRef
import app.myspoti.api.CreditRole
import app.myspoti.api.Credits
import com.music.spotui.di.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * A track's credits, kept on the phone.
 *
 * Credits never change once Spotify publishes a release, and the sheet is opened from the track
 * menu while the Web Player is busy: a second look at a song costs no round trip, and the list
 * is there offline. Spotify's role strings are localised, so only the language they were read in
 * is kept (the app's language changing empties the cache rather than showing French roles in English).
 */
object CreditsCache {
    private const val PREFS = "credits_cache"
    private const val LANGUAGE = "language"
    private const val MAX = 400
    private const val ORDER = "order"

    private val memory = object : LinkedHashMap<String, Credits>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Credits>?) = size > 200
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun app() = Graph.app

    /**
     * What is already in memory for [trackId], or null. Touches no storage, so a screen may ask it
     * as it composes: what was kept on the phone is read by [load], off the calling thread.
     */
    fun peek(trackId: String): Credits? =
        if (trackId.isBlank()) null else synchronized(memory) { memory[trackId] }

    /** [peek], else what was kept for [trackId] (null when never read, or read in another language). */
    private suspend fun kept(trackId: String): Credits? {
        peek(trackId)?.let { return it }
        if (trackId.isBlank()) return null
        val decoded = withContext(Dispatchers.IO) {
            val p = prefs(app())
            // The roles are localised: what was read in another language is not shown.
            if (p.getString(LANGUAGE, null) != com.music.spotui.extensions.Extensions.language()) null
            else p.getString("t:$trackId", null)?.let { runCatching { decode(it) }.getOrNull() }
        } ?: return null
        synchronized(memory) { memory[trackId] = decoded }
        return decoded
    }

    /** [fetch]'s answer kept for the next open; a cached one is not fetched again. */
    suspend fun load(trackId: String, fetch: suspend () -> Credits): Credits {
        kept(trackId)?.let { return it }
        val credits = fetch()
        if (trackId.isNotBlank() && credits.roles.isNotEmpty()) keep(trackId, credits)
        return credits
    }

    private suspend fun keep(trackId: String, credits: Credits) = withContext(Dispatchers.IO) {
        synchronized(memory) { memory[trackId] = credits }
        val p = prefs(app())
        val language = com.music.spotui.extensions.Extensions.language()
        val edit = p.edit()
        if (p.getString(LANGUAGE, null) != language) {
            // Roles in the old language: the whole cache goes.
            p.all.keys.filter { it.startsWith("t:") }.forEach { edit.remove(it) }
            edit.putString(LANGUAGE, language).putString(ORDER, "")
        }
        edit.putString("t:$trackId", encode(credits))
        val order = (p.getString(ORDER, "").orEmpty().split('\n').filter { it.isNotBlank() } + trackId).distinct()
        val kept = if (order.size > MAX) order.takeLast(MAX) else order
        (order - kept.toSet()).forEach { edit.remove("t:$it") }
        edit.putString(ORDER, kept.joinToString("\n")).apply()
    }

    /** Forgets everything (the language changed, or the server's roles no longer parse). */
    fun clear() {
        synchronized(memory) { memory.clear() }
        prefs(app()).edit().clear().apply()
    }

    private fun encode(credits: Credits): String = JSONArray().apply {
        credits.roles.forEach { role ->
            put(JSONArray().put(role.role).put(JSONArray().apply {
                role.artists.forEach { a -> put(JSONArray().put(a.name).put(a.uri)) }
            }))
        }
    }.toString()

    private fun decode(text: String): Credits {
        val roles = mutableListOf<CreditRole>()
        val arr = JSONArray(text)
        for (i in 0 until arr.length()) {
            val row = arr.getJSONArray(i)
            val people = row.getJSONArray(1)
            roles += CreditRole(
                row.getString(0),
                (0 until people.length()).map { j ->
                    val a = people.getJSONArray(j)
                    ArtistRef(a.optString(1, ""), a.getString(0))
                },
            )
        }
        return Credits(roles)
    }
}
