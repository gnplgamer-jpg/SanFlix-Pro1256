package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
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

/**
 * Hardened Android WebView player for Web Embed / Watch Page / Iframe URLs
 * (e.g. https://hdplay4u.tv/watch/tt43738410).
 *
 * Security & UX safeguards:
 * - Strictly enforces http:// and https:// URLs only (blocks intent://, file://, content://, javascript:, data:).
 * - Disables file/content access and blocks popup windows (`setSupportMultipleWindows(false)`).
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
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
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
                webView.loadUrl(safeUrl)
            }
            rootContainer
        },
        update = {
            val wv = webViewRef ?: return@AndroidView
            val loadKey = "$safeUrl#$reloadToken"
            if (safeUrl.isNotBlank() && loadKey != lastLoadedKey) {
                lastLoadedKey = loadKey
                latestOnLoading(true)
                wv.loadUrl(safeUrl)
            }
        }
    )
}
