package com.music.spotui.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.myspoti.engine.R
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer

/**
 * The Quick Settings tile: tap to play or pause the song on screen, or to open the app when
 * nothing is there. The state is the player's own ([SongPlayer]); the app asks for a refresh
 * whenever the now-playing state changes ([refresh]).
 */
class MusicTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        update()
    }

    override fun onClick() {
        if (current().action == MusicTileState.Action.OPEN) {
            openApp()
            return
        }
        // The player answers at once: the tile flips with the tap, the next state confirms it.
        if (SongPlayer.isPlaying()) SongPlayer.pause(by = "tile") else SongPlayer.play(by = "tile")
        update()
    }

    private fun current() = MusicTileState(
        playing = SongPlayer.isPlaying(),
        hasSong = Graph.currentSongState.title.value.isNotBlank(),
    )

    private fun update() {
        val tile = qsTile ?: return
        val state = current()
        tile.state = if (state.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = Graph.currentSongState.title.value.takeIf { state.hasSong } ?: getString(R.string.tile_open_app)
        tile.icon = Icon.createWithResource(this,
            if (state.showsPause) app.myspoti.host.android.R.drawable.msp_ic_pause else app.myspoti.host.android.R.drawable.msp_ic_play)
        tile.updateTile()
    }

    private fun openApp() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return
        val pending = PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(pending)
        else @Suppress("DEPRECATION") startActivityAndCollapse(launch)
    }

    companion object {
        /** The player's state changed: asks the system to draw the tile again (nothing happens when it is not added). */
        fun refresh(context: Context, playing: Boolean, hasSong: Boolean, title: String) {
            // The player reports several times a second; only a state the tile would draw reaches it.
            val shown = "$playing|$hasSong|$title"
            if (shown == lastShown) return
            lastShown = shown
            runCatching { requestListeningState(context, ComponentName(context, MusicTile::class.java)) }
        }

        @Volatile private var lastShown: String? = null
    }
}
