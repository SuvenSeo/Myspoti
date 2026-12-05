package app.myspoti.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.myspoti.api.Image as ApiImage
import app.myspoti.api.best
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Covers, read once and kept decoded at the size they are shown, up to [BUDGET_BYTES] in all (the
 * least recently shown go first). A 640 px cover shown in a 40 dp row is shrunk once, off the UI
 * thread, rather than scaled down by the GPU on every frame it is drawn, and a screenful of rows
 * holds a few hundred kilobytes instead of tens of megabytes.
 */
object Images {
    /** The window's pixels per dp (DesktopWindow sets it): a cover is asked at the pixels it fills, not its dp. */
    @Volatile var density: Float = 1f
    private const val BUDGET_BYTES = 48L * 1024 * 1024
    private val http = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    /** A handful at a time: a page of covers asked at once took every connection and the UI's turn with it. */
    private val gate = Semaphore(6)
    private var held = 0L
    private val cache = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {}
    /** The encoded files, so the same cover at another size is not fetched again. */
    private val files = object : LinkedHashMap<String, ByteArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?) = size > 300
    }

    private fun bytesOf(b: ImageBitmap) = b.width.toLong() * b.height * 4

    /** The sizes a cover is kept at: a few steps, so close sizes share one copy. */
    private fun bucket(px: Int): Int = when {
        px <= 0 -> 0
        px <= 64 -> 64
        px <= 128 -> 128
        px <= 256 -> 256
        px <= 512 -> 512
        else -> 0
    }

    private fun key(url: String, px: Int) = "${bucket(px)}|$url"

    fun cached(url: String, px: Int = 0): ImageBitmap? = synchronized(cache) { cache[key(url, px)] }

    /** The cover at [url], at least [px] pixels on its longer side (0: as it is). */
    suspend fun load(url: String, px: Int = 0): ImageBitmap? {
        val k = key(url, px)
        synchronized(cache) { cache[k] }?.let { return it }
        val bitmap = gate.withPermit {
            synchronized(cache) { cache[k] } ?: withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = synchronized(files) { files[url] } ?: http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        if (!r.isSuccessful) null else r.body.bytes()
                    }?.also { synchronized(files) { files[url] = it } } ?: return@runCatching null
                    decode(bytes, bucket(px))
                }.getOrNull()
            }
        } ?: return null
        synchronized(cache) {
            if (cache.put(k, bitmap) == null) held += bytesOf(bitmap)
            val it = cache.entries.iterator()
            while (held > BUDGET_BYTES && it.hasNext()) { val e = it.next(); if (e.key == k) continue; held -= bytesOf(e.value); it.remove() }
        }
        return bitmap
    }

    /**
     * [bytes] decoded here (off the UI thread) into pixels and, when much larger than [target]
     * pixels, shrunk to it with good filtering. Never handed on still encoded: Skia decodes an image
     * made from its file lazily, at its first draw, which is on the render thread in the middle of a
     * scroll (a 300 px cover shown at 256 px went that way, one JPEG decode per row coming in).
     */
    private fun decode(bytes: ByteArray, target: Int): ImageBitmap {
        val image = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        val longer = maxOf(image.width, image.height)
        if (target == 0 || longer <= target * 5 / 4) {
            val raster = org.jetbrains.skia.Bitmap.makeFromImage(image)
            image.close()
            raster.setImmutable()
            return raster.asComposeImageBitmap()
        }
        val scale = target.toFloat() / longer
        val w = (image.width * scale).toInt().coerceAtLeast(1)
        val h = (image.height * scale).toInt().coerceAtLeast(1)
        val bitmap = org.jetbrains.skia.Bitmap()
        bitmap.allocN32Pixels(w, h)
        val pixmap = bitmap.peekPixels() ?: return image.toComposeImageBitmap()
        image.scalePixels(pixmap, org.jetbrains.skia.SamplingMode.CATMULL_ROM, false)
        bitmap.setImmutable()
        image.close()
        return bitmap.asComposeImageBitmap()
    }
}

/**
 * The variant of [images] to show at [size]: the smallest one wide enough for its pixels (a 200 dp
 * cover on a 200 % screen wants 400 px; asked in dp it took the 300 px one and showed it blurred),
 * never the full cover for a row.
 */
fun List<ApiImage>.urlFor(size: Dp): String? = best((size.value * Images.density * 0.9f).toInt())?.url

@Composable
fun Cover(url: String?, size: Dp, round: Boolean = false, modifier: Modifier = Modifier, corner: Dp? = null) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState(url?.let { Images.cached(it, px) }, url, px) { value = url?.let { Images.cached(it, px) ?: Images.load(it, px) } }
    val shape = if (round) CircleShape else RoundedCornerShape(corner ?: if (size > 120.dp) 10.dp else 6.dp)
    Box(modifier.size(size).clip(shape).background(Theme.imagePlaceholder), contentAlignment = androidx.compose.ui.Alignment.Center) {
        val b = bitmap
        // No cover (none given, or not read): a note, as the phone shows it, rather than an empty square.
        if (b == null) Icon(Glyph.NOTE, size * 0.36f, tint = Theme.disabled)
        else Image(b, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
    }
}
