package com.music.spotui.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Puts the recap's own artifacts in the phone's gallery. No permission is asked for: from Android 10
 * an app may write into its own folder of the shared collections, which is what the poster and the
 * reel do, each marked pending until its bytes are written.
 */
object RecapMedia {
    private const val ALBUM = "Spotless"

    /** Writes [bitmap] to Pictures/Myspoti; false when the store refused it. */
    fun saveImage(context: Context, bitmap: Bitmap, name: String): Boolean = runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val wrote = runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } != null
        }.getOrDefault(false)
        if (!wrote) resolver.delete(uri, null, null)
        else resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        wrote
    }.getOrDefault(false)

    /** Copies the finished [file] into Movies/Myspoti; false when the store refused it. */
    fun saveVideo(context: Context, file: File, name: String): Boolean = runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$ALBUM")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val wrote = runCatching {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
        }.getOrDefault(false)
        if (!wrote) resolver.delete(uri, null, null)
        else resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        wrote
    }.getOrDefault(false)
}
