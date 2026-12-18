package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ads.UnityAdsUiStatus
import com.example.ads.UnityRewardedAdManager
import com.example.data.firebase.SanFlixRepository
import com.example.data.live.DefaultLiveTvCatalog
import com.example.data.live.LiveTvFeedRepository
import com.example.data.local.LocalAdminCmsStore
import com.example.data.local.LocalAppPreferences
import com.example.data.local.LocalPreferencesStore
import com.example.data.model.ActressProfile
import com.example.data.model.AdminAdsConfig
import com.example.data.model.AdminContentPackage
import com.example.data.model.AdminNotificationItem
import com.example.data.model.AdminPublishedItem
import com.example.data.model.AppUpdateConfig
import com.example.data.model.BrokenLinkReport
import com.example.data.model.CatalogTaxonomy
import com.example.data.model.CatalogTitle
import com.example.data.model.LiveChannel
import com.example.data.model.MyListEntry
import com.example.data.model.NetworkBrand
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.isExpired
import com.example.data.tmdb.StreamValidationResult
import com.example.data.tmdb.TmdbAutoFillResult
import com.example.data.tmdb.TmdbRepository
import com.example.notifications.ContentPublishNotificationEngine
import com.example.notifications.NotificationTopicManager
import com.example.notifications.PublishNotificationType
import com.example.notifications.PublishableContentSnapshot
import com.example.auth.isSanFlixAdmin
import com.example.auth.resolveEffectiveEmail
import com.example.ui.theme.SanFlixThemePreset
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FirebaseSyncStatus(
    val firebaseConfigured: Boolean = false,
    val signedInEmail: String? = null,
    val isAdminCloudConnected: Boolean = false,
    val cloudItemsCount: Int = 0,
    val pendingLocalCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncError: String? = null
)

