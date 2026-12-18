package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.model.AdminAdsConfig
import com.example.data.model.AdminContentPackage
import com.example.data.model.AdminNotificationItem
import com.example.data.model.AppUpdateConfig
import com.example.data.model.CatalogTitle
import com.example.data.model.EpisodeItem
import com.example.data.model.LiveChannel
import com.example.data.model.NetworkBrand
import com.example.data.model.SupportConfig
import com.example.data.model.isExpired
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

data class LocalAdminCmsState(
    val titles: List<CatalogTitle> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val notifications: List<AdminNotificationItem> = emptyList(),
    val deletedIds: Set<String> = emptySet(),
    val adsConfig: AdminAdsConfig? = null,
    val appUpdateConfig: AppUpdateConfig? = null,
    val supportConfig: SupportConfig? = null,
    val popularNetworks: List<NetworkBrand>? = null
)

class LocalAdminCmsStore(context: Context) {

    companion object {
        private const val TAG = "LocalAdminCmsStore"
        private const val FILE_NAME = "sanflix_local_cms.json"
    }

    private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(loadFromDisk())
    val state: StateFlow<LocalAdminCmsState> = _state.asStateFlow()

    suspend fun upsertContentPackage(
        pkg: AdminContentPackage,
        assignedDocId: String? = null
    ): String = mutex.withLock {
        val targetCollection = when (pkg.collection.lowercase()) {
            "web_series" -> "web_series"
            "live_tv" -> "live_tv"
            else -> "movies"
        }
        val docId = assignedDocId?.takeIf { it.isNotBlank() }
            ?: pkg.editDocId.takeIf { it.isNotBlank() }
            ?: "local_${targetCollection}_${UUID.randomUUID().toString().take(8)}"

        val nowMs = System.currentTimeMillis()
        val mergedTags = buildList {
            addAll(pkg.tags)
            if (pkg.isPremium) add("Premium")
            if (pkg.matureRestricted) add("18+ Hub")
        }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val castList = pkg.castCrew.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val backupUrls = listOf(pkg.server2Url, pkg.server3Url, pkg.server4Url)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val resolvedQuality = when {
            pkg.downloadHdr.isNotBlank() || pkg.isPremium -> "4K HDR"
            pkg.download1080p.isNotBlank() -> "1080p HD"
            else -> "HD"
        }
        val primaryStream = pkg.server1Url.trim()
            .ifBlank { pkg.downloadHdr.trim() }
            .ifBlank { pkg.download1080p.trim() }
            .ifBlank { pkg.download720p.trim() }
            .ifBlank { pkg.download480p.trim() }

        val current = _state.value
        val updatedState = if (targetCollection == "live_tv") {
            val channel = LiveChannel(
                id = docId,
                name = pkg.title.trim(),
                badgeText = pkg.title.trim().take(6).uppercase().ifBlank { "LIVE" },
                category = mergedTags.firstOrNull().orEmpty().ifBlank { "Entertainment" },
                region = "India",
                language = pkg.language.trim().ifBlank { "Hindi" },
                currentProgram = pkg.synopsis.trim().ifBlank { "Live Broadcast" },
                accentHex = "#E50914",
                streamUrl = primaryStream,
                logoUrl = pkg.posterUrl.trim(),
                bannerUrl = pkg.bannerUrl.trim(),
                qualityBadge = resolvedQuality,
                isFeatured = pkg.isFeatured,
                liveNow = true,
                matureRestricted = pkg.matureRestricted || pkg.isMatureLive,
                published = pkg.published,
                createdAtMillis = nowMs
            )
            current.copy(
                liveChannels = listOf(channel) + current.liveChannels.filterNot { it.id == docId },
                deletedIds = current.deletedIds - docId
            )
        } else {
            val cleanEpisodes = pkg.episodes.mapIndexed { idx, ep ->
                EpisodeItem(
                    number = ep.number.coerceAtLeast(1),
                    season = ep.season.coerceAtLeast(1),
                    title = ep.title.ifBlank { "Episode ${ep.number.coerceAtLeast(idx + 1)}" },
                    durationLabel = ep.durationLabel.ifBlank { "42m" },
                    synopsis = ep.synopsis,
                    streamUrl = ep.streamUrl.trim(),
                    backupStreamUrl = ep.backupStreamUrl.trim(),
                    downloadUrl = ep.downloadUrl.trim()
                )
            }
            val effectiveStream = primaryStream.ifBlank {
                cleanEpisodes
                    .firstOrNull { it.streamUrl.isNotBlank() || it.backupStreamUrl.isNotBlank() }
                    ?.let { it.streamUrl.ifBlank { it.backupStreamUrl } }
                    .orEmpty()
            }
            val catalogTitle = CatalogTitle(
                id = docId,
                title = pkg.title.trim(),
                synopsis = pkg.synopsis.trim(),
                language = pkg.language.trim().ifBlank { "Hindi" },
                genres = mergedTags,
                network = "SanFlix Originals",
                qualityBadge = resolvedQuality,
                releaseYear = pkg.releaseYear,
                durationLabel = if (targetCollection == "web_series") {
                    "${pkg.seasonsCount}S • ${maxOf(pkg.episodesCount, cleanEpisodes.size)} Eps"
                } else {
                    "2h 15m"
                },
                rating = pkg.rating,
                maturityRating = if (pkg.matureRestricted) "A 18+" else "U/A 13+",
                posterUrl = pkg.posterUrl.trim().ifBlank { pkg.bannerUrl.trim() },
                bannerUrl = pkg.bannerUrl.trim(),
                streamUrl = effectiveStream,
                backupStreamUrls = backupUrls,
                trailerYoutubeId = pkg.trailerYoutubeId.trim(),
                download480p = pkg.download480p.trim(),
                download720p = pkg.download720p.trim(),
                download1080p = pkg.download1080p.trim(),
                downloadHdr = pkg.downloadHdr.trim(),
                tmdbId = pkg.tmdbId.trim(),
                mediaFormat = pkg.mediaFormat,
                streamType = pkg.streamType,
                directStreamingMode = pkg.directStreamingMode,
                matureRestricted = pkg.matureRestricted,
                isPremium = pkg.isPremium,
                seasonsCount = pkg.seasonsCount,
                castNames = castList,
                featuredHero = pkg.isFeatured,
                isLive = pkg.isLive || pkg.isMatureLive,
                collectionName = targetCollection,
                series = targetCollection == "web_series",
                episodes = cleanEpisodes,
                languageLinks = pkg.languageLinks
                    .mapKeys { it.key.trim() }
                    .mapValues { it.value.trim() }
                    .filter { it.key.isNotEmpty() && it.value.isNotEmpty() },
                published = pkg.published,
                createdAtMillis = nowMs
            )
            current.copy(
                titles = listOf(catalogTitle) + current.titles.filterNot { it.id == docId },
                deletedIds = current.deletedIds - docId
            )
        }

        persist(updatedState)
        docId
    }

