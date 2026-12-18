package com.example

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.UnityRewardedAdManager
import com.example.ai.AiMagicViewModel
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.findActivity
import com.example.auth.isSanFlixAdmin
import com.example.auth.onGoogleSignInClicked
import com.example.auth.resolveEffectiveEmail
import com.example.auth.signInWithGoogleWebOAuth
import com.example.auth.signOutUser
import com.example.data.firebase.FirebaseBootstrap
import com.example.data.firebase.SanFlixRepository
import com.example.data.local.LocalAdminCmsStore
import com.example.data.local.LocalPreferencesStore
import com.example.data.model.CatalogTitle
import com.example.data.model.PlaybackRequest
import com.example.data.model.isAdult18Plus
import com.example.data.model.isExpired
import com.example.notifications.ContentPublishNotificationEngine
import com.example.notifications.NotificationTopicManager
import com.example.notifications.SanFlixNotificationConstants
import com.example.ui.admin.AdminStudioScreen
import com.example.ui.components.GeminiAiMagicSheet
import com.example.ui.components.HomeAlertsBottomSheet
import com.example.ui.components.OneTimeSessionUnlockModal
import com.example.ui.components.SanFlixNotificationPermissionDialog
import com.example.ui.components.SessionUnlockedToastBanner
import com.example.ui.player.InAppMiniPlayerOverlay
import com.example.ui.player.SanFlixPlaybackController
import com.example.ui.player.VideoPlayerScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TitleDetailScreen
import com.example.ui.splash.SanFlixSplashScreen
import com.example.ui.theme.SanFlixTheme
import com.example.ui.theme.SanFlixThemePreset
import com.example.viewmodel.SanFlixViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class PendingDeepLink(
    val type: String,
    val targetId: String,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0
)

private enum class SanFlixTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    LIVE_TV("Live TV", Icons.Outlined.LiveTv, Icons.Outlined.LiveTv),
    EXPLORE("Explore", Icons.Outlined.Movie, Icons.Outlined.Movie),
    MY_LIST("My List", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    PROFILE("Profile", Icons.Outlined.Person, Icons.Outlined.Person)
}

private sealed interface PendingUnlockAction {
    val displayTitle: String

    data class PlayStream(val request: PlaybackRequest) : PendingUnlockAction {
        override val displayTitle: String get() = request.title
    }

    data class OpenTitleAndPlay(val title: CatalogTitle) : PendingUnlockAction {
        override val displayTitle: String get() = title.title
    }
}

class MainActivity : ComponentActivity() {

    private var isInPipModeState by mutableStateOf(false)
    private var pendingDeepLinkState by mutableStateOf<PendingDeepLink?>(null)
    private var appResumeTick by mutableIntStateOf(0)
    private var localPrefsStore: LocalPreferencesStore? = null
    internal var onAppBackgroundedCallback: ((isSystemPip: Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            configureAppCheck(this, intent)
        } catch (_: Throwable) {
            // Non-critical startup SDK guard
        }
        enableEdgeToEdge()
        try {
            NotificationTopicManager.ensureChannel(applicationContext)
        } catch (_: Throwable) {
            // Non-critical notification channel guard
        }
        try {
            extractDeepLink(intent)
        } catch (_: Throwable) {
            // Non-critical deep-link guard
        }

        val localPrefs = LocalPreferencesStore(applicationContext)
        localPrefsStore = localPrefs
        val localAdminCms = LocalAdminCmsStore(applicationContext)
        var firestoreInitError: String? = null
        val firestore = try {
            val firebaseApp = FirebaseBootstrap.ensureInitialized(applicationContext)
            val databaseId = getString(R.string.firestore_database_id)
            if (firebaseApp != null) {
                FirebaseFirestore.getInstance(firebaseApp, databaseId)
            } else {
                firestoreInitError = "FirebaseApp failed to initialize (check google-services.json)"
                null
            }
        } catch (t: Throwable) {
            firestoreInitError = "Firestore init failed: ${t.message ?: t.javaClass.simpleName}"
            android.util.Log.e("SanFlixMain", firestoreInitError, t)
            null
        }
        val repository = SanFlixRepository(firestore, firestoreInitError)

        setContent {
            SanFlixRootApp(
                repository = repository,
                localPrefs = localPrefs,
                localAdminCms = localAdminCms,
                isInPipMode = isInPipModeState,
                appResumeTick = appResumeTick,
                pendingDeepLink = pendingDeepLinkState,
                onConsumeDeepLink = { pendingDeepLinkState = null }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        appResumeTick++
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            onAppBackgroundedCallback?.invoke(isInPipModeState)
        }
        if (!isChangingConfigurations && !isInPipModeState) {
            val now = System.currentTimeMillis()
            lifecycleScope.launch {
                localPrefsStore?.recordAppBackgrounded(now)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        val type = intent?.getStringExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_TYPE)
            ?: return
        val targetId = intent.getStringExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_ID).orEmpty()
        val seasonNum = intent.getIntExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_SEASON, 0)
        val episodeNum = intent.getIntExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_EPISODE, 0)
        pendingDeepLinkState = PendingDeepLink(
            type = type.lowercase(),
            targetId = targetId,
            seasonNumber = seasonNum,
            episodeNumber = episodeNum
        )
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }
}

