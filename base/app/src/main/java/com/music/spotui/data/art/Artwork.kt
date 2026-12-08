package com.music.spotui.data.art

import android.util.Log
import com.music.spotui.data.DataSaver
import com.music.spotui.data.writeTextSafely
import com.music.spotui.di.Graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** [a] and [b] as the same name: case, accents, punctuation and spacing do not count. */
private fun same(a: String, b: String): Boolean =
    a.isNotBlank() && b.isNotBlank() && normalized(a) == normalized(b)

/**
 * Whether [theirs] (Apple's or Deezer's credit line) is [ours]: equal, or the credited artist on
 * our side - the first of "A, B & C" - named in theirs.
 */
private fun artistMatches(theirs: String, ours: String): Boolean {
    if (same(theirs, ours)) return true
    val primary = normalized(ours.split(',', '&').first())
    return primary.isNotBlank() && normalized(theirs).contains(primary)
}

/**
 * A catalogue name reduced to what identifies it: no case, accents or punctuation. "(Explicit)"
 * and "(Clean)" name the same artwork and come off; "(Deluxe)", "(Remix)" and the like often do
 * not, and stay on so the two albums do not match.
 */
private fun normalized(name: String): String {
    val plain = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
    return plain.replace(Regex(" (explicit|clean)$"), "")
}

/**
 * The sleeve, at the largest size anyone publishes for that recording.
 *
 * Spotify's own image list stops at 640 px - its CDN holds 64, 300 and 640 of one image id and
 * nothing above (measured) - which on a 1080 px screen drawn taller than 2000 px is an upscale
 * that shows. Apple's catalogue serves the same album at up to 3000-4000 px, Deezer's up to 1920,
 * and the Cover Art Archive whatever was scanned into it; so a song's cover is looked up once, by
 * recording, and the biggest one kept.
 *
 * A track only ever gets art of its own recording: the ISRC when Spotify knows one, else a title,
 * artist and album that all match exactly. A wrong cover is worse than a soft one, so a lookup
 * that is not sure finds nothing and the cover the app already had stays.
 */
object Artwork {
    private const val TAG = "Artwork"

    /**
     * The size every list, queue, widget and the lock screen asks for. Spotify's own ceiling is
     * 640, so this loses nothing against the worst case and turns an Apple master into a
     * ~20 KB request.
     */
    const val LIST_PX = 640

    /** One recording to find a sleeve for. */
    data class Lookup(val id: String, val title: String, val artist: String, val album: String) {
        /** What a result is kept under: the track, else the three names as they are written. */
        val key: String
            get() = if (id.isNotBlank()) "t:$id"
            else "n:" + normalized(title) + "|" + normalized(artist) + "|" + normalized(album)
    }

    /** [lookup] for a song, or null when there is too little to look it up by. */
    fun lookup(id: String, title: String, artist: String, album: String): Lookup? {
        val name = title.trim()
        if (name.isBlank() || artist.isBlank()) return null
        return Lookup(id.trim(), name, artist.trim(), album.trim())
    }

    /**
     * Whether a catalogue row is this recording: its title and album as written, and our artist
     * named in its credit line. The one rule every lookup goes through, so a remix single or a
     * same-named song by someone else can never stand in for the track.
     */
    fun matches(lookup: Lookup, title: String, artist: String, album: String): Boolean =
        same(title, lookup.title) && (lookup.album.isBlank() || same(album, lookup.album)) &&
            artistMatches(artist, lookup.artist)

    /** The sleeve to draw now: the biggest size of [url], or the one found for [lookup] before. */
    fun cover(lookup: Lookup?, url: String): String {
        val base = larger(url)
        if (lookup == null) return base
        val known = cached(lookup.key) ?: return base
        return known.ifBlank { base }
    }

    // ── The biggest size of a url ──

    // Apple names the size in the path and answers the master whatever is asked for, up to 10000
    // (11000 is refused as an invalid parameter); Deezer's CDN refuses to go above 1920 (403 at
    // 1921); the Cover Art Archive keeps the original upload beside its -250/-500/-1200 copies.
    private val APPLE_SIZE = Regex("/\\d+x\\d+bb\\.(jpg|jpeg|png)$", RegexOption.IGNORE_CASE)
    private val DEEZER_SIZE = Regex("/\\d+x\\d+-000000-80-0-0\\.jpg$")
    private val ARCHIVE_THUMB = Regex("-\\d+\\.jpg$")
    private const val APPLE_FULL = "/10000x10000bb.jpg"
    private const val DEEZER_FULL = "/1920x1920-000000-80-0-0.jpg"

