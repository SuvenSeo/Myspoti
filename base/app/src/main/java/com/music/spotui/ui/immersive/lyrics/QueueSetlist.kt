package com.music.spotui.ui.immersive.lyrics

/** Visual sections only, never reorder the transport or mistake an unknown provider for Autoplay. */
internal object QueueSetlist {
    data class Run(val start: Int, val end: Int, val autoplay: Boolean) {
        fun headingKey(order: List<String>): String = "edition-queue-heading:${order[start]}"
    }

    fun runs(order: List<String>, nextHeading: String, isAutoplay: (String) -> Boolean): List<Run> {
        val marker = order.indexOf(nextHeading)
        if (marker < 0 || marker == order.lastIndex) return emptyList()
        return buildList {
            var start = marker + 1
            var autoplay = isAutoplay(order[start])
            for (i in start + 1 until order.size) {
                val nextAutoplay = isAutoplay(order[i])
                if (nextAutoplay == autoplay) continue
                add(Run(start, i, autoplay))
                start = i
                autoplay = nextAutoplay
            }
            add(Run(start, order.size, autoplay))
        }
    }
}
