package com.example

import com.example.player.YouTubePlayerUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DspKernelUnitTest {

    @Test
    fun extractYouTubeVideoIdParsesAllSupportedFormats() {
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubePlayerUtils.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubePlayerUtils.extractYouTubeVideoId("https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42s")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubePlayerUtils.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=share")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubePlayerUtils.extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubePlayerUtils.extractYouTubeVideoId("https://www.youtube.com/live/dQw4w9WgXcQ?feature=share")
        )
        assertEquals(11, YouTubePlayerUtils.DEFAULT_TEST_VIDEO_ID.length)
        assertNull(YouTubePlayerUtils.extractYouTubeVideoId("not a youtube link"))
    }

    @Test
    fun cleanEmbedHtmlContainsRequiredIframeAndFullBleedCss() {
        val html = YouTubePlayerUtils.buildCleanEmbedHtml("LXb3EKWsInQ")
        assertTrue(html.contains("https://www.youtube.com/embed/LXb3EKWsInQ?autoplay=1&playsinline=1&rel=0&modestbranding=1"))
        assertTrue(html.contains("allow=\"autoplay; encrypted-media; fullscreen\""))
        assertTrue(html.contains("background: #000;"))
    }
}
