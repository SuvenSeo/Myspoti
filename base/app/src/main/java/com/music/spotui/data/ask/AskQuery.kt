package com.music.spotui.data.ask

import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

/**
 * One part of a question asked of the library ("by <artist>", "from 2003", "longer than 6
 * minutes", a half-remembered lyric...), or plain words when nothing else was recognised.
 */
sealed interface AskClause {
    data class Artist(val text: String) : AskClause
    data class Year(val year: Int) : AskClause
    data class LongerThan(val ms: Long) : AskClause
    data class ShorterThan(val ms: Long) : AskClause
    /** The newest listen on this phone is older than [sinceMs] (0 = never played). */
    data class NotPlayedSince(val sinceMs: Long) : AskClause
    /** A line, or part of one, of the lyrics. */
    data class Lyric(val text: String) : AskClause
    /** Plain words, matched against title, artists and album. */
    data class Text(val text: String) : AskClause
}

/**
 * A parsed question: [groups] are and-ed together, the groups themselves or-ed ("a and b or c"
 * is `[[a, b], [c]]`). [mostPlayed] is not a filter but the order the answer is given in.
 */
data class AskQuery(
    val groups: List<List<AskClause>>,
    val mostPlayed: Boolean = false,
) {
    val clauses: List<AskClause> get() = groups.flatten()

    val isEmpty: Boolean get() = groups.all { it.isEmpty() }

    /** The question reads itself back, for the suggestion under the field. */
    fun describe(): String = groups.joinToString(", or ") { g -> g.joinToString(" and ") { describe(it) } }

    private fun describe(c: AskClause): String = when (c) {
        is AskClause.Artist -> "by ${c.text}"
        is AskClause.Year -> "from ${c.year}"
        is AskClause.LongerThan -> "longer than ${c.ms / 60_000} min"
        is AskClause.ShorterThan -> "shorter than ${c.ms / 60_000} min"
        is AskClause.NotPlayedSince -> "not played recently"
        is AskClause.Lyric -> "goes \"${c.text}\""
        is AskClause.Text -> c.text
    }
}

/**
 * The small language of "Ask your library": songs by <artist>, from <year>, longer/shorter than
 * N minutes, not played in N months, most played, a line in quotes, joined with and / or.
 * Anything not recognised stays as plain words, so a typo'd title is still a search.
 */
object AskParser {
    private const val DAY_MS = 86_400_000L
    private val IGNORE = RegexOption.IGNORE_CASE

    private val SEPARATOR = Regex("\\s+(?:or|and|\\+|&)\\s+", IGNORE)
    private val QUOTES = charArrayOf('"', '\u201C', '\u201D', '\u201E', '\u00AB', '\u00BB')

    /** Words that only carry the question ("show me the songs that...") and are not searched for. */
    private val FILLERS = setOf(
        "songs", "song", "tracks", "track", "music", "tunes", "all", "the", "a", "an", "find", "show",
        "me", "please", "what", "which", "that", "one", "my", "our", "named", "called", "titled",
        "are", "is", "was", "i", "we", "have", "got", "has", "only", "any", "some",
        "goes", "says", "singing", "line", "lines", "lyric", "lyrics", "words",
        "released", "published", "recorded", "album", "albums",
    )

    private val LYRIC_AFTER = Regex("\\b(?:goes|says|singing|sing|line|lyrics?|words)\\s+(\\S.*)$", IGNORE)
    private val MOST_PLAYED = Regex("\\b(?:most played|most listened|favourite|favorite)\\b", IGNORE)
    private val DURATION = "(?:(\\d+(?:[.,]\\d+)?)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)?|an?\\s+(hour|minute))"
    private val LONGER = Regex("\\b(?:(?:longer|more)\\s+than|over|above)\\s+" + DURATION, IGNORE)
    private val SHORTER = Regex("\\b(?:(?:shorter|less)\\s+than|under|below)\\s+" + DURATION, IGNORE)
    private val NOT_PLAYED = Regex(
        "\\bnot\\s+(?:been\\s+)?played\\s*(?:in|for|since|within)?\\s*(?:the\\s+)?(?:last\\s+)?(?:an?\\s+)?" +
            "(\\d+)?\\s*(days?|weeks?|months?|years?)?",
        IGNORE,
    )
    private val YEAR = Regex("\\b(?:from|in|of|during)\\s+(?:the\\s+year\\s+)?((?:19|20)\\d{2})\\b", IGNORE)
    private val BARE_YEAR = Regex("\\b((?:19|20)\\d{2})\\b")
    private val ARTIST = Regex(
        "\\bby\\s+(.+?)(?=\\s+(?:from|in|of|during|longer|shorter|over|under|below|above|not|most|top|that|with|released)\\b|$)",
        IGNORE,
    )
    private val SPACES = Regex("\\s+")

