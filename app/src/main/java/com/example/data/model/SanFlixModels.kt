package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val cause: Throwable? = null) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class AdminAdsConfig(
    val unityGameId: String = "",
    val rewardedPlacementId: String = "",
    val interstitialPlacementId: String = "",
    val enableRealAds: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
    val latestVersion: String = "",
    val versionCode: Int = 0,
    val releaseNotes: List<String> = emptyList(),
    val downloadUrl: String = "",
    val inviteLink: String = "",
    val sizeLabel: String = "",
    val mandatory: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportConfig(
    val tiktokUrl: String = DEFAULT_TIKTOK_URL,
    val tiktokHandle: String = DEFAULT_TIKTOK_HANDLE,
    val supportMessage: String = DEFAULT_SUPPORT_MESSAGE,
    val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_TIKTOK_URL =
            "https://www.tiktok.com/@sanflix.pro.offici?_r=1&_t=ZS-9C9a2btHVv3"
        const val DEFAULT_TIKTOK_HANDLE = "@sanflix.pro.offici"
        const val DEFAULT_SUPPORT_MESSAGE =
            "Follow & message us on TikTok for fast support, movie requests & updates."
    }
}

data class AdminPublishedItem(
    val id: String,
    val collection: String,
    val title: String,
    val quality: String,
    val category: String,
    val language: String,
    val posterUrl: String,
    val bannerUrl: String,
    val streamUrl: String,
    val isFeatured: Boolean,
    val isLive: Boolean,
    val createdAtMillis: Long = 0L,
    val synopsis: String = "",
    val tmdbId: String = "",
    val castCrew: String = "",
    val rating: Double = 0.0,
    val releaseYear: Int = 2025,
    val seasonsCount: Int = 1,
    val episodesCount: Int = 0,
    val mediaFormat: String = "Movie",
    val streamType: String = "Auto-Detect (Recommended)",
    val backupStreamUrls: List<String> = emptyList(),
    val directStreamingMode: Boolean = true,
    val trailerYoutubeId: String = "",
    val download480p: String = "",
    val download720p: String = "",
    val download1080p: String = "",
    val downloadHdr: String = "",
    val matureRestricted: Boolean = false,
    val episodes: List<EpisodeItem> = emptyList(),
    val languageLinks: Map<String, String> = emptyMap()
)

data class AdminContentPackage(
    val editDocId: String = "",
    val collection: String = "movies",
    val title: String = "",
    val tmdbId: String = "",
    val synopsis: String = "",
    val castCrew: String = "",
    val rating: Double = 8.5,
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val matureRestricted: Boolean = false,
    val mediaFormat: String = "Movie",
    val tags: List<String> = emptyList(),
    val language: String = "Hindi",
    val releaseYear: Int = 2026,
    val seasonsCount: Int = 1,
    val episodesCount: Int = 0,
    val streamType: String = "Auto-Detect (Recommended)",
    val server1Url: String = "",
    val server2Url: String = "",
    val server3Url: String = "",
    val server4Url: String = "",
    val directStreamingMode: Boolean = true,
    val trailerYoutubeId: String = "",
    val download480p: String = "",
    val download720p: String = "",
    val download1080p: String = "",
    val downloadHdr: String = "",
    val isPremium: Boolean = false,
    val isMatureLive: Boolean = false,
    val isFeatured: Boolean = false,
    val isLive: Boolean = false,
    val autoPushAlert: Boolean = true,
    val published: Boolean = true,
    val episodes: List<EpisodeItem> = emptyList(),
    val languageLinks: Map<String, String> = emptyMap()
)

@Keep
@IgnoreExtraProperties
data class BrokenLinkReport(
    @DocumentId val id: String = "",
    val contentId: String = "",
    val collection: String = "movies",
    val contentTitle: String = "",
    val failedUrl: String = "",
    val description: String = "",
    val resolved: Boolean = false,
    val updatedUrl: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminNotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "NEW_MOVIE",
    val posterUrl: String = "",
    val targetId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val eventKey: String = "",
    val isManual: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val createdAt: Timestamp? = null
) {
    companion object {
        const val MANUAL_NOTIFICATION_TTL_MS = 60L * 60L * 1000L // 1 hour
    }
}

fun AdminNotificationItem.isManualNotification(): Boolean {
    return isManual || eventKey.startsWith("manual_", ignoreCase = true)
}

fun AdminNotificationItem.isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (expiresAtMillis > 0L) {
        return nowMs >= expiresAtMillis
    }
    if (isManualNotification()) {
        val createdMs = createdAt?.toDate()?.time ?: 0L
        if (createdMs > 0L) {
            return (nowMs - createdMs) >= AdminNotificationItem.MANUAL_NOTIFICATION_TTL_MS
        }
    }
    return false
}