    /**
     * [url] at the biggest size its CDN serves: Spotify's 640 px cover, Apple's master (the path
     * asks for more than exists and the server gives what the label uploaded), Deezer's 1920, the
     * Cover Art Archive's original. Anything else, a file of the device included, as it is.
     */
    fun larger(url: String): String {
        if (url.isBlank()) return url
        val spotify = app.myspoti.host.android.Covers.large(url)
        if (spotify != url) return spotify
        return when {
            url.contains("mzstatic.com/image/thumb/") -> url.replace(APPLE_SIZE, APPLE_FULL)
            url.contains("dzcdn.net/images/cover/") -> url.replace(DEEZER_SIZE, DEEZER_FULL)
            url.contains("coverartarchive.org/") -> url.replace(ARCHIVE_THUMB, ".jpg")
            else -> url
        }
    }

    /**
     * [url] at [px] on the same CDNs [larger] knows: the size the *lists* should ask for.
     *
     * A row, a queue line, a widget and the lock screen draw the same URL as the player, and
     * [larger] would hand them the master (up to 10000 px, 1-3 MB for an mzstatic file) where
     * 640 is already more than a 72 dp thumbnail or a 160 px widget can show. Glide downsamples
     * the decode either way; what this saves is the download, the JPEG decode and the disk
     * cache, which at master sizes holds a hundred covers instead of thousands.
     */
    fun thumb(url: String, px: Int): String {
        if (url.isBlank()) return url
        return when {
            url.contains("mzstatic.com/image/thumb/") -> url.replace(APPLE_SIZE, "/${px}x${px}bb.jpg")
            url.contains("dzcdn.net/images/cover/") -> url.replace(DEEZER_SIZE, "/${px}x${px}-000000-80-0-0.jpg")
            url.contains("coverartarchive.org/") -> url.replace(ARCHIVE_THUMB, "-$px.jpg")
            else -> url
        }
    }

    // ── The lookup, once per track ──

    /**
     * The largest sleeve for [lookup], asked of the catalogues and kept: null when nothing bigger
     * than [from] is known, when the lookup failed, or while the data saver is on. Suspends on IO.
     * A second call for the same track finds the first still running and does not ask again.
     */
    suspend fun resolve(lookup: Lookup, from: String): String? {
        cached(lookup.key)?.let { return it.ifBlank { null } }
        if (DataSaver.active) return null
        if (!running.add(lookup.key)) return null
        return try {
            // One slow catalogue may not hold the sleeve open: whatever has not answered by the
            // budget leaves the app's own cover in place, which is what was drawn anyway.
            val found = withTimeoutOrNull(BUDGET_MS) {
                lookups.withPermit { withContext(Dispatchers.IO) { search(lookup) } }
            }
            remember(lookup.key, found.orEmpty())
            if (found == null) Log.d(TAG, "${lookup.title}: no bigger art than ${larger(from)}")
            else Log.d(TAG, "${lookup.title}: art $found")
            found
        } catch (e: Exception) {
            Log.d(TAG, "${lookup.title}: art lookup failed: $e")
            null
        } finally {
            running.remove(lookup.key)
        }
    }

    /**
     * The biggest of what the catalogues know: Apple's, unless its master turns out smaller than
     * Deezer's; then the exact recording by ISRC; then a strict name match; then the archive.
     */
    private suspend fun search(lookup: Lookup): String? = supervisorScope {
        // The catalogues do not depend on each other, so they are asked together: one round trip
        // on a fast link and, on a slow one, the answer of whichever replied instead of four
        // waits in a row. Awaiting them in preference order below costs nothing extra — an async
        // that already finished is returned at once.
        val apple = async { runCatching { apple(lookup) }.getOrNull() }
        val byName = async { runCatching { deezerByName(lookup) }.getOrNull() }
        val isrc = async { runCatching { isrcOf(lookup) }.getOrNull() }
        val byIsrc = async {
            val i = withTimeoutOrNull(ISRC_WAIT_MS) { isrc.await() } ?: return@async null
            runCatching { deezerByIsrc(i) }.getOrNull()
        }

        val appleUrl = apple.await()
        if (appleUrl != null) {
            // Apple's master is whatever the label uploaded: some are 600 px, less than Deezer's
            // 1000, so the size in the file decides rather than the catalogue it came from.
            val width = widthOf(appleUrl)
            Log.d(TAG, "${lookup.title}: Apple ${width ?: "?"}px")
            if (width == null || width >= 1000) return@supervisorScope appleUrl
        }
        byIsrc.await()?.let { found ->
            Log.d(TAG, "${lookup.title}: Deezer by ISRC")
            return@supervisorScope found
        }
        byName.await()?.let { return@supervisorScope it }
        val i = withTimeoutOrNull(ISRC_WAIT_MS) { isrc.await() } ?: return@supervisorScope null
        coverArtArchive(i, lookup.album)
    }

