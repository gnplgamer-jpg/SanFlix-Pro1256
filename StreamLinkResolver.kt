package com.example.player

import com.example.data.model.PlaybackRequest
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class StreamLinkKind {
    DIRECT_HLS,
    DIRECT_DASH,
    DIRECT_PROGRESSIVE_VIDEO,
    SIGNED_CDN_DIRECT,
    GOOGLE_DRIVE_DIRECT,
    WEB_EMBED,
    INVALID;

    val isWebEmbed: Boolean
        get() = this == WEB_EMBED

    val isDirectExoPlayable: Boolean
        get() = this == DIRECT_HLS ||
            this == DIRECT_DASH ||
            this == DIRECT_PROGRESSIVE_VIDEO ||
            this == SIGNED_CDN_DIRECT ||
            this == GOOGLE_DRIVE_DIRECT
}

data class ResolvedStreamLink(
    val url: String,
    val kind: StreamLinkKind,
    val badgeLabel: String,
    val detectedContainer: String = "",
    val inferredMimeType: String? = null,
    val fallbackEmbedUrl: String? = null,
    val isLikelyExpired: Boolean = false
)

data class PlaybackServerOption(
    val label: String,
    val url: String,
    val kind: StreamLinkKind,
    val badgeLabel: String,
    val detectedContainer: String = "",
    val inferredMimeType: String? = null,
    val fallbackEmbedUrl: String? = null
)

/**
 * Universal SanFlix stream URL sanitizer, classifier, and multi-server candidate builder.
 *
 * Supports:
 * - Signed Cloud/CDN direct video links (Cloudflare R2, AWS S3, Backblaze, BunnyCDN, GCS, Pixeldrain)
 *   including extensionless paths carrying `response-content-disposition=attachment; filename="...mkv"`.
 * - Google Drive links (/file/d/<ID>/view, /file/d/<ID>/preview, /open?id=<ID>, /uc?id=<ID>,
 *   drive.usercontent.google.com/download?id=<ID>) with automatic direct + Drive Web Player pairing.
 * - Direct HLS (.m3u8), DASH (.mpd), MKV, MP4, WebM, MOV, TS streams.
 * - Web Embed / Watch pages (e.g., https://hdplay4u.tv/watch/tt43738410, /embed/, /e/, /play/)
 *   and pasted `<iframe src="...">` markup.
 *
 * Strictly rejects unsafe schemes (javascript:, file:, content:, data:, intent:, vbscript:).
 */
object StreamLinkResolver {

    private val IFRAME_SRC_REGEX = Regex(
        pattern = """<iframe[^>]*\bsrc\s*=\s*["']([^"']+)["']""",
        option = RegexOption.IGNORE_CASE
    )

    private val GDRIVE_FILE_D_REGEX = Regex(
        pattern = """(?:drive|docs)\.google\.com/(?:file/d/|u/\d+/file/d/)([A-Za-z0-9_-]{10,})""",
        option = RegexOption.IGNORE_CASE
    )

    private val GDRIVE_ID_QUERY_REGEX = Regex(
        pattern = """[?&]id=([A-Za-z0-9_-]{10,})""",
        option = RegexOption.IGNORE_CASE
    )

    private val SIGNED_CDN_HOST_HINTS = listOf(
        "r2.cloudflarestorage.com",
        "amazonaws.com",
        "backblazeb2.com",
        "b-cdn.net",
        "storage.googleapis.com",
        "firebasestorage.googleapis.com",
        "digitaloceanspaces.com",
        "wasabisys.com",
        "cloudflarestorage.com",
        "workers.dev",
        "pixeldrain.com",
        "gofile.io",
        "hubcloud",
        "hubcdn",
        "gdflix",
        "fastdl",
        "fsl.gigabytes"
    )

    private val SIGNED_QUERY_KEYS = listOf(
        "x-amz-signature",
        "x-amz-algorithm",
        "x-amz-credential",
        "response-content-disposition",
        "x-goog-signature",
        "googleaccessid"
    )