    suspend fun upsertLiveChannels(channels: List<LiveChannel>) = mutex.withLock {
        if (channels.isEmpty()) return@withLock
        val current = _state.value
        val byId = LinkedHashMap<String, LiveChannel>()
        channels.forEach { ch -> byId[ch.id] = ch }
        current.liveChannels.forEach { existing ->
            if (!byId.containsKey(existing.id)) byId[existing.id] = existing
        }
        persist(
            current.copy(
                liveChannels = byId.values.toList(),
                deletedIds = current.deletedIds - channels.map { it.id }.toSet()
            )
        )
    }

    suspend fun toggleFeatured(collection: String, docId: String, isFeatured: Boolean) = mutex.withLock {
        val current = _state.value
        val next = if (collection.equals("live_tv", ignoreCase = true)) {
            current.copy(
                liveChannels = current.liveChannels.map { ch ->
                    if (ch.id == docId) ch.copy(isFeatured = isFeatured) else ch
                }
            )
        } else {
            current.copy(
                titles = current.titles.map { t ->
                    if (t.id == docId) t.copy(featuredHero = isFeatured) else t
                }
            )
        }
        persist(next)
    }

    suspend fun updateStreamUrl(collection: String, docId: String, newUrl: String) = mutex.withLock {
        if (docId.isBlank() || newUrl.isBlank()) return@withLock
        val current = _state.value
        val next = if (collection.equals("live_tv", ignoreCase = true)) {
            current.copy(
                liveChannels = current.liveChannels.map { ch ->
                    if (ch.id == docId) ch.copy(streamUrl = newUrl) else ch
                }
            )
        } else {
            current.copy(
                titles = current.titles.map { t ->
                    if (t.id == docId) t.copy(streamUrl = newUrl) else t
                }
            )
        }
        persist(next)
    }

