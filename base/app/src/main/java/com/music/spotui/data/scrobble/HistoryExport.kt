package com.music.spotui.data.scrobble

import android.content.Context
import android.content.Intent
import com.music.spotui.data.local.ListenHistory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * The listen history as a file: CSV for a spreadsheet, JSON for a script. It carries every play
 * kept on the phone (skips included) and whether it counted, so a listener can take their own
 * history elsewhere. Nothing is uploaded: the file is handed to the share sheet.
 */
object HistoryExport {
    enum class Format(val extension: String, val mime: String) { CSV("csv", "text/csv"), JSON("json", "application/json") }

    private val COLUMNS = listOf(
        "started_at", "ended_at", "title", "artist", "album", "track_uri", "context_uri",
        "source", "listened_ms", "duration_ms", "skipped", "counted",
    )

    fun csv(listens: List<ListenHistory.Listen>): String = buildString {
        appendLine(COLUMNS.joinToString(","))
        listens.forEach { l ->
            appendLine(listOf(
                iso(l.startedAtMs),
                iso(l.endedAtMs),
                l.title,
                l.artist,
                l.album,
                l.key,
                l.context,
                l.source.name,
                l.playedMs.toString(),
                l.durationMs?.toString().orEmpty(),
                l.skipped?.toString().orEmpty(),
                l.counted.toString(),
            ).joinToString(",") { escape(it) })
        }
    }

    fun json(listens: List<ListenHistory.Listen>): String {
        val array = JSONArray()
        listens.forEach { l ->
            array.put(JSONObject()
                .put("started_at", iso(l.startedAtMs))
                .put("ended_at", iso(l.endedAtMs))
                .put("title", l.title)
                .put("artist", l.artist)
                .put("artists", JSONArray(l.artists))
                .put("album", l.album)
                .put("track_uri", l.key)
                .put("context_uri", l.context)
                .put("source", l.source.name)
                .put("listened_ms", l.playedMs)
                .put("duration_ms", l.durationMs ?: JSONObject.NULL)
                .put("skipped", l.skipped ?: JSONObject.NULL)
                .put("counted", l.counted))
        }
        return JSONObject().put("listens", array).toString(2)
    }

    /** Writes the history to the app's shared cache and opens the share sheet. Returns the file, or null when writing failed. */
    fun share(context: Context, format: Format): File? {
        val listens = ListenHistory.everything()
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val stamp = java.time.LocalDate.now().toString()
        val file = File(dir, "myspoti-history-$stamp.${format.extension}")
        return runCatching {
            file.writeText(if (format == Format.CSV) csv(listens) else json(listens))
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = format.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            file
        }.getOrNull()
    }

    private fun iso(ms: Long): String = Instant.ofEpochMilli(ms).toString()

    private fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
}
