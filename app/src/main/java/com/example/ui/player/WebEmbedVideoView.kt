package com.example.ui.player

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.player.StreamLinkResolver
import com.example.util.DownloadDispatchResult
import com.example.util.SanFlixDownloadHelper
import java.net.URLEncoder
import java.util.Locale

/**
 * Known aggressive popup/redirect ad hosts blocked from hijacking main-frame navigation
 * inside the in-app Web Embed player.
 */
private val BLOCKED_POPUP_AD_HOSTS = listOf(
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "exoclick.com",
    "adsterra.com",
    "highperformanceformat.com",
    "onclickalgo.com",
    "trafficjunky.com",
    "acscdn.com",
    "doubleclick.net",
    "juicyads.com",
    "hilltopads.net",
    "monetag.com",
    "clickadu.com",
    "ad-maven.com"
)

fun isYoutubeWebEmbedUrl(rawUrl: String): Boolean {
    val host = runCatching { Uri.parse(StreamLinkResolver.sanitizeInputUrl(rawUrl)).host.orEmpty() }
        .getOrDefault("")
    return host.isNotBlank() && isYoutubeHost(host)
}

fun resolveExternalWebWatchUrl(rawUrl: String): String {
    val safe = StreamLinkResolver.sanitizeInputUrl(rawUrl)
    if (safe.isBlank()) return ""
    val ytSpec = parseYoutubeEmbedSpec(safe)
    return if (ytSpec != null) {
        buildString {
            append("https://www.youtube.com/watch?v=${ytSpec.videoId}")
            ytSpec.startSeconds?.let { append("&t=${it}s") }
        }
    } else {
        safe
    }
}

fun openWebEmbedExternally(context: Context, rawUrl: String): Boolean {
    val target = resolveExternalWebWatchUrl(rawUrl)
    if (target.isBlank()) {
        Toast.makeText(context, "Stream link is unavailable to open externally", Toast.LENGTH_SHORT).show()
        return false
    }
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrElse {
        Toast.makeText(
            context,
            "No YouTube app or browser found on this device",
            Toast.LENGTH_SHORT
        ).show()
        false
    }
}

private fun isYoutubeHost(host: String): Boolean {
    val h = host.lowercase(Locale.US)
    return h == "youtube.com" ||
        h.endsWith(".youtube.com") ||
        h == "youtu.be" ||
        h == "youtube-nocookie.com" ||
        h.endsWith(".youtube-nocookie.com")
}

private data class YoutubeEmbedSpec(
    val videoId: String,
    val startSeconds: String? = null,
    val listId: String? = null
)

private fun parseYoutubeEmbedSpec(rawUrl: String): YoutubeEmbedSpec? {
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
    val host = uri.host?.lowercase(Locale.US).orEmpty()
    if (!isYoutubeHost(host)) return null

    val rawId = when {
        host == "youtu.be" -> uri.pathSegments.firstOrNull()
        else -> {
            uri.getQueryParameter("v")
                ?: uri.pathSegments.let { segs ->
                    val idx = segs.indexOfFirst {
                        it.equals("embed", ignoreCase = true) ||
                            it.equals("shorts", ignoreCase = true) ||
                            it.equals("live", ignoreCase = true) ||
                            it.equals("v", ignoreCase = true)
                    }
                    if (idx >= 0 && idx + 1 < segs.size) segs[idx + 1] else null
                }
        }
    }?.trim()

    val cleanId = rawId
        ?.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        ?.takeIf { it.length in 6..20 }
        ?: return null

    val startRaw = uri.getQueryParameter("start") ?: uri.getQueryParameter("t")
    val startSeconds = startRaw?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }
    val listId = uri.getQueryParameter("list")
        ?.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        ?.takeIf { it.isNotEmpty() }

    return YoutubeEmbedSpec(
        videoId = cleanId,
        startSeconds = startSeconds,
        listId = listId
    )
}

/**
 * Builds a YouTube IFrame embed page that satisfies YouTube's API Client Identity
 * & Referer policy in Android WebViews (prevents "Video player configuration error • Error 153")
 * and hooks YouTube IFrame Player API `onError` events back into Compose.
 */
