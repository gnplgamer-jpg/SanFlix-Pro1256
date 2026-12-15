package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AdminAdsConfig
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UnityAdsUiStatus(
    val initialized: Boolean = false,
    val testMode: Boolean = true,
    val activeGameId: String = DEFAULT_TEST_GAME_ID,
    val rewardedPlacementId: String = DEFAULT_REWARDED_PLACEMENT,
    val interstitialPlacementId: String = DEFAULT_INTERSTITIAL_PLACEMENT,
    val statusMessage: String = "Unity Ads initialized in safe Test Mode (Real Ads OFF)"
) {
    companion object {
        const val DEFAULT_TEST_GAME_ID = "14851"
        const val DEFAULT_REWARDED_PLACEMENT = "Rewarded_Android"
        const val DEFAULT_INTERSTITIAL_PLACEMENT = "Interstitial_Android"
    }
}

object UnityRewardedAdManager {

    private const val TAG = "SanFlixUnityAds"
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    private val _status = MutableStateFlow(UnityAdsUiStatus())
    val status: StateFlow<UnityAdsUiStatus> = _status.asStateFlow()

    private var lastInitializedKey: String? = null
    private val pendingInitCallbacks = mutableListOf<(Boolean) -> Unit>()
    private var isInitializing = false

    private fun resolveEnvGameId(): String {
        val raw = BuildConfig.UNITY_GAME_ID.trim()
        return if (raw.isBlank() || raw.contains("PLACEHOLDER", ignoreCase = true)) "" else raw
    }

    /**
     * Guards against accidentally passing a numeric Unity Game ID (e.g. "5996901") as a
     * Placement / Ad Unit ID, which causes Unity Ads SDK error:
     * "Load invocation failed: No placement configured for id: 5996901".
     */
    fun sanitizePlacementId(
        raw: String,
        effectiveGameId: String,
        defaultPlacement: String
    ): String {
        val clean = raw.trim()
        if (clean.isBlank() || clean.contains("PLACEHOLDER", ignoreCase = true)) {
            return defaultPlacement
        }
        val matchesGameId = effectiveGameId.isNotBlank() && clean.equals(effectiveGameId, ignoreCase = true)
        val isNumericOnly = clean.all { it.isDigit() }
        if (matchesGameId || isNumericOnly) {
            Log.w(
                TAG,
                "Invalid Unity placement '$clean' (looks like Game ID); falling back to '$defaultPlacement'"
            )
            return defaultPlacement
        }
        return clean
    }

    private fun resolveEnvRewardedId(effectiveGameId: String): String {
        return sanitizePlacementId(
            raw = BuildConfig.UNITY_REWARDED_ID,
            effectiveGameId = effectiveGameId,
            defaultPlacement = UnityAdsUiStatus.DEFAULT_REWARDED_PLACEMENT
        )
    }

    private fun resolveEnvInterstitialId(effectiveGameId: String): String {
        return sanitizePlacementId(
            raw = BuildConfig.UNITY_INTERSTITIAL_ID,
            effectiveGameId = effectiveGameId,
            defaultPlacement = UnityAdsUiStatus.DEFAULT_INTERSTITIAL_PLACEMENT
        )
    }

    private fun resolveEffectiveGameId(config: AdminAdsConfig): String {
        val remote = config.unityGameId.trim()
        val env = resolveEnvGameId()
        return remote.ifBlank { env }.ifBlank { UnityAdsUiStatus.DEFAULT_TEST_GAME_ID }
    }

    private fun resolveRewardedPlacement(config: AdminAdsConfig): String {
        val gameId = resolveEffectiveGameId(config)
        val envFallback = resolveEnvRewardedId(gameId)
        val candidate = config.rewardedPlacementId.trim()
        return if (candidate.isBlank()) {
            envFallback
        } else {
            sanitizePlacementId(candidate, gameId, envFallback)
        }
    }

