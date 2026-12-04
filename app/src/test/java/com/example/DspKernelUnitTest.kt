package com.example

import com.example.audio.AudiophileDspKernel
import com.example.model.DspState
import com.example.player.YouTubePlayerUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DspKernelUnitTest {

    @Test
    fun dspKernelProcessesStereoBufferAndProduces28BandTelemetryWithoutClipping() {
        val kernel = AudiophileDspKernel()
        kernel.configure(48000)
        kernel.updateState(
            DspState(
                subBassBoostDb = 6.0f,
                subHarmonicSynth = 0.5f,
                punchBassDb = 4.0f,
                vocalTrebleClarityDb = 3.5f,
                limiterCeilingDb = -0.5f,
                reverbAmount = 0.35f,
                stereoWidth = 1.4f,
                crossfeedAmount = 0.3f,
                delayLeftMs = 2.0f
            )
        )

        val frames = 2048
        val buffer = FloatArray(frames * 2)
        for (i in 0 until frames) {
            val sample = (0.7 * sin(2.0 * PI * 60.0 * i / 48000.0) +
                0.3 * sin(2.0 * PI * 3000.0 * i / 48000.0)).toFloat()
            buffer[i * 2] = sample
            buffer[i * 2 + 1] = sample
        }

        kernel.processStereoFloatBuffer(buffer, frames, applyDitherFor16Bit = false, forceFullChain = true)

        for (sample in buffer) {
            assertFalse("Sample must not be NaN", sample.isNaN())
            assertFalse("Sample must not be Infinite", sample.isInfinite())
            assertTrue("Limiter must keep sample bounded <= 1.0", abs(sample) <= 1.0f)
        }

        val telemetry = kernel.snapshotTelemetry(24, "Global Mix Session 0")
        assertEquals(28, telemetry.spectrumBands.size)
        assertEquals(28, telemetry.peakHoldBands.size)
        assertTrue(telemetry.peakDb <= 0f)
    }

    @Test
    fun youtubeExtractorParsesWatchShortAndShortsUrls() {
        assertEquals("dQw4w9WgXcQ", YouTubePlayerUtils.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubePlayerUtils.extractVideoId("https://youtu.be/dQw4w9WgXcQ?si=test"))
        assertEquals("dQw4w9WgXcQ", YouTubePlayerUtils.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(YouTubePlayerUtils.extractVideoId("not a youtube link"))
    }
}
