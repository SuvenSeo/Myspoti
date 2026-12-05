package app.myspoti.desktop

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class LanguageTest {
    private fun env(vararg pairs: Pair<String, String>): (String) -> String? = mapOf(*pairs)::get

    @Test fun `on Linux, LANGUAGE first, as gettext reads it, over the formats' LANG`() {
        assertEquals("fr", Language.pick(Os.LINUX, env("LANG" to "en_US.UTF-8", "LANGUAGE" to "fr_FR:en"), null, Locale.US))
        assertEquals("de", Language.pick(Os.LINUX, env("LANG" to "C.UTF-8", "LANGUAGE" to "ja:de_AT"), null, Locale.US))
        assertEquals("pt-BR", Language.pick(Os.LINUX, env("LC_MESSAGES" to "pt_BR.UTF-8"), null, Locale.US))
        assertEquals("pt-PT", Language.pick(Os.LINUX, env("LANG" to "pt_PT.UTF-8"), null, Locale.US))
        assertEquals("pt", Language.pick(Os.LINUX, env("LANG" to "pt_AO.UTF-8"), null, Locale.US))
        assertEquals("en", Language.pick(Os.LINUX, env("LANG" to "ja_JP.UTF-8"), null, Locale.FRANCE))
        assertEquals("fr", Language.pick(Os.LINUX, env("LANG" to "C.UTF-8"), null, Locale.FRANCE))
        assertEquals("es", Language.pick(Os.LINUX, env("LANGUAGE" to "fr", "MYSPOTI_LANG" to "es"), null, Locale.US))
        assertEquals("it", Language.pick(Os.LINUX, env("MYSPOTI_LANG" to "es"), "it", Locale.US))
    }

    @Test fun `on Windows, the display language`() {
        assertEquals("ru", Language.pick(Os.WINDOWS, env("LANG" to "fr_FR"), null, Locale.forLanguageTag("ru-RU")))
        assertEquals("zh", Language.pick(Os.WINDOWS, env(), null, Locale.forLanguageTag("zh-CN")))
        assertEquals("en", Language.pick(Os.WINDOWS, env(), null, Locale.forLanguageTag("ko-KR")))
    }

    @Test fun `texts come in the language, the phone's ones too, then in English`() {
        val fr = Texts("fr")
        assertEquals("Accueil", fr.desktop("home"))
        assertEquals("Titres likés", fr.phone("downloads_kind_liked"))
        assertEquals("Cancel", Texts("en").phone("cancel"))
        assertEquals("Início", Texts("pt-BR").desktop("home"))
        assertEquals("missing_key", fr.desktop("missing_key"))
    }

    @Test fun `Android escapes`() {
        assertEquals("You're here\nnow", Texts.androidText("You\\'re here\\nnow"))
        assertEquals("Playing on: ", Texts.androidText("Playing on:\\u0020"))
        assertEquals(" kept ", Texts.androidText("\" kept \""))
    }

    @Test fun `the desktop's scale from Xft dpi, unless Java reads one itself`() {
        val xrdb = "Xcursor.size:\t48\nXft.antialias:\t1\nXft.dpi:\t192\n"
        assertEquals(192f, DisplayScale.xftDpi(xrdb))
        assertEquals(2f, DisplayScale.linuxScale(env()) { xrdb })
        assertEquals(1.5f, DisplayScale.linuxScale(env()) { "Xft.dpi: 144" })
        assertNull(DisplayScale.linuxScale(env()) { "Xft.dpi: 96" })
        assertNull(DisplayScale.linuxScale(env("GDK_SCALE" to "2")) { xrdb })
        assertNull(DisplayScale.linuxScale(env()) { null })
        assertEquals(1.25f, DisplayScale.linuxScale(env("MYSPOTI_SCALE" to "1.25")) { xrdb })
    }
}
