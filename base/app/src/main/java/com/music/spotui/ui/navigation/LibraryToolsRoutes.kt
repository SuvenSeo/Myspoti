package com.music.spotui.ui.navigation

/**
 * The two routes of the library tools ("Ask your library" and the "Playlist doctor"). They are
 * entries of the app's [Routes] like any other: add them to Routes.kt and map them in MyNavHost:
 *
 * ```
 * page(AskLibraryRoute.route) { ImmersiveAskLibraryScreen(navHostController) }
 * page(PlaylistDoctorRoute.route) { ImmersivePlaylistDoctorScreen(navHostController) }
 * ```
 */
object AskLibraryRoute : Routes(0, "AskLibrary", "asklibrary")

object PlaylistDoctorRoute : Routes(0, "PlaylistDoctor", "playlistdoctor")
