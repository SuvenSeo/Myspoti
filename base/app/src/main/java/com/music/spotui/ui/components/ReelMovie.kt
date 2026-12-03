package com.music.spotui.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/**
 * The reel as a short video: the cards the app drew, each pushed in slowly over a second and
 * crossfaded into the next, encoded by the phone's own H.264 encoder into an MP4.
 *
 * The frames are the recap's own bitmaps, not a screen recording: nothing of the app's controls is
 * in them. Everything here runs off the main thread and refuses quietly (false) when the phone has
 * no encoder to give, so the caller can still offer the still cards.
 */
object ReelMovie {
    const val WIDTH = 720
    const val HEIGHT = 1280
    const val FPS = 24

    /** Frames a card is on screen for: a second at [FPS]. */
    private const val FRAMES_PER_CARD = 24

    /** Frames the change from one card to the next takes. */
    private const val FADE_FRAMES = 6

    /** How far a card is pushed in while it is on screen. */
    private const val PUSH = 0.06f

    private const val BITRATE = 6_000_000
    private const val KEY_FRAME_SECONDS = 1
    private const val TIMEOUT_US = 10_000L

    fun frames(cards: Int): Int = cards * FRAMES_PER_CARD

    /** Writes the MP4 to [out]; false when the phone's encoder refused or failed. */
    fun encode(cards: List<Bitmap>, out: File, onProgress: (Float) -> Unit = {}): Boolean {
        if (cards.isEmpty()) return false
        val total = frames(cards.size)
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxStarted = false
        return try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEY_FRAME_SECONDS)
            }
            val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec = c
            c.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            c.start()
            val m = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = m
            var track = -1
            val info = MediaCodec.BufferInfo()
            val canvas = Canvas()
            val scratch = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(WIDTH * HEIGHT)
            var queued = 0
            var eosSent = false

            // Encoder → file, as AacTranscoder drains its own.
            fun drain(): Boolean {
                while (true) {
                    when (val o = c.dequeueOutputBuffer(info, 0)) {
                        MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            track = m.addTrack(c.outputFormat)
                            m.start()
                            muxStarted = true
                        }
                        else -> if (o >= 0) {
                            val buf = c.getOutputBuffer(o)
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                            if (info.size > 0 && buf != null && track >= 0) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                m.writeSampleData(track, buf, info)
                            }
                            c.releaseOutputBuffer(o, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                        }
                    }
                }
            }

            var done = false
            while (!done) {
                if (queued < total) {
                    val index = c.dequeueInputBuffer(TIMEOUT_US)
                    if (index >= 0) {
                        val image = c.getInputImage(index)
                        if (image == null) {
                            c.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        } else {
                            draw(canvas, cards, queued)
                            scratch.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
                            fill(image, pixels)
                            c.queueInputBuffer(index, 0, WIDTH * HEIGHT * 3 / 2, queued * 1_000_000L / FPS, 0)
                            onProgress(queued.toFloat() / total)
                            queued++
                        }
                    }
                } else if (!eosSent) {
                    // One more buffer, empty and stamped after the last frame, marks the end.
                    val end = c.dequeueInputBuffer(TIMEOUT_US)
                    if (end >= 0) {
                        c.queueInputBuffer(end, 0, 0, total * 1_000_000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosSent = true
                    }
                }
                done = drain()
            }
            onProgress(1f)
            true
        } catch (t: Throwable) {
            false
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            if (!muxStarted) runCatching { out.delete() }
        }
    }

    /** One frame: the card it belongs to, pushed in, over the card before it while they change. */
    private fun draw(canvas: Canvas, cards: List<Bitmap>, frame: Int) {
        val index = (frame / FRAMES_PER_CARD).coerceAtMost(cards.lastIndex)
        val within = frame - index * FRAMES_PER_CARD
        val t = within.toFloat() / (FRAMES_PER_CARD - 1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawColor(Color.BLACK)
        if (index > 0 && within < FADE_FRAMES) {
            paint.alpha = 255
            cover(canvas, cards[index - 1], 1f + PUSH, paint)
            paint.alpha = (255 * within / FADE_FRAMES.toFloat()).toInt()
        }
        cover(canvas, cards[index], 1f + PUSH * t, paint)
    }

    /** Draws [card] over the whole frame at [scale], cropped rather than distorted. */
    private fun cover(canvas: Canvas, card: Bitmap, scale: Float, paint: Paint) {
        val scaleTo = maxOf(WIDTH.toFloat() / card.width, HEIGHT.toFloat() / card.height) * scale
        val dw = card.width * scaleTo
        val dh = card.height * scaleTo
        val left = ((WIDTH - dw) / 2).toInt()
        val top = ((HEIGHT - dh) / 2).toInt()
        canvas.drawBitmap(card, null, Rect(left, top, left + dw.toInt(), top + dh.toInt()), paint)
    }

    /** ARGB pixels into the encoder's YUV 4:2:0 image, honouring its own strides. */
    private fun fill(image: Image, argb: IntArray) {
        val luma = image.planes[0]
        val u = image.planes[1]
        val v = image.planes[2]
        for (row in 0 until HEIGHT) {
            var pos = row * luma.rowStride
            var at = row * WIDTH
            for (col in 0 until WIDTH) {
                val p = argb[at++]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                luma.buffer.put(pos, (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte())
                pos += luma.pixelStride
            }
        }
        val halfW = (WIDTH + 1) / 2
        val halfH = (HEIGHT + 1) / 2
        for (row in 0 until halfH) {
            var uPos = row * u.rowStride
            var vPos = row * v.rowStride
            for (col in 0 until halfW) {
                val p = argb[(row * 2) * WIDTH + col * 2]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                u.buffer.put(uPos, (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte())
                v.buffer.put(vPos, (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte())
                uPos += u.pixelStride
                vPos += v.pixelStride
            }
        }
    }
}