    suspend fun deleteItem(docId: String) = mutex.withLock {
        val current = _state.value
        persist(
            current.copy(
                titles = current.titles.filterNot { it.id == docId },
                liveChannels = current.liveChannels.filterNot { it.id == docId },
                deletedIds = current.deletedIds + docId
            )
        )
    }

    suspend fun promoteLocalTitleId(localId: String, cloudId: String) = mutex.withLock {
        if (localId.isBlank() || cloudId.isBlank() || localId == cloudId) return@withLock
        val current = _state.value
        val updatedTitles = current.titles.map { item ->
            if (item.id == localId) item.copy(id = cloudId) else item
        }.distinctBy { it.id }
        persist(
            current.copy(
                titles = updatedTitles,
                deletedIds = current.deletedIds - cloudId
            )
        )
    }

    suspend fun promoteLocalChannelId(localId: String, cloudId: String) = mutex.withLock {
        if (localId.isBlank() || cloudId.isBlank() || localId == cloudId) return@withLock
        val current = _state.value
        val updatedChannels = current.liveChannels.map { ch ->
            if (ch.id == localId) ch.copy(id = cloudId) else ch
        }.distinctBy { it.id }
        persist(
            current.copy(
                liveChannels = updatedChannels,
                deletedIds = current.deletedIds - cloudId
            )
        )
    }

    suspend fun addNotification(
        title: String,
        message: String,
        posterUrl: String,
        targetContentId: String,
        type: String,
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        eventKey: String = "",
        isManual: Boolean = false,
        expiresAtMillis: Long = 0L
    ) = mutex.withLock {
        val cleanKey = eventKey.trim().ifBlank { "local_notif_${UUID.randomUUID().toString().take(8)}" }
        val nowMs = System.currentTimeMillis()
        val current = _state.value
        val activeExisting = current.notifications.filterNot { it.isExpired(nowMs) }
        if (activeExisting.any { it.id == cleanKey || (it.eventKey.isNotBlank() && it.eventKey == cleanKey) }) {
            return@withLock
        }
        val item = AdminNotificationItem(
            id = cleanKey,
            title = title.trim(),
            message = message.trim(),
            category = type.trim().uppercase().ifBlank { "NEW_MOVIE" },
            posterUrl = posterUrl.trim(),
            targetId = targetContentId.trim(),
            seasonNumber = seasonNumber.coerceAtLeast(0),
            episodeNumber = episodeNumber.coerceAtLeast(0),
            eventKey = cleanKey,
            isManual = isManual,
            expiresAtMillis = expiresAtMillis,
            createdAt = Timestamp.now()
        )
        persist(current.copy(notifications = (listOf(item) + activeExisting).take(50)))
    }

    suspend fun pruneExpiredNotifications(nowMs: Long = System.currentTimeMillis()) = mutex.withLock {
        val current = _state.value
        val active = current.notifications.filterNot { it.isExpired(nowMs) }
        if (active.size != current.notifications.size) {
            persist(current.copy(notifications = active))
        }
    }

