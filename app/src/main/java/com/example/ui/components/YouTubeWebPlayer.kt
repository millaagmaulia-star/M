package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.StudioCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeWebPlayer(
    videoId: String?,
    errorMessage: String?,
    onOpenSearchClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedId by remember { mutableStateOf<String?>(null) }

    val containerShape = RoundedCornerShape(16.dp)

    if (videoId == null) {
        Box(
            modifier = modifier
                .shadow(
                    elevation = 18.dp,
                    shape = containerShape,
                    ambientColor = LuxuryGold.copy(alpha = 0.45f),
                    spotColor = LuxuryGold.copy(alpha = 0.45f)
                )
                .clip(containerShape)
                .background(StudioCard)
                .border(1.dp, GoldBorder, containerShape)
                .clickable(onClick = onOpenSearchClicked),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_backdrop),
                contentDescription = "RSPmusic Studio Gold Backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioAbyss.copy(alpha = 0.72f),
                                StudioAbyss.copy(alpha = 0.48f),
                                StudioAbyss.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(LuxuryGold.copy(alpha = 0.16f))
                        .border(1.dp, LuxuryGold.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Studio Gold & Obsidian Audio Engine",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ketuk ikon pencarian di kanan atas untuk menempel link YouTube (16:9), atau pilih file Hi-Res lokal di Tab OUTPUT & TIME.",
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
                WebView(ctx).apply {
                    setBackgroundColor(Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    webViewRef = this
                }
            },
            update = { wv ->
                if (videoId != lastLoadedId) {
                    lastLoadedId = videoId
                    val html = YouTubePlayerUtils.buildCleanEmbedHtml(videoId)
                    wv.loadDataWithBaseURL(
                        "https://www.youtube.com",
                        html,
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