    private val WEB_EMBED_HOST_HINTS = listOf(
        "hdplay4u",
        "vidsrc",
        "2embed",
        "superembed",
        "embedsu",
        "embed.su",
        "autoembed",
        "multiembed",
        "streamtape",
        "dood",
        "filemoon",
        "mixdrop",
        "vidcloud",
        "vidplay",
        "upstream",
        "streamwish",
        "lulustream",
        "vidoza",
        "moviesapi",
        "smashystream",
        "vidlink",
        "vidbinge",
        "netfilm",
        "showbox",
        "youtube.com",
        "youtu.be",
        "vimeo.com",
        "dailymotion.com"
    )

    private val WEB_EMBED_PATH_HINTS = listOf(
        "/watch/",
        "/watch?",
        "/embed/",
        "/embed-",
        "/e/",
        "/v/",
        "/play/",
        "/player/",
        "/player.php",
        "/d/",
        "/f/",
        "/movie/",
        "/tv/",
        "/series/",
        ".html",
        ".htm",
        ".php",
        ".aspx"
    )

    /**
     * Extracts and sanitizes a stream or embed URL.
     * Supports raw URLs as well as pasted `<iframe src="...">` snippets.
     * Returns empty string for invalid or non-HTTP(S) schemes.
     */
    fun sanitizeInputUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        var candidate = if (trimmed.contains("<iframe", ignoreCase = true)) {
            IFRAME_SRC_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        } else {
            trimmed
        }

        candidate = candidate
            .removePrefix("\"")
            .removeSuffix("\"")
            .removePrefix("'")
            .removeSuffix("'")
            .trim()

        if (candidate.startsWith("//")) {
            candidate = "https:$candidate"
        }

