package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dynamic Live TV Thumbnail System for the Home Screen "Trending Live TV" rail.
 *
 * Extracts fresh video frames every few seconds from live HLS (`.m3u8`) and direct streams:
 * 1. For HLS `.m3u8` live channels, resolves the master playlist to a lightweight variant,
 *    fetches the latest live `.ts`/fMP4 segment (plus `#EXT-X-MAP` init segment if present)
 *    into a temporary cache file, and decodes a keyframe with `MediaMetadataRetriever`.
 * 2. For progressive streams or fallback cases, extracts frames directly via `MediaMetadataRetriever`.
 * 3. Caches scaled `ImageBitmap` frames in an `LruCache` and updates each Trending Live TV card
 *    independently as soon as its frame arrives without freezing or flickering.
 */
object LiveTvThumbnailManager {

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val MAX_PREVIEW_WIDTH = 480
    private const val MAX_SEGMENT_BYTES = 2 * 1024 * 1024 // 2 MB cap per live segment capture
    private val frameCache = LruCache<String, ImageBitmap>(32)
    private val lastCapturedSegmentUrl = ConcurrentHashMap<String, String>()
    private val captureSemaphore = Semaphore(permits = 3)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    fun getCachedFrame(channelId: String): ImageBitmap? = synchronized(frameCache) {
        frameCache.get(channelId)
    }

    suspend fun captureChannelFrame(
        context: Context,
        channelId: String,
        streamUrl: String
    ): ImageBitmap? {
        val cleanUrl = streamUrl.trim()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) {
            return null
        }