    /** Spotify's ISRC for the track (one request through the Web Player's metadata), when it knows one. */
    private suspend fun isrcOf(lookup: Lookup): String? {
        if (lookup.id.isBlank()) return null
        return runCatching {
            app.myspoti.host.android.MyspotiRuntime.api.catalog.isrc("spotify:track:${lookup.id}")
        }.getOrNull()?.takeIf { it.isNotBlank() }?.uppercase()
    }

    // ── Apple (the iTunes catalogue: the art the Music app itself shows) ──

    /**
     * The song of exactly this title, artist and album, at the master size. Apple's search is
     * loose ("Blinding Lights" finds the remix single first), so every name has to match.
     */
    private fun apple(lookup: Lookup): String? {
        if (lookup.album.isBlank()) return null
        val term = URLEncoder.encode("${lookup.artist} ${lookup.title}", "UTF-8")
        val hits = getJson("https://itunes.apple.com/search?term=$term&entity=song&limit=15")
            ?.optJSONArray("results") ?: return null
        for (i in 0 until hits.length()) {
            val row = hits.optJSONObject(i) ?: continue
            val title = row.optString("trackName")
            val album = row.optString("collectionName")
            if (!matches(lookup, title, row.optString("artistName"), album)) continue
            val art = row.optString("artworkUrl100")
            if (art.isNotBlank()) return larger(art)
        }
        return null
    }

    // ── Deezer (by ISRC, which names the recording exactly, else by its names) ──

    private fun deezerByIsrc(isrc: String): String? {
        val o = getJson("https://api.deezer.com/track/isrc:$isrc") ?: return null
        if (o.has("error")) return null
        return deezerCover(o.optJSONObject("album"))
    }

    private fun deezerByName(lookup: Lookup): String? {
        if (lookup.album.isBlank()) return null
        val query = URLEncoder.encode("${lookup.artist} ${lookup.title}", "UTF-8")
        val hits = getJson("https://api.deezer.com/search?q=$query&limit=15")?.optJSONArray("data") ?: return null
        for (i in 0 until hits.length()) {
            val row = hits.optJSONObject(i) ?: continue
            val album = row.optJSONObject("album") ?: continue
            val artist = row.optJSONObject("artist")?.optString("name").orEmpty()
            if (!matches(lookup, row.optString("title"), artist, album.optString("title"))) continue
            deezerCover(album)?.let { return it }
        }
        return null
    }

    /** [album]'s cover at the largest size Deezer's CDN serves for it. */
    private fun deezerCover(album: JSONObject?): String? {
        album ?: return null
        val md5 = album.optString("md5_image")
        if (md5.isNotBlank()) return "https://cdn-images.dzcdn.net/images/cover/$md5$DEEZER_FULL"
        return album.optString("cover_xl").takeIf { it.isNotBlank() }?.let(::larger)
    }

    // ── Cover Art Archive (MusicBrainz's front scans: last, as users make them and sizes vary) ──

    /**
     * The front scan of the release this ISRC plays on - of the release titled [album] when there
     * is one - but only when the file behind it really is a large cover: a release with no art, or
     * a 250 px photo of a jewel case, must not replace a cover the app already has.
     */
    private fun coverArtArchive(isrc: String, album: String): String? {
        val hits = getJson("https://musicbrainz.org/ws/2/recording/?query=isrc:$isrc&fmt=json&limit=3")
            ?.optJSONArray("recordings") ?: return null
        for (i in 0 until hits.length()) {
            val releases = hits.optJSONObject(i)?.optJSONArray("releases") ?: continue
            val found = (0 until releases.length()).mapNotNull { releases.optJSONObject(it) }
            val pick = found.firstOrNull { same(it.optString("title"), album) } ?: found.firstOrNull() ?: continue
            val mbid = pick.optString("id")
            if (mbid.isBlank()) continue
            val url = "https://coverartarchive.org/release/$mbid/front-1200"
            val width = widthOf(url)
            Log.d(TAG, "Cover Art Archive $mbid: ${width?.let { "${it}px" } ?: "no art"}")
            if (width != null && width >= 800) return url
        }
        return null
    }

    // ── The size a url really has ──

