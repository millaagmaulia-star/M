package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.AudioTelemetry
import com.example.model.DspState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Media3 AudioProcessor executing real-time 64-bit internal / 32-bit float DSP on ExoPlayer's
 * audio rendering thread with pre-allocated buffers and throttled telemetry updates.
 */
@OptIn(UnstableApi::class)
class DspAudioProcessor : BaseAudioProcessor() {

    private val kernel = AudiophileDspKernel()
    private var scratchFloatBuffer = FloatArray(4096 * 2)
    private var lastTelemetryEmitMs = 0L

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    fun updateDspState(state: DspState) {
        kernel.updateState(state)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_24BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_32BIT

        if (!supported || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        kernel.configure(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount
        val bytesPerSample = when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_FLOAT, C.ENCODING_PCM_32BIT -> 4
            else -> return
        }

        val frameCount = remaining / (channels * bytesPerSample)
        if (frameCount <= 0) return

        val requiredFloats = frameCount * 2
        if (scratchFloatBuffer.size < requiredFloats) {
            scratchFloatBuffer = FloatArray(requiredFloats)
        }

        // Convert incoming PCM to normalized stereo [-1f, 1f]
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                val scale = 1f / 32768f
                for (i in 0 until frameCount) {
                    val l = inputBuffer.short.toFloat() * scale
                    val r = if (channels == 2) inputBuffer.short.toFloat() * scale else l
                    scratchFloatBuffer[i * 2] = l
                    scratchFloatBuffer[i * 2 + 1] = r
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                for (i in 0 until frameCount) {
                    val l = inputBuffer.float
                    val r = if (channels == 2) inputBuffer.float else l
                    scratchFloatBuffer[i * 2] = l
                    scratchFloatBuffer[i * 2 + 1] = r
                }
            }
            C.ENCODING_PCM_24BIT -> {
                val scale = 1f / 8388608f
                for (i in 0 until frameCount) {
                    val l = readInt24(inputBuffer) * scale
                    val r = if (channels == 2) readInt24(inputBuffer) * scale else l
                    scratchFloatBuffer[i * 2] = l
                    scratchFloatBuffer[i * 2 + 1] = r
                }
            }
            C.ENCODING_PCM_32BIT -> {
                val scale = 1f / 2147483648f
                for (i in 0 until frameCount) {
                    val l = inputBuffer.int.toFloat() * scale
                    val r = if (channels == 2) inputBuffer.int.toFloat() * scale else l
                    scratchFloatBuffer[i * 2] = l
                    scratchFloatBuffer[i * 2 + 1] = r
                }
            }
        }

        // Execute multi-stage audiophile DSP with linear parameter interpolation
        kernel.processStereoFloatBuffer(
            samples = scratchFloatBuffer,
            frameCount = frameCount,
            applyDitherFor16Bit = (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT)
        )

        // Write processed audio to output buffer
        val outBuf = replaceOutputBuffer(frameCount * channels * bytesPerSample)
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                for (i in 0 until frameCount) {
                    val l = (scratchFloatBuffer[i * 2] * 32767f).toInt().coerceIn(-32768, 32767)
                    outBuf.putShort(l.toShort())
                    if (channels == 2) {
                        val r = (scratchFloatBuffer[i * 2 + 1] * 32767f).toInt().coerceIn(-32768, 32767)
                        outBuf.putShort(r.toShort())
                    }
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                for (i in 0 until frameCount) {
                    outBuf.putFloat(scratchFloatBuffer[i * 2])
                    if (channels == 2) {
                        outBuf.putFloat(scratchFloatBuffer[i * 2 + 1])
                    }
                }
            }
            C.ENCODING_PCM_24BIT -> {
                for (i in 0 until frameCount) {
                    val l = (scratchFloatBuffer[i * 2] * 8388607f).toInt().coerceIn(-8388608, 8388607)
                    writeInt24(outBuf, l)
                    if (channels == 2) {
                        val r = (scratchFloatBuffer[i * 2 + 1] * 8388607f).toInt().coerceIn(-8388608, 8388607)
                        writeInt24(outBuf, r)
                    }
                }
            }
            C.ENCODING_PCM_32BIT -> {
                for (i in 0 until frameCount) {
                    val l = (scratchFloatBuffer[i * 2] * 2147483647f).toInt()
                    outBuf.putInt(l)
                    if (channels == 2) {
                        val r = (scratchFloatBuffer[i * 2 + 1] * 2147483647f).toInt()
                        outBuf.putInt(r)
                    }
                }
            }
        }
        outBuf.flip()

        // Emit throttled telemetry (~30Hz) without blocking the audio thread
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastTelemetryEmitMs >= 33L) {
            lastTelemetryEmitMs = now
            val bitDepth = when (inputAudioFormat.encoding) {
                C.ENCODING_PCM_16BIT -> 16
                C.ENCODING_PCM_24BIT -> 24
                else -> 32
            }
            val backend = "Media3 Float DSP (${min(inputAudioFormat.sampleRate, 192000) / 1000}kHz)"
            _telemetry.value = kernel.snapshotTelemetry(bitDepth, backend)
        }
    }

    override fun onFlush() {
        kernel.resetState()
    }

    override fun onReset() {
        kernel.resetState()
    }

    private fun readInt24(buffer: ByteBuffer): Int {
        val b0 = buffer.get().toInt() and 0xFF
        val b1 = buffer.get().toInt() and 0xFF
        val b2 = buffer.get().toInt() // signed MSB
        return (b2 shl 16) or (b1 shl 8) or b0
    }

    private fun writeInt24(buffer: ByteBuffer, value: Int) {
        buffer.put((value and 0xFF).toByte())
        buffer.put(((value shr 8) and 0xFF).toByte())
        buffer.put(((value shr 16) and 0xFF).toByte())
    }
}
