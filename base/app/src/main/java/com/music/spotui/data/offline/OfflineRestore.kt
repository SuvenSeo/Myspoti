package com.music.spotui.data.offline

/**
 * What the index and the files on the phone make together after a restore or a damaged index: the
 * songs that are really downloaded, the ones the index lists but whose file is gone (or is not the
 * file that was written), and the files the index does not list, which are kept aside and never
 * swept. The files are the last word: an entry without its file is not downloaded, so a restore
 * that brought the index back without the audio leaves nothing to be read as present.
 */
class RestoreResult(
    /** The index entries whose file is there, at the length the index recorded. */
    val downloaded: List<OfflineTrack>,
    /** The index entries whose file is gone or of another length: they are not downloaded any more. */
    val dropped: List<OfflineTrack>,
    /** Files the index does not list, by name: kept aside. */
    val strays: List<String>,
) {
    /** The songs the phone really has after the reconcile. */
    val tracks: List<OfflineTrack> get() = downloaded
}

object OfflineRestore {
    /**
     * [entries] against [files] (name to size) in the audio folder. An entry whose file is missing,
     * or whose size is not the one written (a download cut short by a restore or a full phone), is
     * dropped.
     */
    fun reconcile(entries: List<OfflineTrack>, files: Map<String, Long>): RestoreResult {
        val downloaded = mutableListOf<OfflineTrack>()
        val dropped = mutableListOf<OfflineTrack>()
        entries.forEach { e ->
            val size = files[e.file]
            if (size != null && (e.bytes <= 0 || size == e.bytes)) downloaded += e
            else dropped += e
        }
        val listed = entries.mapTo(HashSet()) { it.file }
        return RestoreResult(downloaded, dropped, files.keys.filter { it !in listed }.sorted())
    }
}
