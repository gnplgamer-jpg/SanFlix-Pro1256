package com.example.notifications

import com.example.data.local.LocalAppPreferences
import com.example.data.model.EpisodeItem

enum class PublishNotificationType(
    val categoryCode: String,
    val deepLinkType: String,
    val topic: String,
    val primaryActionLabel: String
) {
    NEW_MOVIE(
        categoryCode = "NEW_MOVIE",
        deepLinkType = SanFlixNotificationConstants.TYPE_MOVIE,
        topic = SanFlixNotificationConstants.TOPIC_NEW_MOVIES,
        primaryActionLabel = "WATCH NOW"
    ),
    NEW_SERIES(
        categoryCode = "NEW_SERIES",
        deepLinkType = SanFlixNotificationConstants.TYPE_SERIES,
        topic = SanFlixNotificationConstants.TOPIC_SERIES_EPISODES,
        primaryActionLabel = "WATCH NOW"
    ),
    NEW_EPISODE(
        categoryCode = "NEW_EPISODE",
        deepLinkType = SanFlixNotificationConstants.TYPE_EPISODE,
        topic = SanFlixNotificationConstants.TOPIC_SERIES_EPISODES,
        primaryActionLabel = "WATCH NOW"
    ),
    NEW_SEASON(
        categoryCode = "NEW_SEASON",
        deepLinkType = SanFlixNotificationConstants.TYPE_SEASON,
        topic = SanFlixNotificationConstants.TOPIC_SERIES_EPISODES,
        primaryActionLabel = "WATCH NOW"
    ),
    NEW_LIVE_TV(
        categoryCode = "NEW_LIVE_TV",
        deepLinkType = SanFlixNotificationConstants.TYPE_LIVE_TV,
        topic = SanFlixNotificationConstants.TOPIC_LIVE_TV,
        primaryActionLabel = "WATCH NOW"
    ),
    APP_UPDATE(
        categoryCode = "APP_UPDATE",
        deepLinkType = SanFlixNotificationConstants.TYPE_APP_UPDATE,
        topic = SanFlixNotificationConstants.TOPIC_APP_UPDATES,
        primaryActionLabel = "UPDATE NOW"
    )
}

data class PublishableContentSnapshot(
    val title: String,
    val published: Boolean,
    val posterUrl: String = "",
    val seasonsCount: Int = 1,
    val episodes: List<EpisodeItem> = emptyList()
)

data class AutomaticPublishAlert(
    val eventKey: String,
    val type: PublishNotificationType,
    val title: String,
    val message: String,
    val posterUrl: String,
    val targetId: String,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0
)

/**
 * Pure, deterministic content-publish notification engine mirrored 1:1 with the
 * Firebase Cloud Functions backend (`functions/publishNotificationEngine.js`).
 */
object ContentPublishNotificationEngine {

    fun buildAlertForType(
        type: PublishNotificationType,
        contentName: String,
        targetId: String,
        posterUrl: String = "",
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        eventKeyOverride: String? = null
    ): AutomaticPublishAlert {
        val cleanName = contentName.trim().ifBlank { "SanFlix Pro" }
        val cleanTarget = targetId.trim()
        val (title, message, defaultKey) = when (type) {
            PublishNotificationType.NEW_MOVIE -> Triple(
                "🎬 New Movie Added!",
                "$cleanName is now available on SanFlix Pro. Watch Now!",
                "movie_$cleanTarget"
            )
            PublishNotificationType.NEW_SERIES -> Triple(
                "🍿 New Series Released!",
                "Discover $cleanName. Start watching today!",
                "series_$cleanTarget"
            )
            PublishNotificationType.NEW_EPISODE -> Triple(
                "🔥 New Episode Available!",
                "A new episode of $cleanName is waiting for you!",
                "episode_${cleanTarget}_s${seasonNumber.coerceAtLeast(1)}_e${episodeNumber.coerceAtLeast(1)}"
            )
            PublishNotificationType.NEW_SEASON -> Triple(
                "✨ New Season Released!",
                "$cleanName is back with a brand-new season!",
                "season_${cleanTarget}_s${seasonNumber.coerceAtLeast(1)}"
            )
            PublishNotificationType.NEW_LIVE_TV -> Triple(
                "📺 New Live TV Channel!",
                "$cleanName is now available on SanFlix Pro. Watch Live!",
                "live_tv_$cleanTarget"
            )
            PublishNotificationType.APP_UPDATE -> Triple(
                "App Update Available",
                "$cleanName is now ready on SanFlix Pro.",
                "app_update_${cleanTarget.ifBlank { cleanName }}"
            )
        }
        return AutomaticPublishAlert(
            eventKey = eventKeyOverride?.takeIf { it.isNotBlank() } ?: defaultKey,
            type = type,
            title = title,
            message = message,
            posterUrl = posterUrl.trim(),
            targetId = cleanTarget,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )
    }