@Composable
private fun SanFlixRootApp(
    repository: SanFlixRepository,
    localPrefs: LocalPreferencesStore,
    localAdminCms: LocalAdminCmsStore,
    isInPipMode: Boolean,
    appResumeTick: Int,
    pendingDeepLink: PendingDeepLink?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }

    val firebaseAuth = remember(repository.isConfigured) {
        if (repository.isConfigured) runCatching { Firebase.auth }.getOrNull() else null
    }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var isAdminStudioOpen by rememberSaveable { mutableStateOf(false) }
    var currentUser by remember(firebaseAuth) { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
    var authRefreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose {}
        } else {
            val authListener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                authRefreshTick++
            }
            val tokenListener = FirebaseAuth.IdTokenListener { auth ->
                currentUser = auth.currentUser
                authRefreshTick++
            }
            firebaseAuth.addAuthStateListener(authListener)
            firebaseAuth.addIdTokenListener(tokenListener)
            onDispose {
                firebaseAuth.removeAuthStateListener(authListener)
                firebaseAuth.removeIdTokenListener(tokenListener)
            }
        }
    }

    // Silently restore previously authorized Google account (zero popup / zero login wall)
    LaunchedEffect(firebaseAuth) {
        if (firebaseAuth != null && firebaseAuth.currentUser == null) {
            val act = context.findActivity()
            if (act != null) {
                val restored = attemptAutoSignIn(act, credentialManager)
                if (restored != null) {
                    currentUser = firebaseAuth.currentUser ?: restored
                    authRefreshTick++
                }
            }
        }
    }

    // Strict Signature Crimson (#E50914) & Pitch Black (#000000) Studio Theme
    SanFlixTheme(preset = SanFlixThemePreset.CRIMSON_BLACK) {
        if (showSplash) {
            SanFlixSplashScreen(onSplashFinished = { showSplash = false })
        } else {
            // Direct Guest Mode right after 2.2s Splash — zero startup login wall!
            val activeUser = remember(currentUser, authRefreshTick) {
                firebaseAuth?.currentUser ?: currentUser
            }
            val uid = activeUser?.uid
            val effectiveEmail = activeUser.resolveEffectiveEmail()
            val isAdminAccount = activeUser.isSanFlixAdmin()
            val verified = activeUser?.isEmailVerified == true || isAdminAccount
            val sessionKey = if (uid != null) "${uid}_${effectiveEmail.orEmpty()}_$isAdminAccount" else "guest_viewer"
            key(sessionKey) {
                val vm: SanFlixViewModel = viewModel(
                    key = sessionKey,
                    factory = viewModelFactory {
                        initializer {
                            SanFlixViewModel(
                                repository = repository,
                                localPrefs = localPrefs,
                                localAdminCms = localAdminCms,
                                currentUserId = uid,
                                currentUserEmail = effectiveEmail,
                                currentUserDisplayName = activeUser?.displayName
                                    ?: effectiveEmail?.substringBefore("@")
                                    ?: "Guest Viewer",
                                currentUserEmailVerified = verified,
                                appContext = context.applicationContext
                            )
                        }
                    }
                )
                SanFlixMainShell(
                    viewModel = vm,
                    userDisplayName = activeUser?.displayName
                        ?: effectiveEmail?.substringBefore("@")
                        ?: "Guest Viewer",
                    userEmail = effectiveEmail,
                    credentialManager = credentialManager,
                    isInPipMode = isInPipMode,
                    appResumeTick = appResumeTick,
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = onConsumeDeepLink,
                    isAdminStudioOpen = isAdminStudioOpen,
                    onSetAdminStudioOpen = { isAdminStudioOpen = it },
                    onAuthStateRefreshed = {
                        currentUser = firebaseAuth?.currentUser
                        authRefreshTick++
                    }
                )
            }
        }
    }
}

