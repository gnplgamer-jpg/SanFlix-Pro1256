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

    private fun resolveEnvGameId(): String {
        val raw = BuildConfig.UNITY_GAME_ID.trim()
        return if (raw.isBlank() || raw.contains("PLACEHOLDER", ignoreCase = true)) "" else raw
    }

    private fun resolveEnvRewardedId(): String {
        val raw = BuildConfig.UNITY_REWARDED_ID.trim()
        return if (raw.isBlank() || raw.contains("PLACEHOLDER", ignoreCase = true)) {
            UnityAdsUiStatus.DEFAULT_REWARDED_PLACEMENT
        } else {
            raw
        }
    }

    private fun resolveEnvInterstitialId(): String {
        val raw = BuildConfig.UNITY_INTERSTITIAL_ID.trim()
        return if (raw.isBlank() || raw.contains("PLACEHOLDER", ignoreCase = true)) {
            UnityAdsUiStatus.DEFAULT_INTERSTITIAL_PLACEMENT
        } else {
            raw
        }
    }

    private fun resolveEffectiveGameId(config: AdminAdsConfig): String {
        val remote = config.unityGameId.trim()
        val env = resolveEnvGameId()
        return remote.ifBlank { env }.ifBlank { UnityAdsUiStatus.DEFAULT_TEST_GAME_ID }
    }

    private fun resolveRewardedPlacement(config: AdminAdsConfig): String {
        return config.rewardedPlacementId.trim().ifBlank { resolveEnvRewardedId() }
    }

    private fun resolveInterstitialPlacement(config: AdminAdsConfig): String {
        return config.interstitialPlacementId.trim().ifBlank { resolveEnvInterstitialId() }
    }

    fun shouldShowDailyInterstitial(lastShownTimestampMs: Long): Boolean {
        val now = System.currentTimeMillis()
        return lastShownTimestampMs <= 0L || (now - lastShownTimestampMs) >= ONE_DAY_MS
    }

    fun syncAndInitialize(
        context: Context,
        config: AdminAdsConfig = AdminAdsConfig(),
        forceInitialize: Boolean = false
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
            return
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
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Unity Ads init throwable: ${t.message}")
            _status.value = _status.value.copy(
                initialized = false,
                statusMessage = "Unity Ads standby: ${t.message ?: "SDK unavailable"}"
            )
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
        if (!UnityAds.isInitialized) {
            syncAndInitialize(activity.applicationContext, config, forceInitialize = true)
        }

        val safeFinish: (Boolean) -> Unit = { shown -> runOnMain { onFinished(shown) } }
        try {
            UnityAds.load(
                placement,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        val target = placementId ?: placement
                        runOnMain {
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
                        Log.w(TAG, "Daily interstitial load notice: $error - $message")
                        safeFinish(false)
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
        if (!UnityAds.isInitialized) {
            syncAndInitialize(activity.applicationContext, config, forceInitialize = true)
        }

        try {
            UnityAds.load(
                effectivePlacement,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        val targetPlacement = placementId ?: effectivePlacement
                        runOnMain {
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
                        Log.w(TAG, "Unity Ads load failed: $error - $message")
                        runOnMain {
                            onAdError(
                                "Rewarded ad is warming up (${message ?: error?.name ?: "try again"}). Please tap again in a moment."
                            )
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
