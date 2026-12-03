package app.myspoti.spotify

import app.myspoti.api.ServerColors
import kotlinx.serialization.json.JsonElement

/**
 * Spotify's two colour calls, read into [ServerColors]. `fetchExtractedColors` (page headers)
 * gives three hexes; `getDynamicColorsByUris` (now-playing) gives a full palette per contrast
 * level, from which the background base of the dark and the light variant are the two colours a
 * page paints itself with. Both answer in the order they were asked.
 */
internal object SpotifyColors {
    /** `fetchExtractedColors`: `data.extractedColors[]` with `colorDark|colorLight|colorRaw.hex`. */
    fun extracted(json: JsonElement): List<ServerColors> =
        (json.list("data.extractedColors").ifEmpty { json.list("extractedColors") }).map { c ->
            ServerColors(
                dark = hex(c.str("colorDark.hex")),
                light = hex(c.str("colorLight.hex")),
                raw = hex(c.str("colorRaw.hex")),
            )
        }

    /**
     * `getDynamicColorsByUris`: `data.dynamicColors[]`, each with a `bestFit` and a `dark` and
     * `light` variant whose `highContrast.backgroundBase` (else `backgroundBase`) is the page's
     * colour. The RGB objects are 0..255 ints plus an alpha.
     */
    fun dynamic(json: JsonElement): List<ServerColors> {
        val list = (json.list("data.dynamicColors").ifEmpty { json.list("dynamicColors") })
        return list.map { c ->
            ServerColors(
                dark = background(c.obj("dark")),
                light = background(c.obj("light")),
                raw = background(c.obj("dark")) ?: background(c.obj("light")),
                bestFit = c.str("bestFit"),
            )
        }
    }

    private fun background(variant: kotlinx.serialization.json.JsonObject?): String? =
        rgb(variant?.obj("highContrast.backgroundBase") ?: variant?.obj("backgroundBase"))

    private fun rgb(obj: kotlinx.serialization.json.JsonObject?): String? {
        val r = obj?.int("red") ?: return null
        val g = obj.int("green") ?: return null
        val b = obj.int("blue") ?: return null
        return hex("#%02x%02x%02x".format(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255)))
    }

    private val HEX = Regex("^#[0-9a-fA-F]{6}$")

    /** A colour as `#rrggbb`, lower case; anything else (an empty string, `"transparent"`) is none. */
    fun hex(v: String?): String? = v?.trim()?.takeIf { HEX.matches(it) }?.lowercase()
}
