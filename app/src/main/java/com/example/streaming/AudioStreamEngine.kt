package com.example.streaming

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight, optimized 8kHz 16-bit mono PCM audio capturer for microphone links.
 * Buffers the latest ~0.9s slice of audio in memory (<= 16KB raw / ~22KB Base64)
 * so each live frame upload carries crisp voice audio with minimal bandwidth.
 */
class MicAudioCapturer(private val context: Context) {

    private val isRunning = AtomicBoolean(false)
    private var audioRecord: AudioRecord? = null
    private var captureThread: Thread? = null
    private val bufferLock = Any()
    private val pcmBuffer = ByteArrayOutputStream()

    fun start() {
        if (isRunning.get()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(3200)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        }.getOrNull() ?: return

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            return
        }

        audioRecord = record
        isRunning.set(true)
        runCatching { record.startRecording() }.onFailure {
            stop()
            return
        }

        captureThread = Thread({
            val chunk = ByteArray(1600) // 100ms at 8kHz 16-bit mono
            while (isRunning.get()) {
                val read = runCatching { record.read(chunk, 0, chunk.size) }.getOrDefault(0)
                if (read > 0) {
                    synchronized(bufferLock) {
                        if (pcmBuffer.size() > MAX_RAW_CHUNK_BYTES) {
                            pcmBuffer.reset()
                        }
                        pcmBuffer.write(chunk, 0, read)
                    }
                }
            }
        }, "LensLinkMicCapture").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * Drains the accumulated microphone audio slice as Base64 for attachment to a StreamFrame.
     */
    fun drainBase64Chunk(): String {
        val raw: ByteArray
        synchronized(bufferLock) {
            if (pcmBuffer.size() == 0) return ""
            raw = pcmBuffer.toByteArray()
            pcmBuffer.reset()
        }
        val bounded = if (raw.size > MAX_RAW_CHUNK_BYTES) {
            raw.copyOfRange(raw.size - MAX_RAW_CHUNK_BYTES, raw.size)
        } else {
            raw
        }
        val b64 = Base64.encodeToString(bounded, Base64.NO_WRAP)
        return if (b64.length <= MAX_AUDIO_BASE64_CHARS) b64 else ""
    }

    fun stop() {
        isRunning.set(false)
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        captureThread = null
        synchronized(bufferLock) { pcmBuffer.reset() }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 8000
        private const val MAX_RAW_CHUNK_BYTES = 20_000 // ~1.25s at 8kHz 16-bit mono
        private const val MAX_AUDIO_BASE64_CHARS = 60_000
    }
}

/**
 * Low-latency 8kHz 16-bit mono AudioTrack player used by the Host viewer to play live
 * microphone audio chunks arriving on StreamFrame.audioBase64.
 */
class LiveAudioPlayer {

    private var track: AudioTrack? = null
    private var lastPlayedSeq: Long = -1L

    private fun ensureTrack(): AudioTrack? {
        if (track != null) return track
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                MicAudioCapturer.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val created = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(MicAudioCapturer.SAMPLE_RATE_HZ)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 4)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            created.play()
            track = created
            created
        } catch (e: Exception) {
            Log.w("LiveAudioPlayer", "Unable to initialize AudioTrack: ${e.message}")
            null
        }
    }

    fun playChunk(frameSeq: Long, audioBase64: String) {
        if (audioBase64.isBlank() || frameSeq == lastPlayedSeq) return
        lastPlayedSeq = frameSeq
        runCatching {
            val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
            if (bytes.isNotEmpty()) {
                ensureTrack()?.write(bytes, 0, bytes.size, AudioTrack.WRITE_NON_BLOCKING)
            }
        }
    }

    fun release() {
        lastPlayedSeq = -1L
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.release() }
        track = null
    }
}
