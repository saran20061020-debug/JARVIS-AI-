package com.example.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Low-overhead AudioRecord wake gate with a 1.0-second pre-roll ring buffer.
 *
 * When conversational speech energy is detected, it continues capturing briefly
 * until a short pause (or max ~2.2s), stops & releases AudioRecord cleanly, and
 * emits the full 16kHz 16-bit mono PCM utterance (including the opening "Hey")
 * so SpeechRecognizer never misses the first syllable of "Hey Jarvis".
 */
class WakeAudioGate(
    private val context: Context,
    private val onUtteranceCaptured: (ByteArray) -> Unit,
    private val onUnavailable: () -> Unit,
) {
    private val running = AtomicBoolean(false)
    @Volatile
    private var workerThread: Thread? = null
    @Volatile
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start() {
        if (running.get()) return
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            onUnavailable()
            return
        }

        val sampleRate = SAMPLE_RATE_HZ
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) {
            onUnavailable()
            return
        }
        val bufferSize = max(minBuf, 4096)

        val record = createAudioRecord(sampleRate, channelConfig, encoding, bufferSize)
        if (record == null) {
            onUnavailable()
            return
        }

        audioRecord = record
        running.set(true)

        val thread = Thread {
            val frameSamples = 1024 // ~64ms per frame at 16kHz
            val samples = ShortArray(frameSamples)
            // Keep ~1.0s of pre-roll frames (16 * 1024 * 2 bytes ≈ 32 KB)
            val preRollMaxFrames = 16
            val preRoll = ArrayDeque<ByteArray>(preRollMaxFrames)

            var ambientFloor = 220.0
            var voicedScore = 0
            var readErrorCount = 0

            // Short calibration window so hands-free wake arms quickly
            val nowStart = System.currentTimeMillis()
            val warmupEndMs = nowStart + 350L

            var capturing = false
            var captureStartMs = 0L
            var lastVoiceMs = 0L
            val captureBuffer = ByteArrayOutputStream(SAMPLE_RATE_HZ * 2 * 3)

            try {
                while (running.get()) {
                    val read = record.read(samples, 0, samples.size)
                    if (read <= 0) {
                        readErrorCount++
                        if (readErrorCount > 25) {
                            stopInternal()
                            onUnavailable()
                            return@Thread
                        }
                        continue
                    }
                    readErrorCount = 0

                    var sumSquares = 0.0
                    var zeroCrossings = 0
                    var peak = 0
                    var prev = samples[0].toInt()
                    for (i in 0 until read) {
                        val s = samples[i].toInt()
                        val a = abs(s)
                        if (a > peak) peak = a
                        sumSquares += s.toDouble() * s.toDouble()
                        if ((s >= 0 && prev < 0) || (s < 0 && prev >= 0)) {
                            zeroCrossings++
                        }
                        prev = s
                    }
                    val rms = sqrt(sumSquares / read)
                    val zcr = zeroCrossings.toDouble() / read
                    val pcmFrame = shortsToLittleEndianBytes(samples, read)
                    val nowMs = System.currentTimeMillis()

                    if (nowMs < warmupEndMs) {
                        ambientFloor = ((ambientFloor * 0.7) + (rms * 0.3)).coerceIn(80.0, 900.0)
                        if (preRoll.size >= preRollMaxFrames) preRoll.removeFirst()
                        preRoll.addLast(pcmFrame)
                        continue
                    }

                    // Tuned for conversational "Hey Jarvis" at normal arm's-length distance
                    val threshold = min(max(ambientFloor * 2.2, 420.0), 2200.0)
                    val isSpeechBand = zcr in 0.01..0.48
                    val notImpulse = peak <= (rms * 8.5)
                    val isVoiced = rms > threshold && isSpeechBand && notImpulse

                    if (!capturing) {
                        if (preRoll.size >= preRollMaxFrames) preRoll.removeFirst()
                        preRoll.addLast(pcmFrame)

                        if (isVoiced) {
                            voicedScore++
                            if (voicedScore >= 2) {
                                capturing = true
                                captureStartMs = nowMs
                                lastVoiceMs = nowMs
                                captureBuffer.reset()
                                for (frame in preRoll) {
                                    captureBuffer.write(frame)
                                }
                                preRoll.clear()
                            }
                        } else {
                            if (voicedScore > 0) voicedScore--
                            if (rms < threshold * 0.8) {
                                ambientFloor = ((ambientFloor * 0.94) + (rms * 0.06)).coerceIn(80.0, 900.0)
                            }
                        }
                    } else {
                        captureBuffer.write(pcmFrame)
                        if (rms > threshold * 0.75) {
                            lastVoiceMs = nowMs
                        }
                        val elapsed = nowMs - captureStartMs
                        val silenceElapsed = nowMs - lastVoiceMs
                        val doneQuiet = elapsed >= MIN_CAPTURE_MS && silenceElapsed >= END_SILENCE_MS
                        val doneMax = elapsed >= MAX_CAPTURE_MS
                        if (doneQuiet || doneMax) {
                            val pcmBytes = captureBuffer.toByteArray()
                            stopInternal()
                            onUtteranceCaptured(pcmBytes)
                            return@Thread
                        }
                    }
                }
            } catch (_: Exception) {
                stopInternal()
            } finally {
                releaseRecord(record)
            }
        }.apply {
            name = "JarvisWakeAudioGate"
            isDaemon = true
        }
        workerThread = thread
        thread.start()
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray, count: Int): ByteArray {
        val out = ByteArray(count * 2)
        var j = 0
        for (i in 0 until count) {
            val v = samples[i].toInt()
            out[j++] = (v and 0xFF).toByte()
            out[j++] = ((v ushr 8) and 0xFF).toByte()
        }
        return out
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(
        sampleRate: Int,
        channelConfig: Int,
        encoding: Int,
        bufferSize: Int,
    ): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            val rec = runCatching {
                AudioRecord(source, sampleRate, channelConfig, encoding, bufferSize)
            }.getOrNull() ?: continue

            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { rec.release() }
                continue
            }

            val started = runCatching { rec.startRecording() }.isSuccess
            if (started && rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                return rec
            }
            runCatching { rec.release() }
        }
        return null
    }

    fun stop() {
        stopInternal()
        val t = workerThread
        workerThread = null
        if (t != null && t !== Thread.currentThread()) {
            runCatching { t.join(250L) }
        }
    }

    private fun stopInternal() {
        running.set(false)
        val rec = audioRecord
        audioRecord = null
        releaseRecord(rec)
    }

    private fun releaseRecord(rec: AudioRecord?) {
        if (rec == null) return
        runCatching {
            if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                rec.stop()
            }
        }
        runCatching { rec.release() }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        private const val MIN_CAPTURE_MS = 650L
        private const val END_SILENCE_MS = 450L
        private const val MAX_CAPTURE_MS = 2_200L
    }
}