@Composable
private fun SanFlixMainShell(
    viewModel: SanFlixViewModel,
    userDisplayName: String,
    userEmail: String?,
    credentialManager: CredentialManager,
    isInPipMode: Boolean,
    appResumeTick: Int,
    pendingDeepLink: PendingDeepLink?,
    onConsumeDeepLink: () -> Unit,
    isAdminStudioOpen: Boolean,
    onSetAdminStudioOpen: (Boolean) -> Unit,
    onAuthStateRefreshed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val configuration = LocalConfiguration.current
    val useNavigationRail = configuration.screenWidthDp >= 600

    val titles by viewModel.catalogTitles.collectAsStateWithLifecycle()
    val isCatalogLoaded by viewModel.isCatalogLoaded.collectAsStateWithLifecycle()
    val liveChannels by viewModel.liveChannels.collectAsStateWithLifecycle()
    val firestoreLiveChannelCount by viewModel.firestoreLiveChannelCount.collectAsStateWithLifecycle()
    val actresses by viewModel.actresses.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val appUpdateConfig by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val supportConfig by viewModel.supportConfig.collectAsStateWithLifecycle()
    val adminPublishedItems by viewModel.adminPublishedItems.collectAsStateWithLifecycle()
    val registeredUsers by viewModel.registeredUsers.collectAsStateWithLifecycle()
    val brokenLinkReports by viewModel.brokenLinkReports.collectAsStateWithLifecycle()
    val hasUnreadAlerts by viewModel.hasUnreadAlerts.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val myList by viewModel.myList.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPreferences.collectAsStateWithLifecycle()
    val adminAdsConfig by viewModel.adminAdsConfig.collectAsStateWithLifecycle()
    val firebaseSyncStatus by viewModel.firebaseSyncStatus.collectAsStateWithLifecycle()
    val ultraBoostUnlockedIds by viewModel.ultraBoostUnlockedMovieIds.collectAsStateWithLifecycle()
    val popularNetworks by viewModel.popularNetworks.collectAsStateWithLifecycle()
    val isCurrentUserBlocked by viewModel.isCurrentUserBlocked.collectAsStateWithLifecycle()
    val effectiveUserDisplayName by viewModel.effectiveUserDisplayName.collectAsStateWithLifecycle()

    val selectedHomeChip by viewModel.selectedHomeChip.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedNetwork by viewModel.selectedNetworkFilter.collectAsStateWithLifecycle()
    val selectedActress by viewModel.selectedActressFilter.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(SanFlixTab.HOME) }
    var selectedDetailTitle by remember { mutableStateOf<CatalogTitle?>(null) }
    var selectedDetailSeason by remember { mutableStateOf<Int?>(null) }
    var selectedDetailEpisode by remember { mutableStateOf<Int?>(null) }
    var openProfileUpdateSheet by remember { mutableStateOf(false) }
    var showHomeAlertsSheet by remember { mutableStateOf(false) }
    var showNotificationPermissionDialog by remember { mutableStateOf(false) }
    var pendingUnlockAction by remember { mutableStateOf<PendingUnlockAction?>(null) }
    var showUnlockedToast by remember { mutableStateOf(false) }

    val aiMagicViewModel: AiMagicViewModel = viewModel()
    val isAiMagicSheetOpen by aiMagicViewModel.isSheetOpen.collectAsStateWithLifecycle()
    val aiMagicFocusedTitle by aiMagicViewModel.focusedTitle.collectAsStateWithLifecycle()
    val aiMagicMessages by aiMagicViewModel.messages.collectAsStateWithLifecycle()
    val aiMagicUiState by aiMagicViewModel.uiState.collectAsStateWithLifecycle()

    val playbackController = remember(context) {
        SanFlixPlaybackController(
            appContext = context.applicationContext,
            scope = scope,
            onSaveProgress = { req, posMs, durMs ->
                val cat = req.catalogTitle
                if (cat != null && !req.liveStream) {
                    viewModel.saveWatchProgress(
                        titleId = cat.id,
                        title = cat.title,
                        episodeLabel = req.subtitle.ifBlank { cat.qualityBadge },
                        positionMs = posMs,
                        durationMs = durMs,
                        posterDrawableKey = cat.posterDrawableKey,
                        posterUrl = cat.posterUrl
                    )
                }
            }
        )
    }

    DisposableEffect(playbackController) {
        val mainAct = context.findActivity() as? MainActivity
        mainAct?.onAppBackgroundedCallback = { isSysPip ->
            playbackController.onAppBackgrounded(isSystemPip = isSysPip)
        }
        onDispose {
            mainAct?.onAppBackgroundedCallback = null
            playbackController.dispose()
        }
    }

    // Re-evaluate 5-minute exit grace period whenever the app returns from background
    LaunchedEffect(appResumeTick) {
        viewModel.expireSessionIfGraceElapsed()
    }

    LaunchedEffect(showUnlockedToast) {
        if (showUnlockedToast) {
            delay(3_200L)
            showUnlockedToast = false
        }
    }

    val startPlaybackNow: (PlaybackRequest) -> Unit = { req ->
        playbackController.startPlayback(
            request = req,
            dataSaverEnabled = localPrefs.dataSaverEnabled,
            autoPlay = true,
            startUltraBoost = req.id in ultraBoostUnlockedIds
        )
    }

    val requestPlayWithSessionGate: (PlaybackRequest) -> Unit = { req ->
        req.catalogTitle?.let { viewModel.recordTitleInterest(it) }
        if (viewModel.isSessionCurrentlyUnlocked()) {
            startPlaybackNow(req)
        } else {
            pendingUnlockAction = PendingUnlockAction.PlayStream(req)
        }
    }

    val requestOpenTitleWithSessionGate: (CatalogTitle) -> Unit = { title ->
        viewModel.recordTitleInterest(title)
        if (viewModel.isSessionCurrentlyUnlocked()) {
            selectedDetailTitle = title
        } else {
            pendingUnlockAction = PendingUnlockAction.OpenTitleAndPlay(title)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.markNotificationPermissionPrompted()
        viewModel.setPushNotificationsEnabled(granted)
        if (granted) {
            NotificationTopicManager.ensureChannel(context)
            Toast.makeText(context, "YouTube-style notifications enabled", Toast.LENGTH_SHORT).show()
        }
    }

    // Sync 4 granular FCM category topics whenever user notification preferences change
    LaunchedEffect(
        localPrefs.pushNotificationsEnabled,
        localPrefs.notifyNewMovies,
        localPrefs.notifySeriesAndEpisodes,
        localPrefs.notifyLiveTvUpdates,
        localPrefs.notifyAppUpdates
    ) {
        NotificationTopicManager.syncPreferenceTopics(localPrefs)
    }

    // Bridge live Firestore & Admin alerts to native Android notifications (respecting all 4 preferences + strict deduplication)
    var hasSeededAlertBaseline by remember { mutableStateOf(false) }
    LaunchedEffect(
        notifications,
        localPrefs.pushNotificationsEnabled,
        localPrefs.notifyNewMovies,
        localPrefs.notifySeriesAndEpisodes,
        localPrefs.notifyLiveTvUpdates,
        localPrefs.notifyAppUpdates
    ) {
        val nowMs = System.currentTimeMillis()
        val activeAlerts = notifications.filterNot { it.isExpired(nowMs) }
        if (activeAlerts.isEmpty()) return@LaunchedEffect

        val isInitialLoad = !hasSeededAlertBaseline
        hasSeededAlertBaseline = true

        val pendingToNotify = mutableListOf<com.example.data.model.AdminNotificationItem>()
        for (item in activeAlerts) {
            val eventKey = item.eventKey.ifBlank { item.id }
            if (eventKey.isBlank()) continue

            val alreadyNotified = eventKey == localPrefs.lastNotifiedAlertId ||
                eventKey in localPrefs.notifiedEventKeys
            if (alreadyNotified) continue

            val createdAtMs = item.createdAt?.toDate()?.time ?: nowMs
            val ageMs = nowMs - createdAtMs
            // Allow up to 60s clock skew with Firestore serverTimestamp
            val maxAgeMs = if (isInitialLoad) 180_000L else 600_000L
            val isFresh = ageMs in -60_000L..maxAgeMs

            if (!isFresh) {
                viewModel.tryClaimNotifiedEventKey(eventKey)
                continue
            }

            if (!ContentPublishNotificationEngine.isCategoryAllowed(item.category, localPrefs)) {
                viewModel.tryClaimNotifiedEventKey(eventKey)
                continue
            }

            pendingToNotify.add(item)
        }

        if (pendingToNotify.isEmpty()) return@LaunchedEffect
        if (!NotificationTopicManager.hasNotificationPermission(context)) return@LaunchedEffect

        // Deliver oldest-to-newest (capped at 5 per burst) with distinct positive notification IDs
        val batch = pendingToNotify
            .sortedBy { it.createdAt?.toDate()?.time ?: nowMs }
            .takeLast(5)
        for (alert in batch) {
            val eventKey = alert.eventKey.ifBlank { alert.id }
            val claimed = viewModel.tryClaimNotifiedEventKey(eventKey)
            if (!claimed) continue

            val deepLinkType = ContentPublishNotificationEngine.resolveDeepLinkType(alert.category)
            val uniqueNotifId = (eventKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
            NotificationTopicManager.showYouTubeStyleAlert(
                context = context.applicationContext,
                notificationId = uniqueNotifId,
                title = alert.title.ifBlank { "SanFlix Pro" },
                body = alert.message.ifBlank { "New content is now available on SanFlix Pro." },
                posterUrl = alert.posterUrl,
                deepLinkType = deepLinkType,
                targetId = alert.targetId,
                seasonNumber = alert.seasonNumber,
                episodeNumber = alert.episodeNumber,
                eventKey = eventKey
            )
        }
    }

    // Prompt once on Android 13+ for the only required runtime permission (POST_NOTIFICATIONS)
    LaunchedEffect(localPrefs.hasPromptedNotificationPermission) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !localPrefs.hasPromptedNotificationPermission &&
            !NotificationTopicManager.hasNotificationPermission(context)
        ) {
            delay(750L)
            showNotificationPermissionDialog = true
        }
    }

    val visibleTitles = remember(titles, localPrefs.kidsModeEnabled) {
        if (!localPrefs.kidsModeEnabled) {
            titles
        } else {
            // Safe Kids Mode: hide only 18+ marked content; show all other movies & series
            titles.filterNot { it.isAdult18Plus() }
        }
    }

    val visibleLiveChannels = remember(liveChannels, localPrefs.kidsModeEnabled) {
        if (!localPrefs.kidsModeEnabled) {
            liveChannels
        } else {
            // Safe Kids Mode: hide only 18+ mature live channels; show all other Live TV
            liveChannels.filterNot { it.isAdult18Plus() }
        }
    }

    // Keep Unity Ads SDK synced with BuildConfig secrets + live admin_config/ads
    LaunchedEffect(adminAdsConfig) {
        UnityRewardedAdManager.syncAndInitialize(context, adminAdsConfig)
    }

    // Handle native notification / WATCH NOW deep links directly to the exact Movie, Series, Episode, Season, or Live TV channel
    LaunchedEffect(pendingDeepLink, titles, liveChannels) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        val normalizedType = link.type.lowercase()
        when {
            normalizedType.contains("update") -> {
                onSetAdminStudioOpen(false)
                selectedDetailTitle = null
                selectedDetailSeason = null
                selectedDetailEpisode = null
                playbackController.stopAndClose()
                currentTab = SanFlixTab.PROFILE
                openProfileUpdateSheet = true
                onConsumeDeepLink()
            }
            normalizedType.contains("live") -> {
                val matchedChannel = liveChannels.firstOrNull { it.id == link.targetId }
                if (matchedChannel != null) {
                    onSetAdminStudioOpen(false)
                    selectedDetailTitle = null
                    currentTab = SanFlixTab.LIVE_TV
                    if (matchedChannel.streamUrl.isNotBlank()) {
                        requestPlayWithSessionGate(
                            PlaybackRequest(
                                id = matchedChannel.id,
                                title = matchedChannel.name,
                                subtitle = matchedChannel.currentProgram,
                                streamUrl = matchedChannel.streamUrl,
                                liveStream = true,
                                artworkUrl = matchedChannel.logoUrl
                            )
                        )
                    }
                    onConsumeDeepLink()
                } else if (link.targetId.isBlank()) {
                    onSetAdminStudioOpen(false)
                    currentTab = SanFlixTab.LIVE_TV
                    onConsumeDeepLink()
                }
            }
            else -> {
                val matchedTitle = titles.firstOrNull { it.id == link.targetId }
                if (matchedTitle != null) {
                    onSetAdminStudioOpen(false)
                    playbackController.stopAndClose()
                    selectedDetailSeason = link.seasonNumber.takeIf { it > 0 }
                    selectedDetailEpisode = link.episodeNumber.takeIf { it > 0 }
                    selectedDetailTitle = matchedTitle
                    viewModel.recordTitleInterest(matchedTitle)
                    onConsumeDeepLink()
                } else if (link.targetId.isBlank()) {
                    onConsumeDeepLink()
                }
            }
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusBanner()
        }
    }

    if (isAdminStudioOpen) {
        AdminStudioScreen(
            publishedItems = adminPublishedItems,
            registeredUsers = registeredUsers,
            notifications = notifications,
            brokenLinkReports = brokenLinkReports,
            adsConfig = adminAdsConfig,
            appUpdateConfig = appUpdateConfig,
            supportConfig = supportConfig,
            activeLiveChannelsCount = liveChannels.size,
            firestoreLiveChannelsCount = firestoreLiveChannelCount,
            firebaseSyncStatus = firebaseSyncStatus,
            onConnectFirebaseCloud = {
                val act = context.findActivity()
                if (act != null) {
                    scope.launch {
                        onGoogleSignInClicked(act, credentialManager).fold(
                            onSuccess = { signedInUser ->
                                onAuthStateRefreshed()
                                val email = signedInUser.resolveEffectiveEmail() ?: "Google Account"
                                Toast.makeText(
                                    context,
                                    "Connected: $email — syncing to Firebase Cloud",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Google Sign-In cancelled",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
                }
            },
            onWebGoogleSignIn = {
                val act = context.findActivity()
                if (act != null) {
                    scope.launch {
                        signInWithGoogleWebOAuth(act).fold(
                            onSuccess = { signedInUser ->
                                onAuthStateRefreshed()
                                val email = signedInUser.resolveEffectiveEmail() ?: "Google Account"
                                Toast.makeText(
                                    context,
                                    "Connected via Web Login: $email — syncing to Firebase Cloud",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Google Web Login failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
                }
            },
            onSyncPendingToFirebase = { cb ->
                viewModel.syncPendingLocalItemsToFirebase(cb)
            },
            savedTmdbApiKey = localPrefs.tmdbApiKeyOverride,
            onSaveTmdbApiKey = { key -> viewModel.saveTmdbApiKeyOverride(key) },
            onRefreshLiveFeeds = { viewModel.refreshDynamicLiveFeeds() },
            onSyncOfficialLiveToCms = { cb ->
                viewModel.syncOfficialLiveChannelsToCms(cb)
            },
            onImportM3uToCms = { url, region, cb ->
                viewModel.importLiveChannelsFromM3uUrl(url, region, cb)
            },
            onImportJsonToCms = { jsonText, cb ->
                viewModel.importLiveChannelsFromJson(jsonText, cb)
            },
            onScrapeTmdb = { query, preferSeries ->
                viewModel.scrapeTmdbAutoFill(query, preferSeries)
            },
            onValidateStreamUrl = { url ->
                viewModel.validateStreamUrl(url)
            },
            onPublishPackage = { pkg, cb ->
                viewModel.publishContentPackage(pkg, cb)
            },
            onToggleItemFeatured = { col, docId, nextFeat, cb ->
                viewModel.toggleAdminItemFeatured(col, docId, nextFeat, cb)
            },
            onDeleteItem = { col, docId, cb ->
                viewModel.deleteAdminContentItem(col, docId, cb)
            },
            onResolveBrokenLinkReport = { report, newUrl, cb ->
                viewModel.resolveBrokenLinkReport(report, newUrl, cb)
            },
            onDeleteBrokenLinkReport = { report, cb ->
                viewModel.deleteBrokenLinkReport(report, cb)
            },
            onUpdateAdminUser = { uid, name, blocked, dataSaver, cb ->
                viewModel.updateAdminUserControls(uid, name, blocked, dataSaver, cb)
            },
            onSaveAdsConfig = { realAds, gameId, rewId, intId, cb ->
                viewModel.saveAdminAdsConfig(realAds, gameId, rewId, intId, cb)
            },
            onSendManualAlert = { t, msg, poster, targetId, type, cb ->
                viewModel.sendManualAlert(t, msg, poster, targetId, type, cb)
            },
            onDeleteNotification = { alert, cb ->
                viewModel.deleteNotification(alert, cb)
            },
            onPublishOtaRelease = { ver, url, notes, invite, cb ->
                viewModel.publishOtaRelease(ver, url, notes, invite, cb)
            },
            onSaveTikTokSupport = { url, msg, cb ->
                viewModel.saveTikTokSupportConfig(url, msg, cb)
            },
            popularNetworks = popularNetworks,
            onSavePopularNetwork = { net, cb ->
                viewModel.savePopularNetwork(net, cb)
            },
            onDeletePopularNetwork = { netId, cb ->
                viewModel.deletePopularNetwork(netId, cb)
            },
            onMovePopularNetwork = { netId, moveUp, cb ->
                viewModel.movePopularNetwork(netId, moveUp, cb)
            },
            onSyncPopularNetworkLogos = { key, cb ->
                viewModel.syncPopularNetworkLogosFromTmdb(key, cb)
            },
            onResetPopularNetworks = { cb ->
                viewModel.resetPopularNetworksToDefaults(cb)
            },
            onLockAndExit = { onSetAdminStudioOpen(false) }
        )
        return
    }

    val backdropBlurModifier = if (pendingUnlockAction != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(16.dp)
    } else {
        Modifier
    }

    val activeRequest = playbackController.activeRequest
    val showFullScreenPlayer = activeRequest != null && (!playbackController.isMiniPlayer || isInPipMode)

    Box(modifier = Modifier.fillMaxSize()) {
        if (showFullScreenPlayer) {
            val request = activeRequest!!
            VideoPlayerScreen(
                request = request,
                controller = playbackController,
                localPrefs = localPrefs,
                adminAdsConfig = adminAdsConfig,
                isUltraBoostUnlockedForMovie = request.id in ultraBoostUnlockedIds,
                isInPipMode = isInPipMode,
                onRecordDailyInterstitialShown = { viewModel.recordDailyInterstitialShown() },
                onUnlockUltraBoostForMovie = { movieId -> viewModel.unlockUltraBoostForMovie(movieId) },
                onMinimizeToInAppPip = { playbackController.enterInAppMiniPlayer() },
                onBack = { playbackController.stopAndClose() }
            )
        } else if (selectedDetailTitle != null) {
            val detail = selectedDetailTitle!!
            val inList = myList.any { it.titleId == detail.id || it.id == detail.id }
            Box(modifier = Modifier.fillMaxSize().then(backdropBlurModifier)) {
                TitleDetailScreen(
                    title = detail,
                    allTitles = titles,
                    allActresses = actresses,
                    watchHistory = watchHistory,
                    recentSearches = localPrefs.recentSearches,
                    initialSeasonNumber = selectedDetailSeason,
                    highlightedEpisodeNumber = selectedDetailEpisode,
                    isSavedInMyList = inList,
                    onBack = {
                        selectedDetailTitle = null
                        selectedDetailSeason = null
                        selectedDetailEpisode = null
                    },
                    onWatchNow = { item, ep ->
                        val url = ep?.streamUrl?.ifBlank { ep.backupStreamUrl }?.ifBlank { item.streamUrl }
                            ?: item.streamUrl
                        if (url.isNotBlank()) {
                            val playbackItem = if (ep != null) {
                                val epBackups = buildList {
                                    if (ep.backupStreamUrl.isNotBlank() && ep.backupStreamUrl != url) {
                                        add(ep.backupStreamUrl)
                                    }
                                    if (item.streamUrl.isNotBlank() && item.streamUrl != url) {
                                        add(item.streamUrl)
                                    }
                                    item.backupStreamUrls.forEach { b ->
                                        if (b.isNotBlank() && b != url) add(b)
                                    }
                                }.distinct()
                                item.copy(streamUrl = url, backupStreamUrls = epBackups)
                            } else {
                                item
                            }
                            requestPlayWithSessionGate(
                                PlaybackRequest(
                                    id = if (ep != null) "${item.id}_s${ep.season}e${ep.number}" else item.id,
                                    title = item.title,
                                    subtitle = if (ep != null) "S${ep.season} E${ep.number} • ${ep.title}" else "${item.language} • ${item.qualityBadge}",
                                    streamUrl = url,
                                    liveStream = false,
                                    artworkUrl = item.posterUrl,
                                    catalogTitle = playbackItem,
                                    languageLinks = playbackItem.languageLinks
                                )
                            )
                        } else {
                            Toast.makeText(context, "Stream URL not available yet", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onToggleMyList = { viewModel.toggleMyList(it) },
                    onSubmitBrokenLinkReport = { reportedTitle, failedUrl, description ->
                        viewModel.submitBrokenLinkReport(reportedTitle, failedUrl, description)
                    },
                    onActressClicked = { actress ->
                        selectedDetailTitle = null
                        viewModel.selectActressFilter(actress)
                        viewModel.selectHomeChip("All Languages")
                        viewModel.selectNetworkFilter(null)
                        currentTab = SanFlixTab.EXPLORE
                    },
                    onRelatedTitleClicked = { requestOpenTitleWithSessionGate(it) },
                    onResolveTrailer = { item -> viewModel.resolveTrailerForTitle(item) },
                    onAiMagicClicked = { focused ->
                        aiMagicViewModel.openForTitle(
                            title = focused,
                            catalogTitles = visibleTitles,
                            liveChannels = liveChannels
                        )
                    }
                )
            }
        } else {
            if (currentTab != SanFlixTab.HOME && pendingUnlockAction == null) {
                BackHandler {
                    currentTab = SanFlixTab.HOME
                }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize().then(backdropBlurModifier),
                containerColor = Color.Black,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!useNavigationRail) {
                Surface(
                    color = Color(0xFF000000).copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFF27272A).copy(alpha = 0.6f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SanFlixTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                val tintColor = if (selected) Color(0xFFEF4444) else Color(0xFF71717A)
                                Column(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { currentTab = tab }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("nav_tab_${tab.name.lowercase()}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = tintColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        color = tintColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useNavigationRail) {
                NavigationRail(containerColor = Color(0xFF0A0A0D)) {
                    SanFlixTab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (currentTab) {
                    SanFlixTab.HOME -> HomeScreen(
                        titles = visibleTitles,
                        liveChannels = visibleLiveChannels,
                        actresses = actresses,
                        popularNetworks = popularNetworks,
                        continueWatching = continueWatching,
                        myList = myList,
                        recentSearches = localPrefs.recentSearches,
                        recentInterestTags = localPrefs.recentInterestTags,
                        isLoading = !isCatalogLoaded && visibleTitles.isEmpty(),
                        isLiteMode = localPrefs.dataSaverEnabled,
                        isKidsMode = localPrefs.kidsModeEnabled,
                        savedAdultPin = localPrefs.adultHubPin,
                        hasUnreadAlerts = hasUnreadAlerts,
                        onSaveAdultPin = { pin -> viewModel.setAdultHubPin(pin) },
                        onRecordSearch = { q -> viewModel.recordSearchQuery(q) },
                        onClearRecentSearches = { viewModel.clearRecentSearches() },
                        onTitleClicked = { requestOpenTitleWithSessionGate(it) },
                        onToggleMyList = { viewModel.toggleMyList(it) },
                        onLiveChannelClicked = { ch ->
                            if (ch.streamUrl.isNotBlank()) {
                                requestPlayWithSessionGate(
                                    PlaybackRequest(
                                        id = ch.id,
                                        title = ch.name,
                                        subtitle = ch.currentProgram,
                                        streamUrl = ch.streamUrl,
                                        liveStream = true,
                                        artworkUrl = ch.logoUrl
                                    )
                                )
                            } else {
                                Toast.makeText(context, "Live stream URL not available yet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onNotificationsClicked = {
                            viewModel.markAllAlertsRead()
                            showHomeAlertsSheet = true
                        },
                        onResumeLatestClicked = {
                            val latestHistory = continueWatching.firstOrNull()
                            val matched = latestHistory?.let { entry ->
                                visibleTitles.firstOrNull { it.id == entry.titleId }
                            } ?: visibleTitles.firstOrNull()
                            if (matched != null && matched.streamUrl.isNotBlank()) {
                                requestPlayWithSessionGate(
                                    PlaybackRequest(
                                        id = matched.id,
                                        title = matched.title,
                                        subtitle = latestHistory?.episodeLabel?.ifBlank { matched.qualityBadge }
                                            ?: "${matched.language} • ${matched.qualityBadge}",
                                        streamUrl = matched.streamUrl,
                                        liveStream = false,
                                        startPositionMs = latestHistory?.positionMs ?: 0L,
                                        artworkUrl = matched.posterUrl,
                                        catalogTitle = matched,
                                        languageLinks = matched.languageLinks
                                    )
                                )
                            } else if (matched != null) {
                                requestOpenTitleWithSessionGate(matched)
                            } else {
                                Toast.makeText(context, "Tap any title to start watching", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onAiMagicClicked = { query ->
                            aiMagicViewModel.openForDiscovery(
                                initialQuery = query,
                                catalogTitles = visibleTitles,
                                liveChannels = visibleLiveChannels
                            )
                        }
                    )

                    SanFlixTab.EXPLORE -> ExploreScreen(
                        titles = visibleTitles,
                        popularNetworks = popularNetworks,
                        searchQuery = searchQuery,
                        selectedChip = selectedHomeChip,
                        selectedNetwork = selectedNetwork,
                        selectedActress = selectedActress,
                        recentSearches = localPrefs.recentSearches,
                        recentInterestTags = localPrefs.recentInterestTags,
                        watchHistory = watchHistory,
                        myList = myList,
                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                        onRecordSearch = { q -> viewModel.recordSearchQuery(q) },
                        onClearRecentSearches = { viewModel.clearRecentSearches() },
                        onChipSelected = { viewModel.selectHomeChip(it) },
                        onNetworkSelected = { viewModel.selectNetworkFilter(it) },
                        onClearActressFilter = { viewModel.selectActressFilter(null) },
                        onClearAllFilters = { viewModel.clearExploreFilters() },
                        onTitleClicked = { requestOpenTitleWithSessionGate(it) },
                        onAiMagicClicked = { query ->
                            aiMagicViewModel.openForDiscovery(
                                initialQuery = query,
                                catalogTitles = visibleTitles,
                                liveChannels = visibleLiveChannels
                            )
                        }
                    )

                    SanFlixTab.LIVE_TV -> LiveTvScreen(
                        channels = visibleLiveChannels,
                        onChannelClicked = { ch ->
                            if (ch.streamUrl.isNotBlank()) {
                                requestPlayWithSessionGate(
                                    PlaybackRequest(
                                        id = ch.id,
                                        title = ch.name,
                                        subtitle = ch.currentProgram,
                                        streamUrl = ch.streamUrl,
                                        liveStream = true,
                                        artworkUrl = ch.logoUrl
                                    )
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "${ch.name}: Stream URL not added yet — add .m3u8 in Admin Studio",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )

                    SanFlixTab.MY_LIST -> MyListScreen(
                        myList = myList,
                        watchHistory = watchHistory,
                        allTitles = titles,
                        isSignedIn = viewModel.isSignedIn,
                        onOpenTitle = { requestOpenTitleWithSessionGate(it) },
                        onPlayTitle = { title, pos ->
                            if (title.streamUrl.isNotBlank()) {
                                requestPlayWithSessionGate(
                                    PlaybackRequest(
                                        id = title.id,
                                        title = title.title,
                                        subtitle = if (pos > 0L) "Resuming • ${title.qualityBadge}" else "${title.language} • ${title.qualityBadge}",
                                        streamUrl = title.streamUrl,
                                        liveStream = false,
                                        startPositionMs = pos,
                                        artworkUrl = title.posterUrl,
                                        catalogTitle = title,
                                        languageLinks = title.languageLinks
                                    )
                                )
                            } else {
                                Toast.makeText(context, "Stream URL not available yet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRemoveFromMyList = { viewModel.toggleMyList(it) },
                        onExploreCatalog = { currentTab = SanFlixTab.EXPLORE }
                    )

                    SanFlixTab.PROFILE -> ProfileScreen(
                        displayName = effectiveUserDisplayName.ifBlank { userDisplayName },
                        email = userEmail,
                        myListCount = myList.size,
                        watchHistoryCount = watchHistory.size,
                        liveChannelsCount = liveChannels.size,
                        appUpdateConfig = appUpdateConfig,
                        supportConfig = supportConfig,
                        localPrefs = localPrefs,
                        isSignedIn = viewModel.isSignedIn,
                        openUpdateSheetTrigger = openProfileUpdateSheet,
                        onConsumeUpdateSheetTrigger = { openProfileUpdateSheet = false },
                        onToggleLiteMode = { enabled -> viewModel.setDataSaverEnabled(enabled) },
                        onToggleKidsMode = { enabled -> viewModel.setKidsModeEnabled(enabled) },
                        onSaveKidsPin = { pin -> viewModel.setKidsModePin(pin) },
                        onOpenNotificationSettings = { showHomeAlertsSheet = true },
                        onActivateAiPass = { viewModel.grant24HourEnhancePass() },
                        onClearCache = { viewModel.clearAppCache(context, silent = true) },
                        onOpenMyList = { currentTab = SanFlixTab.MY_LIST },
                        onOpenLiveTv = { currentTab = SanFlixTab.LIVE_TV },
                        onSignInWithGoogle = {
                            val act = context.findActivity()
                            if (act != null) {
                                scope.launch {
                                    onGoogleSignInClicked(act, credentialManager).fold(
                                        onSuccess = {
                                            onAuthStateRefreshed()
                                            Toast.makeText(
                                                context,
                                                "Signed in with Google • Watchlist Synced",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onFailure = { err ->
                                            Toast.makeText(
                                                context,
                                                err.message ?: "Sign-in cancelled",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    )
                                }
                            }
                        },
                        onSignInWithGoogleWeb = {
                            val act = context.findActivity()
                            if (act != null) {
                                scope.launch {
                                    signInWithGoogleWebOAuth(act).fold(
                                        onSuccess = { signedInUser ->
                                            onAuthStateRefreshed()
                                            val email = signedInUser.resolveEffectiveEmail()
                                            Toast.makeText(
                                                context,
                                                "Signed in as ${email ?: signedInUser.displayName ?: "Member"}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onFailure = { err ->
                                            Toast.makeText(
                                                context,
                                                err.message ?: "Google Web Login failed",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    )
                                }
                            }
                        },
                        onSignOut = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = { onAuthStateRefreshed() }
                            )
                        },
                        onDeleteAccountData = { cb ->
                            viewModel.deleteMyAccountData(cb)
                        },
                        onUnlockAdminStudio = { onSetAdminStudioOpen(true) }
                    )
                }
            }
        }
            }
        }

        // Draggable Floating In-App PiP (Mini-Player inside SanFlix while browsing)
        if (activeRequest != null && playbackController.isMiniPlayer && !isInPipMode) {
            InAppMiniPlayerOverlay(
                controller = playbackController,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Floating One-Time Session Unlock Modal (with deep vignette over blurred background grid)
        val pendingAction = pendingUnlockAction
        if (pendingAction != null) {
            OneTimeSessionUnlockModal(
                targetContentTitle = pendingAction.displayTitle,
                adminAdsConfig = adminAdsConfig,
                onUnlocked = {
                    val actionToLaunch = pendingAction
                    pendingUnlockAction = null
                    viewModel.markSessionUnlocked()
                    showUnlockedToast = true
                    when (actionToLaunch) {
                        is PendingUnlockAction.PlayStream -> {
                            startPlaybackNow(actionToLaunch.request)
                        }
                        is PendingUnlockAction.OpenTitleAndPlay -> {
                            val title = actionToLaunch.title
                            selectedDetailTitle = title
                            val firstEp = title.episodes.firstOrNull { it.streamUrl.isNotBlank() }
                            val directUrl = firstEp?.streamUrl?.ifBlank { title.streamUrl } ?: title.streamUrl
                            if (directUrl.isNotBlank()) {
                                startPlaybackNow(
                                    PlaybackRequest(
                                        id = if (firstEp != null) "${title.id}_s${firstEp.season}e${firstEp.number}" else title.id,
                                        title = title.title,
                                        subtitle = if (firstEp != null) {
                                            "S${firstEp.season} E${firstEp.number} • ${firstEp.title}"
                                        } else {
                                            "${title.language} • ${title.qualityBadge}"
                                        },
                                        streamUrl = directUrl,
                                        liveStream = false,
                                        artworkUrl = title.posterUrl,
                                        catalogTitle = title,
                                        languageLinks = title.languageLinks
                                    )
                                )
                            }
                        }
                    }
                },
                onDismiss = { pendingUnlockAction = null }
            )
        }

        // Green Checkmark Toast ("Unlocked! Enjoy Ad-Free Streaming")
        SessionUnlockedToastBanner(
            visible = showUnlockedToast,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Blocked Account Guard (enforced immediately if Admin blocks this account)
        if (isCurrentUserBlocked && viewModel.isSignedIn && !viewModel.isAdminUser) {
            LaunchedEffect(Unit) {
                playbackController.stopAndClose()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .clickable(enabled = false) {}
                    .padding(24.dp)
                    .testTag("blocked_user_guard_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF141418),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Account Access Restricted",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFEF4444)
                        )
                        Text(
                            text = "Your account has been suspended by the SanFlix-Pro administrator. Sign out to continue as a guest or switch accounts.",
                            fontSize = 13.sp,
                            color = Color(0xFFD4D4D8)
                        )
                        Surface(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = { onAuthStateRefreshed() }
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEF4444),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("blocked_user_sign_out_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign Out",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHomeAlertsSheet) {
        HomeAlertsBottomSheet(
            notifications = notifications,
            pushEnabled = localPrefs.pushNotificationsEnabled,
            notifyNewMovies = localPrefs.notifyNewMovies,
            notifySeriesAndEpisodes = localPrefs.notifySeriesAndEpisodes,
            notifyLiveTvUpdates = localPrefs.notifyLiveTvUpdates,
            notifyAppUpdates = localPrefs.notifyAppUpdates,
            onTogglePush = { enabled -> viewModel.setPushNotificationsEnabled(enabled) },
            onToggleNewMovies = { enabled -> viewModel.setNotifyNewMovies(enabled) },
            onToggleSeriesAndEpisodes = { enabled -> viewModel.setNotifySeriesAndEpisodes(enabled) },
            onToggleLiveTvUpdates = { enabled -> viewModel.setNotifyLiveTvUpdates(enabled) },
            onToggleAppUpdates = { enabled -> viewModel.setNotifyAppUpdates(enabled) },
            onNotificationClicked = { alert ->
                val resolvedType = ContentPublishNotificationEngine.resolveDeepLinkType(alert.category)
                when {
                    resolvedType == SanFlixNotificationConstants.TYPE_APP_UPDATE -> {
                        currentTab = SanFlixTab.PROFILE
                        openProfileUpdateSheet = true
                    }
                    resolvedType == SanFlixNotificationConstants.TYPE_LIVE_TV -> {
                        val ch = liveChannels.firstOrNull { it.id == alert.targetId }
                        if (ch != null && ch.streamUrl.isNotBlank()) {
                            requestPlayWithSessionGate(
                                PlaybackRequest(
                                    id = ch.id,
                                    title = ch.name,
                                    subtitle = ch.currentProgram,
                                    streamUrl = ch.streamUrl,
                                    liveStream = true,
                                    artworkUrl = ch.logoUrl
                                )
                            )
                        } else {
                            currentTab = SanFlixTab.LIVE_TV
                        }
                    }
                    else -> {
                        val title = titles.firstOrNull { it.id == alert.targetId }
                        if (title != null) {
                            selectedDetailSeason = alert.seasonNumber.takeIf { it > 0 }
                            selectedDetailEpisode = alert.episodeNumber.takeIf { it > 0 }
                            selectedDetailTitle = title
                            viewModel.recordTitleInterest(title)
                        }
                    }
                }
            },
            onDismiss = { showHomeAlertsSheet = false }
        )
    }

    if (isAiMagicSheetOpen) {
        GeminiAiMagicSheet(
            focusedTitle = aiMagicFocusedTitle,
            messages = aiMagicMessages,
            uiState = aiMagicUiState,
            catalogTitles = visibleTitles,
            onSendPrompt = { prompt ->
                aiMagicViewModel.sendPrompt(
                    prompt = prompt,
                    catalogTitles = visibleTitles,
                    liveChannels = liveChannels
                )
            },
            onRetry = {
                aiMagicViewModel.retryLastPrompt(
                    catalogTitles = visibleTitles,
                    liveChannels = liveChannels
                )
            },
            onClearChat = { aiMagicViewModel.clearConversation() },
            onSelectCatalogTitle = { picked -> requestOpenTitleWithSessionGate(picked) },
            onDismiss = { aiMagicViewModel.dismissSheet() }
        )
    }

    if (showNotificationPermissionDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        SanFlixNotificationPermissionDialog(
            onAllowClick = {
                showNotificationPermissionDialog = false
                viewModel.markNotificationPermissionPrompted()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDismissClick = {
                showNotificationPermissionDialog = false
                viewModel.markNotificationPermissionPrompted()
            }
        )
    }
}
