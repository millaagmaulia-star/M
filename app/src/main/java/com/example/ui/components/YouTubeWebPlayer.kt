package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.player.YouTubePlayerUtils
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioAbyss

private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * Isolated 16:9 YouTube HTML5 IFrame WebView Player.
 * State is completely decoupled from DSP sliders/knobs using remember inside AndroidView so
 * adjusting EQ, Sub-Bass, or switching tabs never reloads or interrupts playback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeWebPlayer(
    videoId: String,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val webViewHolder = remember { mutableStateOf<WebView?>(null) }
    val loadedVideoIdHolder = remember { mutableStateOf<String?>(null) }
    val fullscreenViewHolder = remember { mutableStateOf<View?>(null) }
    val fullscreenCallbackHolder = remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewHolder.value?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewHolder.value?.onResume()
                Lifecycle.Event.ON_DESTROY -> {
                    webViewHolder.value?.let { wv ->
                        try {
                            wv.stopLoading()
                            wv.loadUrl("about:blank")
                            wv.destroy()
                        } catch (_: Throwable) {
                        }
                    }
                    webViewHolder.value = null
                    loadedVideoIdHolder.value = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                fullscreenCallbackHolder.value?.onCustomViewHidden()
            } catch (_: Throwable) {
            }
            webViewHolder.value?.let { wv ->
                try {
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                } catch (_: Throwable) {
                }
            }
            webViewHolder.value = null
            loadedVideoIdHolder.value = null
        }
    }

    val containerShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .shadow(
                elevation = 20.dp,
                shape = containerShape,
                ambientColor = LuxuryGold.copy(alpha = 0.50f),
                spotColor = LuxuryGold.copy(alpha = 0.50f)
            )
            .clip(containerShape)
            .background(StudioAbyss)
            .border(1.dp, LuxuryGold.copy(alpha = 0.48f), containerShape)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val container = FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)
                }

                val webView = WebView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadsImagesAutomatically = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = CHROME_MOBILE_USER_AGENT
                        useWideViewPort = true
                        loadWithOverviewMode = true
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view == null) return
                            fullscreenViewHolder.value?.let { existing ->
                                container.removeView(existing)
                            }
                            fullscreenViewHolder.value = view
                            fullscreenCallbackHolder.value = callback
                            container.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                )
                            )
                        }

                        override fun onHideCustomView() {
                            fullscreenViewHolder.value?.let { existing ->
                                container.removeView(existing)
                            }
                            fullscreenViewHolder.value = null
                            fullscreenCallbackHolder.value?.onCustomViewHidden()
                            fullscreenCallbackHolder.value = null
                        }
                    }
                    webViewClient = WebViewClient()
                }

                container.addView(webView)
                webViewHolder.value = webView
                container
            },
            update = { _ ->
                val wv = webViewHolder.value ?: return@AndroidView
                if (loadedVideoIdHolder.value != videoId) {
                    loadedVideoIdHolder.value = videoId
                    val htmlContent = YouTubePlayerUtils.buildCleanEmbedHtml(videoId)
                    wv.loadDataWithBaseURL(
                        "https://www.youtube.com",
                        htmlContent,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            }
        )

        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioAbyss.copy(alpha = 0.92f))
                    .border(1.dp, CrimsonClip.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonClip
                )
            }
        }
    }
}