    /**
     * The width of the JPEG at [url], read from its first 4 KB: a JPEG's frame header sits before
     * its image data. Null when nothing answers or it is not a JPEG. Cheaper than the whole cover,
     * and it is what stops a 600 px Apple master from winning over a larger Deezer one.
     */
    private fun widthOf(url: String): Int? {
        val head = getBytes(url, 4 * 1024, ranged = true) ?: return null
        if (head.size < 4 || head[0] != 0xFF.toByte() || head[1] != 0xD8.toByte()) return null
        var i = 2
        while (i + 9 < head.size) {
            if (head[i] != 0xFF.toByte()) { i++; continue }
            val marker = head[i + 1].toInt() and 0xFF
            if (marker == 0xC0 || marker == 0xC1 || marker == 0xC2) {
                return ((head[i + 7].toInt() and 0xFF) shl 8) or (head[i + 8].toInt() and 0xFF)
            }
            if (marker == 0xD8 || marker == 0xD9 || marker in 0xD0..0xD7) { i += 2; continue }
            val length = ((head[i + 2].toInt() and 0xFF) shl 8) or (head[i + 3].toInt() and 0xFF)
            if (length < 2) return null
            i += 2 + length
        }
        return null
    }

    // ── The cache: one answer per track, kept on disk ──

    /** How long a lookup may take in all: what is not found by then leaves the cover the app has. */
    private const val BUDGET_MS = 6_000L
    /** How long the ISRC read may take before the lookups that need it go on without it. */
    private const val ISRC_WAIT_MS = 2_500L
    /** Lookups in flight at once: a screenful of sleeves must not starve the screen's own calls. */
    private val lookups = Semaphore(3)

    private const val FILE = "artwork_lookup.json"
    /** Tracks remembered before the least recently used are dropped: ~90 bytes each, under 1 MB. */
    private const val MAX_ENTRIES = 2000
    /** Answers found or not, by [Lookup.key]; "" for "looked up, nothing better". Access-ordered: LRU. */
    private val entries = object : LinkedHashMap<String, String>(MAX_ENTRIES, 0.75f, true) {}
    private var loaded = false
    private val running = ConcurrentHashMap.newKeySet<String>()
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val file: File by lazy { File(Graph.app.filesDir, FILE) }

    /** The answer kept for [key]: a url, "" when looked up with nothing better, null when never asked. */
    private fun cached(key: String): String? = synchronized(entries) {
        load()
        entries[key]
    }

    private fun remember(key: String, url: String) {
        synchronized(entries) {
            load()
            entries[key] = url
            while (entries.size > MAX_ENTRIES) entries.remove(entries.keys.first())
        }
        // The whole cache is written as one document, and [resolve] asks for it from a screen's
        // effect, on the main thread: the document is made on [io] like it is written there. One
        // task at a time and in the order asked, each of the cache as it is then: the last one
        // written holds every answer, as before.
        io.launch {
            runCatching {
                val text = synchronized(entries) {
                    val o = JSONObject()
                    entries.forEach { (k, v) -> o.put(k, v) }
                    o.toString()
                }
                writeTextSafely(file, text, sync = false)
            }
        }
    }

    /**
     * Reads the cache on the app's IO thread at start-up. [cover] asks for it as a list is mapped,
     * on the main thread: without this the first list after a launch read and parsed the whole file
     * there. A read that has not landed yet is still done by [cached], so nothing is ever skipped.
     */
    fun warm() { io.launch { synchronized(entries) { load() } } }

    private fun load() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!file.exists()) return
            val o = JSONObject(file.readText())
            o.keys().forEach { entries[it] = o.optString(it) }
        }.onFailure { Log.d(TAG, "artwork cache unreadable: $it") }
    }

    // ── HTTP ──

    private fun getJson(spec: String): JSONObject? {
        val body = getBytes(spec, 256 * 1024) ?: return null
        return runCatching { JSONObject(String(body, Charsets.UTF_8)) }.getOrNull()
    }

    /** Up to [limit] bytes of [spec], following redirects; null on any answer but 2xx. */
    private fun getBytes(spec: String, limit: Int, ranged: Boolean = false): ByteArray? {
        DataSaver.check()
        val conn = (URL(spec).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("User-Agent", UA)
            if (ranged) setRequestProperty("Range", "bytes=0-${limit - 1}")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                val buffer = ByteArray(limit)
                var read = 0
                while (read < limit) {
                    val n = input.read(buffer, read, limit - read)
                    if (n <= 0) break
                    read += n
                }
                buffer.copyOf(read)
            }
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private const val UA = "Myspoti/1.0 (album art)"
}