    fun parse(raw: String, nowMs: Long = System.currentTimeMillis()): AskQuery {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return AskQuery(emptyList())

        // A quoted stretch is a lyric, wherever it stands in the sentence.
        val lyrics = mutableListOf<String>()
        val unquoted = extractQuoted(trimmed, lyrics)

        val pieces = mutableListOf<String>()
        val joins = mutableListOf<String>()
        var start = 0
        for (m in SEPARATOR.findAll(unquoted)) {
            pieces += unquoted.substring(start, m.range.first)
            joins += m.value.trim().lowercase()
            start = m.range.last + 1
        }
        pieces += unquoted.substring(start)

        val groups = mutableListOf<MutableList<AskClause>>()
        val first = mutableListOf<AskClause>()
        lyrics.filter { it.isNotBlank() }.forEach { first += AskClause.Lyric(it) }
        var current = first
        var mostPlayed = false
        pieces.forEachIndexed { i, piece ->
            val segment = parseSegment(piece, nowMs)
            mostPlayed = mostPlayed || segment.mostPlayed
            if (i > 0) {
                val join = joins[i - 1]
                if (join == "or" || join == "+") {
                    groups += current
                    current = mutableListOf()
                }
            }
            current += segment.clauses
        }
        groups += current
        val cleaned = groups.map { it.toList() }.filter { it.isNotEmpty() }
        return AskQuery(if (cleaned.isEmpty()) listOf(emptyList()) else cleaned, mostPlayed)
    }

    private class Segment(val clauses: List<AskClause>, val mostPlayed: Boolean)

    private fun parseSegment(raw: String, nowMs: Long): Segment {
        var rest = " $raw "
        val clauses = mutableListOf<AskClause>()
        var mostPlayed = false

        fun cut(pattern: Regex): MatchResult? {
            val m = pattern.find(rest) ?: return null
            rest = (rest.substring(0, m.range.first) + " " + rest.substring(m.range.last + 1))
            return m
        }

        // "the one that goes ..." is a lyric, not a title search.
        cut(LYRIC_AFTER)?.let { m ->
            val line = m.groupValues[1].trim()
            if (line.isNotBlank()) clauses += AskClause.Lyric(line)
        }

        cut(MOST_PLAYED)?.let { mostPlayed = true }

        cut(LONGER)?.let { m ->
            durationOf(m)?.let { clauses += AskClause.LongerThan(it) }
        }
        cut(SHORTER)?.let { m ->
            durationOf(m)?.let { clauses += AskClause.ShorterThan(it) }
        }

        cut(NOT_PLAYED)?.let { m ->
            val count = m.groupValues[1].toIntOrNull() ?: 1
            val unit = m.groupValues[2].lowercase().ifBlank { "years" }
            clauses += AskClause.NotPlayedSince(nowMs - windowMs(count, unit))
        }

        cut(YEAR)?.let { clauses += AskClause.Year(it.groupValues[1].toInt()) }
        if (clauses.none { it is AskClause.Year }) {
            cut(BARE_YEAR)?.let { clauses += AskClause.Year(it.groupValues[1].toInt()) }
        }

        cut(ARTIST)?.let { m ->
            val name = m.groupValues[1].trim().trim(',', '.', ';')
            // First in the group: "by Queen and longer than 6 minutes" reads back in that order.
            if (name.isNotBlank()) clauses.add(0, AskClause.Artist(name))
        }

        // What is left is plain words; the fillers of the question are not searched for.
        val words = SPACES.split(rest.trim()).filter { it.isNotBlank() }
            .map { it.trim(',', '.', '!', '?', ':', ';') }
            .filter { it.isNotBlank() && AskText.fold(it) !in FILLERS }
        if (words.isNotEmpty()) clauses += AskClause.Text(words.joinToString(" "))

        return Segment(clauses, mostPlayed)
    }

    private fun durationOf(m: MatchResult): Long? {
        val number = m.groupValues.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
        val unitWord = (m.groupValues.getOrNull(3).orEmpty() + m.groupValues.getOrNull(4).orEmpty()).lowercase()
        val value = number ?: if (unitWord.isNotBlank()) 1.0 else return null
        val unit = m.groupValues.getOrNull(2)?.lowercase()?.ifBlank { null } ?: unitWord.ifBlank { null }
        return when (unit) {
            null -> (value * 60_000).toLong() // "longer than 6": minutes, as a person means it
            "s", "sec", "secs", "second", "seconds" -> (value * 1_000).toLong()
            "h", "hr", "hrs", "hour", "hours" -> (value * 3_600_000).toLong()
            else -> (value * 60_000).toLong()
        }
    }

    private fun windowMs(count: Int, unit: String): Long = when {
        unit.startsWith("day") -> count * DAY_MS
        unit.startsWith("week") -> count * 7 * DAY_MS
        unit.startsWith("month") -> count * 30 * DAY_MS
        else -> count * 365 * DAY_MS
    }

