package com.music.spotui.audio.karaoke

import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord

/**
 * LRC, the lyric file every player and most lyric sites read: one `[mm:ss.xx]` stamp per line,
 * and — in the enhanced form the karaoke editor writes — one `<mm:ss.xx>` stamp per word inside
 * the line.
 *
 * The writer keeps the source's word timings exactly. The reader fills a word's missing end from
 * the next word, because the format has nowhere to put an end: what a file holds is when every
 * word starts.
 */
object Lrc {
    /** The lines as an LRC file, with the metadata a lyric player uses to find it again. */
    fun write(
        lines: List<LyricLine>,
        title: String? = null,
        artist: String? = null,
        lengthMs: Long = 0L,
    ): String = buildString {
        title?.takeIf { it.isNotBlank() }?.let { appendLine("[ti:${it.replaceLineBreaks()}]") }
        artist?.takeIf { it.isNotBlank() }?.let { appendLine("[ar:${it.replaceLineBreaks()}]") }
        if (lengthMs > 0L) appendLine("[length:${clock(lengthMs)}]")
        appendLine("[offset:0]")
        lines.forEach { line ->
            val words = line.words.orEmpty().filter { it.text.isNotBlank() }
            append('[').append(stamp(line.timeMs)).append(']')
            if (words.isEmpty()) {
                append(line.text.replaceLineBreaks())
            } else {
                words.forEach { word ->
                    append('<').append(stamp(word.startMs)).append('>')
                    append(word.text.trim().replaceLineBreaks())
                    append(' ')
                }
            }
            append('\n')
        }
    }

    /**
     * The lines an LRC file holds. A line with `<…>` markers gets timed words; the line's text is
     * then the words as they were written, one space apart. Metadata tags are not lines.
     */
    fun parse(text: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        text.lineSequence().forEach { raw ->
            val line = raw.trimEnd()
            if (line.isEmpty()) return@forEach
            if (METADATA.any { line.startsWith(it) }) return@forEach
            val stamps = ArrayList<Long>()
            var rest = line
            while (true) {
                val match = LINE_STAMP.find(rest) ?: break
                if (match.range.first != 0) break
                val value = timeOf(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                if (value == null) break
                stamps += value
                rest = rest.substring(match.range.last + 1)
            }
            if (stamps.isEmpty()) return@forEach
            val (lineText, words) = splitWords(rest)
            stamps.forEach { time -> out += LyricLine(time, lineText, words) }
        }
        return out
    }

    /** `mm:ss.xx`, the stamp a line carries. */
    fun stamp(ms: Long): String {
        val whole = ms.coerceAtLeast(0L)
        val minutes = whole / 60_000
        val seconds = (whole % 60_000) / 1_000
        val hundredths = (whole % 1_000) / 10
        return "%02d:%02d.%02d".format(minutes, seconds, hundredths)
    }

    /** `mm:ss`, the length a header carries. */
    private fun clock(ms: Long): String {
        val whole = ms.coerceAtLeast(0L)
        return "%02d:%02d".format(whole / 60_000, (whole % 60_000) / 1_000)
    }

    /** The line's words where it has `<>` markers, else the line whole. */
    private fun splitWords(rest: String): Pair<String, List<LyricWord>?> {
        val words = ArrayList<LyricWord>()
        val text = StringBuilder()
        var cursor = 0
        var pendingStart: Long? = null
        var pendingTextStart = 0
        while (cursor < rest.length) {
            val open = rest.indexOf('<', cursor)
            if (open < 0) break
            val close = rest.indexOf('>', open + 1)
            if (close < 0) break
            val match = INLINE_STAMP.matchEntire(rest.substring(open, close + 1)) ?: break
            val time = timeOf(match.groupValues[1], match.groupValues[2], match.groupValues[3]) ?: break
            if (pendingStart == null) {
                pendingStart = time
            } else {
                words += LyricWord(pendingStart, time, rest.substring(pendingTextStart, open).trim())
                pendingStart = time
            }
            pendingTextStart = close + 1
            cursor = close + 1
        }
        if (pendingStart == null) return rest.trim() to null
        words += LyricWord(pendingStart, 0L, rest.substring(pendingTextStart).trim())
        val kept = words.filter { it.text.isNotEmpty() }
        if (kept.isEmpty()) return rest.replace(INLINE_STAMP, "").trim() to null
        kept.forEach { text.append(it.text).append(' ') }
        return text.toString().trim() to kept
    }

    private fun timeOf(minutes: String, seconds: String, fraction: String): Long? {
        val m = minutes.toLongOrNull() ?: return null
        val s = seconds.toLongOrNull() ?: return null
        val f = fraction.padEnd(3, '0').take(3).toLongOrNull() ?: return null
        return m * 60_000 + s * 1_000 + f
    }

    private fun String.replaceLineBreaks(): String = replace('\n', ' ').replace('\r', ' ').trim()

    private val LINE_STAMP = Regex("""\[(\d+):(\d{1,2})[.:](\d{1,3})]""")
    private val INLINE_STAMP = Regex("""<(\d+):(\d{1,2})[.:](\d{1,3})>""")
    private val METADATA = listOf("[ti:", "[ar:", "[al:", "[by:", "[offset:", "[length:", "[re:", "[ve:")
}