    /**
     * Evaluates a before/after content publish transition and returns an [AutomaticPublishAlert]
     * ONLY when newly published content, a newly added season, or a newly added episode occurs.
     *
     * Strictly returns `null` for:
     * - Drafts (`after.published == false`)
     * - Plain metadata/URL edits on existing published movies, Live TV channels, or series
     * - Blank titles or target IDs
     */
    fun detectPublishEvent(
        collection: String,
        docId: String,
        before: PublishableContentSnapshot?,
        after: PublishableContentSnapshot
    ): AutomaticPublishAlert? {
        val cleanDocId = docId.trim()
        val cleanTitle = after.title.trim()
        if (cleanDocId.isEmpty() || cleanTitle.isEmpty()) return null
        if (!after.published) return null

        val wasPublished = before?.published == true
        return when (collection.trim().lowercase()) {
            "live_tv" -> {
                if (wasPublished) return null
                buildAlertForType(
                    type = PublishNotificationType.NEW_LIVE_TV,
                    contentName = cleanTitle,
                    targetId = cleanDocId,
                    posterUrl = after.posterUrl
                )
            }
            "web_series" -> {
                if (!wasPublished) {
                    buildAlertForType(
                        type = PublishNotificationType.NEW_SERIES,
                        contentName = cleanTitle,
                        targetId = cleanDocId,
                        posterUrl = after.posterUrl,
                        seasonNumber = 1
                    )
                } else {
                    val beforeMaxSeason = maxOf(
                        before.seasonsCount.coerceAtLeast(1),
                        before.episodes.maxOfOrNull { it.season } ?: 1
                    )
                    val afterMaxSeason = maxOf(
                        after.seasonsCount.coerceAtLeast(1),
                        after.episodes.maxOfOrNull { it.season } ?: 1
                    )
                    if (afterMaxSeason > beforeMaxSeason) {
                        buildAlertForType(
                            type = PublishNotificationType.NEW_SEASON,
                            contentName = cleanTitle,
                            targetId = cleanDocId,
                            posterUrl = after.posterUrl,
                            seasonNumber = afterMaxSeason
                        )
                    } else {
                        val beforeEpisodeKeys = before.episodes.map { it.season to it.number }.toSet()
                        val newlyAddedEpisodes = after.episodes.filter { (it.season to it.number) !in beforeEpisodeKeys }
                        val latestNewEpisode = newlyAddedEpisodes.maxWithOrNull(
                            compareBy<EpisodeItem> { it.season }.thenBy { it.number }
                        ) ?: if (after.episodes.size > before.episodes.size) {
                            after.episodes.lastOrNull()
                        } else {
                            null
                        }

                        if (latestNewEpisode != null) {
                            buildAlertForType(
                                type = PublishNotificationType.NEW_EPISODE,
                                contentName = cleanTitle,
                                targetId = cleanDocId,
                                posterUrl = after.posterUrl,
                                seasonNumber = latestNewEpisode.season.coerceAtLeast(1),
                                episodeNumber = latestNewEpisode.number.coerceAtLeast(1)
                            )
                        } else {
                            null
                        }
                    }
                }
            }
            else -> {
                // Default: movies collection
                if (wasPublished) return null
                buildAlertForType(
                    type = PublishNotificationType.NEW_MOVIE,
                    contentName = cleanTitle,
                    targetId = cleanDocId,
                    posterUrl = after.posterUrl
                )
            }
        }
    }

    fun isCategoryAllowed(
        typeOrCategory: String,
        prefs: LocalAppPreferences
    ): Boolean {
        if (!prefs.pushNotificationsEnabled) return false
        val normalized = typeOrCategory.trim().uppercase()
        return when {
            normalized.contains("UPDATE") -> prefs.notifyAppUpdates
            normalized.contains("LIVE") -> prefs.notifyLiveTvUpdates
            normalized.contains("SERIES") ||
                normalized.contains("EPISODE") ||
                normalized.contains("SEASON") -> prefs.notifySeriesAndEpisodes
            else -> prefs.notifyNewMovies
        }
    }

    fun resolveDeepLinkType(typeOrCategory: String): String {
        val normalized = typeOrCategory.trim().uppercase()
        return when {
            normalized.contains("UPDATE") -> SanFlixNotificationConstants.TYPE_APP_UPDATE
            normalized.contains("LIVE") -> SanFlixNotificationConstants.TYPE_LIVE_TV
            normalized.contains("EPISODE") -> SanFlixNotificationConstants.TYPE_EPISODE
            normalized.contains("SEASON") -> SanFlixNotificationConstants.TYPE_SEASON
            normalized.contains("SERIES") -> SanFlixNotificationConstants.TYPE_SERIES
            else -> SanFlixNotificationConstants.TYPE_MOVIE
        }
    }
}