    private fun resolveInterstitialPlacement(config: AdminAdsConfig): String {
        val gameId = resolveEffectiveGameId(config)
        val envFallback = resolveEnvInterstitialId(gameId)
        val candidate = config.interstitialPlacementId.trim()
        return if (candidate.isBlank()) {
            envFallback
        } else {
            sanitizePlacementId(candidate, gameId, envFallback)
        }
    }

    fun shouldShowDailyInterstitial(lastShownTimestampMs: Long): Boolean {
        val now = System.currentTimeMillis()
        return lastShownTimestampMs <= 0L || (now - lastShownTimestampMs) >= ONE_DAY_MS
    }

    private fun dispatchInitCallbacks(success: Boolean) {
        val callbacks = synchronized(pendingInitCallbacks) {
            isInitializing = false
            val copy = pendingInitCallbacks.toList()
            pendingInitCallbacks.clear()
            copy
        }
        runOnMain {
            callbacks.forEach { cb ->
                try {
                    cb(success)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun syncAndInitialize(
        context: Context,
        config: AdminAdsConfig = AdminAdsConfig(),
        forceInitialize: Boolean = false,
        onInitFinished: ((Boolean) -> Unit)? = null
    ) {
        val effectiveGameId = resolveEffectiveGameId(config)
        val effectiveRewarded = resolveRewardedPlacement(config)
        val effectiveInterstitial = resolveInterstitialPlacement(config)

        // Safe Test Mode by default unless Firebase admin_config/ads explicitly enables enable_real_ads = true
        // AND a real non-placeholder Unity Game ID is configured via Secrets or Firebase.
        val hasRealGameId = config.unityGameId.isNotBlank() || resolveEnvGameId().isNotBlank()
        val testMode = !config.enableRealAds || !hasRealGameId
        val key = "$effectiveGameId|$effectiveRewarded|$effectiveInterstitial|$testMode"

        val alreadyInitialized = try {
            UnityAds.isInitialized
        } catch (_: Throwable) {
            false
        }

        if (lastInitializedKey == key && alreadyInitialized) {
            onInitFinished?.let { cb -> runOnMain { cb(true) } }
            return
        }

        _status.value = UnityAdsUiStatus(
            initialized = alreadyInitialized,
            testMode = testMode,
            activeGameId = effectiveGameId,
            rewardedPlacementId = effectiveRewarded,
            interstitialPlacementId = effectiveInterstitial,
            statusMessage = if (testMode) {
                "Safe Test Mode active (enable_real_ads=false)"
            } else {
                "Live Unity Ads active"
            }
        )

        // Avoid eager Unity Ads SDK startup (and Android AdServices MEASUREMENT_SERVICE binding)
        // until real ads are enabled or an ad is explicitly requested by the user.
        if (testMode && !forceInitialize) {
            onInitFinished?.let { cb -> runOnMain { cb(false) } }
            return
        }

        if (alreadyInitialized) {
            lastInitializedKey = key
            onInitFinished?.let { cb -> runOnMain { cb(true) } }
            return
        }

        synchronized(pendingInitCallbacks) {
            if (onInitFinished != null) {
                pendingInitCallbacks.add(onInitFinished)
            }
            if (isInitializing) {
                return
            }
            isInitializing = true
        }

        lastInitializedKey = key

        try {
            UnityAds.initialize(
                context.applicationContext,
                effectiveGameId,
                testMode,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        Log.i(TAG, "Unity Ads initialized (testMode=$testMode, gameId=$effectiveGameId)")
                        _status.value = _status.value.copy(
                            initialized = true,
                            statusMessage = if (testMode) "Ready in safe Test Mode" else "Ready for Live Ads"
                        )
                        dispatchInitCallbacks(true)
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Unity Ads init notice: $error - $message")
                        _status.value = _status.value.copy(
                            initialized = false,
                            statusMessage = "Unity Ads standby (${message ?: error?.name ?: "offline"})"
                        )
                        dispatchInitCallbacks(false)
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Unity Ads init throwable: ${t.message}")
            _status.value = _status.value.copy(
                initialized = false,
                statusMessage = "Unity Ads standby: ${t.message ?: "SDK unavailable"}"
            )
            dispatchInitCallbacks(false)
        }
    }

    /**
     * Rule A (Daily 1-Ad): Plays 1 short Unity Interstitial Ad once every 24 hours on first playback.
     * Gracefully resumes playback if the SDK is offline or warming up.
     */
    fun showDailyInterstitialAd(
        activity: Activity,
        config: AdminAdsConfig,
        onFinished: (adWasShown: Boolean) -> Unit
    ) {
        val placement = resolveInterstitialPlacement(config)
        val safeFinish: (Boolean) -> Unit = { shown -> runOnMain { onFinished(shown) } }
        val isReady = try {
            UnityAds.isInitialized
        } catch (_: Throwable) {
            false
        }
        if (!isReady) {
            syncAndInitialize(
                context = activity.applicationContext,
                config = config,
                forceInitialize = true,
                onInitFinished = { ok ->
                    if (ok && !activity.isFinishing && !activity.isDestroyed) {
                        loadAndShowInterstitial(activity, placement, allowDefaultFallback = true, safeFinish = safeFinish)
                    } else {
                        safeFinish(false)
                    }
                }
            )
            return
        }
        loadAndShowInterstitial(activity, placement, allowDefaultFallback = true, safeFinish = safeFinish)
    }

    private fun loadAndShowInterstitial(
        activity: Activity,
        placement: String,
        allowDefaultFallback: Boolean,
        safeFinish: (Boolean) -> Unit
    ) {
        try {
            UnityAds.load(
                placement,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        val target = placementId ?: placement
                        runOnMain {
                            if (activity.isFinishing || activity.isDestroyed) {
                                safeFinish(false)
                                return@runOnMain
                            }
                            try {
                                UnityAds.show(
                                    activity,
                                    target,
                                    UnityAdsShowOptions(),
                                    object : IUnityAdsShowListener {
                                        override fun onUnityAdsShowFailure(
                                            placementId: String?,
                                            error: UnityAds.UnityAdsShowError?,
                                            message: String?
                                        ) {
                                            Log.w(TAG, "Daily interstitial show failure: $error - $message")
                                            safeFinish(false)
                                        }

                                        override fun onUnityAdsShowStart(placementId: String?) {
                                            Log.i(TAG, "Daily interstitial ad started: $placementId")
                                        }

                                        override fun onUnityAdsShowClick(placementId: String?) = Unit

                                        override fun onUnityAdsShowComplete(
                                            placementId: String?,
                                            state: UnityAds.UnityAdsShowCompletionState?
                                        ) {
                                            safeFinish(true)
                                        }
                                    }
                                )
                            } catch (e: Exception) {
                                Log.w(TAG, "Daily interstitial show exception: ${e.message}")
                                safeFinish(false)
                            }
                        }
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Daily interstitial load notice ($placement): $error - $message")
                        val fallback = UnityAdsUiStatus.DEFAULT_INTERSTITIAL_PLACEMENT
                        val missingPlacement = message?.contains("No placement", ignoreCase = true) == true ||
                            error == UnityAds.UnityAdsLoadError.INVALID_ARGUMENT
                        if (allowDefaultFallback && missingPlacement && !placement.equals(fallback, ignoreCase = true)) {
                            loadAndShowInterstitial(activity, fallback, allowDefaultFallback = false, safeFinish = safeFinish)
                        } else {
                            safeFinish(false)
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Daily interstitial exception: ${e.message}")
            safeFinish(false)
        }
    }

    /**
     * Rule B (Per-Movie Ultra Boost HDR): Plays 1 Unity Rewarded Ad to unlock real-time HDR + Audio Boost for that movie.
     */
    fun showRewardedAd(
        activity: Activity,
        config: AdminAdsConfig,
        onRewardEarned: () -> Unit,
        onAdDismissed: () -> Unit,
        onAdError: (String) -> Unit
    ) {
        val effectivePlacement = resolveRewardedPlacement(config)
        val isReady = try {
            UnityAds.isInitialized
        } catch (_: Throwable) {
            false
        }
        if (!isReady) {
            syncAndInitialize(
                context = activity.applicationContext,
                config = config,
                forceInitialize = true,
                onInitFinished = { ok ->
                    if (ok && !activity.isFinishing && !activity.isDestroyed) {
                        loadAndShowRewarded(
                            activity = activity,
                            placement = effectivePlacement,
                            allowDefaultFallback = true,
                            onRewardEarned = onRewardEarned,
                            onAdDismissed = onAdDismissed,
                            onAdError = onAdError
                        )
                    } else {
                        runOnMain { onAdError("Rewarded ad is warming up. Please tap again in a moment.") }
                    }
                }
            )
            return
        }

        loadAndShowRewarded(
            activity = activity,
            placement = effectivePlacement,
            allowDefaultFallback = true,
            onRewardEarned = onRewardEarned,
            onAdDismissed = onAdDismissed,
            onAdError = onAdError
        )
    }

    private fun loadAndShowRewarded(
        activity: Activity,
        placement: String,
        allowDefaultFallback: Boolean,
        onRewardEarned: () -> Unit,
        onAdDismissed: () -> Unit,
        onAdError: (String) -> Unit
    ) {
        try {
            UnityAds.load(
                placement,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        val targetPlacement = placementId ?: placement
                        runOnMain {
                            if (activity.isFinishing || activity.isDestroyed) {
                                onAdDismissed()
                                return@runOnMain
                            }
                            try {
                                UnityAds.show(
                                    activity,
                                    targetPlacement,
                                    UnityAdsShowOptions(),
                                    object : IUnityAdsShowListener {
                                        override fun onUnityAdsShowFailure(
                                            placementId: String?,
                                            error: UnityAds.UnityAdsShowError?,
                                            message: String?
                                        ) {
                                            Log.w(TAG, "Unity Ads show failed: $error - $message")
                                            runOnMain { onAdError("Rewarded ad couldn't start right now. Please try again.") }
                                        }

                                        override fun onUnityAdsShowStart(placementId: String?) {
                                            Log.i(TAG, "Unity Ads rewarded video started: $placementId")
                                        }

                                        override fun onUnityAdsShowClick(placementId: String?) = Unit

                                        override fun onUnityAdsShowComplete(
                                            placementId: String?,
                                            state: UnityAds.UnityAdsShowCompletionState?
                                        ) {
                                            runOnMain {
                                                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                                    onRewardEarned()
                                                } else {
                                                    onAdDismissed()
                                                }
                                            }
                                        }
                                    }
                                )
                            } catch (e: Exception) {
                                Log.e(TAG, "Unity Ads show error", e)
                                runOnMain { onAdError("Unable to display rewarded video right now.") }
                            }
                        }
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Unity Ads load failed ($placement): $error - $message")
                        val fallback = UnityAdsUiStatus.DEFAULT_REWARDED_PLACEMENT
                        val missingPlacement = message?.contains("No placement", ignoreCase = true) == true ||
                            error == UnityAds.UnityAdsLoadError.INVALID_ARGUMENT
                        if (allowDefaultFallback && missingPlacement && !placement.equals(fallback, ignoreCase = true)) {
                            loadAndShowRewarded(
                                activity = activity,
                                placement = fallback,
                                allowDefaultFallback = false,
                                onRewardEarned = onRewardEarned,
                                onAdDismissed = onAdDismissed,
                                onAdError = onAdError
                            )
                        } else {
                            runOnMain {
                                onAdError(
                                    "Rewarded ad is warming up (${message ?: error?.name ?: "try again"}). Please tap again in a moment."
                                )
                            }
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unity Ads show error", e)
            runOnMain { onAdError("Unable to load rewarded video right now. Please check your connection.") }
        }
    }
}
