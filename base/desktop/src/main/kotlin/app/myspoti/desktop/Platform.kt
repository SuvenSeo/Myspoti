package app.myspoti.desktop

import java.io.File

/**
 * Where the app runs, and what that changes: the operating system, the app's folder, the
 * browsers to look for. The decisions are plain functions of the system's name, the environment
 * and the files that exist, so they are tested for every system from any one of them. Paths of a
 * system are written in its own way (a Windows path keeps its backslashes on Linux, too).
 */
enum class Os {
    LINUX, WINDOWS, MAC, OTHER;

    companion object {
        fun of(osName: String?): Os {
            val n = osName.orEmpty()
            return when {
                n.startsWith("Windows", ignoreCase = true) -> WINDOWS
                n.startsWith("Linux", ignoreCase = true) -> LINUX
                n.startsWith("Mac", ignoreCase = true) || n.startsWith("Darwin", ignoreCase = true) -> MAC
                else -> OTHER
            }
        }

        val current: Os by lazy { of(System.getProperty("os.name")) }
    }
}

object Platform {
    val os: Os get() = Os.current
    val isWindows: Boolean get() = os == Os.WINDOWS
    val isLinux: Boolean get() = os == Os.LINUX

    /**
     * The app's folder: `$XDG_DATA_HOME/myspoti` (else `~/.local/share/myspoti`) everywhere
     * but on Windows, where it is `%LOCALAPPDATA%\Myspoti` (else `<home>\AppData\Local\Myspoti`).
     * [name] is the folder's name on Windows, lower-cased elsewhere.
     */
    fun dataDirPath(os: Os, env: (String) -> String?, home: String, name: String = "Myspoti"): String =
        if (os == Os.WINDOWS) {
            val base = env("LOCALAPPDATA")?.takeIf { it.isNotBlank() } ?: (home.trimEnd('\\', '/') + "\\AppData\\Local")
            base.trimEnd('\\', '/') + "\\" + name
        } else {
            val base = env("XDG_DATA_HOME")?.takeIf { it.isNotBlank() } ?: (home.trimEnd('/') + "/.local/share")
            base.trimEnd('/') + "/" + name.lowercase()
        }

    /** Data folders from earlier desktop versions, newest first. */
    fun previousDataDirPaths(os: Os, env: (String) -> String?, home: String): List<String> =
        listOf("Orpheon", "Newsprint").map { dataDirPath(os, env, home, it) }

    /**
     * The folder to use: [current], after the files of [previous] were moved into it when only
     * those exist (the sign-in, the extensions and the browser's profile go on under the new
     * name); [previous] itself when that move fails (a file held open on Windows), so nothing is lost.
     */
    fun takeOver(current: File, previous: File): File = when {
        current.exists() || !previous.isDirectory -> current
        runCatching { current.parentFile?.mkdirs(); previous.renameTo(current) }.getOrDefault(false) -> current
        else -> previous
    }

    /** Names looked for on the `PATH` of Linux and the like, in the order of preference. */
    val unixBrowserNames = listOf(
        "google-chrome", "google-chrome-stable", "chromium", "chromium-browser", "brave-browser", "microsoft-edge", "vivaldi",
    )

    /** Where Windows browsers are installed, under a program folder, in the order of preference. */
    private val windowsBrowserFiles = listOf(
        "Google\\Chrome\\Application\\chrome.exe", "Microsoft\\Edge\\Application\\msedge.exe",
        "Chromium\\Application\\chrome.exe", "BraveSoftware\\Brave-Browser\\Application\\brave.exe",
    )

    /** The program folders of Windows that [env] names (all users, the 32-bit ones, the user's own). */
    fun windowsProgramRoots(env: (String) -> String?): List<String> =
        listOf("ProgramFiles", "ProgramW6432", "ProgramFiles(x86)", "LOCALAPPDATA")
            .mapNotNull { env(it)?.trim()?.trimEnd('\\', '/')?.takeIf(String::isNotEmpty) }.distinct()

    /** Every path where a Windows browser may be, in the order of preference (a browser first, then the folder). */
    fun windowsBrowserCandidates(env: (String) -> String?): List<String> {
        val roots = windowsProgramRoots(env)
        return windowsBrowserFiles.flatMap { f -> roots.map { "$it\\$f" } }
    }

    /** The registry keys (App Paths) where Windows browsers say where they are, with `reg query`. */
    val windowsRegistryKeys: List<String> = listOf("chrome.exe", "msedge.exe", "brave.exe").flatMap { exe ->
        listOf("HKCU", "HKLM").map { hive -> "$hive\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\$exe" }
    }

    /**
     * The path in the output of `reg query <key> /ve` (its default value), null when there is none.
     * The line is found by its type, not its name: Windows translates "(Default)" into the
     * system's language ("(par défaut)", "(Standard)"), and `/ve` prints that value alone. The
     * `%VAR%` in it are expanded with [env] (REG_EXPAND_SZ paths are often `%ProgramFiles%\…`).
     */
    fun registryDefaultValue(output: String, env: (String) -> String? = { null }): String? = output.lines().firstNotNullOfOrNull { line ->
        Regex("""\sREG_(?:EXPAND_)?SZ\s+(\S.*?)\s*$""").find(line)?.groupValues?.get(1)?.trim('"')?.let { expandEnv(it, env) }?.takeIf { it.isNotEmpty() }
    }

    /** [value] with each `%NAME%` that [env] knows replaced by its value (names in any case, as Windows reads them); the others left as they are. */
    fun expandEnv(value: String, env: (String) -> String?): String =
        Regex("%([^%\\s]+)%").replace(value) { m -> (env(m.groupValues[1]) ?: env(m.groupValues[1].uppercase()))?.trim('"') ?: m.value }

    /** What `reg query` says for [key]; null when it fails or the key is missing. */
    private fun registryOf(key: String, env: (String) -> String?): String? = runCatching {
        val reg = env("SystemRoot")?.let { "$it\\System32\\reg.exe" }?.takeIf { File(it).isFile } ?: "reg"
        val p = ProcessBuilder(reg, "query", key, "/ve").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().use { it.readText() }
        if (p.waitFor() == 0) registryDefaultValue(out, env) else null
    }.getOrNull()

    /**
     * The browser to use on Windows: the first of the usual folders where the file exists, else
     * the one the registry names. [exists] and [registry] are the file system and `reg query`.
     */
    fun findWindowsBrowser(
        env: (String) -> String?,
        exists: (String) -> Boolean = { File(it).isFile },
        registry: (String) -> String? = { registryOf(it, env) },
    ): String? =
        windowsBrowserCandidates(env).firstOrNull(exists)
            ?: windowsRegistryKeys.firstNotNullOfOrNull { registry(it)?.takeIf(exists) }

    /** The first of [names] in the `PATH` that [executable] says runs, on Linux and the like. */
    fun findUnixBrowser(env: (String) -> String?, executable: (File) -> Boolean = File::canExecute): File? {
        val path = env("PATH").orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }.map(::File)
        return unixBrowserNames.firstNotNullOfOrNull { n -> path.map { File(it, n) }.firstOrNull(executable) }
    }
}
