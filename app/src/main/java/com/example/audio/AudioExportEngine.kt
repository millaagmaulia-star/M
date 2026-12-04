package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import com.example.model.DspState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * High-quality offline audio mastering exporter.
 * Decodes local FLAC/WAV/MP3/MP4 audio via MediaExtractor + MediaCodec,
 * processes every frame through AudiophileDspKernel, and writes a 24-bit PCM WAV file.
 */
class AudioExportEngine(private val context: Context) {

    suspend fun exportProcessedWav(
        sourceUri: Uri,
        outputUri: Uri,
        dspState: DspState,
        onProgress: (Float, String) -> Unit
    ): Result<String> = withContext(Dispatchers.Default) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val tempPcmFile = File.createTempFile("rsp_export_", ".pcm", context.cacheDir)

        try {
            onProgress(0.05f, "Inspecting Hi-Res audio stream...")
            extractor.setDataSource(context, sourceUri, null)

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }

            if (audioTrackIndex == -1 || audioFormat == null) {
                return@withContext Result.failure(IllegalStateException("No audio track found in selected file"))
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else {
                1L
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            var sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            var pcmEncoding = android.media.AudioFormat.ENCODING_PCM_16BIT

            val kernel = AudiophileDspKernel().apply {
                configure(sampleRate)
                updateState(dspState)
            }

            var totalFramesWritten = 0L
            var sawInputEos = false
            var sawOutputEos = false
            val bufferInfo = MediaCodec.BufferInfo()
            var floatScratch = FloatArray(8192)
            val byteOutScratch = ByteArray(8192 * 3)

            BufferedOutputStream(FileOutputStream(tempPcmFile), 65536).use { pcmOut ->
                while (!sawOutputEos) {
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    val pts = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                    val prog = (pts.toFloat() / durationUs.toFloat()).coerceIn(0.05f, 0.85f)
                                    onProgress(prog, "Mastering DSP (${sampleRate / 1000}kHz / 24-bit)...")
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                kernel.configure(sampleRate)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                            ) {
                                pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)

                                val bytesPerSample = if (pcmEncoding == android.media.AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                                val frames = bufferInfo.size / (channelCount * bytesPerSample)
                                if (frames > 0) {
                                    if (floatScratch.size < frames * 2) {
                                        floatScratch = FloatArray(frames * 2)
                                    }
                                    if (bytesPerSample == 4) {
                                        for (i in 0 until frames) {
                                            val l = outBuf.float
                                            val r = if (channelCount == 2) outBuf.float else l
                                            floatScratch[i * 2] = l
                                            floatScratch[i * 2 + 1] = r
                                        }
                                    } else {
                                        val scale = 1f / 32768f
                                        for (i in 0 until frames) {
                                            val l = outBuf.short.toFloat() * scale
                                            val r = if (channelCount == 2) outBuf.short.toFloat() * scale else l
                                            floatScratch[i * 2] = l
                                            floatScratch[i * 2 + 1] = r
                                        }
                                    }

                                    kernel.processStereoFloatBuffer(floatScratch, frames, applyDitherFor16Bit = false)

                                    // Write 24-bit stereo little-endian PCM
                                    val neededBytes = frames * 6
                                    val outBytes = if (byteOutScratch.size >= neededBytes) byteOutScratch else ByteArray(neededBytes)
                                    var writePos = 0
                                    for (i in 0 until frames * 2) {
                                        val sample24 = (floatScratch[i] * 8388607f).toInt().coerceIn(-8388608, 8388607)
                                        outBytes[writePos++] = (sample24 and 0xFF).toByte()
                                        outBytes[writePos++] = ((sample24 shr 8) and 0xFF).toByte()
                                        outBytes[writePos++] = ((sample24 shr 16) and 0xFF).toByte()
                                    }
                                    pcmOut.write(outBytes, 0, neededBytes)
                                    totalFramesWritten += frames
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                    }
                }
            }

            onProgress(0.92f, "Writing 24-bit WAV container...")
            val dataByteSize = totalFramesWritten * 2L * 3L
            context.contentResolver.openOutputStream(outputUri)?.use { finalOut ->
                BufferedOutputStream(finalOut, 65536).use { buffered ->
                    writeWavHeader24Bit(buffered, sampleRate, 2, dataByteSize)
                    FileInputStream(tempPcmFile).use { pcmIn ->
                        val copyBuf = ByteArray(65536)
                        while (true) {
                            val read = pcmIn.read(copyBuf)
                            if (read <= 0) break
                            buffered.write(copyBuf, 0, read)
                        }
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file"))

            onProgress(1.0f, "Export complete")
            Result.success("Exported 24-bit / ${sampleRate / 1000}kHz mastered WAV")
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
            tempPcmFile.delete()
        }
    }

    private fun writeWavHeader24Bit(
        out: BufferedOutputStream,
        sampleRate: Int,
        channels: Int,
        dataSize: Long
    ) {
        val bitsPerSample = 24
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val totalDataLen = (dataSize + 36L).coerceAtMost(0xFFFFFFFFL).toInt()
        val dataLen32 = dataSize.coerceAtMost(0xFFFFFFFFL).toInt()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // PCM linear
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataLen32)
        }
        out.write(header.array())
    }
}
