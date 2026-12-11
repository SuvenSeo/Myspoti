package com.music.spotui.ui.immersive

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Spotless's own colours for Immersive art that has no cover of its own, built on the look's pink
 * accent rather than on another app's palette.
 *
 * The Liked Songs sleeve runs from the accent pink through coral to amber. A white heart sits on
 * its middle, coral, which measures 3.3:1 against white, above the 3:1 an icon needs.
 */
object ImmersiveIdentity {
    val LikedPink = Color(0xFFE63E6D)
    val LikedCoral = Color(0xFFF0605A)
    val LikedAmber = Color(0xFFF79A52)

    /** The Liked Songs sleeve, corner to corner. */
    val LikedSleeve: Brush get() = Brush.linearGradient(listOf(LikedPink, LikedCoral, LikedAmber))

    /** The page wash behind Liked Songs: the sleeve's colours, deepened toward the bottom so white text stays readable. */
    val LikedWash: List<Color> = listOf(LikedPink, LikedCoral, Color(0xFF8C2A4A), Color(0xFF3A1222))

    /** The single tint a Liked Songs page takes where one colour is needed. */
    val LikedTint = Color(0xFF8C2A4A)
}
