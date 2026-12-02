package com.music.spotui.ui.components

/**
 * A key per row of a lazy list, built from the key each row would carry on its own: a repeat gets
 * a counter, as a lazy list refuses two equal keys, and the row's place in the list never enters
 * its key, so rows scrolled past keep their state and their composition when the list changes
 * around them.
 */
internal fun uniqueKeys(bases: List<String>): List<String> {
    val seen = HashMap<String, Int>(bases.size)
    return bases.map { base ->
        val n = seen.merge(base, 1, Int::plus) ?: 1
        if (n == 1) base else "$base#$n"
    }
}
