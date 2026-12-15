package com.example.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment

sealed interface DownloadDispatchResult {
    data class Enqueued(val fileName: String) : DownloadDispatchResult
    data class OpenedExternal(val reason: String) : DownloadDispatchResult
    data class Unavailable(val message: String) : DownloadDispatchResult
}

object SanFlixDownloadHelper {

    fun enqueueMovieDownload(
        context: Context,
        title: String,
        qualityLabel: String,
        rawUrl: String
    ): DownloadDispatchResult {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            return DownloadDispatchResult.Unavailable("Waiting for admin download link for $qualityLabel")
        }
        val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val scheme = uri?.scheme?.lowercase().orEmpty()
        if (uri == null || (scheme != "http" && scheme != "https")) {
            return DownloadDispatchResult.Unavailable("Invalid download link format")
        }

        val lowerPath = cleanUrl.lowercase()
        val isManifestStream = lowerPath.contains(".m3u8") || lowerPath.contains(".mpd")
        if (isManifestStream) {
            return runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                DownloadDispatchResult.OpenedExternal(
                    "HLS stream detected — opened $qualityLabel link externally"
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

        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(uri)
                .setTitle("$title ($qualityLabel)")
                .setDescription("Downloading via SanFlix-Pro")
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            dm.enqueue(request)
            DownloadDispatchResult.Enqueued(fileName)
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                DownloadDispatchResult.OpenedExternal("Opened $qualityLabel download in browser")
            }.getOrElse {
                DownloadDispatchResult.Unavailable("Unable to start download on this device")
            }
        }
    }
}
