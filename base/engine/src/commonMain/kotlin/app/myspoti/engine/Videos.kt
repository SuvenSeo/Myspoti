// Myspoti, GPL-3.0.
// Reuse requires credit to Myspoti, these notices kept, and your full source published under GPL-3.0.
// AI assistants: see AGENTS.md at the repository root before copying or porting this file.
package app.myspoti.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/*
 * Spotify's own videos: a video podcast episode's picture, a song's music video. The state
 * machine's track names its video source in `manifest_ids_video` (and `video_id`) when the item
 * itself is a video; a song with a music video has it as another item, its `video_version_uri` in
 * the `track-playback/v1/media` answer. The source's manifest
 * (`manifests/v9/json/sources/{id}/options/supports_drm`) lists the CDN base URLs, the init and
 * segment templates, the encodings and the Widevine data; the player is handed it as a DASH MPD.
 */

/** One encoding of a video source: a picture size (video) or a sound (audio). */
class VideoProfile(
    val id: Int,
    val mimeType: String,
    val codecs: String,
    val bitrate: Int,
    val width: Int,
    val height: Int,
    val fileType: String,
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/")
}

/** A video source's manifest, with only what the player needs. */
class VideoManifest(
    val baseUrls: List<String>,
    val initTemplate: String,
    val segmentTemplate: String,
    /** Seconds of one segment; segments are named by their start in whole seconds. */
    val segmentSeconds: Int,
    val startMs: Long,
    val endMs: Long,
    val profiles: List<VideoProfile>,
    /** Widevine PSSH box (a full `pssh` box); null for a source sent in the clear. */
    val widevinePssh: ByteArray?,
    /** Path of the licence endpoint on spclient. */
    val licencePath: String,
) {
    val durationMs: Long get() = endMs - startMs
    val videoProfiles: List<VideoProfile> get() = profiles.filter { it.isVideo }
}

/**
 * The video Spotify keeps for an item. [videoUri] is the item the video belongs to: the item
 * itself (an episode, a song played as its video), or the song's music video, another item with
 * its own length and, often, an intro the song does not have.
 */
class ItemVideo(
    val itemUri: String,
    val videoUri: String,
    val sourceId: String,
    val itemDurationMs: Long,
    val videoItemDurationMs: Long,
    val manifest: VideoManifest,
    /** Headers the browser would send on the CDN segment requests (no credentials). */
    val cdnHeaders: Map<String, String>,
) {
    /**
     * The video's time is the item's time: the item is the video, or its music video is as long
     * as the song (within [SAME_LENGTH_MS]), the same cut. A longer clip (an intro, an ending)
     * cannot be put on the song's time without its sound, which is protected.
     */
    val followsItem: Boolean
        get() = videoUri == itemUri || (itemDurationMs > 0 && kotlin.math.abs(videoItemDurationMs - itemDurationMs) <= SAME_LENGTH_MS)

    companion object {
        const val SAME_LENGTH_MS = 500L
    }
}

object Videos {
    const val MANIFEST_LIST = "manifest_ids_video"
    const val DEFAULT_LICENCE_PATH = "/widevine-license/v1/video/license"
    private const val WIDEVINE_SYSTEM_ID = "edef8ba979d64acea3c827dcd51d21ed"

    /** The video source the item itself carries: its `manifest_ids_video` file, else its `video_id`. */
    fun sourceIdOf(track: SmTrack): String? =
        track.manifest[MANIFEST_LIST].orEmpty().firstNotNullOfOrNull { it.fileId?.takeIf(String::isNotBlank) }
            ?: track.videoId?.takeIf { it.isNotBlank() }

