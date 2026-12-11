package com.music.spotui.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the translations: the main languages may not fall further behind, a translation may not
 * drop or add a placeholder ("%1$s"), and every language the picker offers has a folder of strings.
 */
class TranslationsTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
    private val entry = Regex("""<string\s+name="([^"]+)"([^>]*)>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
    private val plural = Regex("""<plurals\s+name="([^"]+)"""")
    private val placeholder = Regex("""%(\d+\$)?[sd]""")

    private fun strings(dir: File): Map<String, String> = dir.listFiles { f -> f.extension == "xml" }.orEmpty()
        .flatMap { f ->
            val text = f.readText()
            entry.findAll(text).filter { "translatable=\"false\"" !in it.groupValues[2] }
                .map { it.groupValues[1] to it.groupValues[3] }.toList() +
                plural.findAll(text).map { it.groupValues[1] to "" }.toList()
        }.toMap()

    private val english by lazy { strings(File(res, "values")) }

    private fun coverage(folder: String): Int {
        val own = strings(File(res, "values-$folder")).keys
        return own.count { it in english } * 100 / english.size
    }

    /**
     * The languages Spotless itself is translated into. Each may only gain: raise the floor when
     * a language catches up, never lower it. (2026-12-11: every one of them is at 62 %.)
     */
    private val floors = mapOf(
        "de" to 60, "el" to 60, "es" to 60, "fr" to 60, "it" to 60, "pl" to 60,
        "pt" to 60, "ru" to 60, "zh" to 60, "pt-rBR" to 59,
    )

    @Test fun theMainLanguagesDoNotFallFurtherBehind() {
        val behind = floors.filter { (folder, floor) -> coverage(folder) < floor }
            .map { (folder, floor) -> "$folder: ${coverage(folder)} % (floor $floor %)" }
        assertTrue("Translations fell behind, translate the new strings: $behind", behind.isEmpty())
    }

    @Test fun translationsKeepTheirPlaceholders() {
        fun args(text: String) = placeholder.findAll(text).map { m ->
            (m.groupValues[1].ifEmpty { "1$" }) + m.value.last()
        }.toSortedSet()
        val wrong = res.listFiles { f -> f.isDirectory && f.name.startsWith("values-") }.orEmpty().flatMap { dir ->
            strings(dir).filter { (key, text) -> key in english && text.isNotEmpty() && args(text) != args(english.getValue(key)) }
                .map { (key, _) -> "${dir.name}/$key" }
        }
        assertTrue("Placeholders differ from English: ${wrong.take(20)}", wrong.isEmpty())
    }

    @Test fun everyOfferedLanguageHasStrings() {
        val folders = res.listFiles { f -> f.isDirectory && f.name.startsWith("values-") }.orEmpty().map { it.name.removePrefix("values-") }.toSet()
        val tags = AppLanguage.AVAILABLE.filter { it != AppLanguage.SYSTEM && it != "en" }
        val missing = tags.filter { tag ->
            val q = tag.replace("-", "-r").let { if (it == "he") "iw" else if (it == "id") "in" else it }
            q !in folders && tag.substringBefore('-') !in folders
        }
        assertTrue("The language picker offers languages with no strings: $missing", missing.isEmpty())
    }
}