        return captureSemaphore.withPermit {
            withTimeoutOrNull(7_000L) {
                withContext(Dispatchers.IO) {
                    val lower = cleanUrl.lowercase(Locale.US)
                    val isLikelyHls = lower.contains(".m3u8") || lower.contains("m3u8")

                    val hlsBitmap = if (isLikelyHls) {
                        extractFrameFromHlsStream(
                            cacheDir = context.applicationContext.cacheDir,
                            channelId = channelId,
                            playlistUrl = cleanUrl
                        )
                    } else {
                        null
                    }

                    val rawBitmap = hlsBitmap ?: extractFrameDirect(cleanUrl) ?: return@withContext null
                    val scaledBitmap = scaleDownToPreview(rawBitmap)
                    if (scaledBitmap !== rawBitmap) {
                        rawBitmap.recycle()
                    }
                    val imageBitmap = scaledBitmap.asImageBitmap()
                    synchronized(frameCache) {
                        frameCache.put(channelId, imageBitmap)
                    }
                    imageBitmap
                }
            }
        }
    }

    private fun extractFrameFromHlsStream(
        cacheDir: File,
        channelId: String,
        playlistUrl: String
    ): Bitmap? {
        val (firstUrl, firstBody) = fetchPlaylistText(playlistUrl) ?: return null
        val (mediaPlaylistUrl, mediaBody) = if (firstBody.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val variantUrl = pickLightweightVariantUrl(firstUrl, firstBody) ?: return null
            fetchPlaylistText(variantUrl) ?: return null
        } else {
            firstUrl to firstBody
        }

        // Skip encrypted AES-128 HLS segments cleanly since raw segment bytes are encrypted
        if (mediaBody.contains("#EXT-X-KEY", ignoreCase = true) &&
            !mediaBody.contains("#EXT-X-KEY:METHOD=NONE", ignoreCase = true)
        ) {
            return null
        }

        val initMapUrl = parseInitMapUrl(mediaPlaylistUrl, mediaBody)
        val segments = parseMediaSegmentUrls(mediaPlaylistUrl, mediaBody)
        if (segments.isEmpty()) return null

        val lastPicked = lastCapturedSegmentUrl[channelId]
        val chosenSegment = when {
            segments.size >= 2 && segments.last() == lastPicked -> segments[segments.size - 2]
            else -> segments.last()
        }
        lastCapturedSegmentUrl[channelId] = chosenSegment

        val isMp4Chunk = initMapUrl != null ||
            chosenSegment.substringBefore('?').lowercase(Locale.US).run {
                endsWith(".m4s") || endsWith(".mp4")
            }
        val suffix = if (isMp4Chunk) ".mp4" else ".ts"
        val tempFile = runCatching {
            File.createTempFile("sanflix_live_${channelId.hashCode()}_", suffix, cacheDir)
        }.getOrNull() ?: return null

        return try {
            val downloaded = downloadSegmentToFile(
                initUrl = initMapUrl,
                segmentUrl = chosenSegment,
                targetFile = tempFile
            )
            if (!downloaded || tempFile.length() < 4_096L) return null
            decodeLocalMediaFrame(tempFile)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun fetchPlaylistText(url: String): Pair<HttpUrl, String>? {
        val parsed = url.toHttpUrlOrNull() ?: return null
        val req = Request.Builder()
            .url(parsed)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/vnd.apple.mpegurl, application/x-mpegurl, */*")
            .get()
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val finalUrl = resp.request.url
                val body = resp.body?.string().orEmpty()
                if (!body.contains("#EXTM3U", ignoreCase = true)) return@use null
                finalUrl to body
            }
        }.getOrNull()
    }

    private fun pickLightweightVariantUrl(baseUrl: HttpUrl, masterText: String): String? {
        val lines = masterText.lineSequence().map { it.trim() }.toList()
        val variants = mutableListOf<Pair<Int, String>>()
        var pendingBandwidth: Int? = null
        val bandwidthRegex = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)

        for (line in lines) {
            if (line.isBlank()) continue
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                pendingBandwidth = bandwidthRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: Int.MAX_VALUE
            } else if (!line.startsWith("#") && pendingBandwidth != null) {
                val resolved = baseUrl.resolve(line)?.toString()
                if (resolved != null) {
                    variants.add(pendingBandwidth to resolved)
                }
                pendingBandwidth = null
            }
        }

        if (variants.isEmpty()) return null
        // Prefer a crisp 360p-540p variant (~350kbps-1.1Mbps) for rapid low-bandwidth frame extraction
        val sweetSpot = variants
            .filter { it.first in 250_000..1_200_000 }
            .minByOrNull { it.first }
        return (sweetSpot ?: variants.minByOrNull { it.first })?.second
    }

    private fun parseInitMapUrl(baseUrl: HttpUrl, mediaText: String): String? {
        val mapLine = mediaText.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("#EXT-X-MAP", ignoreCase = true) }
            ?: return null
        val uriAttr = Regex("""URI="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(mapLine)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?: return null
        return baseUrl.resolve(uriAttr)?.toString()
    }

    private fun parseMediaSegmentUrls(baseUrl: HttpUrl, mediaText: String): List<String> {
        return mediaText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { relative -> baseUrl.resolve(relative)?.toString() }
            .toList()
    }

    private fun downloadSegmentToFile(
        initUrl: String?,
        segmentUrl: String,
        targetFile: File
    ): Boolean {
        return runCatching {
            FileOutputStream(targetFile).use { out ->
                var totalWritten = 0
                if (!initUrl.isNullOrBlank()) {
                    val initReq = Request.Builder()
                        .url(initUrl)
                        .header("User-Agent", BROWSER_USER_AGENT)
                        .get()
                        .build()
                    httpClient.newCall(initReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.byteStream()?.use { input ->
                                val buf = ByteArray(16_384)
                                while (totalWritten < MAX_SEGMENT_BYTES) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    totalWritten += read
                                }
                            }
                        }
                    }
                }

                val segReq = Request.Builder()
                    .url(segmentUrl)
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .get()
                    .build()
                httpClient.newCall(segReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val input = resp.body?.byteStream() ?: return@use false
                    input.use { stream ->
                        val buf = ByteArray(16_384)
                        while (totalWritten < MAX_SEGMENT_BYTES) {
                            val read = stream.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            totalWritten += read
                        }
                    }
                    totalWritten > 0
                }
            }
        }.getOrDefault(false)
    }

    private fun decodeLocalMediaFrame(file: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractFrameDirect(cleanUrl: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(
                cleanUrl,
                mapOf("User-Agent" to BROWSER_USER_AGENT)
            )
            retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownToPreview(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= MAX_PREVIEW_WIDTH || w <= 0 || h <= 0) return source
        val targetH = ((h.toFloat() / w.toFloat()) * MAX_PREVIEW_WIDTH).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, MAX_PREVIEW_WIDTH, targetH, true)
    }
}

@Composable
fun rememberLiveChannelPreviewFrames(
    channels: List<Pair<String, String>>,
    enabled: Boolean,
    refreshIntervalMs: Long = 7_500L
): Map<String, ImageBitmap> {
    val appContext = LocalContext.current.applicationContext
    val channelsKey = remember(channels) {
        channels.take(12).joinToString("|") { "${it.first}:${it.second}" }
    }
    var frames by remember {
        mutableStateOf(
            buildMap {
                channels.forEach { (id, _) ->
                    LiveTvThumbnailManager.getCachedFrame(id)?.let { put(id, it) }
                }
            }
        )
    }

    LaunchedEffect(channelsKey, enabled) {
        if (!enabled || channels.isEmpty()) return@LaunchedEffect
        val targets = channels.take(12)
        // Seed any cached frames immediately when channels list changes
        val cachedNow = buildMap {
            targets.forEach { (id, _) ->
                LiveTvThumbnailManager.getCachedFrame(id)?.let { put(id, it) }
            }
        }
        if (cachedNow.isNotEmpty()) {
            frames = frames + cachedNow
        }

        while (isActive) {
            supervisorScope {
                targets.forEach { (id, url) ->
                    launch {
                        val bmp = LiveTvThumbnailManager.captureChannelFrame(appContext, id, url)
                        if (bmp != null) {
                            frames = frames + (id to bmp)
                        }
                    }
                }
            }
            delay(refreshIntervalMs)
        }
    }

    return frames
}