@Keep
@IgnoreExtraProperties
data class EpisodeItem(
    val number: Int = 1,
    val season: Int = 1,
    val title: String = "",
    val durationLabel: String = "42m",
    val synopsis: String = "",
    val streamUrl: String = "",
    val backupStreamUrl: String = "",
    val downloadUrl: String = ""
)

@Keep
@IgnoreExtraProperties
data class CatalogTitle(
    @DocumentId val id: String = "",
    val title: String = "",
    val synopsis: String = "",
    val language: String = "Hindi",
    val genres: List<String> = emptyList(),
    val network: String = "SanFlix Originals",
    val qualityBadge: String = "4K HDR",
    val releaseYear: Int = 2025,
    val durationLabel: String = "",
    val rating: Double = 0.0,
    val maturityRating: String = "U/A 13+",
    val posterDrawableKey: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val streamUrl: String = "",
    val backupStreamUrls: List<String> = emptyList(),
    val trailerYoutubeId: String = "",
    val download480p: String = "",
    val download720p: String = "",
    val download1080p: String = "",
    val downloadHdr: String = "",
    val tmdbId: String = "",
    val mediaFormat: String = "Movie",
    val streamType: String = "Auto-Detect (Recommended)",
    val directStreamingMode: Boolean = true,
    val matureRestricted: Boolean = false,
    val isPremium: Boolean = false,
    val seasonsCount: Int = 1,
    val actressIds: List<String> = emptyList(),
    val castNames: List<String> = emptyList(),
    val featuredHero: Boolean = false,
    val isLive: Boolean = false,
    val collectionName: String = "movies",
    val topTenCategory: String = "Global Movies",
    val topTenRank: Int = 0,
    val series: Boolean = false,
    val episodes: List<EpisodeItem> = emptyList(),
    val languageLinks: Map<String, String> = emptyMap(),
    val published: Boolean = true,
    val createdAtMillis: Long = 0L
)

fun CatalogTitle.isAdult18Plus(): Boolean {
    if (matureRestricted) return true
    if (maturityRating.contains("18+", ignoreCase = true)) return true
    if (genres.any { it.contains("18+", ignoreCase = true) || it.equals("Adult", ignoreCase = true) }) {
        return true
    }
    return false
}

fun CatalogTitle.isAdminPremiumContent(): Boolean {
    if (isPremium) return true
    return genres.any { it.equals("Premium", ignoreCase = true) }
}

@Keep
@IgnoreExtraProperties
data class LiveChannel(
    @DocumentId val id: String = "",
    val name: String = "",
    val badgeText: String = "LIVE",
    val category: String = "Entertainment",
    val region: String = "",
    val language: String = "Hindi",
    val currentProgram: String = "",
    val viewerCountLabel: String = "",
    val accentHex: String = "#E50914",
    val streamUrl: String = "",
    val logoUrl: String = "",
    val bannerUrl: String = "",
    val qualityBadge: String = "HD LIVE",
    val isFeatured: Boolean = false,
    val liveNow: Boolean = true,
    val matureRestricted: Boolean = false,
    val published: Boolean = true,
    val createdAtMillis: Long = 0L
)

fun LiveChannel.isAdult18Plus(): Boolean {
    if (matureRestricted) return true
    if (category.contains("18+", ignoreCase = true) || category.equals("Adult", ignoreCase = true)) {
        return true
    }
    return false
}

@Keep
@IgnoreExtraProperties
data class ActressProfile(
    @DocumentId val id: String = "",
    val name: String = "",
    val initials: String = "",
    val knownFor: String = "",
    val ringColorHex: String = "#E50914",
    val avatarDrawableKey: String = "",
    val avatarUrl: String = "",
    val published: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    val selectedTheme: String = "CRIMSON_BLACK",
    val dataSaverEnabled: Boolean = false,
    val blocked: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MyListEntry(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val title: String = "",
    val language: String = "",
    val qualityBadge: String = "",
    val posterDrawableKey: String = "",
    val posterUrl: String = "",
    val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntry(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val title: String = "",
    val episodeLabel: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progressFraction: Double = 0.0,
    val posterDrawableKey: String = "",
    val posterUrl: String = "",
    val updatedAt: Timestamp? = null
)

data class NetworkBrand(
    val id: String,
    val name: String,
    val tagline: String,
    val accentHex: String,
    val slug: String = "",
    val tmdbProviderId: Int? = null,
    val priority: Int = 0,
    val logoUrl: String = ""
)

data class PlaybackRequest(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val liveStream: Boolean = false,
    val startPositionMs: Long = 0L,
    val artworkUrl: String = "",
    val catalogTitle: CatalogTitle? = null,
    val languageLinks: Map<String, String> = emptyMap()
)
