package com.music.spotui.ui.components

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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
        val statusBar = window.statusBarColor
        val navigationBar = window.navigationBarColor
        val lightStatusBars = controller.isAppearanceLightStatusBars
        val lightNavigationBars = controller.isAppearanceLightNavigationBars
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        controller.isAppearanceLightStatusBars = darkIcons
        controller.isAppearanceLightNavigationBars = darkIcons
        onDispose {
            window.statusBarColor = statusBar
            window.navigationBarColor = navigationBar
            controller.isAppearanceLightStatusBars = lightStatusBars
            controller.isAppearanceLightNavigationBars = lightNavigationBars
        }
    }
}
