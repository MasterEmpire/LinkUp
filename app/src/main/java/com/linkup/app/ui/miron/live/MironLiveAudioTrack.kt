package com.linkup.app.ui.miron.live

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

class MironLiveAudioTrack(@Suppress("UNUSED_PARAMETER") private val scope: CoroutineScope) {
    private val sampleRate = 24000
    private val executor = Executors.newSingleThreadExecutor()
    private var track: AudioTrack? = null
    private val samplesWritten = AtomicLong(0L)
    private val flushGeneration = AtomicInteger(0)
    @Volatile private var isReleased = false

    private fun ensureTrack(): AudioTrack? {
        if (track != null && track?.state == AudioTrack.STATE_INITIALIZED) return track
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufSize = max(minBuf * 4, sampleRate * 2) // ~1s ring buffer
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufSize)
                .build().also { t ->
                    t.play()
                    track = t
                }
        } catch (_: Exception) {
            null
        }
    }

    fun currentPlaybackSec(): Double {
        val t = track ?: return 0.0
        return try {
            if (t.state != AudioTrack.STATE_INITIALIZED) 0.0
            else (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL).toDouble() / sampleRate.toDouble()
        } catch (_: Exception) {
            0.0
        }
    }

    fun queuedTailSec(): Double = samplesWritten.get().toDouble() / sampleRate.toDouble()

    fun remainingAudioMs(): Long {
        val remSec = queuedTailSec() - currentPlaybackSec()
        return if (remSec > 0.0) (remSec * 1000.0).toLong() else 0L
    }

    fun enqueueBase64Pcm16(base64Data: String) {
        if (base64Data.isBlank() || isReleased) return
        val myGen = flushGeneration.get()
        try {
            executor.execute {
                if (isReleased || myGen != flushGeneration.get()) return@execute
                try {
                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                    val evenLen = bytes.size - (bytes.size % 2)
                    if (evenLen <= 0) return@execute

                    // Micro edge anti-pop smoothing (~1.5ms = 36 samples)
                    val samples = evenLen / 2
                    val fadeSamples = min(36, samples / 4)
                    if (fadeSamples > 0) {
                        for (i in 0 until fadeSamples) {
                            val factor = i.toFloat() / fadeSamples.toFloat()
                            applySampleScale(bytes, i, factor)
                            applySampleScale(bytes, samples - 1 - i, factor)
                        }
                    }

                    if (isReleased || myGen != flushGeneration.get()) return@execute
                    val t = ensureTrack() ?: return@execute
                    if (t.playState != AudioTrack.PLAYSTATE_PLAYING) t.play()
                    val writtenBytes = t.write(bytes, 0, evenLen)
                    if (writtenBytes > 0 && myGen == flushGeneration.get()) {
                        samplesWritten.addAndGet((writtenBytes / 2).toLong())
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun applySampleScale(bytes: ByteArray, sampleIdx: Int, factor: Float) {
        val bIdx = sampleIdx * 2
        val lo = bytes[bIdx].toInt() and 0xFF
        val hi = bytes[bIdx + 1].toInt()
        val raw = (hi shl 8) or lo
        val scaled = (raw * factor).toInt().coerceIn(-32768, 32767)
        bytes[bIdx] = (scaled and 0xFF).toByte()
        bytes[bIdx + 1] = ((scaled shr 8) and 0xFF).toByte()
    }

    private fun releaseTrackLocked() {
        try {
            track?.pause()
            track?.flush()
            track?.release()
        } catch (_: Exception) {}
        track = null
        samplesWritten.set(0L)
    }

    fun stopAndFlush() {
        flushGeneration.incrementAndGet()
        samplesWritten.set(0L)
        if (isReleased) return
        try {
            executor.execute { releaseTrackLocked() }
        } catch (_: RejectedExecutionException) {
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        flushGeneration.incrementAndGet()
        samplesWritten.set(0L)
        try {
            executor.execute {
                releaseTrackLocked()
                executor.shutdown()
            }
        } catch (_: RejectedExecutionException) {
            executor.shutdown()
        }
    }
}