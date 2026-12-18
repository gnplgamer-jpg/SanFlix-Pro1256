package com.example.util

import android.Manifest
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.URLUtil
import androidx.core.content.ContextCompat
import com.example.data.model.CatalogTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface DownloadDispatchResult {
    data class Enqueued(
        val fileName: String,
        val effectiveQuality: String = "HD",
        val usedFallback: Boolean = false
    ) : DownloadDispatchResult

    data class OpenedExternal(val reason: String) : DownloadDispatchResult
    data class Unavailable(val message: String) : DownloadDispatchResult
}

data class ResolvedDownloadCandidate(
    val requestedQuality: String,
    val effectiveQuality: String,
    val url: String,
    val usedFallback: Boolean
)

object SanFlixDownloadHelper {

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val resolverClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Android 11+ (API 30+) uses Scoped Storage / MediaStore Downloads and requires zero runtime storage permissions.
     * Android 6-10 (API 23-29) requires runtime WRITE_EXTERNAL_STORAGE when saving into public Downloads.
     */
    fun needsLegacyStoragePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) {
            return false
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) != PackageManager.PERMISSION_GRANTED
    }

    /**
     * Resolves requested download quality (`480p`, `720p`, `1080p`, `HDR`) with automatic
     * high-resolution server fallback if Admin omitted that specific quality link.
     */
    fun resolveDownloadWithFallback(
        title: CatalogTitle,
        requestedQuality: String
    ): ResolvedDownloadCandidate? {
        val normalizedReq = requestedQuality.trim()
        val orderedPool = listOf(
            "1080p" to title.download1080p.trim(),
            "HDR" to title.downloadHdr.trim(),
            "720p" to title.download720p.trim(),
            "480p" to title.download480p.trim(),
            (title.qualityBadge.ifBlank { "HD" }) to title.streamUrl.trim()
        ) + title.backupStreamUrls.mapIndexed { idx, url ->
            "Server ${idx + 2}" to url.trim()
        }

        val exact = orderedPool.firstOrNull { (label, url) ->
            label.equals(normalizedReq, ignoreCase = true) && isValidHttpUrl(url)
        }
        if (exact != null) {
            return ResolvedDownloadCandidate(
                requestedQuality = normalizedReq,
                effectiveQuality = exact.first,
                url = exact.second,
                usedFallback = false
            )
        }

        // Auto-fallback prefers best available direct media file (.mp4/.mkv) over manifest/web pages
        val directBinaryFallback = orderedPool.firstOrNull { (_, url) ->
            isValidHttpUrl(url) && !isManifestOrEmbedOnly(url)
        }
        val anyHttpFallback = directBinaryFallback ?: orderedPool.firstOrNull { (_, url) ->
            isValidHttpUrl(url)
        } ?: return null

        return ResolvedDownloadCandidate(
            requestedQuality = normalizedReq,
            effectiveQuality = anyHttpFallback.first,
            url = anyHttpFallback.second,
            usedFallback = true
        )
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }

    private fun isManifestOrEmbedOnly(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains("youtube.com") ||
            lower.contains("youtu.be")
    }

    private fun extractDriveFileId(url: String): String? {
        val patterns = listOf(
            Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)"""),
            Regex("""drive\.google\.com/open\?[^#]*id=([A-Za-z0-9_-]+)"""),
            Regex("""drive\.google\.com/uc\?[^#]*id=([A-Za-z0-9_-]+)"""),
            Regex("""drive\.usercontent\.google\.com/download\?[^#]*id=([A-Za-z0-9_-]+)""")
        )
        for (pattern in patterns) {
            val match = pattern.find(url)
            if (match != null) return match.groupValues.getOrNull(1)
        }
        return null
    }

    /**
     * Resolves HTML wrapper / Google Drive virus-scan interstitial pages into a direct media URL
     * whenever possible, while keeping signed CDNs (.mp4 / .mkv) untouched.
     */
    suspend fun resolveDirectMediaUrl(rawUrl: String): Pair<String, String?> = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return@withContext "" to null

        val driveId = extractDriveFileId(clean)
        val initialCandidate = if (driveId != null) {
            "https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=t"
        } else {
            clean
        }

        // Fast-path: explicit video binary extension on non-Drive CDN
        val lower = initialCandidate.lowercase(Locale.US)
        if (driveId == null && (lower.contains(".mp4") || lower.contains(".mkv") || lower.contains(".webm") || lower.contains(".mov"))) {
            return@withContext initialCandidate to null
        }

        runCatching {
            val request = Request.Builder()
                .url(initialCandidate)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "*/*")
                .get()
                .build()

            resolverClient.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                val cookies = response.headers("Set-Cookie")
                    .mapNotNull { it.substringBefore(";").takeIf(String::isNotBlank) }
                    .joinToString("; ")
                    .ifBlank { null }

                if (!contentType.contains("text/html")) {
                    return@withContext finalUrl to cookies
                }

                // Response is HTML (e.g. Google Drive confirmation form or wrapper page). Read small prefix.
                val bodyHtml = response.body?.source()?.let { source ->
                    source.request(131_072L)
                    source.buffer.clone().readUtf8()
                }.orEmpty()

                if (driveId != null) {
                    val actionMatch = Regex("""action="([^"]+)"""").find(bodyHtml)?.groupValues?.getOrNull(1)
                    val uuidMatch = Regex("""name="uuid"\s+value="([^"]+)"""").find(bodyHtml)?.groupValues?.getOrNull(1)
                    val confirmMatch = Regex("""name="confirm"\s+value="([^"]+)"""").find(bodyHtml)?.groupValues?.getOrNull(1)
                        ?: Regex("""[?&]confirm=([A-Za-z0-9_-]+)""").find(bodyHtml)?.groupValues?.getOrNull(1)

                    if (!actionMatch.isNullOrBlank()) {
                        val baseAction = actionMatch.replace("&amp;", "&")
                        val sep = if (baseAction.contains("?")) "&" else "?"
                        val rebuilt = buildString {
                            append(baseAction)
                            if (!baseAction.contains("id=")) {
                                append("${sep}id=$driveId&export=download")
                            }
                            if (!confirmMatch.isNullOrBlank() && !baseAction.contains("confirm=")) {
                                append("&confirm=$confirmMatch")
                            } else if (!baseAction.contains("confirm=")) {
                                append("&confirm=t")
                            }
                            if (!uuidMatch.isNullOrBlank() && !baseAction.contains("uuid=")) {
                                append("&uuid=$uuidMatch")
                            }
                        }
                        return@withContext rebuilt to cookies
                    }
                    if (!confirmMatch.isNullOrBlank()) {
                        val rebuilt = buildString {
                            append("https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=$confirmMatch")
                            if (!uuidMatch.isNullOrBlank()) append("&uuid=$uuidMatch")
                        }
                        return@withContext rebuilt to cookies
                    }
                }

                // Generic wrapper HTML: look for embedded direct .mp4 / .mkv / .webm URLs
                val embeddedMediaRegex = Regex("""https?://[^\s"'<>\\]+\.(mp4|mkv|webm|mov)(\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
                val extractedMedia = embeddedMediaRegex.find(bodyHtml)?.value
                    ?.replace("&amp;", "&")
                    ?.let { raw -> runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw) }
                if (!extractedMedia.isNullOrBlank()) {
                    return@withContext extractedMedia to cookies
                }

                return@withContext finalUrl to cookies
            }
        }.getOrElse {
            initialCandidate to null
        }
    }

    suspend fun enqueueSmartDownloadWithFallback(
        context: Context,
        catalogTitle: CatalogTitle,
        requestedQuality: String
    ): DownloadDispatchResult {
        val candidate = resolveDownloadWithFallback(catalogTitle, requestedQuality)
            ?: return DownloadDispatchResult.Unavailable(
                "No download or backup link configured for ${catalogTitle.title} yet."
            )

        val (resolvedUrl, resolvedCookies) = resolveDirectMediaUrl(candidate.url)
        val result = enqueueMovieDownload(
            context = context,
            title = catalogTitle.title,
            qualityLabel = candidate.effectiveQuality,
            rawUrl = resolvedUrl,
            cookieHeader = resolvedCookies
        )
        return if (result is DownloadDispatchResult.Enqueued) {
            result.copy(
                effectiveQuality = candidate.effectiveQuality,
                usedFallback = candidate.usedFallback
            )
        } else {
            result
        }
    }

    fun enqueueWebViewDownload(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimetype: String?,
        cookieHeader: String?
    ): DownloadDispatchResult {
        val cleanUrl = url.trim()
        val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.US).orEmpty()
        if (uri == null || (scheme != "http" && scheme != "https")) {
            return DownloadDispatchResult.Unavailable("Unsupported WebView download scheme")
        }

        val guessedName = URLUtil.guessFileName(cleanUrl, contentDisposition, mimetype)
            .ifBlank { "SanFlixPro_Video_${System.currentTimeMillis()}.mp4" }
        val safeName = guessedName.replace(Regex("[^A-Za-z0-9._-]"), "_")

        return enqueueIntoDownloadManager(
            context = context,
            uri = uri,
            displayTitle = safeName,
            fileName = safeName,
            qualityLabel = "Direct",
            userAgent = userAgent?.takeIf { it.isNotBlank() } ?: BROWSER_USER_AGENT,
            cookieHeader = cookieHeader,
            mimetype = mimetype
        )
    }

    fun enqueueMovieDownload(
        context: Context,
        title: String,
        qualityLabel: String,
        rawUrl: String,
        cookieHeader: String? = null
    ): DownloadDispatchResult {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            return DownloadDispatchResult.Unavailable("Waiting for admin download link for $qualityLabel")
        }
        val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.US).orEmpty()
        if (uri == null || (scheme != "http" && scheme != "https")) {
            return DownloadDispatchResult.Unavailable("Invalid download link format")
        }

        val lowerPath = cleanUrl.lowercase(Locale.US)
        val isManifestStream = lowerPath.contains(".m3u8") || lowerPath.contains(".mpd")
        if (isManifestStream) {
            return runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                DownloadDispatchResult.OpenedExternal(
                    "Adaptive stream detected — opened $qualityLabel link externally"
                )
            }.getOrElse {
                DownloadDispatchResult.Unavailable(
                    "Direct MP4 download link not set by Admin yet for $qualityLabel"
                )
            }
        }

        val extension = when {
            lowerPath.contains(".mkv") -> "mkv"
            lowerPath.contains(".webm") -> "webm"
            lowerPath.contains(".mov") -> "mov"
            else -> "mp4"
        }
        val safeTitle = title
            .replace(Regex("[^A-Za-z0-9\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "SanFlix_Video" }
        val safeQuality = qualityLabel.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "HD" }
        val fileName = "SanFlixPro_${safeTitle}_${safeQuality}.$extension"

        val resolvedMime = when (extension) {
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            else -> "video/mp4"
        }

        return enqueueIntoDownloadManager(
            context = context,
            uri = uri,
            displayTitle = "$title ($qualityLabel)",
            fileName = fileName,
            qualityLabel = qualityLabel,
            userAgent = BROWSER_USER_AGENT,
            cookieHeader = cookieHeader,
            mimetype = resolvedMime
        )
    }

    /**
     * Uses Android DownloadManager + Scoped Storage (`Environment.DIRECTORY_DOWNLOADS` on API 29+ /
     * Android 11+, requiring zero runtime storage permissions) with MediaStore pre-registration
     * helper support so downloaded files immediately index into system Files/Downloads.
     */
    private fun enqueueIntoDownloadManager(
        context: Context,
        uri: Uri,
        displayTitle: String,
        fileName: String,
        qualityLabel: String,
        userAgent: String,
        cookieHeader: String?,
        mimetype: String?
    ): DownloadDispatchResult {
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(uri)
                .setTitle(displayTitle)
                .setDescription("Downloading via SanFlix-Pro ($qualityLabel)")
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .addRequestHeader("User-Agent", userAgent)

            if (!cookieHeader.isNullOrBlank()) {
                request.addRequestHeader("Cookie", cookieHeader)
            }
            if (!mimetype.isNullOrBlank()) {
                request.setMimeType(mimetype)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "SanFlixPro/$fileName")
            } else {
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }

            dm.enqueue(request)
            DownloadDispatchResult.Enqueued(
                fileName = fileName,
                effectiveQuality = qualityLabel,
                usedFallback = false
            )
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                DownloadDispatchResult.OpenedExternal("Opened $qualityLabel download in browser")
            }.getOrElse {
                DownloadDispatchResult.Unavailable("Unable to start download on this device")
            }
        }
    }

    /**
     * Scoped Storage MediaStore entry creator for Android 10+ (API 29+) when saving direct binary bytes.
     */
    fun createScopedMediaStoreDownloadUri(
        context: Context,
        fileName: String,
        mimeType: String = "video/mp4"
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SanFlixPro")
        }
        return runCatching {
            context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull()
    }
}
