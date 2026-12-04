package com.example.player

import android.net.Uri

object YouTubePlayerUtils {

    // Built-in embed-enabled audiophile sound test music video loaded on initial launch
    const val DEFAULT_TEST_VIDEO_ID = "LXb3EKWsInQ"

    private val rawIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val vParamRegex = Regex("[?&]v=([A-Za-z0-9_-]{11})")
    private val pathSegmentRegex = Regex(
        "(?:youtu\\.be/|youtube\\.com/(?:embed/|shorts/|live/|v/)|m\\.youtube\\.com/(?:shorts/|live/|embed/|v/))([A-Za-z0-9_-]{11})"
    )

    /**
     * Extracts the 11-character YouTube Video ID from any common YouTube URL format:
     * youtu.be/, youtube.com/watch?v=, m.youtube.com/watch?v=, shorts/, live/, embed/, or raw ID.
     */
    fun extractYouTubeVideoId(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null

        if (rawIdRegex.matches(trimmed)) {
            return trimmed
        }

        vParamRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        pathSegmentRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

        try {
            val uri = Uri.parse(trimmed)
            uri.getQueryParameter("v")?.takeIf { rawIdRegex.matches(it) }?.let { return it }
            val host = uri.host?.lowercase() ?: ""
            if (host.contains("youtu.be") || host.contains("youtube.com")) {
                val segs = uri.pathSegments
                for (i in segs.indices) {
                    val seg = segs[i]
                    if (rawIdRegex.matches(seg)) return seg
                }
            }
        } catch (_: Throwable) {
        }

        return null
    }

    /**
     * Builds full-bleed 100% HTML wrapper embedding YouTube video without webpage/comments.
     */
    fun buildCleanEmbedHtml(videoId: String): String {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
  html, body {
    margin: 0;
    padding: 0;
    background: #000;
    width: 100%;
    height: 100%;
    overflow: hidden;
  }
  iframe {
    border: 0;
    width: 100%;
    height: 100%;
    display: block;
  }
</style>
</head>
<body>
<iframe
  src="https://www.youtube.com/embed/$safeId?autoplay=1&playsinline=1&rel=0&modestbranding=1"
  allow="autoplay; encrypted-media; fullscreen"
  allowfullscreen>
</iframe>
</body>
</html>
        """.trimIndent()
    }
}
