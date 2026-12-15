package com.example.ui.player

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.player.StreamLinkResolver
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
 * & Referer policy in Android WebViews (prevents "Video player configuration error • Error 153").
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
                src="$embedSrc"
                allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                allowfullscreen
                referrerpolicy="strict-origin-when-cross-origin">
            </iframe>
        </body>
        </html>
    """.trimIndent()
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
    val safeUrl = remember(url) { StreamLinkResolver.sanitizeInputUrl(url) }
    val latestOnLoading by rememberUpdatedState(onLoadingChanged)
    val latestOnError by rememberUpdatedState(onError)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                try {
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
                            val ytSpec = parseYoutubeEmbedSpec(safeUrl)
                            val externalTarget = if (ytSpec != null) {
                                "https://www.youtube.com/watch?v=${ytSpec.videoId}"
                            } else {
                                safeUrl
                            }
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(externalTarget)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                ctx.startActivity(intent)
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