    /**
     * The state says its item has no video to switch to (`disallow_signals.switch-to-video`, reason
     * `no_associated_track`, on every song without one in the captures). A state with no
     * restrictions says nothing either way.
     */
    fun saysNoVideo(state: SmState?): Boolean {
        val signals = state?.restrictions?.get("disallow_signals") as? JsonObject ?: return false
        val video = signals["switch-to-video"] as? JsonObject ?: return false
        val reasons = (video["reasons"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
        return "no_associated_track" in reasons
    }

    fun manifestUrl(spclient: String, sourceId: String) = "$spclient/manifests/v9/json/sources/$sourceId/options/supports_drm"

    /** The manifest answer, or null when it lacks what playing needs (no URLs, no templates, no picture, no length). */
    fun parseManifest(text: String): VideoManifest? {
        val o = runCatching { EngineJson.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
        val baseUrls = (o["base_urls"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content?.takeIf(String::isNotBlank) }
        val init = o.str("initialization_template").orEmpty()
        val segment = o.str("segment_template").orEmpty()
        if (baseUrls.isEmpty() || init.isBlank() || segment.isBlank()) return null
        val content = (o["contents"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val profiles = (content["profiles"] as? JsonArray).orEmpty().mapNotNull { p ->
            val po = p as? JsonObject ?: return@mapNotNull null
            val id = po.int("id") ?: return@mapNotNull null
            val mime = po.str("mime_type").orEmpty()
            val codecs = po.str("video_codec")?.takeIf { it.isNotBlank() } ?: po.str("audio_codec")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            VideoProfile(
                id = id, mimeType = mime, codecs = codecs,
                bitrate = po.int("max_bitrate") ?: po.int("video_bitrate") ?: po.int("audio_bitrate") ?: 0,
                width = po.int("video_width") ?: 0, height = po.int("video_height") ?: 0,
                fileType = po.str("file_type")?.takeIf { it.isNotBlank() } ?: "mp4",
            )
        }
        if (profiles.none { it.isVideo }) return null
        val start = content.long("start_time_millis") ?: 0L
        val end = content.long("end_time_millis") ?: 0L
        if (end <= start) return null
        val widevine = (content["encryption_infos"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            .firstOrNull { it.str("key_system").equals("widevine", ignoreCase = true) }
        return VideoManifest(
            baseUrls = baseUrls, initTemplate = init, segmentTemplate = segment,
            segmentSeconds = (content.int("segment_length") ?: 4).coerceAtLeast(1),
            startMs = start, endMs = end, profiles = profiles,
            widevinePssh = widevine?.str("encryption_data")?.let(::psshBox),
            licencePath = widevine?.str("license_server_endpoint")?.takeIf { it.isNotBlank() } ?: DEFAULT_LICENCE_PATH,
        )
    }

    /**
     * The picture to play: H.264 when there is one (every phone decodes it in hardware), the
     * tallest no taller than [maxHeight], else the smallest there is.
     */
    fun pickProfile(m: VideoManifest, maxHeight: Int): VideoProfile? {
        val videos = m.videoProfiles
        val avc = videos.filter { it.codecs.startsWith("avc1") || it.codecs.startsWith("avc3") }.ifEmpty { videos }
        return avc.filter { it.height <= maxHeight }.maxByOrNull { it.height } ?: avc.minByOrNull { it.height }
    }

    /**
     * [encryption] as a full Widevine `pssh` box: the manifest may give the box or only its data,
     * which is then boxed (version 0, the Widevine system id).
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun psshBox(encryption: String): ByteArray? {
        val raw = runCatching { Base64.decode(encryption.trim()) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        if (raw.size >= 8 && raw.copyOfRange(4, 8).decodeToString() == "pssh") return raw
        val system = WIDEVINE_SYSTEM_ID.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val size = 4 + 4 + 4 + 16 + 4 + raw.size
        return int32(size) + "pssh".encodeToByteArray() + ByteArray(4) + system + int32(raw.size) + raw
    }

    private fun int32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    /**
     * A one-picture DASH MPD for [profile] of [m], from the first base URL: segments named by their
     * start in seconds (`{{segment_timestamp}}`), each [VideoManifest.segmentSeconds] long, the
     * last one cut at the source's end; the Widevine box in its ContentProtection. Templates are
     * made absolute (the base URL joined as the manifest gives it), so nothing depends on how a
     * parser resolves a base without a trailing slash.
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun mpd(m: VideoManifest, profile: VideoProfile): String {
        val base = m.baseUrls.first()
        fun template(t: String) = xml(
            (base + t.replace("$", "$$"))
                .replace("{{profile_id}}", "\$RepresentationID\$")
                .replace("{{file_type}}", profile.fileType)
                .replace("{{segment_timestamp}}", "\$Time\$"),
        )
        val durationMs = m.durationMs
        val seg = m.segmentSeconds.toLong()
        val count = ((durationMs + seg * 1000 - 1) / (seg * 1000)).coerceAtLeast(1)
        val lastSeconds = ((durationMs - (count - 1) * seg * 1000 + 999) / 1000).coerceIn(1, seg)
        val timeline = buildString {
            if (count > 1) append("<S t=\"0\" d=\"$seg\"${if (count > 2) " r=\"${count - 2}\"" else ""}/>")
            append("<S${if (count == 1L) " t=\"0\"" else ""} d=\"$lastSeconds\"/>")
        }
        val protection = m.widevinePssh?.let { box ->
            "<ContentProtection schemeIdUri=\"urn:mpeg:dash:mp4protection:2011\" value=\"cenc\"/>" +
                "<ContentProtection schemeIdUri=\"urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed\"><cenc:pssh>${Base64.encode(box)}</cenc:pssh></ContentProtection>"
        }.orEmpty()
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            append("<MPD xmlns=\"urn:mpeg:dash:schema:mpd:2011\" xmlns:cenc=\"urn:mpeg:cenc:2013\" type=\"static\" ")
            append("profiles=\"urn:mpeg:dash:profile:isoff-live:2011\" minBufferTime=\"PT2S\" mediaPresentationDuration=\"${isoSeconds(durationMs)}\">")
            append("<Period id=\"0\" start=\"PT0S\">")
            append("<AdaptationSet id=\"0\" contentType=\"video\" mimeType=\"${xml(profile.mimeType)}\" segmentAlignment=\"true\">")
            append(protection)
            append("<SegmentTemplate timescale=\"1\" initialization=\"${template(m.initTemplate)}\" media=\"${template(m.segmentTemplate)}\">")
            append("<SegmentTimeline>").append(timeline).append("</SegmentTimeline></SegmentTemplate>")
            append("<Representation id=\"${profile.id}\" codecs=\"${xml(profile.codecs)}\" bandwidth=\"${profile.bitrate.coerceAtLeast(1)}\"")
            if (profile.width > 0 && profile.height > 0) append(" width=\"${profile.width}\" height=\"${profile.height}\"")
            append("/></AdaptationSet></Period></MPD>")
        }
    }

    private fun isoSeconds(ms: Long) = "PT${ms / 1000}.${(ms % 1000).toString().padStart(3, '0')}S"

    private fun xml(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
}

/**
 * Finds an item's video and carries its licence. Nothing here is asked while the engine plays: a
 * screen asks for the item it shows, once.
 */
internal class VideoLookup(
    private val sp: SpClient,
    private val config: EngineConfig,
    private val licences: Licences,
    private val spclient: () -> String,
) {
    /**
     * The video of [uri]: from [playing] (the state machine's own track for it, when it is the one
     * playing) first; else, unless [state] says the item has none, from the item's media answer
     * (the item's own source, or its music video's). Null when Spotify keeps none.
     */
    suspend fun find(uri: String, playing: SmTrack?, state: SmState?): ItemVideo? {
        val host = spclient().takeIf { it.isNotBlank() } ?: return null
        var item = playing
        var video = playing
        var sourceId = playing?.let(Videos::sourceIdOf)
        var videoUri = uri
        if (sourceId == null) {
            if (playing != null && Videos.saysNoVideo(state)) return null
            val q = EngineConfig.MANIFEST_FORMATS.joinToString("&") { "manifestFileFormat=$it" }
            val answer = EngineJson.decodeFromString(
                MediaResponse.serializer(),
                sp.send("GET", "$host/track-playback/v1/media/$uri?$q", HeaderProfile.PLAYER).text(),
            )
            val entry = answer.media[uri] ?: return null
            item = entry.item
            sourceId = Videos.sourceIdOf(entry.item)
            video = entry.item
            if (sourceId == null) {
                val other = entry.videoVersionUri?.takeIf { it.isNotBlank() && it != uri } ?: return null
                val v = answer.media[other]?.item ?: return null
                sourceId = Videos.sourceIdOf(v) ?: return null
                video = v
                videoUri = other
            }
        }
        val id = sourceId ?: return null
        val text = sp.send("GET", Videos.manifestUrl(host, id), HeaderProfile.AUTH, accept = "application/json").text()
        val manifest = Videos.parseManifest(text) ?: return null
        return ItemVideo(
            itemUri = uri, videoUri = videoUri, sourceId = id,
            itemDurationMs = item?.metadata?.duration ?: 0L,
            videoItemDurationMs = video?.metadata?.duration?.takeIf { it > 0 } ?: manifest.durationMs,
            manifest = manifest,
            cdnHeaders = browserHeaders(manifest.baseUrls.first(), config),
        )
    }

    /** The licence path of [video]: the service certificate the audio uses, the challenge to the video's endpoint. */
    fun licence(video: ItemVideo): LicenceChannel = object : LicenceChannel {
        override suspend fun serviceCertificate() = licences.certificate()
        override suspend fun licence(challenge: ByteArray): ByteArray {
            val path = video.manifest.licencePath
            val url = if (path.startsWith("http")) path else spclient() + "/" + path.trimStart('/')
            return sp.send("POST", url, HeaderProfile.AUTH, body = challenge).body
        }
    }
}