class SanFlixViewModel(
    private val repository: SanFlixRepository,
    private val localPrefs: LocalPreferencesStore,
    private val localAdminCms: LocalAdminCmsStore,
    private val currentUserId: String?,
    private val currentUserEmail: String?,
    private val currentUserDisplayName: String,
    private val currentUserEmailVerified: Boolean = false,
    private val appContext: Context? = null
) : ViewModel() {

    companion object {
        private const val TAG = "SanFlixViewModel"
        private const val BOOTSTRAPPED_ADMIN_EMAIL = "chanelentertainment93@gmail.com"
        private const val SESSION_EXIT_GRACE_MS = 5L * 60L * 1000L
    }

    val isFirebaseConfigured: Boolean = repository.isConfigured
    val isSignedIn: Boolean
        get() = currentUserId != null || runCatching { Firebase.auth.currentUser }.getOrNull() != null
    val isAdminUser: Boolean
        get() {
            val liveUser = if (isFirebaseConfigured) runCatching { Firebase.auth.currentUser }.getOrNull() else null
            if (liveUser.isSanFlixAdmin()) return true
            return currentUserId != null &&
                currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        }

    private fun activeSignedInEmail(): String? {
        val liveEmail = if (isFirebaseConfigured) {
            runCatching { Firebase.auth.currentUser }.getOrNull().resolveEffectiveEmail()
        } else {
            null
        }
        return liveEmail ?: currentUserEmail
    }

    private suspend fun ensureFreshAdminToken() {
        if (!isFirebaseConfigured) return
        runCatching {
            Firebase.auth.currentUser?.getIdToken(false)?.await()
        }
    }

    private val tmdbRepository = TmdbRepository()
    private val trailerKeyCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val liveTvFeedRepository = LiveTvFeedRepository()
    private val _dynamicOfficialLiveChannels = MutableStateFlow(DefaultLiveTvCatalog.verifiedOfficialChannels)
    private val localMyList = MutableStateFlow<List<MyListEntry>>(emptyList())
    private val localWatchHistory = MutableStateFlow<List<WatchHistoryEntry>>(emptyList())
    private val localReports = MutableStateFlow<List<BrokenLinkReport>>(emptyList())
    private val _deletedReportIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isCatalogLoaded = MutableStateFlow(false)
    val isCatalogLoaded: StateFlow<Boolean> = _isCatalogLoaded.asStateFlow()

    val localPreferences: StateFlow<LocalAppPreferences> = localPrefs.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LocalAppPreferences()
        )

    // Live Firebase admin_config/ads merged with local Admin Studio config
    val adminAdsConfig: StateFlow<AdminAdsConfig> = combine(
        repository.observeAdminAdsConfig()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Admin ads config listener notice: ${err.message}")
                emit(AdminAdsConfig())
            },
        localAdminCms.state
    ) { remote, local ->
        local.adsConfig ?: remote
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localAdminCms.state.value.adsConfig ?: AdminAdsConfig()
    )

    // Live Firebase admin_config/app_update merged with local Admin Studio OTA config
    val appUpdateConfig: StateFlow<AppUpdateConfig?> = combine(
        repository.observeAppUpdateConfig()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "App update config listener notice: ${err.message}")
                emit(null)
            },
        localAdminCms.state
    ) { remote, local ->
        local.appUpdateConfig ?: remote
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localAdminCms.state.value.appUpdateConfig
    )

    // Live Firebase admin_config/support merged with local Admin Studio support config
    val supportConfig: StateFlow<SupportConfig> = combine(
        repository.observeSupportConfig()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Support config listener notice: ${err.message}")
                emit(SupportConfig())
            },
        localAdminCms.state
    ) { remote, local ->
        local.supportConfig ?: remote
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localAdminCms.state.value.supportConfig ?: SupportConfig()
    )

    // Live TMDB provider logo map (provider_id -> https://image.tmdb.org/t/p/w300<logo_path>)
    private val _tmdbProviderLogos = MutableStateFlow<Map<Int, String>>(emptyMap())

    // Dynamic Popular Network Channels: Admin-customized (local/Firestore) or 12 defaults, enriched with TMDB logos
    val popularNetworks: StateFlow<List<NetworkBrand>> = combine(
        repository.observePopularNetworks()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Popular networks listener notice: ${err.message}")
                emit(null)
            },
        localAdminCms.state,
        _tmdbProviderLogos
    ) { remote, local, tmdbLogos ->
        val base = local.popularNetworks ?: remote ?: CatalogTaxonomy.networks
        base.mapIndexed { idx, net ->
            val resolvedLogo = net.logoUrl.trim().ifBlank {
                net.tmdbProviderId?.let { tmdbLogos[it] }.orEmpty()
            }
            net.copy(
                priority = if (net.priority > 0) net.priority else idx + 1,
                logoUrl = resolvedLogo
            )
        }.sortedBy { if (it.priority > 0) it.priority else Int.MAX_VALUE }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localAdminCms.state.value.popularNetworks ?: CatalogTaxonomy.networks
    )

    private val _cloudMoviesCount = MutableStateFlow(0)
    private val _cloudSeriesCount = MutableStateFlow(0)
    private val _cloudLiveCount = MutableStateFlow(0)
    private val _isSyncingCloud = MutableStateFlow(false)
    private val _lastSyncError = MutableStateFlow<String?>(null)

    // Live Firestore Movies + Web Series merged with persistent Admin Studio uploads
    private val moviesFlow = repository.observeMovies()
        .onEach { list ->
            _cloudMoviesCount.value = list.size
            _isCatalogLoaded.value = true
        }
        .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Movies listener error: ${err.message}")
            _lastSyncError.value = err.message
            _isCatalogLoaded.value = true
            emit(emptyList())
        }
        .onStart { emit(emptyList()) }

    private val webSeriesFlow = repository.observeWebSeries()
        .onEach { list ->
            _cloudSeriesCount.value = list.size
            _isCatalogLoaded.value = true
        }
        .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Web series listener error: ${err.message}")
            _lastSyncError.value = err.message
            _isCatalogLoaded.value = true
            emit(emptyList())
        }
        .onStart { emit(emptyList()) }

    private val mergedTitlesFlow = combine(
        moviesFlow,
        webSeriesFlow,
        localAdminCms.state
    ) { movies, series, localCms ->
        val deleted = localCms.deletedIds
        val byId = LinkedHashMap<String, CatalogTitle>()
        for (item in localCms.titles) {
            if (item.id !in deleted) byId[item.id] = item
        }
        for (m in movies) {
            if (m.id !in deleted && !byId.containsKey(m.id)) byId[m.id] = m
        }
        for (s in series) {
            if (s.id !in deleted && !byId.containsKey(s.id)) byId[s.id] = s
        }
        byId.values.sortedByDescending { it.createdAtMillis }
    }

    val catalogTitles: StateFlow<List<CatalogTitle>> = mergedTitlesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = localAdminCms.state.value.titles
        )

    // Live Firestore + local Admin Studio Live TV CMS channels
    private val firestoreLiveChannelsFlow = repository.observeLiveTv()
        .onEach { list -> _cloudLiveCount.value = list.size }
        .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Live TV listener error: ${err.message}")
            _lastSyncError.value = err.message
            emit(emptyList())
        }
        .onStart { emit(emptyList()) }

    private val cmsLiveChannelsFlow = combine(
        firestoreLiveChannelsFlow,
        localAdminCms.state
    ) { remote, localCms ->
        val deleted = localCms.deletedIds
        val byId = LinkedHashMap<String, LiveChannel>()
        for (ch in localCms.liveChannels) {
            if (ch.id !in deleted) byId[ch.id] = ch
        }
        for (ch in remote) {
            if (ch.id !in deleted && !byId.containsKey(ch.id)) byId[ch.id] = ch
        }
        byId.values.toList()
    }

    val firebaseSyncStatus: StateFlow<FirebaseSyncStatus> = combine(
        localAdminCms.state,
        _cloudMoviesCount,
        _cloudSeriesCount,
        _cloudLiveCount,
        combine(_isSyncingCloud, _lastSyncError) { syncing, err -> syncing to err }
    ) { localCms, cloudMovies, cloudSeries, cloudLive, syncPair ->
        val pendingTitles = localCms.titles.count { it.id.startsWith("local_") }
        val pendingChannels = localCms.liveChannels.count { it.id.startsWith("local_") }
        FirebaseSyncStatus(
            firebaseConfigured = isFirebaseConfigured,
            signedInEmail = activeSignedInEmail(),
            isAdminCloudConnected = isAdminUser && isFirebaseConfigured,
            cloudItemsCount = cloudMovies + cloudSeries + cloudLive,
            pendingLocalCount = pendingTitles + pendingChannels,
            isSyncing = syncPair.first,
            lastSyncError = syncPair.second ?: repository.initError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FirebaseSyncStatus(
            firebaseConfigured = isFirebaseConfigured,
            signedInEmail = activeSignedInEmail(),
            isAdminCloudConnected = isAdminUser && isFirebaseConfigured,
            lastSyncError = repository.initError
        )
    )

    val firestoreLiveChannelCount: StateFlow<Int> = cmsLiveChannelsFlow
        .map { list -> list.count { liveTvFeedRepository.isValidOfficialChannel(it) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = localAdminCms.state.value.liveChannels.size
        )

    val liveChannels: StateFlow<List<LiveChannel>> = combine(
        cmsLiveChannelsFlow,
        _dynamicOfficialLiveChannels
    ) { cmsChannels, dynamicChannels ->
        val validCms = cmsChannels.filter { liveTvFeedRepository.isValidOfficialChannel(it) }
        val cmsByKey = validCms.associateBy { it.name.trim().lowercase() }
        val merged = buildList {
            addAll(validCms)
            for (ftaCh in dynamicChannels) {
                if (liveTvFeedRepository.isValidOfficialChannel(ftaCh) &&
                    !cmsByKey.containsKey(ftaCh.name.trim().lowercase())
                ) {
                    add(ftaCh)
                }
            }
        }
        merged.distinctBy { it.id }.sortedByDescending { it.isFeatured }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DefaultLiveTvCatalog.verifiedOfficialChannels
    )

    // Unified catalog list across movies, web_series, and live_tv for Admin Studio Content Library
    val adminPublishedItems: StateFlow<List<AdminPublishedItem>> = combine(
        mergedTitlesFlow,
        cmsLiveChannelsFlow
    ) { titles, channels ->
        val titleItems = titles.map { item ->
            AdminPublishedItem(
                id = item.id,
                collection = item.collectionName,
                title = item.title,
                quality = item.qualityBadge,
                category = item.genres.joinToString(", "),
                language = item.language,
                posterUrl = item.posterUrl,
                bannerUrl = item.bannerUrl,
                streamUrl = item.streamUrl,
                isFeatured = item.featuredHero,
                isLive = item.isLive,
                createdAtMillis = item.createdAtMillis,
                synopsis = item.synopsis,
                tmdbId = item.tmdbId,
                castCrew = item.castNames.joinToString(", "),
                rating = item.rating,
                releaseYear = item.releaseYear,
                seasonsCount = item.seasonsCount,
                episodesCount = item.episodes.size,
                mediaFormat = item.mediaFormat,
                streamType = item.streamType,
                backupStreamUrls = item.backupStreamUrls,
                directStreamingMode = item.directStreamingMode,
                trailerYoutubeId = item.trailerYoutubeId,
                download480p = item.download480p,
                download720p = item.download720p,
                download1080p = item.download1080p,
                downloadHdr = item.downloadHdr,
                matureRestricted = item.matureRestricted,
                episodes = item.episodes,
                languageLinks = item.languageLinks
            )
        }
        val channelItems = channels.map { ch ->
            AdminPublishedItem(
                id = ch.id,
                collection = "live_tv",
                title = ch.name,
                quality = ch.qualityBadge,
                category = ch.category,
                language = ch.language,
                posterUrl = ch.logoUrl,
                bannerUrl = ch.bannerUrl,
                streamUrl = ch.streamUrl,
                isFeatured = ch.isFeatured,
                isLive = ch.liveNow,
                createdAtMillis = ch.createdAtMillis,
                synopsis = ch.currentProgram,
                mediaFormat = "Live TV"
            )
        }
        (titleItems + channelItems).sortedByDescending { it.createdAtMillis }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    // Live Broken Link Reports (Firestore /reports when signed in as Admin + local session submissions)
    private val firestoreReportsFlow = if (isAdminUser) {
        repository.observeBrokenLinkReports()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Reports listener notice: ${err.message}")
                emit(emptyList())
            }
    } else {
        flowOf(emptyList())
    }

    val brokenLinkReports: StateFlow<List<BrokenLinkReport>> = combine(
        firestoreReportsFlow,
        localReports,
        _deletedReportIds,
        localAdminCms.state
    ) { remote, local, deletedIds, localCms ->
        val allDeleted = deletedIds + localCms.deletedIds
        val merged = LinkedHashMap<String, BrokenLinkReport>()
        for (item in remote) {
            if (item.id !in allDeleted) merged[item.id] = item
        }
        for (item in local) {
            if (item.id !in allDeleted && !merged.containsKey(item.id)) merged[item.id] = item
        }
        merged.values.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    // Registered Users (Admin-only live view of /users)
    val registeredUsers: StateFlow<List<UserProfile>> = (
        if (isAdminUser) {
            repository.observeRegisteredUsers()
                .catch { err ->
                    if (err is CancellationException) throw err
                    Log.w(TAG, "Users listener notice: ${err.message}")
                    emit(emptyList())
                }
        } else {
            flowOf(emptyList())
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    // Live user profile document for signed-in user (receives Admin edits for name, Lite/HD mode, and block status)
    val currentUserProfile: StateFlow<UserProfile?> = (
        if (currentUserId != null && isFirebaseConfigured) {
            repository.observeUserProfile(currentUserId)
                .catch { err ->
                    if (err is CancellationException) throw err
                    emit(null)
                }
        } else {
            flowOf(null)
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null
    )

    val effectiveUserDisplayName: StateFlow<String> = currentUserProfile
        .map { profile -> profile?.displayName?.trim().orEmpty().ifBlank { currentUserDisplayName } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = currentUserDisplayName
        )

    // Live blocked-account monitor for current signed-in non-admin user
    val isCurrentUserBlocked: StateFlow<Boolean> = currentUserProfile
        .map { profile -> profile?.blocked == true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false
        )

    // Strictly 100% Admin-published Firestore actresses (ZERO auto-fetched TMDB fallback)
    private val firestoreActressesFlow = repository.observeActresses()
        .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Actresses listener error: ${err.message}")
            emit(emptyList())
        }

    val actresses: StateFlow<List<ActressProfile>> = firestoreActressesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    // 1-minute ticker so expired manual notifications disappear automatically right after 1 hour
    private val notificationExpiryClockFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    // Live Admin Alerts Feed merged with local Admin Studio alerts (auto-hides expired manual alerts after 1 hour)
    val notifications: StateFlow<List<AdminNotificationItem>> = combine(
        repository.observeNotifications()
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Notifications listener error: ${err.message}")
                emit(emptyList())
            },
        localAdminCms.state,
        notificationExpiryClockFlow
    ) { remote, localCms, nowMs ->
        val deleted = localCms.deletedIds
        val byId = LinkedHashMap<String, AdminNotificationItem>()
        for (item in remote) {
            if (item.id !in deleted && item.eventKey !in deleted && !item.isExpired(nowMs)) {
                byId[item.id] = item
            }
        }
        for (item in localCms.notifications) {
            if (item.id !in deleted && item.eventKey !in deleted && !item.isExpired(nowMs) && !byId.containsKey(item.id)) {
                byId[item.id] = item
            }
        }
        byId.values.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localAdminCms.state.value.notifications.filterNot { it.isExpired() }
    )

    // Unread indicator for Home Top Bar Notification Bell
    val hasUnreadAlerts: StateFlow<Boolean> = combine(
        notifications,
        appUpdateConfig,
        localPreferences
    ) { alerts, updateCfg, prefs ->
        val latestAlertTime = alerts.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
        val hasNewAlert = alerts.isNotEmpty() && (latestAlertTime == 0L && prefs.lastSeenNotificationAt == 0L || latestAlertTime > prefs.lastSeenNotificationAt)
        val hasNewUpdate = updateCfg != null &&
            updateCfg.latestVersion.isNotBlank() &&
            isRemoteVersionNewer(updateCfg.latestVersion, BuildConfig.VERSION_NAME) &&
            ((updateCfg.updatedAt?.toDate()?.time ?: Long.MAX_VALUE) > prefs.lastSeenNotificationAt)
        hasNewAlert || hasNewUpdate
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = false
    )

    val myList: StateFlow<List<MyListEntry>> = (
        if (currentUserId != null) {
            repository.observeMyList(currentUserId)
                .catch { err ->
                    if (err is CancellationException) throw err
                    Log.w(TAG, "MyList listener error: ${err.message}")
                    emit(emptyList())
                }
        } else {
            localMyList
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val watchHistory: StateFlow<List<WatchHistoryEntry>> = (
        if (currentUserId != null) {
            repository.observeWatchHistory(currentUserId)
                .catch { err ->
                    if (err is CancellationException) throw err
                    Log.w(TAG, "Watch history listener error: ${err.message}")
                    emit(emptyList())
                }
        } else {
            localWatchHistory
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    // Strictly real watch history — ZERO fake continue watching placeholders
    val continueWatching: StateFlow<List<WatchHistoryEntry>> = watchHistory

    private val _selectedHomeChip = MutableStateFlow("All Languages")
    val selectedHomeChip: StateFlow<String> = _selectedHomeChip.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedNetworkFilter = MutableStateFlow<String?>(null)
    val selectedNetworkFilter: StateFlow<String?> = _selectedNetworkFilter.asStateFlow()

    private val _selectedActressFilter = MutableStateFlow<ActressProfile?>(null)
    val selectedActressFilter: StateFlow<ActressProfile?> = _selectedActressFilter.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Per-movie Ultra Boost HDR unlock memory (Rule B)
    private val _ultraBoostUnlockedMovieIds = MutableStateFlow<Set<String>>(emptySet())
    val ultraBoostUnlockedMovieIds: StateFlow<Set<String>> = _ultraBoostUnlockedMovieIds.asStateFlow()

    init {
        if (currentUserId != null) {
            syncUserProfileToCloud(currentUserId)
        }
        if (isAdminUser && isFirebaseConfigured) {
            syncPendingLocalItemsToFirebase()
        }
        refreshDynamicLiveFeeds()
        startManualNotificationAutoCleanup()
        refreshTmdbProviderLogos()
    }

    private fun refreshTmdbProviderLogos() {
        viewModelScope.launch {
            val savedKey = runCatching { localPrefs.preferencesFlow.first().tmdbApiKeyOverride }
                .getOrDefault(localPreferences.value.tmdbApiKeyOverride)
            val fetched = runCatching {
                tmdbRepository.fetchWatchProviderLogos(region = "IN", runtimeApiKey = savedKey)
            }.getOrDefault(emptyMap())
            if (fetched.isNotEmpty()) {
                _tmdbProviderLogos.value = fetched
            }
        }
    }

    private fun startManualNotificationAutoCleanup() {
        viewModelScope.launch {
            while (true) {
                val nowMs = System.currentTimeMillis()
                runCatching { localAdminCms.pruneExpiredNotifications(nowMs) }
                if (isAdminUser && isFirebaseConfigured) {
                    runCatching { repository.deleteExpiredManualNotifications(nowMs) }
                }
                delay(60_000L)
            }
        }
    }

    fun refreshDynamicLiveFeeds() {
        viewModelScope.launch {
            val fetched = liveTvFeedRepository.fetchDynamicOfficialLiveChannels()
            if (fetched.isNotEmpty()) {
                _dynamicOfficialLiveChannels.value = fetched
            }
        }
    }

    @Volatile
    private var lastLocalDataSaverWriteAt: Long = 0L

    private fun syncUserProfileToCloud(uid: String) {
        viewModelScope.launch {
            val prefs = runCatching { localPrefs.preferencesFlow.first() }
                .getOrDefault(localPreferences.value)
            val existing = repository.fetchUserProfile(uid)
            if (existing != null) {
                // Respect Admin-controlled displayName & HD/Lite mode stored in Firestore
                if (existing.dataSaverEnabled != prefs.dataSaverEnabled) {
                    localPrefs.setDataSaverEnabled(existing.dataSaverEnabled)
                }
            } else {
                repository.upsertUserProfile(
                    userId = uid,
                    displayName = currentUserDisplayName,
                    email = currentUserEmail.orEmpty(),
                    selectedTheme = prefs.selectedTheme.id,
                    dataSaverEnabled = prefs.dataSaverEnabled
                )
            }
            // Continuously mirror live Admin-side mode toggles (HD <-> Lite) to this device
            currentUserProfile.collect { remote ->
                if (remote != null && (System.currentTimeMillis() - lastLocalDataSaverWriteAt) > 2_000L) {
                    val localMode = runCatching { localPrefs.preferencesFlow.first().dataSaverEnabled }
                        .getOrNull()
                    if (localMode != null && remote.dataSaverEnabled != localMode) {
                        localPrefs.setDataSaverEnabled(remote.dataSaverEnabled)
                    }
                }
            }
        }
    }

    fun consumeStatusBanner() {
        _statusBanner.value = null
    }

    fun selectThemePreset(preset: SanFlixThemePreset) {
        viewModelScope.launch {
            localPrefs.setSelectedTheme(preset)
            if (currentUserId != null) {
                val activeName = currentUserProfile.value?.displayName?.ifBlank { currentUserDisplayName }
                    ?: currentUserDisplayName
                repository.upsertUserProfile(
                    userId = currentUserId,
                    displayName = activeName,
                    email = currentUserEmail.orEmpty(),
                    selectedTheme = preset.id,
                    dataSaverEnabled = localPreferences.value.dataSaverEnabled
                )
            }
        }
    }

    fun setDataSaverEnabled(enabled: Boolean) {
        lastLocalDataSaverWriteAt = System.currentTimeMillis()
        viewModelScope.launch {
            localPrefs.setDataSaverEnabled(enabled)
            if (currentUserId != null) {
                val activeName = currentUserProfile.value?.displayName?.ifBlank { currentUserDisplayName }
                    ?: currentUserDisplayName
                repository.upsertUserProfile(
                    userId = currentUserId,
                    displayName = activeName,
                    email = currentUserEmail.orEmpty(),
                    selectedTheme = localPreferences.value.selectedTheme.id,
                    dataSaverEnabled = enabled
                )
            }
        }
    }

    fun setKidsModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setKidsModeEnabled(enabled)
        }
    }

    fun setKidsModePin(pin: String) {
        viewModelScope.launch {
            localPrefs.setKidsModePin(pin)
        }
    }

    fun setLastNotifiedAlertId(alertId: String) {
        viewModelScope.launch {
            localPrefs.setLastNotifiedAlertId(alertId)
        }
    }

    fun grant24HourEnhancePass() {
        viewModelScope.launch {
            localPrefs.grant24HourEnhancePass(System.currentTimeMillis())
        }
    }

    fun setPushNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setPushNotificationsEnabled(enabled)
            val updated = localPreferences.value.copy(pushNotificationsEnabled = enabled)
            NotificationTopicManager.syncPreferenceTopics(updated)
        }
    }

    fun setNotifyNewMovies(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setNotifyNewMovies(enabled)
            val updated = localPreferences.value.copy(notifyNewMovies = enabled)
            NotificationTopicManager.syncPreferenceTopics(updated)
        }
    }

    fun setNotifySeriesAndEpisodes(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setNotifySeriesAndEpisodes(enabled)
            val updated = localPreferences.value.copy(notifySeriesAndEpisodes = enabled)
            NotificationTopicManager.syncPreferenceTopics(updated)
        }
    }

    fun setNotifyLiveTvUpdates(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setNotifyLiveTvUpdates(enabled)
            val updated = localPreferences.value.copy(notifyLiveTvUpdates = enabled)
            NotificationTopicManager.syncPreferenceTopics(updated)
        }
    }

    fun setNotifyAppUpdates(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setNotifyAppUpdates(enabled)
            val updated = localPreferences.value.copy(notifyAppUpdates = enabled)
            NotificationTopicManager.syncPreferenceTopics(updated)
        }
    }

    suspend fun tryClaimNotifiedEventKey(eventKey: String): Boolean {
        return localPrefs.tryClaimNotifiedEventKey(eventKey)
    }

    fun markNotificationPermissionPrompted() {
        viewModelScope.launch {
            localPrefs.markNotificationPermissionPrompted()
        }
    }

    fun markAllAlertsRead() {
        viewModelScope.launch {
            localPrefs.markNotificationsSeen(System.currentTimeMillis())
        }
    }

    fun recordDailyInterstitialShown() {
        viewModelScope.launch {
            localPrefs.recordDailyInterstitialShown(System.currentTimeMillis())
        }
    }

    fun markSessionUnlocked() {
        viewModelScope.launch {
            localPrefs.setSessionUnlocked(true)
        }
    }

    fun expireSessionIfGraceElapsed(nowMillis: Long = System.currentTimeMillis()) {
        val prefs = localPreferences.value
        val bgAt = prefs.lastAppBackgroundAt
        if (prefs.sessionUnlocked && bgAt > 0L && (nowMillis - bgAt) > SESSION_EXIT_GRACE_MS) {
            viewModelScope.launch {
                localPrefs.setSessionUnlocked(false)
            }
        }
    }

    fun isSessionCurrentlyUnlocked(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = localPreferences.value
        if (!prefs.sessionUnlocked) return false
        val bgAt = prefs.lastAppBackgroundAt
        if (bgAt > 0L && (nowMillis - bgAt) > SESSION_EXIT_GRACE_MS) {
            viewModelScope.launch {
                localPrefs.setSessionUnlocked(false)
            }
            return false
        }
        return true
    }

    fun unlockUltraBoostForMovie(movieId: String) {
        _ultraBoostUnlockedMovieIds.value = _ultraBoostUnlockedMovieIds.value + movieId
    }

    fun setAdultHubPin(pin: String) {
        viewModelScope.launch {
            localPrefs.setAdultHubPin(pin)
        }
    }

    fun clearAppCache(context: Context, silent: Boolean = false) {
        viewModelScope.launch {
            try {
                context.cacheDir?.deleteRecursively()
                if (!silent) {
                    _statusBanner.value = "Temporary poster and stream cache cleared"
                }
            } catch (_: Exception) {
                if (!silent) {
                    _statusBanner.value = "Cache clean finished"
                }
            }
        }
    }

    fun deleteMyAccountData(onResult: (Boolean, String) -> Unit) {
        val uid = currentUserId
        if (uid.isNullOrBlank()) {
            onResult(false, "No signed-in account to delete")
            return
        }
        viewModelScope.launch {
            repository.deleteUserAccountData(uid).fold(
                onSuccess = {
                    onResult(true, "Cloud Watchlist, History & Profile deleted")
                },
                onFailure = { err ->
                    onResult(false, err.message ?: "Could not delete account data")
                }
            )
        }
    }

    fun selectHomeChip(chip: String) {
        _selectedHomeChip.value = chip
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun recordSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        viewModelScope.launch {
            localPrefs.addRecentSearch(clean)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            localPrefs.clearRecentSearches()
        }
    }

    fun recordTitleInterest(title: CatalogTitle) {
        viewModelScope.launch {
            val signals = buildList {
                addAll(title.genres)
                if (title.language.isNotBlank()) add(title.language)
                title.castNames.take(3).forEach { add(it) }
            }
            localPrefs.recordInterestTags(signals)
        }
    }

    fun selectNetworkFilter(network: String?) {
        _selectedNetworkFilter.value = network
    }

    fun selectActressFilter(actress: ActressProfile?) {
        _selectedActressFilter.value = actress
    }

    fun clearExploreFilters() {
        _searchQuery.value = ""
        _selectedHomeChip.value = "All Languages"
        _selectedNetworkFilter.value = null
        _selectedActressFilter.value = null
    }

    fun toggleMyList(title: CatalogTitle) {
        viewModelScope.launch {
            val exists = myList.value.any { it.titleId == title.id || it.id == title.id }
            if (currentUserId == null) {
                localMyList.value = if (exists) {
                    localMyList.value.filterNot { it.titleId == title.id || it.id == title.id }
                } else {
                    listOf(
                        MyListEntry(
                            id = title.id,
                            titleId = title.id,
                            title = title.title,
                            language = title.language,
                            qualityBadge = title.qualityBadge,
                            posterDrawableKey = title.posterDrawableKey,
                            posterUrl = title.posterUrl,
                            addedAt = Timestamp.now()
                        )
                    ) + localMyList.value
                }
                _statusBanner.value = if (exists) {
                    "Removed \"${title.title}\" from My List"
                } else {
                    "Added \"${title.title}\" to My List"
                }
                return@launch
            }

            val result = if (exists) {
                repository.removeFromMyList(currentUserId, title.id)
            } else {
                repository.addToMyList(currentUserId, title)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (exists) {
                        "Removed \"${title.title}\" from My List"
                    } else {
                        "Added \"${title.title}\" to My List"
                    }
                },
                onFailure = { err ->
                    _statusBanner.value = "Could not update My List: ${err.message ?: "check connection"}"
                }
            )
        }
    }

    fun saveWatchProgress(
        titleId: String,
        title: String,
        episodeLabel: String,
        positionMs: Long,
        durationMs: Long,
        posterDrawableKey: String,
        posterUrl: String
    ) {
        viewModelScope.launch {
            if (currentUserId == null) {
                val fraction = if (durationMs > 0L) {
                    (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0)
                } else 0.0
                val updated = WatchHistoryEntry(
                    id = titleId,
                    titleId = titleId,
                    title = title,
                    episodeLabel = episodeLabel,
                    positionMs = positionMs.coerceAtLeast(0L),
                    durationMs = durationMs.coerceAtLeast(0L),
                    progressFraction = fraction,
                    posterDrawableKey = posterDrawableKey,
                    posterUrl = posterUrl,
                    updatedAt = Timestamp.now()
                )
                localWatchHistory.value = listOf(updated) +
                    localWatchHistory.value.filterNot { it.titleId == titleId || it.id == titleId }
                return@launch
            }

            repository.saveWatchProgress(
                userId = currentUserId,
                titleId = titleId,
                title = title,
                episodeLabel = episodeLabel,
                positionMs = positionMs,
                durationMs = durationMs,
                posterDrawableKey = posterDrawableKey,
                posterUrl = posterUrl
            )
        }
    }

    // =========================================================================
    // ADMIN STUDIO ACTIONS (Direct Immediate Publishing + Automatic Cloud Sync)
    // =========================================================================

    fun publishAdminContent(
        collection: String,
        title: String,
        quality: String,
        category: String,
        language: String,
        posterUrl: String,
        bannerUrl: String,
        streamUrl: String,
        isFeatured: Boolean,
        isLive: Boolean,
        autoPushAlert: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        val pkg = AdminContentPackage(
            collection = collection,
            title = title,
            posterUrl = posterUrl,
            bannerUrl = bannerUrl,
            tags = category.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            language = language,
            server1Url = streamUrl,
            isPremium = category.split(",").any { it.trim().equals("Premium", ignoreCase = true) },
            isFeatured = isFeatured,
            isLive = isLive,
            autoPushAlert = autoPushAlert
        )
        publishContentPackage(pkg, onResult)
    }

    fun toggleAdminItemFeatured(
        collection: String,
        docId: String,
        nextFeatured: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            localAdminCms.toggleFeatured(collection, docId, nextFeatured)
            if (isAdminUser && isFirebaseConfigured && !docId.startsWith("local_")) {
                repository.toggleContentFeatured(collection, docId, nextFeatured)
            }
            onResult(true, if (nextFeatured) "Marked as Featured Hero" else "Removed from Featured")
        }
    }

    fun deleteAdminContentItem(
        collection: String,
        docId: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            localAdminCms.deleteItem(docId)
            if (isAdminUser && isFirebaseConfigured && !docId.startsWith("local_")) {
                repository.deleteContentItem(collection, docId)
            }
            onResult(true, "Deleted item from $collection")
        }
    }

    fun saveAdminAdsConfig(
        enableRealAds: Boolean,
        unityGameId: String,
        rewardedPlacementId: String,
        interstitialPlacementId: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanGameId = unityGameId.trim()
            val cleanRewarded = UnityRewardedAdManager.sanitizePlacementId(
                raw = rewardedPlacementId,
                effectiveGameId = cleanGameId,
                defaultPlacement = UnityAdsUiStatus.DEFAULT_REWARDED_PLACEMENT
            )
            val cleanInterstitial = UnityRewardedAdManager.sanitizePlacementId(
                raw = interstitialPlacementId,
                effectiveGameId = cleanGameId,
                defaultPlacement = UnityAdsUiStatus.DEFAULT_INTERSTITIAL_PLACEMENT
            )
            val cleanConfig = AdminAdsConfig(
                unityGameId = cleanGameId,
                rewardedPlacementId = cleanRewarded,
                interstitialPlacementId = cleanInterstitial,
                enableRealAds = enableRealAds,
                updatedAt = Timestamp.now()
            )
            localAdminCms.saveAdsConfig(cleanConfig)
            val syncedCloud = if (isAdminUser && isFirebaseConfigured) {
                repository.saveAdminAdsConfig(
                    enableRealAds = enableRealAds,
                    unityGameId = cleanGameId,
                    rewardedPlacementId = cleanRewarded,
                    interstitialPlacementId = cleanInterstitial
                ).isSuccess
            } else {
                false
            }
            val mode = if (enableRealAds) "LIVE" else "TEST"
            onResult(
                true,
                if (syncedCloud) "Ads config synced to Firebase ($mode)" else "Ads config saved ($mode)"
            )
        }
    }

    fun sendManualAlert(
        title: String,
        message: String,
        posterUrl: String,
        targetContentId: String,
        type: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val expiresAtMillis = nowMs + AdminNotificationItem.MANUAL_NOTIFICATION_TTL_MS
            val uniqueEventKey = "manual_$nowMs"
            val syncedCloud = if (isAdminUser && isFirebaseConfigured) {
                repository.publishAdminNotification(
                    title = title,
                    message = message,
                    posterUrl = posterUrl,
                    targetContentId = targetContentId,
                    type = type,
                    eventKey = uniqueEventKey,
                    isManual = true,
                    expiresAtMillis = expiresAtMillis
                ).isSuccess
            } else {
                false
            }
            if (!syncedCloud) {
                localAdminCms.addNotification(
                    title = title,
                    message = message,
                    posterUrl = posterUrl,
                    targetContentId = targetContentId,
                    type = type,
                    eventKey = uniqueEventKey,
                    isManual = true,
                    expiresAtMillis = expiresAtMillis
                )
            }

            // Deliver immediately on this device with unique event key so manual broadcasts always pop
            val ctx = appContext
            if (ctx != null && NotificationTopicManager.hasNotificationPermission(ctx)) {
                val claimed = localPrefs.tryClaimNotifiedEventKey(uniqueEventKey)
                if (claimed) {
                    val notificationId = (nowMs and 0x7FFFFFFF).toInt().coerceAtLeast(1)
                    val deepLinkType = ContentPublishNotificationEngine.resolveDeepLinkType(type)
                    NotificationTopicManager.showYouTubeStyleAlert(
                        context = ctx.applicationContext,
                        notificationId = notificationId,
                        title = title.ifBlank { "SanFlix Pro" },
                        body = message.ifBlank { "New alert from SanFlix Pro." },
                        posterUrl = posterUrl,
                        deepLinkType = deepLinkType,
                        targetId = targetContentId,
                        eventKey = uniqueEventKey
                    )
                }
            }

            onResult(
                true,
                if (syncedCloud) "Alert broadcast sent to Firebase (auto-deletes in 1 hr)"
                else "Alert saved & queued (auto-deletes in 1 hr)"
            )
        }
    }

    fun publishOtaRelease(
        latestVersion: String,
        apkUrl: String,
        releaseNotes: String,
        inviteLink: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanVer = latestVersion.trim().removePrefix("v").removePrefix("V")
            val cleanUrl = apkUrl.trim()
            val cleanInvite = inviteLink.trim()
            val notesList = releaseNotes.lines()
                .map { it.trim().removePrefix("•").trim() }
                .filter { it.isNotEmpty() }
            localAdminCms.saveAppUpdateConfig(
                AppUpdateConfig(
                    latestVersion = cleanVer,
                    downloadUrl = cleanUrl,
                    inviteLink = cleanInvite,
                    releaseNotes = notesList,
                    updatedAt = Timestamp.now()
                )
            )
            val syncedCloud = if (isAdminUser && isFirebaseConfigured) {
                repository.publishOtaRelease(cleanVer, cleanUrl, releaseNotes, cleanInvite).isSuccess
            } else {
                false
            }
            if (syncedCloud) {
                repository.publishAdminNotification(
                    title = "App Update v$cleanVer",
                    message = releaseNotes.trim().ifBlank { "New release available." },
                    posterUrl = "",
                    targetContentId = "",
                    type = "UPDATE"
                )
            } else {
                localAdminCms.addNotification(
                    title = "App Update v$cleanVer",
                    message = releaseNotes.trim().ifBlank { "New release available." },
                    posterUrl = "",
                    targetContentId = "",
                    type = "UPDATE"
                )
            }
            onResult(
                true,
                if (syncedCloud) "OTA v$cleanVer published to Firebase" else "OTA v$cleanVer saved"
            )
        }
    }

    fun saveTikTokSupportConfig(
        tiktokUrl: String,
        supportMessage: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanUrl = tiktokUrl.trim()
            if (!cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("http://", ignoreCase = true)) {
                onResult(false, "Enter a valid https:// TikTok profile link")
                return@launch
            }
            val extractedHandle = Regex("@[A-Za-z0-9._]+").find(cleanUrl)?.value
                ?: SupportConfig.DEFAULT_TIKTOK_HANDLE
            val cleanMsg = supportMessage.trim().ifBlank { SupportConfig.DEFAULT_SUPPORT_MESSAGE }
            localAdminCms.saveSupportConfig(
                SupportConfig(
                    tiktokUrl = cleanUrl,
                    tiktokHandle = extractedHandle,
                    supportMessage = cleanMsg,
                    updatedAt = Timestamp.now()
                )
            )
            val syncedCloud = if (isAdminUser && isFirebaseConfigured) {
                repository.saveTikTokSupportConfig(cleanUrl, extractedHandle, cleanMsg).isSuccess
            } else {
                false
            }
            onResult(
                true,
                if (syncedCloud) "TikTok support saved to Firebase" else "TikTok support saved"
            )
        }
    }

    private suspend fun persistPopularNetworksList(list: List<NetworkBrand>): Boolean {
        val normalized = list
            .sortedBy { if (it.priority > 0) it.priority else Int.MAX_VALUE }
            .mapIndexed { idx, net ->
                val cleanName = net.name.trim()
                val cleanSlug = net.slug.trim().ifBlank {
                    cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                }
                net.copy(
                    id = net.id.trim().ifBlank { "net_${System.currentTimeMillis()}_${idx + 1}" },
                    name = cleanName,
                    tagline = net.tagline.trim().ifBlank { "Global" },
                    accentHex = net.accentHex.trim().ifBlank { "#E50914" },
                    slug = cleanSlug,
                    priority = idx + 1,
                    logoUrl = net.logoUrl.trim()
                )
            }
        localAdminCms.savePopularNetworks(normalized)
        return if (isAdminUser && isFirebaseConfigured) {
            repository.savePopularNetworks(normalized).isSuccess
        } else {
            false
        }
    }

    fun savePopularNetwork(
        network: NetworkBrand,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanName = network.name.trim()
            if (cleanName.isBlank()) {
                onResult(false, "Channel name is required")
                return@launch
            }
            val current = popularNetworks.value.toMutableList()
            val existingIdx = current.indexOfFirst { it.id == network.id && network.id.isNotBlank() }
            val resolvedLogo = network.logoUrl.trim().ifBlank {
                network.tmdbProviderId?.let { _tmdbProviderLogos.value[it] }.orEmpty()
            }
            val updatedItem = network.copy(
                id = network.id.trim().ifBlank { "net_${System.currentTimeMillis()}" },
                name = cleanName,
                tagline = network.tagline.trim().ifBlank { "Global" },
                accentHex = network.accentHex.trim().ifBlank { "#E50914" },
                slug = network.slug.trim().ifBlank {
                    cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                },
                priority = if (network.priority > 0) network.priority else (current.size + 1),
                logoUrl = resolvedLogo
            )
            if (existingIdx >= 0) {
                current[existingIdx] = updatedItem
            } else {
                current.add(updatedItem)
            }
            val syncedCloud = persistPopularNetworksList(current)
            val verb = if (existingIdx >= 0) "Updated" else "Added"
            onResult(
                true,
                if (syncedCloud) "$verb \"$cleanName\" & synced to Firebase" else "$verb \"$cleanName\""
            )
        }
    }

    fun deletePopularNetwork(
        networkId: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val current = popularNetworks.value
            val target = current.firstOrNull { it.id == networkId }
            val remaining = current.filterNot { it.id == networkId }
            val syncedCloud = persistPopularNetworksList(remaining)
            val label = target?.name ?: "Channel"
            onResult(
                true,
                if (syncedCloud) "Deleted \"$label\" from Firebase" else "Deleted \"$label\""
            )
        }
    }

    fun movePopularNetwork(
        networkId: String,
        moveUp: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val list = popularNetworks.value.toMutableList()
            val idx = list.indexOfFirst { it.id == networkId }
            if (idx < 0) return@launch
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (swapIdx !in list.indices) return@launch
            val tmp = list[idx]
            list[idx] = list[swapIdx]
            list[swapIdx] = tmp
            val reindexed = list.mapIndexed { i, item -> item.copy(priority = i + 1) }
            val syncedCloud = persistPopularNetworksList(reindexed)
            onResult(
                true,
                if (syncedCloud) "Channel order saved to Firebase" else "Channel order updated"
            )
        }
    }

    fun syncPopularNetworkLogosFromTmdb(
        overrideApiKey: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanOverride = overrideApiKey.trim()
            if (cleanOverride.isNotEmpty()) {
                localPrefs.setTmdbApiKeyOverride(cleanOverride)
            }
            val effectiveKey = cleanOverride.ifBlank {
                runCatching { localPrefs.preferencesFlow.first().tmdbApiKeyOverride }
                    .getOrDefault(localPreferences.value.tmdbApiKeyOverride)
            }
            if (!tmdbRepository.isConfigured(effectiveKey)) {
                onResult(false, "Enter your TMDB API Key first to auto-fetch official logos")
                return@launch
            }
            val fetched = runCatching {
                tmdbRepository.fetchWatchProviderLogos(region = "IN", runtimeApiKey = effectiveKey)
            }.getOrDefault(emptyMap())
            if (fetched.isEmpty()) {
                onResult(false, "Could not fetch TMDB provider logos. Check API key or network.")
                return@launch
            }
            _tmdbProviderLogos.value = fetched
            var updatedCount = 0
            val updatedList = popularNetworks.value.map { net ->
                val tmdbLogo = net.tmdbProviderId?.let { fetched[it] }
                if (!tmdbLogo.isNullOrBlank()) {
                    updatedCount++
                    net.copy(logoUrl = tmdbLogo)
                } else {
                    net
                }
            }
            val syncedCloud = persistPopularNetworksList(updatedList)
            onResult(
                true,
                if (syncedCloud) "Synced $updatedCount official TMDB logos to Firebase"
                else "Synced $updatedCount official TMDB logos"
            )
        }
    }

    fun resetPopularNetworksToDefaults(
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val logos = _tmdbProviderLogos.value
            val defaults = CatalogTaxonomy.networks.map { net ->
                val logo = net.tmdbProviderId?.let { logos[it] }.orEmpty()
                net.copy(logoUrl = logo)
            }
            val syncedCloud = persistPopularNetworksList(defaults)
            onResult(
                true,
                if (syncedCloud) "Restored 12 default channels to Firebase" else "Restored 12 default channels"
            )
        }
    }

    fun submitBrokenLinkReport(
        title: CatalogTitle,
        failedUrl: String,
        description: String
    ) {
        viewModelScope.launch {
            val cleanFailed = failedUrl.trim().ifBlank { title.streamUrl }
            val cleanDesc = description.trim()
            val result = repository.submitBrokenLinkReport(
                contentId = title.id,
                collection = title.collectionName,
                contentTitle = title.title,
                failedUrl = cleanFailed,
                description = cleanDesc
            )
            val reportId = result.getOrNull() ?: "local_${System.currentTimeMillis()}"
            val entry = BrokenLinkReport(
                id = reportId,
                contentId = title.id,
                collection = title.collectionName,
                contentTitle = title.title,
                failedUrl = cleanFailed,
                description = cleanDesc,
                resolved = false,
                updatedUrl = "",
                createdAt = Timestamp.now()
            )
            localReports.value = listOf(entry) + localReports.value.filterNot { it.id == reportId }
            _statusBanner.value = "Broken link report submitted for \"${title.title}\""
        }
    }

    fun resolveBrokenLinkReport(
        report: BrokenLinkReport,
        newStreamUrl: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanUrl = newStreamUrl.trim()
            localReports.value = localReports.value.map { existing ->
                if (existing.id == report.id) {
                    existing.copy(resolved = true, updatedUrl = cleanUrl)
                } else {
                    existing
                }
            }
            if (cleanUrl.isNotBlank() && report.contentId.isNotBlank()) {
                localAdminCms.updateStreamUrl(report.collection, report.contentId, cleanUrl)
            }
            if (!report.id.startsWith("local_") && isAdminUser && isFirebaseConfigured) {
                repository.resolveBrokenLinkReport(
                    reportId = report.id,
                    collection = report.collection,
                    contentId = report.contentId,
                    newStreamUrl = cleanUrl
                )
            }
            onResult(
                true,
                if (cleanUrl.isNotBlank()) "Stream URL updated & report resolved" else "Report marked resolved"
            )
        }
    }

    fun deleteBrokenLinkReport(
        report: BrokenLinkReport,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _deletedReportIds.value = _deletedReportIds.value + report.id
            localReports.value = localReports.value.filterNot { it.id == report.id }
            localAdminCms.markDeletedIds(report.id)
            val syncedCloud = if (!report.id.startsWith("local_") && isAdminUser && isFirebaseConfigured) {
                ensureFreshAdminToken()
                repository.deleteBrokenLinkReport(report.id).isSuccess
            } else {
                false
            }
            onResult(
                true,
                if (syncedCloud) "Report deleted from Firebase" else "Report removed"
            )
        }
    }

    fun deleteNotification(
        notification: AdminNotificationItem,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val targetId = notification.id.ifBlank { notification.eventKey }
            val altKey = notification.eventKey
            localAdminCms.deleteNotification(targetId, altKey)
            val syncedCloud = if (!targetId.startsWith("local_") && isAdminUser && isFirebaseConfigured) {
                ensureFreshAdminToken()
                repository.deleteNotification(targetId).isSuccess
            } else {
                false
            }
            onResult(
                true,
                if (syncedCloud) "Notification deleted from Firebase" else "Notification removed"
            )
        }
    }

    fun updateAdminUserControls(
        userId: String,
        displayName: String,
        blocked: Boolean,
        dataSaverEnabled: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            if (!isAdminUser || !isFirebaseConfigured) {
                onResult(false, "Connect Admin Gmail to update users in Firebase")
                return@launch
            }
            ensureFreshAdminToken()
            repository.updateUserAdminControls(
                userId = userId,
                displayName = displayName,
                blocked = blocked,
                dataSaverEnabled = dataSaverEnabled
            ).fold(
                onSuccess = {
                    val statusTag = if (blocked) "BLOCKED" else if (dataSaverEnabled) "Lite Mode" else "HD Mode"
                    onResult(true, "Updated user ($statusTag)")
                },
                onFailure = { err ->
                    onResult(false, err.message ?: "Failed to update user")
                }
            )
        }
    }

    fun publishContentPackage(
        pkg: AdminContentPackage,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            // Snapshot existing item BEFORE write so we accurately detect:
            // New Movie, New Series, New Season, New Episode, New Live TV — and ignore plain edits!
            val previousPublishedItem = if (pkg.editDocId.isNotBlank()) {
                adminPublishedItems.value.firstOrNull { it.id == pkg.editDocId }
            } else {
                null
            }
            val beforeSnapshot = previousPublishedItem?.let { prev ->
                PublishableContentSnapshot(
                    title = prev.title,
                    published = true,
                    posterUrl = prev.posterUrl,
                    seasonsCount = prev.seasonsCount,
                    episodes = prev.episodes
                )
            }

            var cloudDocId: String? = null
            var cloudFailureReason: String? = null
            if (isAdminUser && isFirebaseConfigured) {
                ensureFreshAdminToken()
                val cloudResult = repository.publishContentPackage(pkg)
                cloudResult.fold(
                    onSuccess = { docId ->
                        cloudDocId = docId
                        _lastSyncError.value = null
                    },
                    onFailure = { err ->
                        cloudFailureReason = err.message ?: "Firestore write failed"
                        _lastSyncError.value = cloudFailureReason
                        Log.e(TAG, "Firebase publishContentPackage failed: $cloudFailureReason", err)
                    }
                )
            }
            val finalDocId = localAdminCms.upsertContentPackage(
                pkg = pkg,
                assignedDocId = cloudDocId
            )

            // Automatic notification on EVERY published upload when Auto-Push Alert is enabled.
            // Falls back to building a fresh alert for the collection if Admin explicitly re-publishes
            // with Auto-Push enabled, and stamps a unique timestamped eventKey + notificationId so
            // consecutive uploads (2nd, 3rd, 4th...) ALWAYS fire a fresh notification without collapsing.
            val afterSnapshot = PublishableContentSnapshot(
                title = pkg.title.trim(),
                published = pkg.published,
                posterUrl = pkg.posterUrl.trim().ifBlank { pkg.bannerUrl.trim() },
                seasonsCount = pkg.seasonsCount,
                episodes = pkg.episodes
            )
            val detectedAlert = ContentPublishNotificationEngine.detectPublishEvent(
                collection = pkg.collection,
                docId = finalDocId,
                before = beforeSnapshot,
                after = afterSnapshot
            )
            val baseAlert = detectedAlert ?: if (pkg.autoPushAlert && pkg.published && afterSnapshot.title.isNotEmpty()) {
                val fallbackType = when (pkg.collection.trim().lowercase()) {
                    "live_tv" -> PublishNotificationType.NEW_LIVE_TV
                    "web_series" -> PublishNotificationType.NEW_SERIES
                    else -> PublishNotificationType.NEW_MOVIE
                }
                ContentPublishNotificationEngine.buildAlertForType(
                    type = fallbackType,
                    contentName = afterSnapshot.title,
                    targetId = finalDocId,
                    posterUrl = afterSnapshot.posterUrl
                )
            } else {
                null
            }

            val publishStamp = System.currentTimeMillis()
            val autoAlert = baseAlert?.copy(
                eventKey = "${baseAlert.eventKey}_$publishStamp"
            )

            var nativeAlertPosted = false
            if (pkg.autoPushAlert && autoAlert != null) {
                if (cloudDocId != null) {
                    repository.publishAdminNotification(
                        title = autoAlert.title,
                        message = autoAlert.message,
                        posterUrl = autoAlert.posterUrl,
                        targetContentId = autoAlert.targetId,
                        type = autoAlert.type.categoryCode,
                        seasonNumber = autoAlert.seasonNumber,
                        episodeNumber = autoAlert.episodeNumber,
                        eventKey = autoAlert.eventKey,
                        topic = autoAlert.type.topic,
                        isManual = false,
                        expiresAtMillis = 0L
                    )
                } else {
                    localAdminCms.addNotification(
                        title = autoAlert.title,
                        message = autoAlert.message,
                        posterUrl = autoAlert.posterUrl,
                        targetContentId = autoAlert.targetId,
                        type = autoAlert.type.categoryCode,
                        seasonNumber = autoAlert.seasonNumber,
                        episodeNumber = autoAlert.episodeNumber,
                        eventKey = autoAlert.eventKey,
                        isManual = false,
                        expiresAtMillis = 0L
                    )
                }

                // Trigger native Android notification immediately on publish (with unique ID +
                // strict dedup claim so the live Firestore listener never fires a duplicate for
                // this exact upload, while every subsequent upload fires cleanly).
                val ctx = appContext
                if (ctx != null && NotificationTopicManager.hasNotificationPermission(ctx)) {
                    val claimed = localPrefs.tryClaimNotifiedEventKey(autoAlert.eventKey)
                    if (claimed) {
                        val uniqueNotificationId = (publishStamp and 0x7FFFFFFF).toInt().coerceAtLeast(1)
                        nativeAlertPosted = NotificationTopicManager.showYouTubeStyleAlert(
                            context = ctx.applicationContext,
                            notificationId = uniqueNotificationId,
                            title = autoAlert.title,
                            body = autoAlert.message,
                            posterUrl = autoAlert.posterUrl,
                            deepLinkType = autoAlert.type.deepLinkType,
                            targetId = autoAlert.targetId,
                            seasonNumber = autoAlert.seasonNumber,
                            episodeNumber = autoAlert.episodeNumber,
                            eventKey = autoAlert.eventKey
                        )
                    }
                }
            }

            val actionVerb = if (pkg.editDocId.isNotBlank()) "Updated" else "Published"
            val notifSuffix = when {
                nativeAlertPosted -> " • Push alert sent"
                pkg.autoPushAlert && autoAlert != null -> " • Alert queued"
                else -> ""
            }
            val message = when {
                cloudDocId != null -> "$actionVerb \"${pkg.title.trim()}\" live to Firebase Cloud$notifSuffix"
                cloudFailureReason != null -> "Saved locally (Firebase error: $cloudFailureReason)$notifSuffix"
                !isFirebaseConfigured -> "Saved locally (Firebase not configured in build)$notifSuffix"
                else -> "Saved on this device$notifSuffix — tap Connect Firebase above for cloud sync"
            }
            onResult(true, message)
        }
    }

    /**
     * Automatically pushes any previously added local-only movies, series, and Live TV channels
     * (`local_*` IDs) up to Firebase Firestore once the Admin Google account is active.
     */
    fun syncPendingLocalItemsToFirebase(
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            if (!isFirebaseConfigured) {
                onResult?.invoke(false, "Firebase is not configured in this APK build")
                return@launch
            }
            if (!isAdminUser) {
                onResult?.invoke(false, "Sign in with $BOOTSTRAPPED_ADMIN_EMAIL to sync to Firebase Cloud")
                return@launch
            }
            if (_isSyncingCloud.value) return@launch
            _isSyncingCloud.value = true
            ensureFreshAdminToken()

            var syncedCount = 0
            var failedCount = 0
            var firstError: String? = null

            val snapshot = localAdminCms.state.value
            val pendingTitles = snapshot.titles.filter { it.id.startsWith("local_") }
            for (item in pendingTitles) {
                val pkg = AdminContentPackage(
                    editDocId = "",
                    collection = if (item.series || item.collectionName == "web_series") "web_series" else "movies",
                    title = item.title,
                    tmdbId = item.tmdbId,
                    synopsis = item.synopsis,
                    castCrew = item.castNames.joinToString(", "),
                    rating = item.rating,
                    releaseYear = item.releaseYear,
                    seasonsCount = item.seasonsCount,
                    episodesCount = item.episodes.size,
                    posterUrl = item.posterUrl,
                    bannerUrl = item.bannerUrl,
                    trailerYoutubeId = item.trailerYoutubeId,
                    language = item.language,
                    mediaFormat = item.mediaFormat,
                    streamType = item.streamType,
                    tags = item.genres,
                    server1Url = item.streamUrl,
                    server2Url = item.backupStreamUrls.getOrNull(0).orEmpty(),
                    server3Url = item.backupStreamUrls.getOrNull(1).orEmpty(),
                    server4Url = item.backupStreamUrls.getOrNull(2).orEmpty(),
                    download480p = item.download480p,
                    download720p = item.download720p,
                    download1080p = item.download1080p,
                    downloadHdr = item.downloadHdr,
                    directStreamingMode = item.directStreamingMode,
                    isPremium = item.isPremium || item.genres.any { it.equals("Premium", ignoreCase = true) },
                    matureRestricted = item.matureRestricted,
                    isFeatured = item.featuredHero,
                    isLive = item.isLive,
                    published = item.published,
                    episodes = item.episodes,
                    languageLinks = item.languageLinks
                )
                repository.publishContentPackage(pkg).fold(
                    onSuccess = { cloudId ->
                        localAdminCms.promoteLocalTitleId(item.id, cloudId)
                        syncedCount++
                    },
                    onFailure = { err ->
                        failedCount++
                        if (firstError == null) firstError = err.message
                    }
                )
            }

            val pendingChannels = snapshot.liveChannels.filter { it.id.startsWith("local_") }
            for (ch in pendingChannels) {
                val pkg = AdminContentPackage(
                    editDocId = "",
                    collection = "live_tv",
                    title = ch.name,
                    synopsis = ch.currentProgram,
                    posterUrl = ch.logoUrl,
                    bannerUrl = ch.bannerUrl,
                    language = ch.language,
                    tags = listOf(ch.category),
                    server1Url = ch.streamUrl,
                    isFeatured = ch.isFeatured,
                    isLive = true,
                    published = ch.published
                )
                repository.publishContentPackage(pkg).fold(
                    onSuccess = { cloudId ->
                        localAdminCms.promoteLocalChannelId(ch.id, cloudId)
                        syncedCount++
                    },
                    onFailure = { err ->
                        failedCount++
                        if (firstError == null) firstError = err.message
                    }
                )
            }

            // Also sync any local-only popular networks customization to Firebase Cloud
            snapshot.popularNetworks?.takeIf { it.isNotEmpty() }?.let { localNets ->
                repository.savePopularNetworks(localNets).onFailure { err ->
                    if (firstError == null) firstError = err.message
                }
            }

            _isSyncingCloud.value = false
            _lastSyncError.value = firstError

            val summary = when {
                failedCount > 0 -> "Synced $syncedCount item(s), $failedCount failed (${firstError ?: "check connection"})"
                syncedCount > 0 -> "Synced $syncedCount local item(s) permanently to Firebase Cloud"
                else -> "Firebase Cloud is up to date"
            }
            onResult?.invoke(failedCount == 0, summary)
        }
    }

    fun saveTmdbApiKeyOverride(apiKey: String) {
        viewModelScope.launch {
            localPrefs.setTmdbApiKeyOverride(apiKey)
        }
    }

    suspend fun scrapeTmdbAutoFill(query: String, preferSeries: Boolean): TmdbAutoFillResult? {
        return tmdbRepository.scrapeByQueryOrLink(
            rawInput = query,
            preferSeries = preferSeries,
            runtimeApiKey = localPreferences.value.tmdbApiKeyOverride
        )
    }

    suspend fun resolveTrailerForTitle(title: CatalogTitle): String? {
        val existing = title.trailerYoutubeId.trim()
        if (existing.isNotBlank()) return existing
        val cacheKey = title.id.ifBlank { "${title.title}_${title.releaseYear}" }
        trailerKeyCache[cacheKey]?.let { return it }
        val fetched = tmdbRepository.fetchTrailerYoutubeKey(
            title = title.title,
            releaseYear = title.releaseYear,
            tmdbId = title.tmdbId,
            isSeries = title.series,
            runtimeApiKey = localPreferences.value.tmdbApiKeyOverride
        )
        if (!fetched.isNullOrBlank()) {
            trailerKeyCache[cacheKey] = fetched
        }
        return fetched
    }

    suspend fun validateStreamUrl(url: String): StreamValidationResult {
        return tmdbRepository.validateStreamUrl(url)
    }

    fun syncOfficialLiveChannelsToCms(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val latestChannels = liveTvFeedRepository.fetchDynamicOfficialLiveChannels()
                .ifEmpty { DefaultLiveTvCatalog.verifiedOfficialChannels }
            _dynamicOfficialLiveChannels.value = latestChannels
            localAdminCms.upsertLiveChannels(latestChannels)
            val syncedCloudCount = if (isAdminUser && isFirebaseConfigured) {
                repository.bulkImportLiveChannels(
                    channels = latestChannels,
                    deleteLegacyIds = DefaultLiveTvCatalog.LEGACY_REMOVED_CHANNEL_IDS
                ).getOrNull()
            } else {
                null
            }
            if (syncedCloudCount != null) {
                onResult(true, "Synced $syncedCloudCount Live TV channels to Firebase CMS")
            } else {
                onResult(true, "Synced ${latestChannels.size} Live TV channels to CMS")
            }
        }
    }

    fun importLiveChannelsFromM3uUrl(
        playlistUrl: String,
        defaultRegion: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanUrl = playlistUrl.trim()
            if (!cleanUrl.startsWith("https://")) {
                onResult(false, "Enter a valid HTTPS M3U playlist URL")
                return@launch
            }
            val parsed = liveTvFeedRepository.fetchM3uFromUrl(
                playlistUrl = cleanUrl,
                defaultRegion = defaultRegion.ifBlank { "Global" },
                defaultLanguage = when (defaultRegion) {
                    "Nepal" -> "Nepali"
                    "India" -> "Hindi"
                    else -> "English"
                },
                maxItems = 50
            )
            if (parsed.isEmpty()) {
                onResult(false, "No verified HTTPS channels with official logos found in playlist")
                return@launch
            }
            val existingByName = _dynamicOfficialLiveChannels.value.associateBy { it.name.trim().lowercase() }
            val combined = buildList {
                addAll(parsed)
                existingByName.values.forEach { ch ->
                    if (parsed.none { it.name.equals(ch.name, ignoreCase = true) }) add(ch)
                }
            }
            _dynamicOfficialLiveChannels.value = combined
            localAdminCms.upsertLiveChannels(parsed)

            val cloudCount = if (isAdminUser && isFirebaseConfigured) {
                repository.bulkImportLiveChannels(parsed).getOrNull()
            } else {
                null
            }
            onResult(
                true,
                if (cloudCount != null) "Imported $cloudCount channels to Firebase CMS"
                else "Imported ${parsed.size} live channels to CMS"
            )
        }
    }

    fun importLiveChannelsFromJson(
        jsonText: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = liveTvFeedRepository.parseJsonChannels(jsonText)
                .filter { liveTvFeedRepository.isValidOfficialChannel(it) }
            if (parsed.isEmpty()) {
                onResult(false, "Provide valid JSON with real HTTPS stream_url & official logo_url (no example.com)")
                return@launch
            }
            localAdminCms.upsertLiveChannels(parsed)
            val cloudCount = if (isAdminUser && isFirebaseConfigured) {
                repository.bulkImportLiveChannels(parsed).getOrNull()
            } else {
                null
            }
            onResult(
                true,
                if (cloudCount != null) "Imported $cloudCount JSON channels to Firebase CMS"
                else "Imported ${parsed.size} JSON channels to CMS"
            )
        }
    }
}

fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
    val rParts = remoteVersion.removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
    val cParts = currentVersion.removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
    if (rParts.isEmpty()) return false
    val maxLen = maxOf(rParts.size, cParts.size)
    for (i in 0 until maxLen) {
        val r = rParts.getOrElse(i) { 0 }
        val c = cParts.getOrElse(i) { 0 }
        if (r > c) return true
        if (r < c) return false
    }
    return false
}
