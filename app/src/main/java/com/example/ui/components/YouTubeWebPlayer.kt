package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.player.YouTubePlayerUtils
import com.example.player.YouTubeTarget
import com.example.ui.theme.CyanPrecision
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeWebPlayer(
    videoId: String?,
    searchUrl: String?,
    tempoMultiplier: Float,
    isBypassed: Boolean,
    errorMessage: String?,
    onVideoPickedFromSearch: (String) -> Unit,
    onTitleUpdated: (String) -> Unit,
    onPlaybackStateChanged: (Int) -> Unit,
    onPlayerError: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf<String?>(null) }

    // Empty state before user pastes URL or opens local file
    if (videoId == null && searchUrl == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StudioAbyss),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_backdrop),
                contentDescription = "RSPmusic studio mastering room",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.42f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioAbyss.copy(alpha = 0.72f),
                                StudioAbyss.copy(alpha = 0.45f),
                                StudioAbyss.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(CyanPrecision.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = CyanPrecision,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Audiophile YouTube & Hi-Res Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Paste a YouTube link, search above, or open a local FLAC / WAV / MP3 / MP4 file for real-time DSP mastering.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                Lifecycle.Event.ON_DESTROY -> {
                    webViewRef?.let { wv ->
                        try {
                            wv.evaluateJavascript("if(window.rspCleanup) window.rspCleanup();", null)
                            wv.loadUrl("about:blank")
                            wv.stopLoading()
                            wv.destroy()
                        } catch (_: Throwable) {
                        }
                    }
                    webViewRef = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.let { wv ->
                try {
                    wv.evaluateJavascript("if(window.rspCleanup) window.rspCleanup();", null)
                    wv.loadUrl("about:blank")
                    wv.stopLoading()
                    wv.destroy()
                } catch (_: Throwable) {
                }
            }
            webViewRef = null
        }
    }

    // Update YouTube playback speed when DSP tempo changes
    LaunchedEffect(tempoMultiplier, isBypassed, videoId) {
        if (videoId != null) {
            val rate = if (isBypassed) 1.0f else tempoMultiplier.coerceIn(0.5f, 2.0f)
            webViewRef?.evaluateJavascript("if(window.rspSetPlaybackRate) window.rspSetPlaybackRate($rate);", null)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(StudioAbyss)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onPlayerReady() {
                                // Handled via main thread post if needed
                            }

                            @JavascriptInterface
                            fun onVideoTitle(title: String) {
                                post { onTitleUpdated(title) }
                            }

                            @JavascriptInterface
                            fun onPlaybackState(state: Int) {
                                post { onPlaybackStateChanged(state) }
                            }

                            @JavascriptInterface
                            fun onPlayerError(code: Int) {
                                post { onPlayerError(code) }
                            }
                        },
                        "RSPBridge"
                    )
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString() ?: return false
                            // Intercept video watch clicks during YouTube search browsing
                            if (searchUrl != null && (url.contains("watch?v=") || url.contains("youtu.be/") || url.contains("/shorts/"))) {
                                val parsed = YouTubePlayerUtils.parseInput(url)
                                if (parsed is YouTubeTarget.VideoId) {
                                    onVideoPickedFromSearch(parsed.id)
                                    return true
                                }
                            }
                            return false
                        }
                    }
                    webViewRef = this
                }
            },
            update = { wv ->
                val targetKey = when {
                    videoId != null -> "vid:$videoId"
                    searchUrl != null -> "search:$searchUrl"
                    else -> null
                }
                if (targetKey != null && targetKey != lastLoadedKey) {
                    lastLoadedKey = targetKey
                    if (videoId != null) {
                        val html = YouTubePlayerUtils.buildIFrameHtml(videoId)
                        wv.loadDataWithBaseURL(
                            "https://www.youtube.com",
                            html,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    } else if (searchUrl != null) {
                        wv.loadUrl(searchUrl)
                    }
                }
            }
        )

        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioAbyss.copy(alpha = 0.9f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
