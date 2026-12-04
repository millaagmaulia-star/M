package com.example.player

import android.net.Uri

object YouTubePlayerUtils {

    private val rawIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val vParamRegex = Regex("[?&]v=([A-Za-z0-9_-]{11})")
    private val shortUrlRegex = Regex("(?:youtu\\.be/|youtube\\.com/(?:embed/|shorts/|live/|v/))([A-Za-z0-9_-]{11})")

    /**
     * Automatically extracts an 11-character YouTube Video ID from youtu.be/, youtube.com/watch?v=,
     * shorts/, live/, embed/, or raw ID. Returns null if the input is not a valid YouTube link/ID.
     */
    fun extractVideoId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        if (rawIdRegex.matches(trimmed)) {
            return trimmed
        }

        vParamRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        shortUrlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

        try {
            val uri = Uri.parse(trimmed)
            uri.getQueryParameter("v")?.takeIf { rawIdRegex.matches(it) }?.let { return it }
        } catch (_: Throwable) {
        }

        return null
    }

    /**
     * Builds clean 16:9 HTML wrapper embedding https://www.youtube.com/embed/{VIDEO_ID}
     * with zero web clutter, comments, or related distractions.
     */
    fun buildCleanEmbedHtml(videoId: String): String {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        val embedUrl = "https://www.youtube.com/embed/$safeId?autoplay=1&controls=1&rel=0&modestbranding=1&playsinline=1&enablejsapi=1&origin=https://www.youtube.com"
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body { width: 100%; height: 100%; background: #0A0A0C; overflow: hidden; }
  iframe { position: absolute; inset: 0; width: 100%; height: 100%; border: 0; }
</style>
</head>
<body>
<iframe id="yt-embed"
  src="$embedUrl"
  allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
  allowfullscreen>
</iframe>
<script>
  window.rspCleanup = function() {
    try {
      var frame = document.getElementById('yt-embed');
      if (frame) {
        frame.src = 'about:blank';
        frame.remove();
      }
    } catch (e) {}
  };
  window.addEventListener('pagehide', window.rspCleanup);
  window.addEventListener('beforeunload', window.rspCleanup);
</script>
</body>
</html>
        """.trimIndent()
    }
}
