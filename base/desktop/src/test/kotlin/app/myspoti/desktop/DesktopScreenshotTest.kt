package app.myspoti.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.myspoti.api.Album
import app.myspoti.api.AlbumRef
import app.myspoti.api.Artist
import app.myspoti.api.ArtistPage
import app.myspoti.api.ArtistRef
import app.myspoti.api.HomeFeed
import app.myspoti.api.Image
import app.myspoti.api.ItemKind
import app.myspoti.api.LibraryItem
import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.MyspotiApi
import app.myspoti.api.NowPlaying
import app.myspoti.api.Page
import app.myspoti.api.PlayerRestrictions
import app.myspoti.api.PlayerState
import app.myspoti.api.Playlist
import app.myspoti.api.Queue
import app.myspoti.api.Repeat
import app.myspoti.api.SavedTrack
import app.myspoti.api.SearchResults
import app.myspoti.api.Shelf
import app.myspoti.api.TopTrack
import app.myspoti.api.Track
import app.myspoti.extensions.Catalog
import app.myspoti.extensions.ExtensionPackage
import app.myspoti.extensions.Manifest
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.skia.EncodedImageFormat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.Proxy
import java.net.InetSocketAddress
import javax.imageio.ImageIO
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

/**
 * The window's pages drawn with no screen and no network: a made-up account (an API whose answers
 * are written here) and covers served from this computer. Writes build/screenshots/<page>-<width>.png
 * at 1280x800 and 1920x1080, to look at the layout.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DesktopScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    // A cover per address: a gradient of two colours drawn from its name.
    private val covers: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { x ->
            val bytes = coverPng(x.requestURI.path)
            x.responseHeaders.add("Content-Type", "image/png")
            x.sendResponseHeaders(200, bytes.size.toLong())
            x.responseBody.use { it.write(bytes) }
        }
        start()
    }
    private val base = "http://127.0.0.1:${covers.address.port}"

    @AfterAll
    fun stop() = covers.stop(0)

    private fun coverPng(name: String): ByteArray {
        val h = name.hashCode()
        val a = Color.getHSBColor(((h and 0xff) / 255f), 0.55f, 0.75f)
        val b = Color.getHSBColor((((h shr 8) and 0xff) / 255f), 0.65f, 0.35f)
        val img = BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            paint = GradientPaint(0f, 0f, a, 300f, 300f, b); fillRect(0, 0, 300, 300)
            color = Color(255, 255, 255, 60); fillOval(60 + (h and 63), 50 + ((h shr 6) and 63), 140, 140)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    private fun img(name: String) = listOf(Image("$base/$name.png", 300, 300))

    // --- Made-up catalogue ----------------------------------------------------------------------

    private val artistNames = listOf("Velvet Harbor", "Neon Fjords", "The Paper Comets Club", "Maru Okafor", "Lumen Drift", "Static Orchard", "Koa & The Tides", "Ivy Lanterns")
    private val artists = artistNames.mapIndexed { i, n -> ArtistRef("spotify:artist:a$i", n) }
    private val albumNames = listOf("Night Swimming", "Glass Houses", "Paper Moons", "Low Tide Static", "Summer Engines", "Quiet Machines", "After the Rain", "Gold Leaf", "Northern Lines", "Small Hours")
    private val albums = albumNames.mapIndexed { i, n ->
        Album("spotify:album:b$i", n, listOf(artists[i % artists.size]), img("album$i"), if (i % 3 == 0) "single" else "album", "20${10 + i}-03-01", 8 + i)
    }
    private val songNames = listOf(
        "Afterglow", "Paper Planes Over Lisbon", "Midnight Arcade", "Satellites", "Slow Burn", "Coastline", "Electric Garden",
        "Heavy Water", "Northern Lights (Extended Mix)", "Weightless", "Golden Hour", "City of Glass", "Echoes", "Run Away With Me",
        "Lanterns", "Static", "Blue Hour", "Driftwood", "Open Roads", "Fever Dream", "Silver Lining", "Undertow", "Wildfire", "Daybreak",
    )
    private val tracks = songNames.mapIndexed { i, n ->
        val al = albums[i % albums.size]
        Track(
            "spotify:track:t$i", n, 150_000L + i * 13_457L % 120_000L,
            if (i % 4 == 1) listOf(artists[i % artists.size], artists[(i + 3) % artists.size]) else listOf(artists[i % artists.size]),
            AlbumRef(al.uri, al.name, al.images), explicit = i % 5 == 2, uid = "u$i",
        )
    }
    private val playlists = listOf("Morning Coffee", "Deep Focus", "Late Night Drive", "Indie Mix", "Workout Energy", "Chill Vibes", "Road Trip 2026", "Rainy Day Jazz", "Discover Weekly", "Release Radar", "Throwbacks", "Sunday Slow")
        .mapIndexed { i, n -> Playlist("spotify:playlist:p$i", n, "Songs for $n", if (i % 3 == 0) "Spotify" else "alex", img("playlist$i"), 20 + i * 7) }
    private val fullArtists = artists.mapIndexed { i, a -> Artist(a.uri, a.name, img("artist$i"), followers = 120_000L * (i + 1), monthlyListeners = 2_345_678L + i * 100_000L, verified = i % 2 == 0) }

    private fun card(uri: String, kind: MediaKind, title: String, sub: String?, image: String) = MediaCard(uri, kind, title, sub, img(image))

    private val feed = HomeFeed(
        "Good evening", emptyList(),
        listOf(
            Shelf("spotify:shelf:recent", "Recently played", playlists.take(6).map { card(it.uri, MediaKind.PLAYLIST, it.name, it.description, it.uri.substringAfterLast(':').let { s -> "playlist${s.drop(1)}" }) }, 6),
            Shelf("spotify:shelf:made", "Made for you", playlists.drop(6).map { card(it.uri, MediaKind.PLAYLIST, it.name, "Your weekly mixtape of fresh music", "playlist${it.uri.substringAfterLast(":p")}") }, 6),
            Shelf("spotify:shelf:artists", "Your favourite artists", fullArtists.take(6).mapIndexed { i, a -> card(a.uri, MediaKind.ARTIST, a.name, "Artist", "artist$i") }, 6),
            Shelf("spotify:shelf:albums", "New releases", albums.take(8).mapIndexed { i, a -> card(a.uri, MediaKind.ALBUM, a.name, a.artists.first().name, "album$i") }, 8),
        ),
    )

    private val libraryItems = buildList {
        add(LibraryItem("spotify:collection:tracks", MediaKind.COLLECTION, "Liked Songs", "Playlist • 342 songs", img("liked"), true, null))
        playlists.take(6).forEachIndexed { i, p -> add(LibraryItem(p.uri, MediaKind.PLAYLIST, p.name, "Playlist • ${p.owner}", img("playlist$i"), false, null)) }
        fullArtists.take(4).forEachIndexed { i, a -> add(LibraryItem(a.uri, MediaKind.ARTIST, a.name, "Artist", img("artist$i"), false, null)) }
        albums.take(5).forEachIndexed { i, a -> add(LibraryItem(a.uri, MediaKind.ALBUM, a.name, "Album • ${a.artists.first().name}", img("album$i"), false, null)) }
    }

    private val playing = NowPlaying(ItemKind.TRACK, tracks[2].uri, "u2", tracks[2].name, tracks[2].artists, tracks[2].album, "$base/album2.png", tracks[2].durationMs)

    private val playerState = MutableStateFlow<PlayerState?>(
        PlayerState(
            item = playing, contextUri = playlists[1].uri, contextName = playlists[1].name, isPaused = false, isBuffering = false,
            positionMs = 63_000, timestampMs = System.currentTimeMillis(), speed = 0.0, shuffle = true, repeat = Repeat.CONTEXT,
            restrictions = PlayerRestrictions(),
        ),
    )
    private val queueState = MutableStateFlow<Queue?>(Queue(playing, tracks.subList(5, 8).map(::nowPlayingOf), tracks.subList(8, 14).map(::nowPlayingOf)))

    // --- The made-up API: what the pages read is answered, the rest never answers ---------------

    private val answers: Map<String, (Array<Any?>) -> Any?> = mapOf(
        "Home.feed" to { _ -> feed },
        "Playlists.mine" to { _ -> playlists },
        "Playlists.playlist" to { a -> playlists.first { it.uri == a[0] } },
        "Playlists.tracks" to { a -> if (a[1] == 0) Page(tracks, 0, tracks.size, null) else Page(emptyList<Track>(), 0, tracks.size, null) },
        "Library.items" to { _ -> Page(libraryItems, 0, libraryItems.size, null) },
        "Library.likedTracks" to { _ -> Page(tracks.map { SavedTrack(it, null) }, 0, tracks.size, null) },
        "Catalog.album" to { a -> albums.first { it.uri == a[0] } },
        "Catalog.albumTracks" to { a ->
            val al = albums.first { it.uri == a[0] }
            val list = tracks.take(al.trackCount).mapIndexed { i, t -> t.copy(uri = "spotify:track:${al.uri}-$i", artists = al.artists, album = AlbumRef(al.uri, al.name, al.images)) }
            if (a[1] == 0) Page(list, 0, list.size, null) else Page(emptyList<Track>(), 0, list.size, null)
        },
        "Catalog.artistPage" to { a ->
            val i = artists.indexOfFirst { it.uri == a[0] }.coerceAtLeast(0)
            ArtistPage(fullArtists[i], "Bio", img("artist$i"), tracks.take(10).map { TopTrack(it.copy(artists = listOf(artists[i])), 1_234_567L) }, albums.take(8), albums.drop(5), fullArtists.drop(1))
        },
        "Search.all" to { _ -> SearchResults(Page(tracks.take(6), 0, 6, null), Page(fullArtists.take(6), 0, 6, null), Page(albums.take(6), 0, 6, null), Page(playlists.take(6), 0, 6, null)) },
        "Player.getState" to { _ -> playerState },
        "Player.getQueue" to { _ -> queueState },
        "Player.volume" to { _ -> 0.7 },
        "MyspotiApi.getReady" to { _ -> MutableStateFlow(true) },
    )

    private fun <T> stub(type: Class<T>): T = type.cast(
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, m, args ->
            val a = args ?: emptyArray()
            when (m.name) {
                "toString" -> return@newProxyInstance "stub ${type.simpleName}"
                "hashCode" -> return@newProxyInstance System.identityHashCode(proxy)
                "equals" -> return@newProxyInstance proxy === a[0]
            }
            answers["${type.simpleName}.${m.name}"]?.let { return@newProxyInstance it(a) }
            if (type == MyspotiApi::class.java && m.name.startsWith("get") && m.returnType.isInterface && m.parameterCount == 0) return@newProxyInstance stub(m.returnType)
            when {
                a.lastOrNull() is Continuation<*> -> COROUTINE_SUSPENDED
                StateFlow::class.java.isAssignableFrom(m.returnType) -> MutableStateFlow(null)
                Flow::class.java.isAssignableFrom(m.returnType) -> emptyFlow<Unit>()
                m.returnType == java.lang.Boolean.TYPE -> false
                m.returnType == Integer.TYPE -> 0
                m.returnType == java.lang.Long.TYPE -> 0L
                m.returnType == java.lang.Double.TYPE -> 0.0
                else -> null
            }
        },
    )

    // --- Drawing ---------------------------------------------------------------------------------

    private fun shoot(name: String, setUp: (Model) -> Unit, hover: Offset? = null) {
        // The last one is a 3072 x 1728 screen at 200 %, as a laptop's: 1536 x 864 dp.
        for ((w, h, d) in listOf(Triple(1280, 800, 1f), Triple(1920, 1080, 1f), Triple(3072, 1728, 2f))) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val model = Model(stub(MyspotiApi::class.java), scope, null)
            setUp(model)
            val scene = ImageComposeScene(w, h, Density(d)) { Window(model) }
            try {
                var t = 0L
                // The pages read off the UI thread and the covers come from the local server: a few frames until it settles.
                repeat(40) {
                    Snapshot.sendApplyNotifications()
                    scene.render(t); t += 50_000_000L
                    Thread.sleep(40)
                }
                if (hover != null) {
                    scene.sendPointerEvent(PointerEventType.Enter, hover)
                    scene.sendPointerEvent(PointerEventType.Move, hover)
                    repeat(5) { Snapshot.sendApplyNotifications(); scene.render(t); t += 50_000_000L; Thread.sleep(20) }
                }
                Snapshot.sendApplyNotifications()
                val image = scene.render(t)
                File(out, "$name-$w.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            } finally {
                // The model's loads stopped first: one still writing while the scene is torn down
                // now and then broke Compose's teardown (a node missing from its list of rects).
                scope.cancel()
                scene.close()
            }
        }
    }

    @Composable
    private fun Window(model: Model) = DesktopWindow { App(model) }

    @Test
    fun pages() {
        shoot("home", { it.root(Screen.Home) })
        shoot("library", { it.root(Screen.Library) })
        shoot("playlist", { it.root(Screen.Collection(playlists[1].uri, playlists[1].name)) }, hover = Offset(700f, 420f))
        shoot("album", { it.root(Screen.Collection(albums[1].uri, albums[1].name)) })
        shoot("artist", { it.root(Screen.Artist(artists[0].uri, artists[0].name)) })
        shoot("search", { it.root(Screen.Search); it.searchQuery = "night" })
        shoot("queue", { it.root(Screen.Home); it.side = Side.QUEUE })
        shoot("extensions", { m ->
            m.root(Screen.Extensions)
            m.extensions.installed.add(
                app.myspoti.desktop.DesktopExtensions.Installed(
                    ExtensionPackage(Manifest(id = "io.example.lyrics", name = "Open Lyrics", version = "1.4.0", author = "someone"), "", null, ""), true,
                ),
            )
            m.extensions.store = listOf(
                DesktopExtensions.StoreEntry(Catalog.Entry("io.example.lyrics", "Open Lyrics", "1.4.0", 4, author = "someone", description = "Synced lyrics from open sources.", url = "x", sha256 = ""), "x"),
                DesktopExtensions.StoreEntry(Catalog.Entry("io.example.scrobble", "Scrobbler", "0.9.2", 2, author = "another", description = "Sends what you listen to to your scrobbling service.", url = "x", sha256 = ""), "x"),
                DesktopExtensions.StoreEntry(Catalog.Entry("io.example.stats", "Listening Stats", "2.1.0", 7, author = "third", description = "Charts of what you play most, by week and by month.", url = "x", sha256 = ""), "x"),
            )
        })
    }
}
