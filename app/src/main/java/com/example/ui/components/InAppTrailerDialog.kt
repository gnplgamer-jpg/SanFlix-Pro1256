package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import java.net.URLEncoder

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppTrailerDialog(
    movieTitle: String,
    releaseYear: Int,
    youtubeKeyOrUrl: String,
    onResolveTrailer: (suspend () -> String?)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialVideoId = remember(youtubeKeyOrUrl) {
        extractYoutubeVideoId(youtubeKeyOrUrl)
    }

    var resolvedVideoId by remember(youtubeKeyOrUrl, movieTitle, releaseYear) {
        mutableStateOf(initialVideoId)
    }
    var isResolvingTrailer by remember(youtubeKeyOrUrl, movieTitle, releaseYear) {
        mutableStateOf(initialVideoId == null && onResolveTrailer != null)
    }
    var resolveAttempt by remember(youtubeKeyOrUrl, movieTitle, releaseYear) {
        mutableIntStateOf(0)
    }
    var isWebLoading by remember(resolvedVideoId) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Automatically fetch official YouTube Trailer ID from TMDB when not already saved on the title
    LaunchedEffect(initialVideoId, movieTitle, releaseYear, resolveAttempt) {
        if (initialVideoId != null) {
            resolvedVideoId = initialVideoId
            isResolvingTrailer = false
            return@LaunchedEffect
        }
        val resolver = onResolveTrailer
        if (resolver == null) {
            isResolvingTrailer = false
            return@LaunchedEffect
        }
        isResolvingTrailer = true
        val fetched = runCatching { resolver() }.getOrNull()
        val cleanId = fetched?.let { extractYoutubeVideoId(it) }
        resolvedVideoId = cleanId
        isResolvingTrailer = false
    }

    val externalUrl = remember(resolvedVideoId, movieTitle, releaseYear) {
        val vid = resolvedVideoId
        if (!vid.isNullOrBlank()) {
            "https://www.youtube.com/watch?v=$vid"
        } else {
            val q = URLEncoder.encode("$movieTitle $releaseYear official trailer", "UTF-8")
            "https://www.youtube.com/results?search_query=$q"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    loadUrl("about:blank")
                    onPause()
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.90f))
                .padding(horizontal = 14.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0E0F15),
                border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.45f)),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("in_app_trailer_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                tint = Color(0xFFE50914),
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = movieTitle,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isResolvingTrailer) {
                                        "Fetching TMDB Official Trailer..."
                                    } else {
                                        "Official Trailer • Auto-Play"
                                    },
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 11.sp,
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .testTag("in_app_trailer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close trailer",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Embedded 16:9 Direct YouTube Trailer Player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val activeVideoId = resolvedVideoId
                        when {
                            isResolvingTrailer -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFE50914),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "Fetching official trailer from TMDB...",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = Color(0xFFD4D4D8)
                                    )
                                }
                            }

                            !activeVideoId.isNullOrBlank() -> {
                                val appOriginUrl = remember(context) {
                                    "https://${context.packageName}/"
                                }
                                val embedHtml = remember(activeVideoId, appOriginUrl) {
                                    buildDirectTrailerIframeHtml(activeVideoId, appOriginUrl)
                                }
                                AndroidView(
                                    factory = { ctx ->
                                        val container = FrameLayout(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            setBackgroundColor(android.graphics.Color.BLACK)
                                        }
                                        var customFullView: View? = null
                                        var customViewCallback: WebChromeClient.CustomViewCallback? = null

                                        val wv = WebView(ctx).apply {
                                            layoutParams = FrameLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            setBackgroundColor(android.graphics.Color.BLACK)
                                            runCatching {
                                                val cm = CookieManager.getInstance()
                                                cm.setAcceptCookie(true)
                                                cm.setAcceptThirdPartyCookies(this, true)
                                            }
                                            settings.javaScriptEnabled = true
                                            settings.domStorageEnabled = true
                                            settings.mediaPlaybackRequiresUserGesture = false
                                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                            settings.allowFileAccess = false
                                            settings.allowContentAccess = false
                                            settings.setSupportMultipleWindows(false)
                                            settings.loadWithOverviewMode = true
                                            settings.useWideViewPort = true
                                            // Keep genuine system WebView UA to avoid UA/Client-Hints mismatch bot checks

                                            webChromeClient = object : WebChromeClient() {
                                                override fun onShowCustomView(
                                                    view: View?,
                                                    callback: CustomViewCallback?
                                                ) {
                                                    if (view == null) return
                                                    customFullView?.let { container.removeView(it) }
                                                    customFullView = view
                                                    customViewCallback = callback
                                                    container.addView(
                                                        view,
                                                        FrameLayout.LayoutParams(
                                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                                            ViewGroup.LayoutParams.MATCH_PARENT
                                                        )
                                                    )
                                                }

                                                override fun onHideCustomView() {
                                                    customFullView?.let { container.removeView(it) }
                                                    customFullView = null
                                                    customViewCallback?.onCustomViewHidden()
                                                    customViewCallback = null
                                                }
                                            }
                                            webViewClient = object : WebViewClient() {
                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    isWebLoading = false
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    val target = request?.url?.toString().orEmpty()
                                                    val host = request?.url?.host?.lowercase().orEmpty()
                                                    if (host.contains("accounts.google.com") ||
                                                        ((host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")) &&
                                                            target.contains("signin", ignoreCase = true))
                                                    ) {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)).apply {
                                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                }
                                                            )
                                                        }
                                                        return true
                                                    }
                                                    return !(host.endsWith("youtube.com") ||
                                                        host.endsWith("youtu.be") ||
                                                        host.endsWith("youtube-nocookie.com") ||
                                                        host.endsWith("googlevideo.com") ||
                                                        host.endsWith("ytimg.com"))
                                                }

                                                override fun onRenderProcessGone(
                                                    view: WebView?,
                                                    detail: RenderProcessGoneDetail?
                                                ): Boolean {
                                                    isWebLoading = false
                                                    return true
                                                }
                                            }
                                            loadDataWithBaseURL(
                                                appOriginUrl,
                                                embedHtml,
                                                "text/html",
                                                "utf-8",
                                                null
                                            )
                                        }
                                        webViewRef = wv
                                        container.addView(wv)
                                        container
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (isWebLoading) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFE50914),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Text(
                                        text = "Official trailer could not be auto-fetched right now.",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = Color(0xFFE4E4E7),
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (onResolveTrailer != null) {
                                            Button(
                                                onClick = { resolveAttempt++ },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = "Retry",
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl))
                                                    )
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27272A)),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "Search on YouTube",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Footer bar with external YouTube option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (resolvedVideoId != null) {
                                "Direct TMDB Trailer • Tap video for controls"
                            } else {
                                "Powered by TMDB Trailer Lookup"
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.sp,
                            color = Color(0xFF71717A)
                        )
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                                }
                            },
                            modifier = Modifier.testTag("in_app_trailer_external_button")
                        ) {
                            Text(
                                text = "YouTube",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFFF4D58)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open in YouTube",
                                tint = Color(0xFFFF4D58),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildDirectTrailerIframeHtml(
    videoId: String,
    appOriginUrl: String
): String {
    val safeId = videoId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(20)
    val encodedOrigin = runCatching { URLEncoder.encode(appOriginUrl.trimEnd('/'), "UTF-8") }
        .getOrDefault(appOriginUrl.trimEnd('/'))
    val src = "https://www.youtube-nocookie.com/embed/$safeId?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=1&enablejsapi=1&origin=$encodedOrigin&widget_referrer=$encodedOrigin"
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <meta name="referrer" content="strict-origin-when-cross-origin" />
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                iframe { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; }
            </style>
        </head>
        <body>
            <iframe
                src="$src"
                allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                allowfullscreen
                referrerpolicy="strict-origin-when-cross-origin">
            </iframe>
        </body>
        </html>
    """.trimIndent()
}

private fun extractYoutubeVideoId(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
        return trimmed.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{6,20}$")) }
    }
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    return when {
        host.contains("youtu.be") -> uri.lastPathSegment?.takeIf { it.length >= 6 }
        host.contains("youtube.com") || host.contains("youtube-nocookie.com") -> {
            uri.getQueryParameter("v")
                ?: uri.pathSegments.let { segs ->
                    val idx = segs.indexOfFirst { it == "embed" || it == "shorts" || it == "live" }
                    if (idx >= 0 && idx + 1 < segs.size) segs[idx + 1] else null
                }
        }
        else -> null
    }
}