        return if (isSafeHttpUrl(candidate)) candidate else ""
    }

    /**
     * Strictly allows only http:// or https:// URLs with a valid non-blank host.
     */
    fun isSafeHttpUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isEmpty()) return false
        return try {
            val uri = URI(clean)
            val scheme = uri.scheme?.lowercase(Locale.US)
            val host = uri.host
            (scheme == "https" || scheme == "http") && !host.isNullOrBlank()
        } catch (_: Exception) {
            val lower = clean.lowercase(Locale.US)
            val hasHttp = lower.startsWith("https://") || lower.startsWith("http://")
            if (!hasHttp) return false
            val withoutScheme = clean.substringAfter("://")
            val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            authority.isNotBlank() && !authority.contains(' ') && !authority.contains('\n')
        }
    }

    /**
     * Extracts the Google Drive File ID from any Google Drive share/view/preview/download URL.
     */
    fun extractGoogleDriveFileId(rawUrl: String): String? {
        val clean = sanitizeInputUrl(rawUrl)
        if (clean.isEmpty()) return null
        val lower = clean.lowercase(Locale.US)
        if (!lower.contains("drive.google.com") &&
            !lower.contains("drive.usercontent.google.com") &&
            !lower.contains("docs.google.com/file/")
        ) {
            return null
        }
        GDRIVE_FILE_D_REGEX.find(clean)?.groupValues?.getOrNull(1)?.let { return it }
        GDRIVE_ID_QUERY_REGEX.find(clean)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    fun buildGoogleDriveDirectUrl(fileId: String): String =
        "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"

    fun buildGoogleDrivePreviewUrl(fileId: String): String =
        "https://drive.google.com/file/d/$fileId/preview"

    /**
     * Checks if an AWS S3 / Cloudflare R2 presigned URL (`X-Amz-Date` + `X-Amz-Expires`)
     * is already expired relative to `nowMillis`.
     */
    fun isPresignedUrlExpired(url: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val dateMatch = Regex("""[?&]X-Amz-Date=(\d{8}T\d{6}Z)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1) ?: return false
        val expiresSec = Regex("""[?&]X-Amz-Expires=(\d+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: return false
        return try {
            val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val signedAt = sdf.parse(dateMatch)?.time ?: return false
            val expiresAt = signedAt + (expiresSec * 1_000L)
            nowMillis > expiresAt
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Classifies a link into Direct HLS, Direct DASH, Google Drive, Signed CDN Direct (MKV/MP4/etc.),
     * Direct Progressive Video, Web Embed / Watch Page, or Invalid.
     */
    fun classify(rawUrl: String, streamTypeHint: String = ""): ResolvedStreamLink {
        val clean = sanitizeInputUrl(rawUrl)
        if (clean.isEmpty()) {
            return ResolvedStreamLink(
                url = "",
                kind = StreamLinkKind.INVALID,
                badgeLabel = "INVALID LINK"
            )
        }

        val hintLower = streamTypeHint.lowercase(Locale.US)

        // 0. Google Drive links (share/view/open/uc/usercontent/preview)
        val gdriveId = extractGoogleDriveFileId(clean)
        if (gdriveId != null) {
            val previewUrl = buildGoogleDrivePreviewUrl(gdriveId)
            val directUrl = buildGoogleDriveDirectUrl(gdriveId)
            val explicitPreview = clean.lowercase(Locale.US).contains("/preview") ||
                hintLower.contains("embed") ||
                hintLower.contains("iframe")
            return if (explicitPreview) {
                ResolvedStreamLink(
                    url = previewUrl,
                    kind = StreamLinkKind.WEB_EMBED,
                    badgeLabel = "GOOGLE DRIVE • EMBED",
                    detectedContainer = "GDRIVE",
                    inferredMimeType = null,
                    fallbackEmbedUrl = previewUrl
                )
            } else {
                ResolvedStreamLink(
                    url = directUrl,
                    kind = StreamLinkKind.GOOGLE_DRIVE_DIRECT,
                    badgeLabel = "GOOGLE DRIVE • DIRECT",
                    detectedContainer = "GDRIVE",
                    inferredMimeType = null,
                    fallbackEmbedUrl = previewUrl
                )
            }
        }

        if (hintLower.contains("embed") || hintLower.contains("iframe") || hintLower.contains("watch page")) {
            return ResolvedStreamLink(
                url = clean,
                kind = StreamLinkKind.WEB_EMBED,
                badgeLabel = "WEB EMBED",
                detectedContainer = "HTML5"
            )
        }

        val uri = try {
            URI(clean)
        } catch (_: Exception) {
            null
        }
        val host = uri?.host?.lowercase(Locale.US)
            ?: clean.substringAfter("://").substringBefore('/').substringBefore('?').lowercase(Locale.US)
        val rawPath = uri?.rawPath?.lowercase(Locale.US)
            ?: clean.substringAfter("://").substringAfter('/', "").substringBefore('?').lowercase(Locale.US)
        val rawQuery = uri?.rawQuery
            ?: clean.substringAfter('?', "").substringBefore('#')
        val decodedQuery = safeUrlDecode(rawQuery).lowercase(Locale.US)
        val decodedPath = safeUrlDecode(rawPath).lowercase(Locale.US)
        val combinedInspect = "$decodedPath $decodedQuery"

        val isSignedCdn = SIGNED_CDN_HOST_HINTS.any { host.contains(it) } ||
            SIGNED_QUERY_KEYS.any { rawQuery.lowercase(Locale.US).contains(it) || decodedQuery.contains(it) }
        val expired = if (isSignedCdn) isPresignedUrlExpired(clean) else false

        // 1. Explicit streaming manifest formats (HLS / DASH)
        if (containsExtension(decodedPath, ".m3u8") ||
            containsExtension(decodedQuery, ".m3u8") ||
            hintLower.contains("hls") ||
            hintLower.contains(".m3u8")
        ) {
            return ResolvedStreamLink(
                url = clean,
                kind = StreamLinkKind.DIRECT_HLS,
                badgeLabel = if (isSignedCdn) "CDN • HLS" else "HLS STREAM",
                detectedContainer = "HLS",
                inferredMimeType = "application/x-mpegURL",
                isLikelyExpired = expired
            )
        }

        if (containsExtension(decodedPath, ".mpd") ||
            containsExtension(decodedQuery, ".mpd") ||
            hintLower.contains("dash") ||
            hintLower.contains(".mpd")
        ) {
            return ResolvedStreamLink(
                url = clean,
                kind = StreamLinkKind.DIRECT_DASH,
                badgeLabel = if (isSignedCdn) "CDN • DASH" else "DASH STREAM",
                detectedContainer = "DASH",
                inferredMimeType = "application/dash+xml",
                isLikelyExpired = expired
            )
        }

        // 2. Explicit direct video container detection (in path OR decoded disposition/filename query!)
        val detectedMedia = detectVideoContainer(combinedInspect)
        if (detectedMedia != null) {
            val (containerLabel, mime) = detectedMedia
            val kind = if (isSignedCdn) StreamLinkKind.SIGNED_CDN_DIRECT else StreamLinkKind.DIRECT_PROGRESSIVE_VIDEO
            val badge = when {
                expired -> "EXPIRED CDN • $containerLabel"
                isSignedCdn -> "SIGNED CDN • $containerLabel"
                else -> "DIRECT • $containerLabel"
            }
            return ResolvedStreamLink(
                url = clean,
                kind = kind,
                badgeLabel = badge,
                detectedContainer = containerLabel,
                inferredMimeType = mime,
                isLikelyExpired = expired
            )
        }

        // 3. Extensionless Signed Cloud Storage / CDN direct links (e.g., Cloudflare R2 / S3 / Pixeldrain file API)
        if (isSignedCdn && !WEB_EMBED_HOST_HINTS.any { host.contains(it) }) {
            return ResolvedStreamLink(
                url = clean,
                kind = StreamLinkKind.SIGNED_CDN_DIRECT,
                badgeLabel = if (expired) "EXPIRED SIGNED CDN" else "SIGNED CDN DIRECT",
                detectedContainer = "AUTO",
                inferredMimeType = null,
                isLikelyExpired = expired
            )
        }

        // 4. Web Embed / Watch Pages (e.g. https://hdplay4u.tv/watch/tt43738410)
        val isKnownEmbedHost = WEB_EMBED_HOST_HINTS.any { host.contains(it) }
        val isEmbedPath = WEB_EMBED_PATH_HINTS.any { decodedPath.contains(it) || clean.lowercase(Locale.US).contains(it) }
        if (isKnownEmbedHost || isEmbedPath) {
            return ResolvedStreamLink(
                url = clean,
                kind = StreamLinkKind.WEB_EMBED,
                badgeLabel = "WEB EMBED / WATCH",
                detectedContainer = "HTML5",
                inferredMimeType = null
            )
        }

        // 5. Fallback: treat as direct stream first (ExoPlayer auto-falls back to Web Embed if HTML is served)
        return ResolvedStreamLink(
            url = clean,
            kind = StreamLinkKind.DIRECT_PROGRESSIVE_VIDEO,
            badgeLabel = "DIRECT STREAM",
            detectedContainer = "AUTO",
            inferredMimeType = null
        )
    }

    fun isPresignedCloudUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return SIGNED_CDN_HOST_HINTS.any { lower.contains(it) } ||
            SIGNED_QUERY_KEYS.any { lower.contains(it) } ||
            lower.contains("drive.google.com") ||
            lower.contains("drive.usercontent.google.com")
    }

    /**
     * Builds an ordered, deduplicated list of playback servers from primary + backups + quality links
     * so playback automatically fails over and users can switch servers anytime.
     */
    fun buildServerOptions(request: PlaybackRequest): List<PlaybackServerOption> {
        val title = request.catalogTitle
        val isEpisodeRequest = request.id.contains("_s") && request.id.contains("e")
        val extraBackups = buildList {
            if (title != null) {
                if (!isEpisodeRequest && title.streamUrl.isNotBlank()) {
                    add(title.streamUrl)
                }
                addAll(title.backupStreamUrls)
            }
        }
        return buildServerOptions(
            primaryUrl = request.streamUrl,
            backupUrls = extraBackups,
            downloadHdr = if (isEpisodeRequest) "" else title?.downloadHdr.orEmpty(),
            download1080p = if (isEpisodeRequest) "" else title?.download1080p.orEmpty(),
            download720p = if (isEpisodeRequest) "" else title?.download720p.orEmpty(),
            download480p = if (isEpisodeRequest) "" else title?.download480p.orEmpty(),
            streamTypeHint = title?.streamType.orEmpty()
        )
    }

    fun buildServerOptions(
        primaryUrl: String,
        backupUrls: List<String> = emptyList(),
        downloadHdr: String = "",
        download1080p: String = "",
        download720p: String = "",
        download480p: String = "",
        streamTypeHint: String = ""
    ): List<PlaybackServerOption> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<PlaybackServerOption>()

        fun addCandidate(label: String, raw: String, hint: String = ""): Boolean {
            val resolved = classify(raw, streamTypeHint = hint)
            if (resolved.kind == StreamLinkKind.INVALID || resolved.url.isBlank()) return false
            if (!seen.add(resolved.url)) return false
            result += PlaybackServerOption(
                label = label,
                url = resolved.url,
                kind = resolved.kind,
                badgeLabel = resolved.badgeLabel,
                detectedContainer = resolved.detectedContainer,
                inferredMimeType = resolved.inferredMimeType,
                fallbackEmbedUrl = resolved.fallbackEmbedUrl
            )
            // For Google Drive direct links, automatically pair a Drive Web Player fallback
            // so >100MB virus-scan files or HEVC files play cleanly with zero manual setup!
            val driveEmbed = resolved.fallbackEmbedUrl
            if (resolved.kind == StreamLinkKind.GOOGLE_DRIVE_DIRECT &&
                !driveEmbed.isNullOrBlank() &&
                seen.add(driveEmbed)
            ) {
                result += PlaybackServerOption(
                    label = "$label (Drive Web)",
                    url = driveEmbed,
                    kind = StreamLinkKind.WEB_EMBED,
                    badgeLabel = "GOOGLE DRIVE • WEB PLAYER",
                    detectedContainer = "GDRIVE",
                    inferredMimeType = null,
                    fallbackEmbedUrl = driveEmbed
                )
            }
            return true
        }

        addCandidate("Server 1 (Primary)", primaryUrl, streamTypeHint)
        var serverNum = 2
        backupUrls.forEach { backup ->
            if (addCandidate("Server $serverNum", backup)) {
                serverNum++
            }
        }

        addCandidate("4K HDR Direct", downloadHdr)
        addCandidate("1080p FHD Direct", download1080p)
        addCandidate("720p HD Direct", download720p)
        addCandidate("480p SD Direct", download480p)

        return result
    }

    private fun detectVideoContainer(text: String): Pair<String, String?>? = when {
        containsExtension(text, ".mkv") -> "MKV" to "video/x-matroska"
        containsExtension(text, ".mp4") || containsExtension(text, ".m4v") -> "MP4" to "video/mp4"
        containsExtension(text, ".webm") -> "WEBM" to "video/webm"
        containsExtension(text, ".mov") -> "MOV" to "video/quicktime"
        containsExtension(text, ".ts") -> "TS" to "video/mp2t"
        containsExtension(text, ".avi") -> "AVI" to "video/x-msvideo"
        containsExtension(text, ".flv") -> "FLV" to "video/x-flv"
        containsExtension(text, ".3gp") -> "3GP" to "video/3gpp"
        else -> null
    }

    private fun containsExtension(text: String, ext: String): Boolean {
        var idx = text.indexOf(ext)
        while (idx >= 0) {
            val end = idx + ext.length
            val nextChar = text.getOrNull(end)
            if (nextChar == null || !nextChar.isLetterOrDigit()) {
                return true
            }
            idx = text.indexOf(ext, startIndex = end)
        }
        return false
    }

    private fun safeUrlDecode(raw: String): String {
        if (raw.isEmpty()) return ""
        return try {
            val once = URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            if (once.contains('%')) {
                try {
                    URLDecoder.decode(once.replace("+", "%2B"), StandardCharsets.UTF_8.name())
                } catch (_: Exception) {
                    once
                }
            } else {
                once
            }
        } catch (_: Exception) {
            raw
        }
    }
}
