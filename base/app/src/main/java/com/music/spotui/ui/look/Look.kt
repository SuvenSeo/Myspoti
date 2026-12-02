package com.music.spotui.ui.look

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.music.spotui.data.preferences.Look
import com.music.spotui.data.preferences.LookPref

/** The look the screens below are drawn in; see [Look]. */
val LocalLook = compositionLocalOf { Look.CLASSIC }

/** Hands the chosen look ([LookPref.look]) to everything inside. */
@Composable
fun ProvideLook(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLook provides LookPref.look, content = content)
}

/**
 * Body text, captions, buttons: the font picked in Settings > Display > App font, Inter by
 * default. Its "Text" cut (opsz 14) at these sizes, its "Display" cut for titles
 * ([ImmersiveDisplay]), as that face does. See ui/theme/Fonts.kt for every choice.
 */
val ImmersiveSans: FontFamily
    get() = com.music.spotui.ui.theme.families(com.music.spotui.data.preferences.AppFontPref.current(Look.IMMERSIVE)).text

/** Titles, the player's title and the lyrics (20sp and up). */
val ImmersiveDisplay: FontFamily
    get() = com.music.spotui.ui.theme.families(com.music.spotui.data.preferences.AppFontPref.current(Look.IMMERSIVE)).display

/**
 * The phone's "Remove animations" setting, read once at the root (see App) for both looks.
 * Null where nothing provides it: [rememberReduceMotion] then reads the setting itself.
 */
val LocalReduceMotion = compositionLocalOf<Boolean?> { null }

/**
 * True when the phone asks for no animation ("Remove animations": the animator duration
 * scale is 0). Read once per composition; the setting rarely changes while a screen is up.
 */
@Composable
fun rememberReduceMotion(): Boolean = LocalReduceMotion.current ?: rememberReduceMotionSetting()

@Composable
private fun rememberReduceMotionSetting(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
