package app.myspoti.desktop

import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The desktop app's own log, `~/.local/share/myspoti/myspoti.log`: one line per event of the
 * account's page and per failed command, started over when it passes 4 MB.
 */
object DesktopLog {
    private val file = File(Browser.dataDir, "myspoti.log")
    private val time = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private const val MAX_BYTES = 4L * 1024 * 1024

    @Synchronized
    fun line(text: String) {
        runCatching {
            if (file.length() > MAX_BYTES) file.writeText("")
            file.appendText("${LocalTime.now().format(time)} ${text.take(600)}\n")
        }
    }
}
