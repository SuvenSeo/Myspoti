package app.myspoti.desktop

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class PlatformTest {
    private fun env(vararg pairs: Pair<String, String>): (String) -> String? = mapOf(*pairs)::get

    @Test fun `the system is told from its name`() {
        assertEquals(Os.WINDOWS, Os.of("Windows 11"))
        assertEquals(Os.WINDOWS, Os.of("windows 10"))
        assertEquals(Os.LINUX, Os.of("Linux"))
        assertEquals(Os.MAC, Os.of("Mac OS X"))
        assertEquals(Os.OTHER, Os.of("FreeBSD"))
        assertEquals(Os.OTHER, Os.of(null))
    }

    @Test fun `Linux keeps its folder under XDG_DATA_HOME or the home`() {
        assertEquals("/data/x/myspoti", Platform.dataDirPath(Os.LINUX, env("XDG_DATA_HOME" to "/data/x"), "/home/a"))
        assertEquals("/home/a/.local/share/myspoti", Platform.dataDirPath(Os.LINUX, env(), "/home/a"))
        assertEquals("/home/a/.local/share/myspoti", Platform.dataDirPath(Os.LINUX, env("XDG_DATA_HOME" to " "), "/home/a/"))
        // A Windows variable means nothing on Linux.
        assertEquals("/home/a/.local/share/myspoti", Platform.dataDirPath(Os.LINUX, env("LOCALAPPDATA" to "C:\\Users\\a\\AppData\\Local"), "/home/a"))
    }

    @Test fun `Windows keeps its folder under LOCALAPPDATA or the user profile`() {
        assertEquals("C:\\Users\\a\\AppData\\Local\\Myspoti", Platform.dataDirPath(Os.WINDOWS, env("LOCALAPPDATA" to "C:\\Users\\a\\AppData\\Local"), "C:\\Users\\a"))
        assertEquals("D:\\L\\Myspoti", Platform.dataDirPath(Os.WINDOWS, env("LOCALAPPDATA" to "D:\\L\\"), "C:\\Users\\a"))
        assertEquals("C:\\Users\\a\\AppData\\Local\\Myspoti", Platform.dataDirPath(Os.WINDOWS, env("XDG_DATA_HOME" to "/x"), "C:\\Users\\a"))
    }

    private val winEnv = env(
        "ProgramFiles" to "C:\\Program Files", "ProgramW6432" to "C:\\Program Files",
        "ProgramFiles(x86)" to "C:\\Program Files (x86)", "LOCALAPPDATA" to "C:\\Users\\a\\AppData\\Local",
    )

    @Test fun `Windows program folders are listed once, in order`() {
        assertEquals(listOf("C:\\Program Files", "C:\\Program Files (x86)", "C:\\Users\\a\\AppData\\Local"), Platform.windowsProgramRoots(winEnv))
        assertEquals(emptyList<String>(), Platform.windowsProgramRoots(env()))
    }

    @Test fun `Chrome is preferred to Edge wherever it is`() {
        val found = Platform.findWindowsBrowser(winEnv, exists = {
            it == "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe" || it == "C:\\Users\\a\\AppData\\Local\\Google\\Chrome\\Application\\chrome.exe"
        }, registry = { null })
        assertEquals("C:\\Users\\a\\AppData\\Local\\Google\\Chrome\\Application\\chrome.exe", found)
    }

    @Test fun `Edge is found when it is the only one`() {
        val edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe"
        assertEquals(edge, Platform.findWindowsBrowser(winEnv, exists = { it == edge }, registry = { null }))
    }

    @Test fun `the registry finds a browser installed elsewhere, only if the file is there`() {
        val custom = "E:\\Apps\\Chrome\\chrome.exe"
        assertEquals(custom, Platform.findWindowsBrowser(winEnv, exists = { it == custom }, registry = { if (it.endsWith("chrome.exe")) custom else null }))
        assertNull(Platform.findWindowsBrowser(winEnv, exists = { false }, registry = { custom }))
    }

    @Test fun `no browser, no answer`() {
        assertNull(Platform.findWindowsBrowser(env(), exists = { false }, registry = { null }))
    }

    @Test fun `the folder of the app's previous name is taken over once, and kept when it cannot move`() {
        val root = java.nio.file.Files.createTempDirectory("data").toFile()
        try {
            val old = File(root, "newsprint").apply { mkdirs() }; File(old, "signed-in").writeText("")
            val new = File(root, "myspoti")
            assertEquals(new, Platform.takeOver(new, old))
            assertTrue(File(new, "signed-in").isFile); assertFalse(old.exists())
            File(root, "newsprint").mkdirs()
            assertEquals(new, Platform.takeOver(new, File(root, "newsprint")))
            assertEquals(File(root, "none"), Platform.takeOver(File(root, "none"), File(root, "nothing")))
            assertEquals(listOf("/home/a/.local/share/orpheon", "/home/a/.local/share/newsprint"), Platform.previousDataDirPaths(Os.LINUX, env(), "/home/a"))
            assertEquals(listOf("C:\\L\\Orpheon", "C:\\L\\Newsprint"), Platform.previousDataDirPaths(Os.WINDOWS, env("LOCALAPPDATA" to "C:\\L"), "C:\\Users\\a"))
        } finally { root.deleteRecursively() }
    }

    @Test fun `the registry's answer is read`() {
        val out = "\r\nHKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\chrome.exe\r\n    (Default)    REG_SZ    C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe\r\n    Path    REG_SZ    C:\\x\r\n\r\n"
        assertEquals("C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe", Platform.registryDefaultValue(out))
        assertEquals("C:\\a b\\msedge.exe", Platform.registryDefaultValue("    (Default)    REG_EXPAND_SZ    \"C:\\a b\\msedge.exe\"\r\n"))
        assertNull(Platform.registryDefaultValue("ERROR: The system was unable to find the specified registry key or value.\r\n"))
        assertNull(Platform.registryDefaultValue("    (Default)    REG_SZ    "))
    }

    @Test fun `the registry's answer is read on a Windows in another language, its variables expanded`() {
        val chrome = "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe"
        assertEquals(chrome, Platform.registryDefaultValue("\r\nHKEY_CURRENT_USER\\x\r\n    (par défaut)    REG_SZ    $chrome\r\n\r\n"))
        assertEquals(chrome, Platform.registryDefaultValue("    (Standard)    REG_SZ    $chrome\r\n"))
        val env = mapOf("ProgramFiles" to "C:\\Program Files", "LOCALAPPDATA" to "C:\\Users\\u\\AppData\\Local")::get
        assertEquals(chrome, Platform.registryDefaultValue("    (Predeterminado)    REG_EXPAND_SZ    %ProgramFiles%\\Google\\Chrome\\Application\\chrome.exe\r\n", env))
        assertEquals("C:\\Users\\u\\AppData\\Local\\B\\brave.exe", Platform.registryDefaultValue("    (Default)    REG_EXPAND_SZ    \"%localappdata%\\B\\brave.exe\"\r\n", env))
        assertEquals("%NOPE%\\x.exe", Platform.expandEnv("%NOPE%\\x.exe", env))
    }

    @Test fun `registry keys name Chrome, Edge and Brave for the user and the machine`() {
        assertEquals(6, Platform.windowsRegistryKeys.size)
        assertEquals("HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\chrome.exe", Platform.windowsRegistryKeys.first())
    }

    @Test fun `Linux browsers are found by name on the PATH, the first name first`() {
        val dir = java.nio.file.Files.createTempDirectory("path").toFile()
        try {
            File(dir, "chromium").writeText(""); File(dir, "google-chrome").writeText("")
            File(dir, "chromium").setExecutable(true); File(dir, "google-chrome").setExecutable(true)
            assertEquals(File(dir, "google-chrome"), Platform.findUnixBrowser(env("PATH" to dir.path + File.pathSeparator + "/nowhere")))
            File(dir, "google-chrome").delete()
            assertEquals(File(dir, "chromium"), Platform.findUnixBrowser(env("PATH" to dir.path)))
            assertNull(Platform.findUnixBrowser(env("PATH" to "/nowhere")))
        } finally { dir.deleteRecursively() }
    }
}