    suspend fun markDeletedIds(vararg ids: String) = mutex.withLock {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanIds.isEmpty()) return@withLock
        val current = _state.value
        persist(current.copy(deletedIds = current.deletedIds + cleanIds))
    }

    suspend fun deleteNotification(vararg notificationIds: String) = mutex.withLock {
        val cleanIds = notificationIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanIds.isEmpty()) return@withLock
        val current = _state.value
        persist(
            current.copy(
                notifications = current.notifications.filterNot {
                    it.id in cleanIds || it.eventKey in cleanIds
                },
                deletedIds = current.deletedIds + cleanIds
            )
        )
    }

    suspend fun saveAdsConfig(config: AdminAdsConfig) = mutex.withLock {
        persist(_state.value.copy(adsConfig = config))
    }

    suspend fun saveAppUpdateConfig(config: AppUpdateConfig) = mutex.withLock {
        persist(_state.value.copy(appUpdateConfig = config))
    }

    suspend fun saveSupportConfig(config: SupportConfig) = mutex.withLock {
        persist(_state.value.copy(supportConfig = config))
    }

    suspend fun savePopularNetworks(networks: List<NetworkBrand>?) = mutex.withLock {
        persist(_state.value.copy(popularNetworks = networks))
    }

    private suspend fun persist(next: LocalAdminCmsState) {
        _state.value = next
        withContext(Dispatchers.IO) {
            runCatching {
                val root = serializeState(next).toString()
                val tmp = File(storageFile.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(root)
                if (!tmp.renameTo(storageFile)) {
                    storageFile.writeText(root)
                    tmp.delete()
                }
            }.onFailure { err ->
                Log.w(TAG, "Could not persist local CMS state: ${err.message}")
            }
        }
    }

    private fun loadFromDisk(): LocalAdminCmsState {
        if (!storageFile.exists()) return LocalAdminCmsState()
        return runCatching {
            val raw = storageFile.readText()
            if (raw.isBlank()) return LocalAdminCmsState()
            deserializeState(JSONObject(raw))
        }.getOrElse { err ->
            Log.w(TAG, "Could not load local CMS state: ${err.message}")
            LocalAdminCmsState()
        }
    }

    private fun serializeState(state: LocalAdminCmsState): JSONObject = JSONObject().apply {
        put("titles", JSONArray().apply { state.titles.forEach { put(serializeTitle(it)) } })
        put("liveChannels", JSONArray().apply { state.liveChannels.forEach { put(serializeChannel(it)) } })
        put("notifications", JSONArray().apply { state.notifications.forEach { put(serializeNotification(it)) } })
        put("deletedIds", JSONArray().apply { state.deletedIds.forEach { put(it) } })
        state.adsConfig?.let { cfg ->
            put(
                "adsConfig",
                JSONObject().apply {
                    put("unityGameId", cfg.unityGameId)
                    put("rewardedPlacementId", cfg.rewardedPlacementId)
                    put("interstitialPlacementId", cfg.interstitialPlacementId)
                    put("enableRealAds", cfg.enableRealAds)
                }
            )
        }
        state.appUpdateConfig?.let { upd ->
            put(
                "appUpdateConfig",
                JSONObject().apply {
                    put("latestVersion", upd.latestVersion)
                    put("versionCode", upd.versionCode)
                    put("downloadUrl", upd.downloadUrl)
                    put("inviteLink", upd.inviteLink)
                    put("sizeLabel", upd.sizeLabel)
                    put("mandatory", upd.mandatory)
                    put("releaseNotes", JSONArray(upd.releaseNotes))
                    put("updatedAtMs", upd.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        state.supportConfig?.let { sup ->
            put(
                "supportConfig",
                JSONObject().apply {
                    put("tiktokUrl", sup.tiktokUrl)
                    put("tiktokHandle", sup.tiktokHandle)
                    put("supportMessage", sup.supportMessage)
                }
            )
        }
        state.popularNetworks?.let { nets ->
            put(
                "popularNetworks",
                JSONArray().apply {
                    nets.forEach { n ->
                        put(
                            JSONObject().apply {
                                put("id", n.id)
                                put("name", n.name)
                                put("tagline", n.tagline)
                                put("accentHex", n.accentHex)
                                put("slug", n.slug)
                                if (n.tmdbProviderId != null) put("tmdbProviderId", n.tmdbProviderId)
                                put("priority", n.priority)
                                put("logoUrl", n.logoUrl)
                            }
                        )
                    }
                }
            )
        }
    }

    private fun deserializeState(root: JSONObject): LocalAdminCmsState {
        val titles = buildList {
            val arr = root.optJSONArray("titles") ?: return@buildList
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(deserializeTitle(it)) }
            }
        }
        val channels = buildList {
            val arr = root.optJSONArray("liveChannels") ?: return@buildList
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(deserializeChannel(it)) }
            }
        }
        val nowMs = System.currentTimeMillis()
        val notifications = buildList {
            val arr = root.optJSONArray("notifications") ?: return@buildList
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { obj ->
                    val item = deserializeNotification(obj)
                    if (!item.isExpired(nowMs)) add(item)
                }
            }
        }
        val deletedIds = buildSet {
            val arr = root.optJSONArray("deletedIds") ?: return@buildSet
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val adsConfig = root.optJSONObject("adsConfig")?.let { obj ->
            AdminAdsConfig(
                unityGameId = obj.optString("unityGameId"),
                rewardedPlacementId = obj.optString("rewardedPlacementId"),
                interstitialPlacementId = obj.optString("interstitialPlacementId"),
                enableRealAds = obj.optBoolean("enableRealAds", false)
            )
        }
        val appUpdateConfig = root.optJSONObject("appUpdateConfig")?.let { obj ->
            val notesArr = obj.optJSONArray("releaseNotes")
            val notes = buildList {
                if (notesArr != null) {
                    for (i in 0 until notesArr.length()) {
                        notesArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            val updatedMs = obj.optLong("updatedAtMs", 0L)
            AppUpdateConfig(
                latestVersion = obj.optString("latestVersion"),
                versionCode = obj.optInt("versionCode", 0),
                releaseNotes = notes,
                downloadUrl = obj.optString("downloadUrl"),
                inviteLink = obj.optString("inviteLink"),
                sizeLabel = obj.optString("sizeLabel"),
                mandatory = obj.optBoolean("mandatory", false),
                updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else null
            )
        }
        val supportConfig = root.optJSONObject("supportConfig")?.let { obj ->
            val savedUrl = obj.optString("tiktokUrl").trim()
                .takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
                ?: SupportConfig.DEFAULT_TIKTOK_URL
            SupportConfig(
                tiktokUrl = savedUrl,
                tiktokHandle = obj.optString("tiktokHandle", SupportConfig.DEFAULT_TIKTOK_HANDLE)
                    .ifBlank { SupportConfig.DEFAULT_TIKTOK_HANDLE },
                supportMessage = obj.optString("supportMessage", SupportConfig.DEFAULT_SUPPORT_MESSAGE)
                    .ifBlank { SupportConfig.DEFAULT_SUPPORT_MESSAGE }
            )
        }
        val popularNetworks = root.optJSONArray("popularNetworks")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val providerId = if (obj.has("tmdbProviderId") && !obj.isNull("tmdbProviderId")) {
                        obj.optInt("tmdbProviderId", -1).takeIf { it > 0 }
                    } else {
                        null
                    }
                    add(
                        NetworkBrand(
                            id = obj.optString("id").ifBlank { "net_${i + 1}" },
                            name = name,
                            tagline = obj.optString("tagline", "Global").ifBlank { "Global" },
                            accentHex = obj.optString("accentHex", "#E50914").ifBlank { "#E50914" },
                            slug = obj.optString("slug"),
                            tmdbProviderId = providerId,
                            priority = obj.optInt("priority", i + 1),
                            logoUrl = obj.optString("logoUrl")
                        )
                    )
                }
            }
        }
        return LocalAdminCmsState(
            titles = titles,
            liveChannels = channels,
            notifications = notifications,
            deletedIds = deletedIds,
            adsConfig = adsConfig,
            appUpdateConfig = appUpdateConfig,
            supportConfig = supportConfig,
            popularNetworks = popularNetworks
        )
    }

    private fun serializeTitle(t: CatalogTitle): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("synopsis", t.synopsis)
        put("language", t.language)
        put("genres", JSONArray(t.genres))
        put("network", t.network)
        put("qualityBadge", t.qualityBadge)
        put("releaseYear", t.releaseYear)
        put("durationLabel", t.durationLabel)
        put("rating", t.rating)
        put("maturityRating", t.maturityRating)
        put("posterDrawableKey", t.posterDrawableKey)
        put("posterUrl", t.posterUrl)
        put("bannerUrl", t.bannerUrl)
        put("streamUrl", t.streamUrl)
        put("backupStreamUrls", JSONArray(t.backupStreamUrls))
        put("trailerYoutubeId", t.trailerYoutubeId)
        put("download480p", t.download480p)
        put("download720p", t.download720p)
        put("download1080p", t.download1080p)
        put("downloadHdr", t.downloadHdr)
        put("tmdbId", t.tmdbId)
        put("mediaFormat", t.mediaFormat)
        put("streamType", t.streamType)
        put("directStreamingMode", t.directStreamingMode)
        put("matureRestricted", t.matureRestricted)
        put("isPremium", t.isPremium)
        put("seasonsCount", t.seasonsCount)
        put("castNames", JSONArray(t.castNames))
        put("featuredHero", t.featuredHero)
        put("isLive", t.isLive)
        put("collectionName", t.collectionName)
        put("series", t.series)
        put("published", t.published)
        put("createdAtMillis", t.createdAtMillis)
        put(
            "episodes",
            JSONArray().apply {
                t.episodes.forEach { ep ->
                    put(
                        JSONObject().apply {
                            put("number", ep.number)
                            put("season", ep.season)
                            put("title", ep.title)
                            put("durationLabel", ep.durationLabel)
                            put("synopsis", ep.synopsis)
                            put("streamUrl", ep.streamUrl)
                            put("backupStreamUrl", ep.backupStreamUrl)
                            put("downloadUrl", ep.downloadUrl)
                        }
                    )
                }
            }
        )
        put(
            "languageLinks",
            JSONObject().apply {
                t.languageLinks.forEach { (lang, link) ->
                    if (lang.isNotBlank() && link.isNotBlank()) put(lang.trim(), link.trim())
                }
            }
        )
    }

    private fun deserializeTitle(o: JSONObject): CatalogTitle {
        val episodes = buildList {
            val arr = o.optJSONArray("episodes") ?: return@buildList
            for (i in 0 until arr.length()) {
                val ep = arr.optJSONObject(i) ?: continue
                add(
                    EpisodeItem(
                        number = ep.optInt("number", i + 1),
                        season = ep.optInt("season", 1),
                        title = ep.optString("title"),
                        durationLabel = ep.optString("durationLabel", "42m"),
                        synopsis = ep.optString("synopsis"),
                        streamUrl = ep.optString("streamUrl"),
                        backupStreamUrl = ep.optString("backupStreamUrl"),
                        downloadUrl = ep.optString("downloadUrl")
                    )
                )
            }
        }
        return CatalogTitle(
            id = o.optString("id"),
            title = o.optString("title"),
            synopsis = o.optString("synopsis"),
            language = o.optString("language", "Hindi"),
            genres = o.optStringList("genres"),
            network = o.optString("network", "SanFlix Originals"),
            qualityBadge = o.optString("qualityBadge", "4K HDR"),
            releaseYear = o.optInt("releaseYear", 2025),
            durationLabel = o.optString("durationLabel"),
            rating = o.optDouble("rating", 0.0),
            maturityRating = o.optString("maturityRating", "U/A 13+"),
            posterDrawableKey = o.optString("posterDrawableKey"),
            posterUrl = o.optString("posterUrl"),
            bannerUrl = o.optString("bannerUrl"),
            streamUrl = o.optString("streamUrl"),
            backupStreamUrls = o.optStringList("backupStreamUrls"),
            trailerYoutubeId = o.optString("trailerYoutubeId"),
            download480p = o.optString("download480p"),
            download720p = o.optString("download720p"),
            download1080p = o.optString("download1080p"),
            downloadHdr = o.optString("downloadHdr"),
            tmdbId = o.optString("tmdbId"),
            mediaFormat = o.optString("mediaFormat", "Movie"),
            streamType = o.optString("streamType", "Auto-Detect (Recommended)"),
            directStreamingMode = o.optBoolean("directStreamingMode", true),
            matureRestricted = o.optBoolean("matureRestricted", false),
            isPremium = o.optBoolean(
                "isPremium",
                o.optStringList("genres").any { it.equals("Premium", ignoreCase = true) }
            ),
            seasonsCount = o.optInt("seasonsCount", 1),
            castNames = o.optStringList("castNames"),
            featuredHero = o.optBoolean("featuredHero", false),
            isLive = o.optBoolean("isLive", false),
            collectionName = o.optString("collectionName", "movies"),
            series = o.optBoolean("series", false),
            episodes = episodes,
            languageLinks = buildMap {
                val mapObj = o.optJSONObject("languageLinks")
                if (mapObj != null) {
                    val keys = mapObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next().trim()
                        val v = mapObj.optString(k).trim()
                        if (k.isNotEmpty() && v.isNotEmpty()) put(k, v)
                    }
                }
            },
            published = o.optBoolean("published", true),
            createdAtMillis = o.optLong("createdAtMillis", 0L)
        )
    }

    private fun serializeChannel(ch: LiveChannel): JSONObject = JSONObject().apply {
        put("id", ch.id)
        put("name", ch.name)
        put("badgeText", ch.badgeText)
        put("category", ch.category)
        put("region", ch.region)
        put("language", ch.language)
        put("currentProgram", ch.currentProgram)
        put("accentHex", ch.accentHex)
        put("streamUrl", ch.streamUrl)
        put("logoUrl", ch.logoUrl)
        put("bannerUrl", ch.bannerUrl)
        put("qualityBadge", ch.qualityBadge)
        put("isFeatured", ch.isFeatured)
        put("liveNow", ch.liveNow)
        put("matureRestricted", ch.matureRestricted)
        put("published", ch.published)
        put("createdAtMillis", ch.createdAtMillis)
    }

    private fun deserializeChannel(o: JSONObject): LiveChannel = LiveChannel(
        id = o.optString("id"),
        name = o.optString("name"),
        badgeText = o.optString("badgeText", "LIVE"),
        category = o.optString("category", "Entertainment"),
        region = o.optString("region"),
        language = o.optString("language", "Hindi"),
        currentProgram = o.optString("currentProgram"),
        accentHex = o.optString("accentHex", "#E50914"),
        streamUrl = o.optString("streamUrl"),
        logoUrl = o.optString("logoUrl"),
        bannerUrl = o.optString("bannerUrl"),
        qualityBadge = o.optString("qualityBadge", "HD LIVE"),
        isFeatured = o.optBoolean("isFeatured", false),
        liveNow = o.optBoolean("liveNow", true),
        matureRestricted = o.optBoolean("matureRestricted", false),
        published = o.optBoolean("published", true),
        createdAtMillis = o.optLong("createdAtMillis", 0L)
    )

    private fun serializeNotification(n: AdminNotificationItem): JSONObject = JSONObject().apply {
        put("id", n.id)
        put("title", n.title)
        put("message", n.message)
        put("category", n.category)
        put("posterUrl", n.posterUrl)
        put("targetId", n.targetId)
        put("seasonNumber", n.seasonNumber)
        put("episodeNumber", n.episodeNumber)
        put("eventKey", n.eventKey.ifBlank { n.id })
        put("isManual", n.isManual)
        put("expiresAtMillis", n.expiresAtMillis)
        put("createdAtMs", n.createdAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun deserializeNotification(o: JSONObject): AdminNotificationItem {
        val ms = o.optLong("createdAtMs", 0L)
        val id = o.optString("id")
        return AdminNotificationItem(
            id = id,
            title = o.optString("title"),
            message = o.optString("message"),
            category = o.optString("category", "NEW_MOVIE"),
            posterUrl = o.optString("posterUrl"),
            targetId = o.optString("targetId"),
            seasonNumber = o.optInt("seasonNumber", 0),
            episodeNumber = o.optInt("episodeNumber", 0),
            eventKey = o.optString("eventKey").ifBlank { id },
            isManual = o.optBoolean("isManual", false),
            expiresAtMillis = o.optLong("expiresAtMillis", 0L),
            createdAt = if (ms > 0L) Timestamp(Date(ms)) else null
        )
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }
}
