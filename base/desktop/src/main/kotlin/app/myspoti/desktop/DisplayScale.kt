package app.myspoti.desktop

import java.util.concurrent.TimeUnit
import kotlin.math.floor

/**
 * The scale the desktop asks of the window when Java does not see it. GNOME on Wayland with
 * XWayland's own scaling (`xwayland-native-scaling`), and KDE's "apply scaling themselves", give
 * X11 apps their full-size screen and say the scale only in `Xft.dpi` (192 at 200 %): Java reads
 * `GDK_SCALE` and GNOME's old `scaling-factor`, not that, and drew the window at 100 %, every
 * text and cover half its size. Read here before anything of AWT starts, and told to Java as
 * `sun.java2d.uiScale` (whole steps only on Linux); a remainder (150 %) is [extra], applied to
 * Compose's density.
 */
object DisplayScale {
    /** The density over AWT's, for a fractional scale (1.5 at 150 %, 1 when whole or unknown). */
    var extra: Float = 1f
        private set

    /** `Xft.dpi` in the output of `xrdb -query`; null when it is not there. */
    fun xftDpi(xrdb: String): Float? = xrdb.lines().firstNotNullOfOrNull { line ->
        Regex("""^\s*Xft\.dpi:\s*([0-9.]+)\s*$""").find(line)?.groupValues?.get(1)?.toFloatOrNull()
    }?.takeIf { it in 48f..480f }

    /**
     * The scale to apply ourselves, or null when Java's own applies: `MYSPOTI_SCALE` when set,
     * else nothing when `GDK_SCALE` or `J2D_UISCALE` is set (Java reads them), else `Xft.dpi` / 96
     * from [xrdb] when it says more than 100 %.
     */
    fun linuxScale(env: (String) -> String?, xrdb: () -> String?): Float? {
        env("MYSPOTI_SCALE")?.trim()?.toFloatOrNull()?.takeIf { it in 0.5f..4f }?.let { return it }
        if (!env("GDK_SCALE").isNullOrBlank() || !env("J2D_UISCALE").isNullOrBlank()) return null
        val dpi = xrdb()?.let(::xftDpi) ?: return null
        return (dpi / 96f).takeIf { it >= 1.1f }
    }

    /** Applies the scale (Linux; a scale set by hand with `-Dsun.java2d.uiScale` is left alone). Call first in main. */
    fun apply() {
        if (!Platform.isLinux || System.getProperty("sun.java2d.uiScale") != null) return
        val scale = runCatching { linuxScale(System::getenv, ::readXrdb) }.getOrNull() ?: return
        val whole = floor(scale).toInt().coerceAtLeast(1)
        if (whole >= 2) System.setProperty("sun.java2d.uiScale", whole.toString())
        extra = scale / whole
    }

    private fun readXrdb(): String? {
        if (System.getenv("DISPLAY").isNullOrBlank()) return null
        val p = runCatching { ProcessBuilder("xrdb", "-query").redirectErrorStream(true).start() }.getOrNull() ?: return null
        if (!p.waitFor(1500, TimeUnit.MILLISECONDS)) { p.destroy(); return null }
        return p.inputStream.bufferedReader().use { it.readText() }
    }
}
