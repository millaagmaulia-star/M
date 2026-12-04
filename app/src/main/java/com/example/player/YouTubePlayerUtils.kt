package com.example.player

import android.net.Uri

sealed interface YouTubeTarget {
    data class VideoId(val id: String) : YouTubeTarget
    data class SearchQuery(val query: String) : YouTubeTarget
}

object YouTubePlayerUtils {

    private val rawIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val vParamRegex = Regex("[?&]v=([A-Za-z0-9_-]{11})")
    private val shortUrlRegex = Regex("(?:youtu\\.be/|youtube\\.com/(?:embed/|shorts/|live/|v/))([A-Za-z0-9_-]{11})")

    fun parseInput(rawInput: String): YouTubeTarget? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        if (rawIdRegex.matches(trimmed)) {
            return YouTubeTarget.VideoId(trimmed)
        }

        vParamRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return YouTubeTarget.VideoId(id)
        }

        shortUrlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return YouTubeTarget.VideoId(id)
        }

        // Try URI parsing as fallback
        try {
            val uri = Uri.parse(trimmed)
            uri.getQueryParameter("v")?.takeIf { rawIdRegex.matches(it) }?.let { id ->
                return YouTubeTarget.VideoId(id)
            }
        } catch (_: Throwable) {
        }

        return YouTubeTarget.SearchQuery(trimmed)
    }

    fun buildSearchUrl(query: String): String {
        val encoded = Uri.encode(query)
        return "https://m.youtube.com/results?search_query=$encoded"
    }

    /**
     * Generates a clean, memory-safe YouTube IFrame Player HTML wrapper with Web Audio API
     * monitoring/cleanup hooks and origin matching to prevent Error 150/153.
     */
    fun buildIFrameHtml(videoId: String): String {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body { width: 100%; height: 100%; background: #05070B; overflow: hidden; }
  #player { position: absolute; inset: 0; width: 100%; height: 100%; border: 0; }
</style>
</head>
<body>
<div id="player"></div>
<script>
  var ytPlayer = null;
  var audioCtx = null;
  var activeVideoId = "$safeId";

  function initWebAudioMemorySafe() {
    try {
      var AC = window.AudioContext || window.webkitAudioContext;
      if (AC && !audioCtx) {
        audioCtx = new AC({ latencyHint: 'interactive' });
      }
    } catch (e) {}
  }

  window.rspCleanup = function() {
    try {
      if (ytPlayer && typeof ytPlayer.stopVideo === 'function') {
        ytPlayer.stopVideo();
      }
      if (ytPlayer && typeof ytPlayer.destroy === 'function') {
        ytPlayer.destroy();
      }
      ytPlayer = null;
    } catch (e) {}
    try {
      if (audioCtx && audioCtx.state !== 'closed') {
        audioCtx.close();
      }
      audioCtx = null;
    } catch (e) {}
  };

  window.addEventListener('pagehide', window.rspCleanup);
  window.addEventListener('beforeunload', window.rspCleanup);

  var tag = document.createElement('script');
  tag.src = "https://www.youtube.com/iframe_api";
  var firstScriptTag = document.getElementsByTagName('script')[0];
  firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

  function onYouTubeIframeAPIReady() {
    initWebAudioMemorySafe();
    ytPlayer = new YT.Player('player', {
      videoId: activeVideoId,
      width: '100%',
      height: '100%',
      playerVars: {
        autoplay: 1,
        controls: 1,
        playsinline: 1,
        rel: 0,
        modestbranding: 1,
        fs: 1,
        enablejsapi: 1,
        origin: 'https://www.youtube.com'
      },
      events: {
        onReady: function(event) {
          if (window.RSPBridge) {
            window.RSPBridge.onPlayerReady();
          }
          try {
            var data = event.target.getVideoData();
            if (data && data.title && window.RSPBridge) {
              window.RSPBridge.onVideoTitle(data.title);
            }
          } catch (e) {}
        },
        onStateChange: function(event) {
          if (audioCtx && audioCtx.state === 'suspended') {
            audioCtx.resume().catch(function(){});
          }
          if (window.RSPBridge) {
            window.RSPBridge.onPlaybackState(event.data);
            try {
              var data = event.target.getVideoData();
              if (data && data.title) {
                window.RSPBridge.onVideoTitle(data.title);
              }
            } catch (e) {}
          }
        },
        onError: function(event) {
          if (window.RSPBridge) {
            window.RSPBridge.onPlayerError(event.data);
          }
        }
      }
    });
  }

  window.rspLoadVideo = function(videoId) {
    activeVideoId = videoId;
    if (ytPlayer && typeof ytPlayer.loadVideoById === 'function') {
      ytPlayer.loadVideoById(videoId);
    }
  };

  window.rspSetPlaybackRate = function(rate) {
    if (ytPlayer && typeof ytPlayer.setPlaybackRate === 'function') {
      ytPlayer.setPlaybackRate(rate);
    }
  };

  window.rspTogglePlay = function() {
    if (!ytPlayer) return;
    var st = ytPlayer.getPlayerState();
    if (st === 1) ytPlayer.pauseVideo(); else ytPlayer.playVideo();
  };
</script>
</body>
</html>
        """.trimIndent()
    }
}
