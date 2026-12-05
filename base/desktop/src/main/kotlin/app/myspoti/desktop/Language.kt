package app.myspoti.desktop

import java.util.Locale
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The language of the window: the system's, when the app has texts in it, else English. The
 * phone's twelve: the app's own texts are the phone's (`app/src/main/res/values-*\/myspoti_strings.xml`,
 * copied in at build time) where the phone says the same thing, and the desktop's own
 * (`resources/strings/desktop-<language>.properties`) for the rest.
 */
object Language {
    /** The languages with texts, as Android names them (`pt-BR` for `values-pt-rBR`). */
    val supported = listOf("en", "de", "el", "es", "fr", "it", "pl", "pt", "pt-BR", "pt-PT", "ru", "zh")

    /**
     * The language to use. `-Dmyspoti.lang` or `MYSPOTI_LANG` first; then, on Linux and the like,
     * the gettext order (`LANGUAGE`, a list, then `LC_ALL`, `LC_MESSAGES`, `LANG`): Java reads only
     * the last ones, and a desktop in French with English formats has `LANG=en_US.UTF-8` and
     * `LANGUAGE=fr_FR:en`. Elsewhere, the language of the system's display ([display]).
     */
    fun pick(os: Os, env: (String) -> String?, property: String?, display: Locale): String {
        val wanted = buildList {
            property?.let(::add); env("MYSPOTI_LANG")?.let(::add)
            if (os != Os.WINDOWS && os != Os.MAC) {
                env("LANGUAGE")?.split(':')?.let(::addAll)
                listOf("LC_ALL", "LC_MESSAGES", "LANG").forEach { v -> env(v)?.let(::add) }
            }
        }.mapNotNull(::tagOf)
        wanted.firstNotNullOfOrNull(::match)?.let { return it }
        // A system language the app has no texts in: English, not Java's guess from another variable.
        if (wanted.isNotEmpty()) return "en"
        return match(display.toLanguageTag()) ?: "en"
    }

    /** `fr_FR.UTF-8@euro` → `fr-FR`; null for the "no language" locales (C, POSIX) and blanks. */
    internal fun tagOf(value: String): String? {
        val v = value.trim().substringBefore('.').substringBefore('@').replace('_', '-')
        if (v.isEmpty() || v.equals("C", true) || v.equals("POSIX", true)) return null
        return v
    }

    /** The supported language closest to [tag]: its region's own texts when there are, else its language's. */
    internal fun match(tag: String): String? {
        val parts = tag.split('-')
        val lang = parts[0].lowercase().let { if (it == "iw") "he" else it }
        val region = parts.getOrNull(1)?.uppercase()
        if (region != null) supported.firstOrNull { it == "$lang-$region" }?.let { return it }
        return supported.firstOrNull { it == lang }
    }

    /** This run's language. */
    val current: String by lazy {
        pick(Os.current, System::getenv, System.getProperty("myspoti.lang"), Locale.getDefault(Locale.Category.DISPLAY))
    }
}

/** The texts of [language], each looked for in its own language first, then its base language, then English. */
class Texts(private val language: String) {
    private val chain = buildList { add(language); if ('-' in language) add(language.substringBefore('-')); add("en") }.distinct()
    private val desktop = chain.map { l -> load("/strings/desktop-$l.properties") }
    private val phone = chain.map { l -> phoneStrings(if (l == "en") "values" else "values-" + l.replace("-", "-r")) }

    /** The desktop's own text [key]. */
    fun desktop(key: String): String = desktop.firstNotNullOfOrNull { it.getProperty(key)?.takeIf(String::isNotBlank) } ?: key

    /** The phone's text [key] (its `myspoti_strings.xml`), with the app's name as it is now. */
    fun phone(key: String): String = phone.firstNotNullOfOrNull { it[key] }?: key

    private fun load(path: String) = Properties().apply {
        Texts::class.java.getResourceAsStream(path)?.use { load(it.reader(Charsets.UTF_8)) }
    }

    private fun phoneStrings(folder: String): Map<String, String> =
        listOf("myspoti_strings.xml", "immersive_shell_strings.xml", "spotify_strings.xml", "immersive_player_strings.xml")
            .fold(emptyMap()) { all, f -> all + phoneFile(folder, f) }

    private fun phoneFile(folder: String, file: String): Map<String, String> = runCatching {
        val stream = Texts::class.java.getResourceAsStream("/strings/$folder/$file") ?: return@runCatching emptyMap()
        val doc = stream.use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
        val list = doc.getElementsByTagName("string")
        (0 until list.length).associate { i ->
            val e = list.item(i) as org.w3c.dom.Element
            e.getAttribute("name") to androidText(e.textContent)
        }
    }.getOrDefault(emptyMap())

    companion object {
        /** An Android string resource's text as shown: its escapes resolved, its quotes and outer spaces dropped. */
        internal fun androidText(raw: String): String {
            val s = raw.trim().let { if (it.length >= 2 && it.startsWith('"') && it.endsWith('"')) it.substring(1, it.length - 1) else it }
            val out = StringBuilder()
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    val n = s[i + 1]
                    when (n) {
                        'n' -> out.append('\n'); 't' -> out.append('\t')
                        'u' -> if (i + 5 < s.length) { out.append(s.substring(i + 2, i + 6).toInt(16).toChar()); i += 4 } else out.append(n)
                        else -> out.append(n)
                    }
                    i += 2
                } else { out.append(c); i++ }
            }
            return out.toString()
        }
    }
}
