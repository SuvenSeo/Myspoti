package com.music.spotui.data.offline

internal object ExtensionCacheNamespace {
    fun key(trackId: String, representation: String): String = "ext:v2:${trackId.length}:$trackId:$representation"
}
