package app.myspoti.extensions.cli

import app.myspoti.extensions.ExtensionException
import app.myspoti.extensions.Manifest
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * The starter extension `init` copies: `templates/extension` in this repository, copied into this
 * module's resources at build time (`templateResources` in build.gradle.kts), so the command works
 * from the installed binary as well as from a checkout. `index.txt` lists its files, dotfiles
 * included: a jar cannot be walked.
 */
internal object Template {
    private const val ROOT = "app/myspoti/extensions/cli/template/"
    private const val INDEX = "index.txt"

    /** The types package: one file, copied next to the starter so a new extension is typed from its first line. */
    private const val TYPES = "app/myspoti/extensions/cli/template-types/index.d.ts"

    /** What the template's manifest says of itself, renamed after the folder [scaffold] is given. */
    private const val ID = "io.github.you.starter"
    private const val NAME = "My Extension"

    /** Its files by their path in it, `.github/workflows/release.yml` and all. */
    fun files(): Map<String, ByteArray> {
        val index = resource(ROOT + INDEX) ?: throw ExtensionException("this build of myspoti-ext has no starter template")
        return index.decodeToString().lineSequence().map { it.trim() }.filter { it.isNotEmpty() && it != INDEX }
            .associateWith { path -> resource(ROOT + path) ?: throw ExtensionException("the starter template is missing $path") }
    }

    /** The declarations of `myspoti`, or null in a build without them. */
    fun types(): ByteArray? = resource(TYPES)

    private fun resource(path: String): ByteArray? = Template::class.java.classLoader?.getResourceAsStream(path)?.use { it.readBytes() }

    /**
     * Writes the template into [dir] with its id and name taken from the folder's: `my-lyrics`
     * becomes `io.github.you.my_lyrics` and "My Lyrics". Refused when the folder's name would make
     * a manifest the app refuses, and nothing is written until every file it will hold is ready.
     */
    fun scaffold(dir: File): List<String> {
        if (dir.exists() && dir.listFiles()?.isNotEmpty() == true) throw ExtensionException("${dir.path} is not empty: init writes into a new folder")
        val id = "io.github.you." + slug(dir.name)
        val name = title(dir.name)
        val files = files().toMutableMap()
        files["manifest.json"] = rename(files["manifest.json"]?.decodeToString() ?: throw ExtensionException("the starter template has no manifest.json"), id, name).toByteArray()
        types()?.let { files["extension-types/index.d.ts"] = it }
        files["jsconfig.json"] = JS_CONFIG.toByteArray()
        val problems = Manifest.parse(files.getValue("manifest.json").decodeToString()).problems()
        if (problems.isNotEmpty()) throw ExtensionException("\"${dir.name}\" gives an extension the app refuses (${problems.joinToString("; ")}): name the folder differently")
        files.forEach { (path, bytes) ->
            File(dir, path).also { it.parentFile?.mkdirs() }.writeBytes(bytes)
        }
        return listOf(id, name, files.size.toString())
    }

    /** The manifest with [id] and [name], its layout as written: only those two values change. */
    private fun rename(manifest: String, id: String, name: String): String {
        val renamed = manifest.replace("\"$ID\"", literal(id)).replace("\"$NAME\"", literal(name))
        val got = runCatching { Manifest.parse(renamed) }.getOrElse { throw ExtensionException("the starter template's manifest.json: ${it.message}") }
        if (got.id != id || got.name != name) throw ExtensionException("this build's starter template does not hold the id $ID and the name $NAME")
        return renamed
    }

    /** [text] as a JSON string, quotes and all. */
    private fun literal(text: String): String = JsonPrimitive(text).toString()

    /** "my-lyrics" → "my_lyrics": what an extension id may hold. */
    private fun slug(folder: String): String {
        val s = folder.lowercase().map { if (it.isLetterOrDigit() && it.code < 128) it else '_' }.joinToString("")
            .replace(Regex("_+"), "_").trim('_')
        return (s.ifEmpty { "extension" }).let { if (it[0].isDigit()) "ext_$it" else it }
    }

    /** "my-lyrics" → "My Lyrics", 40 characters at most (a manifest name's limit). */
    private fun title(folder: String): String = folder.split('-', '_', ' ', '.').filter { it.isNotBlank() }
        .joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }
        .take(40).trim().ifBlank { "My Extension" }

    /** A new extension's editor settings: `myspoti` typed in main.js, checked when the folder is opened. */
    private val JS_CONFIG = """{
  "compilerOptions": { "allowJs": true, "checkJs": true, "noEmit": true },
  "include": ["main.js", "extension-types/index.d.ts"]
}
"""
}