    /** Takes the quoted stretches out of [text], in either kind of quote, and keeps them in [into]. */
    private fun extractQuoted(text: String, into: MutableList<String>): String {
        val sb = StringBuilder(text.length)
        val quote = StringBuilder()
        var inside = false
        for (c in text) {
            if (c in QUOTES) {
                if (inside) {
                    into += quote.toString().trim()
                    quote.clear()
                }
                inside = !inside
                sb.append(' ')
            } else if (inside) {
                quote.append(c)
            } else {
                sb.append(c)
            }
        }
        if (inside) {
            // An unclosed quote runs to the end of the question.
            into += quote.toString().trim()
        }
        return sb.toString()
    }
}

/** Normalising, fuzzy comparisons and the per-clause scoring that ranks an answer. */
object AskText {
    private val MARKS = Regex("\\p{Mn}+")
    private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** Case- and accent-folded words separated by single spaces ("Beyoncé!" -> "beyonce"). */
    fun fold(s: String): String {
        val decomposed = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        return NOT_WORD.replace(decomposed.replace(MARKS, " "), " ").trim().replace(Regex(" +"), " ")
    }

    fun words(s: String): List<String> = fold(s).split(' ').filter { it.isNotBlank() }

    /** True when two words are the same, allowing one typo in a word of four letters or more. */
    fun sameWord(a: String, b: String): Boolean {
        if (a == b) return true
        if (min(a.length, b.length) >= 4 && kotlin.math.abs(a.length - b.length) <= 1) {
            return levenshtein(a, b) <= if (max(a.length, b.length) >= 8) 2 else 1
        }
        return false
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val swap = prev; prev = cur; cur = swap
        }
        return prev[b.length]
    }

    /** The longest run of characters the two share, as a string. */
    fun longestCommonSubstring(a: String, b: String): String {
        if (a.isEmpty() || b.isEmpty()) return ""
        var best = 0
        var bestEnd = 0
        var prev = IntArray(b.length + 1)
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                cur[j] = if (a[i - 1] == b[j - 1]) prev[j - 1] + 1 else 0
                if (cur[j] > best) {
                    best = cur[j]
                    bestEnd = i
                }
            }
            val swap = prev; prev = cur; cur = swap
            java.util.Arrays.fill(cur, 0)
        }
        return a.substring(bestEnd - best, bestEnd)
    }

    /**
     * How well [query] names [target], 0..1: a contained name is nearly all of it, otherwise the
     * words the two share and the longest common run count most.
     */
    fun similarity(query: String, target: String): Double {
        val a = fold(query)
        val b = fold(target)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        if (a.length >= 3 && b.length >= 3 && (b.contains(a) || a.contains(b))) {
            val short = min(a.length, b.length).toDouble()
            val long = max(a.length, b.length).toDouble()
            return 0.85 + 0.15 * short / long
        }
        val qt = a.split(' ').filter { it.length > 1 }
        val bt = b.split(' ').filter { it.isNotBlank() }
        val tokenScore = if (qt.isEmpty()) 0.0 else {
            val shared = qt.count { w -> bt.any { sameWord(w, it) } }
            shared.toDouble() / qt.size * 0.9
        }
        val lcs = longestCommonSubstring(a, b).length.toDouble() / a.length * 0.85
        return max(tokenScore, lcs)
    }

    /** How well a remembered lyric fragment fits one line of a song. */
    fun lineScore(query: String, line: String): Double {
        val a = fold(query)
        val b = fold(line)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a.length < 3) return if (a in b.split(' ')) 1.0 else 0.0
        if (b.contains(a)) return 1.0
        val qt = a.split(' ').filter { it.length > 1 }
        if (qt.isEmpty()) return 0.0
        val bt = b.split(' ')
        // A number is remembered exactly or not at all ("…remembers 251" is not "…remembers 250").
        if (qt.any { w -> w.any { it.isDigit() } && w !in bt }) return 0.0
        val shared = qt.count { w -> bt.any { it == w || (w.length >= 4 && sameWord(w, it)) } }
        val overlap = shared.toDouble() / qt.size
        // A shared run counts only when it is nearly the whole fragment: "everybody remembers"
        // must not pass for "everybody remembers 4321" just because the first words match.
        val lcs = longestCommonSubstring(a, b).length.toDouble() / a.length
        return if (lcs >= 0.95) max(overlap, lcs * 0.95) else overlap
    }

    /** Short fragments must fit almost wholly; a longer one may miss a word or two. */
    fun lyricMatches(score: Double, words: Int): Boolean = when {
        words <= 1 -> score >= 0.9
        words == 2 -> score >= 0.8
        else -> score >= 0.75
    }
}