private fun buildYoutubeWebEmbedHtml(
    spec: YoutubeEmbedSpec,
    appOriginUrl: String
): String {
    val encodedOrigin = runCatching { URLEncoder.encode(appOriginUrl.trimEnd('/'), "UTF-8") }
        .getOrDefault(appOriginUrl.trimEnd('/'))
    val params = buildList {
        add("autoplay=1")
        add("playsinline=1")
        add("rel=0")
        add("modestbranding=1")
        add("fs=1")
        add("enablejsapi=1")
        add("origin=$encodedOrigin")
        add("widget_referrer=$encodedOrigin")
        spec.startSeconds?.let { add("start=$it") }
        spec.listId?.let { add("list=$it") }
    }.joinToString("&")
    val embedSrc = "https://www.youtube-nocookie.com/embed/${spec.videoId}?$params"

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
                id="sanflix-yt-frame"
                src="$embedSrc"
                allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                allowfullscreen
                referrerpolicy="strict-origin-when-cross-origin">
            </iframe>
            <script>
                window.addEventListener('message', function(ev) {
                    try {
                        var data = typeof ev.data === 'string' ? JSON.parse(ev.data) : ev.data;
                        if (data && data.event === 'onError' && window.SanFlixYtBridge) {
                            window.SanFlixYtBridge.onYoutubeEmbedError(Number(data.info || 0));
                        }
                    } catch (e) {}
                });
                function notifyReady() {
                    var f = document.getElementById('sanflix-yt-frame');
                    if (f && f.contentWindow) {
                        f.contentWindow.postMessage(JSON.stringify({ event: 'listening', id: 1 }), '*');
                    }
                }
                window.addEventListener('load', function() {
                    notifyReady();
                    setTimeout(notifyReady, 1200);
                });
            </script>
        </body>
        </html>
    """.trimIndent()
}

@Keep
private class YoutubeEmbedBridge(
    private val onEmbedError: (Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onYoutubeEmbedError(code: Int) {
        mainHandler.post { onEmbedError(code) }
    }
}

private fun loadUrlIntoWebView(
    webView: WebView,
    safeUrl: String,
    appOriginUrl: String
) {
    val ytSpec = parseYoutubeEmbedSpec(safeUrl)
    if (ytSpec != null) {
        val html = buildYoutubeWebEmbedHtml(ytSpec, appOriginUrl)
        webView.loadDataWithBaseURL(
            appOriginUrl,
            html,
            "text/html",
            "utf-8",
            null
        )
        return
    }

    val host = runCatching { Uri.parse(safeUrl).host.orEmpty() }.getOrDefault("")
    if (isYoutubeHost(host)) {
        webView.loadUrl(safeUrl, mapOf("Referer" to appOriginUrl))
    } else {
        webView.loadUrl(safeUrl)
    }
}

/**
 * Hardened Android WebView player for Web Embed / Watch Page / Iframe URLs
 * (e.g. https://hdplay4u.tv/watch/tt43738410 or YouTube embeds).
 *
 * Security & UX safeguards:
 * - Strictly enforces http:// and https:// URLs only (blocks intent://, file://, content://, javascript:, data:).
 * - Disables file/content access and blocks popup windows (`setSupportMultipleWindows(false)`).
 * - Supplies a valid HTTPS app-identity `Referer` / `origin` & `referrerpolicy` for YouTube embeds (fixes Error 153).
 * - Supports HTML5 video fullscreen (`onShowCustomView` / `onHideCustomView`) inside a dedicated overlay container.
 * - Cleanly stops loading and destroys WebView on dispose so background audio never leaks.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebEmbedVideoView(
    url: String,
    reloadToken: Int = 0,
    onLoadingChanged: (Boolean) -> Unit = {},
    onError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val safeUrl = remember(url) { StreamLinkResolver.sanitizeInputUrl(url) }
    val latestOnLoading by rememberUpdatedState(onLoadingChanged)
    val latestOnError by rememberUpdatedState(onError)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf("") }
    var pendingWebDownload by remember {
        mutableStateOf<Triple<String, Triple<String?, String?, String?>, String?>?>(null)
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingWebDownload
        pendingWebDownload = null
        if (granted && pending != null) {
            val (dlUrl, meta, cookies) = pending
            val (ua, disp, mime) = meta
            when (
                val dispatch = SanFlixDownloadHelper.enqueueWebViewDownload(
                    context = context,
                    url = dlUrl,
                    userAgent = ua,
                    contentDisposition = disp,
                    mimetype = mime,
                    cookieHeader = cookies
                )
            ) {
                is DownloadDispatchResult.Enqueued -> {
                    Toast.makeText(
                        context,
                        "Downloading ${dispatch.fileName} to Downloads",
                        Toast.LENGTH_LONG
                    ).show()
                }
                is DownloadDispatchResult.OpenedExternal -> {
                    Toast.makeText(context, dispatch.reason, Toast.LENGTH_SHORT).show()
                }
                is DownloadDispatchResult.Unavailable -> {
                    Toast.makeText(context, dispatch.message, Toast.LENGTH_SHORT).show()
                }
            }
        } else if (!granted) {
            Toast.makeText(
                context,
                "Storage permission is required on Android 6-10 to download files.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                try {
                    wv.removeJavascriptInterface("SanFlixYtBridge")
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.onPause()
                    wv.removeAllViews()
                    wv.destroy()
                } catch (_: Exception) {
                }
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val appOriginUrl = "https://${ctx.packageName}/"
            val rootContainer = FrameLayout(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val fullscreenContainer = FrameLayout(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val webView = WebView(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                runCatching {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                }
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                    builtInZoomControls = false
                    displayZoomControls = false
                    // Keep the genuine system WebView User-Agent so Chromium UA matches
                    // Sec-CH-UA client hints (spoofing an outdated Chrome version triggers YouTube bot checks).
                }

                addJavascriptInterface(
                    YoutubeEmbedBridge { code ->
                        latestOnLoading(false)
                        val detail = when (code) {
                            101, 150 -> "YouTube owner disabled embedded playback (Code $code)."
                            153 -> "YouTube player blocked embedded playback (Code 153)."
                            100 -> "YouTube video was removed or marked private (Code 100)."
                            else -> "YouTube embed playback was blocked (Code $code)."
                        }
                        latestOnError("$detail Tap 'Open in YouTube / Browser' below to watch directly.")
                    },
                    "SanFlixYtBridge"
                )

                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
                    val cookies = runCatching {
                        CookieManager.getInstance().getCookie(downloadUrl)
                    }.getOrNull()
                    if (SanFlixDownloadHelper.needsLegacyStoragePermission(ctx)) {
                        pendingWebDownload = Triple(
                            downloadUrl,
                            Triple(userAgent, contentDisposition, mimetype),
                            cookies
                        )
                        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        return@setDownloadListener
                    }
                    when (
                        val dispatch = SanFlixDownloadHelper.enqueueWebViewDownload(
                            context = ctx,
                            url = downloadUrl,
                            userAgent = userAgent,
                            contentDisposition = contentDisposition,
                            mimetype = mimetype,
                            cookieHeader = cookies
                        )
                    ) {
                        is DownloadDispatchResult.Enqueued -> {
                            Toast.makeText(
                                ctx,
                                "Downloading ${dispatch.fileName} to Downloads",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        is DownloadDispatchResult.OpenedExternal -> {
                            Toast.makeText(ctx, dispatch.reason, Toast.LENGTH_SHORT).show()
                        }
                        is DownloadDispatchResult.Unavailable -> {
                            Toast.makeText(ctx, dispatch.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url?.toString().orEmpty()
                        // Strictly block non-http(s) schemes (intent://, market://, file://, javascript:, etc.)
                        if (!StreamLinkResolver.isSafeHttpUrl(target)) {
                            return true
                        }
                        val host = request?.url?.host?.lowercase(Locale.US).orEmpty()
                        if (BLOCKED_POPUP_AD_HOSTS.any { host.contains(it) }) {
                            return true
                        }
                        // Google blocks embedded WebView sign-in (403 disallowed_useragent).
                        // If YouTube shows a bot/sign-in gate (e.g. on VPN or cloud emulator IPs),
                        // open the video directly in the YouTube app / Chrome where the user is signed in.
                        if (host.contains("accounts.google.com") ||
                            (isYoutubeHost(host) && target.contains("signin", ignoreCase = true))
                        ) {
                            val opened = openWebEmbedExternally(ctx, safeUrl)
                            if (!opened) {
                                latestOnError("YouTube requires sign-in on this IP, and no browser or YouTube app was found to open it.")
                            }
                            return true
                        }
                        if (isYoutubeHost(host) && target.contains("/embed/", ignoreCase = true)) {
                            view?.loadUrl(target, mapOf("Referer" to appOriginUrl))
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                        latestOnLoading(true)
                    }

                    override fun onPageFinished(view: WebView?, pageUrl: String?) {
                        latestOnLoading(false)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            latestOnLoading(false)
                            val desc = error?.description?.toString().orEmpty().ifBlank { "Embed page failed to load" }
                            latestOnError(desc)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        latestOnLoading(false)
                        latestOnError("Web player restarted. Tap Reload to resume.")
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    private var customView: View? = null
                    private var customViewCallback: CustomViewCallback? = null

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view == null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        if (customView != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customView = view
                        customViewCallback = callback
                        fullscreenContainer.removeAllViews()
                        fullscreenContainer.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        fullscreenContainer.visibility = View.VISIBLE
                        this@apply.visibility = View.GONE
                    }

                    override fun onHideCustomView() {
                        val existing = customView ?: return
                        fullscreenContainer.removeView(existing)
                        fullscreenContainer.visibility = View.GONE
                        this@apply.visibility = View.VISIBLE
                        customView = null
                        try {
                            customViewCallback?.onCustomViewHidden()
                        } catch (_: Exception) {
                        }
                        customViewCallback = null
                    }
                }
            }

            rootContainer.addView(webView)
            rootContainer.addView(fullscreenContainer)
            webViewRef = webView

            val loadKey = "$safeUrl#$reloadToken"
            if (safeUrl.isNotBlank()) {
                lastLoadedKey = loadKey
                latestOnLoading(true)
                loadUrlIntoWebView(webView, safeUrl, appOriginUrl)
            }
            rootContainer
        },
        update = { root ->
            val wv = webViewRef ?: return@AndroidView
            val loadKey = "$safeUrl#$reloadToken"
            if (safeUrl.isNotBlank() && loadKey != lastLoadedKey) {
                lastLoadedKey = loadKey
                latestOnLoading(true)
                val appOriginUrl = "https://${root.context.packageName}/"
                loadUrlIntoWebView(wv, safeUrl, appOriginUrl)
            }
        }
    )
}
