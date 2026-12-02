package com.music.spotui.ui.components

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * The colours the app had before any page went full-bleed, and how many such pages are showing.
 * Two full-bleed pages can be on screen at once (an artist opened from an album): the second one
 * mounts while the first has already made the bars transparent, so it must not save *that* as the
 * colours to put back - it would restore a transparent bar to a page that needs it opaque. Only the
 * first page in saves, and only the last one out restores.
 */
private var showing = 0
private var savedStatusBar: Int? = null
private var savedNavigationBar: Int? = null
private var savedLightStatusBars = false
private var savedLightNavigationBars = false

/**
 * Lets a screen draw behind the status and navigation bars while it is shown, and puts the app's
 * own colours back when it leaves. Used by the pages whose artwork runs to the screen's edges (the
 * player, an album or a playlist): their content carries the bars itself, so the system painting
 * an opaque strip over it would cut the art.
 *
 * [darkIcons] is for a light backdrop, where the status bar's glyphs have to turn dark to be seen.
 */
@Composable
fun ClearSystemBars(darkIcons: Boolean = false) {
    val view = LocalView.current
    DisposableEffect(view, darkIcons) {
        val window = (view.context as? android.app.Activity)?.window
        if (window == null) return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        if (showing == 0) {
            savedStatusBar = window.statusBarColor
            savedNavigationBar = window.navigationBarColor
            savedLightStatusBars = controller.isAppearanceLightStatusBars
            savedLightNavigationBars = controller.isAppearanceLightNavigationBars
        }
        showing++
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        controller.isAppearanceLightStatusBars = darkIcons
        controller.isAppearanceLightNavigationBars = darkIcons
        onDispose {
            showing--
            // Back to the app's own bars only when the last full-bleed page has gone.
            if (showing <= 0) {
                showing = 0
                savedStatusBar?.let { window.statusBarColor = it }
                savedNavigationBar?.let { window.navigationBarColor = it }
                controller.isAppearanceLightStatusBars = savedLightStatusBars
                controller.isAppearanceLightNavigationBars = savedLightNavigationBars
            }
        }
    }
}
