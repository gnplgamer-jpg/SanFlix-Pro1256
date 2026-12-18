package com.example.ui.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.ads.UnityRewardedAdManager
import com.example.auth.findActivity
import com.example.data.local.LocalAppPreferences
import com.example.data.model.AdminAdsConfig
import com.example.data.model.PlaybackRequest
import com.example.ui.components.LiveDotBadge
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private val PlayerCrimson = Color(0xFFE50914)
private val PlayerCrimsonBright = Color(0xFFFF3B47)
private val PlayerAmber = Color(0xFFF59E0B)
private val PlayerSheetBg = Color(0xFF111116)

private enum class PlayerSheetType {
    NONE, SERVERS, QUALITY, SPEED, TRACKS, SCREEN_MODE, ULTRA_BOOST_UNLOCK, CAST, SLEEP_TIMER, PIP_CHOICE
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: PlaybackRequest,
    controller: SanFlixPlaybackController,
    localPrefs: LocalAppPreferences,
    adminAdsConfig: AdminAdsConfig,
    isUltraBoostUnlockedForMovie: Boolean,
    isInPipMode: Boolean,
    onRecordDailyInterstitialShown: () -> Unit,
    onUnlockUltraBoostForMovie: (String) -> Unit,
    onMinimizeToInAppPip: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    val restoreSystemChrome: () -> Unit = {
        try {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        } catch (_: Exception) {
        }
    }

    val exitPlayer: () -> Unit = {
        restoreSystemChrome()
        onBack()
    }

    val enterInAppPipCleanly: () -> Unit = {
        restoreSystemChrome()
        onMinimizeToInAppPip()
    }

    val launchSystemHomePip: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            try {
                if (controller.isAudioOnlyMode) {
                    controller.setAudioOnlyMode(false)
                }
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            } catch (_: Exception) {
                Toast.makeText(context, "Home Screen PiP unavailable on this device", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Home Screen PiP requires Android 8.0+", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        exitPlayer()
    }

    // Keep screen awake in Video Mode, but allow screen-off naturally in Audio Mode!
    DisposableEffect(activity, controller.isAudioOnlyMode) {
        val win = activity?.window
        try {
            if (win != null) {
                if (controller.isAudioOnlyMode) {
                    win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                    insetsController.show(WindowInsetsCompat.Type.systemBars())
                } else {
                    win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                    insetsController.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    insetsController.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        } catch (_: Exception) {
        }
        onDispose {
            restoreSystemChrome()
        }
    }

    val needsDailyAdInitially = remember(request.id, adminAdsConfig.enableRealAds) {
        adminAdsConfig.enableRealAds &&
            UnityRewardedAdManager.shouldShowDailyInterstitial(localPrefs.lastDailyInterstitialAt)
    }
    var waitingForDailyAd by remember(request.id) { mutableStateOf(needsDailyAdInitially) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.65f
        )
    }
    var adNoticeMessage by remember { mutableStateOf<String?>(null) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    val toggleOrientation: () -> Unit = {
        if (activity != null) {
            try {
                if (isLandscape) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    hudLabel = "Orientation: Vertical (Portrait)"
                } else {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    hudLabel = "Orientation: Horizontal (Full Screen)"
                }
            } catch (_: Exception) {
            }
        }
    }

    val cycleResizeMode: () -> Unit = {
        val next = controller.resizeMode.next()
        controller.resizeMode = next
        hudLabel = "Screen: ${next.title}"
    }

    // Rule A (Daily 1-Ad): Play 1 short Unity Interstitial Ad once every 24 hours on first playback
    LaunchedEffect(request.id) {
        if (waitingForDailyAd) {
            controller.pause()
            if (activity == null) {
                waitingForDailyAd = false
                controller.play()
            } else {
                var completed = false
                UnityRewardedAdManager.showDailyInterstitialAd(
                    activity = activity,
                    config = adminAdsConfig,
                    onFinished = { shown ->
                        if (!completed) {
                            completed = true
                            if (shown) onRecordDailyInterstitialShown()
                            waitingForDailyAd = false
                            controller.play()
                        }
                    }
                )
                delay(4_500L)
                if (!completed) {
                    completed = true
                    waitingForDailyAd = false
                    controller.play()
                }
            }
        }
    }

    // Rule B: Real-time Ultra Boost HDR visual filter on PlayerView
    LaunchedEffect(controller.ultraBoostActive, playerViewRef) {
        playerViewRef?.let { pv ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (controller.ultraBoostActive) {
                    val saturationMatrix = ColorMatrix().apply { setSaturation(1.30f) }
                    val contrast = 1.15f
                    val translate = (-0.5f * contrast + 0.5f) * 255f
                    val contrastMatrix = ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, translate,
                            0f, contrast, 0f, 0f, translate,
                            0f, 0f, contrast, 0f, translate,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    contrastMatrix.preConcat(saturationMatrix)
                    pv.setRenderEffect(
                        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(contrastMatrix))
                    )
                } else {
                    pv.setRenderEffect(null)
                }
            }
        }
    }

    LaunchedEffect(controller.failoverNotice) {
        val notice = controller.failoverNotice
        if (!notice.isNullOrBlank()) {
            hudLabel = notice
            delay(2_600L)
            controller.clearFailoverNotice()
        }
    }
    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(1_800L)
            hudLabel = null
        }
    }
    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(900L)
            seekFeedbackText = null
        }
    }

    // Auto-hide player controls after 4.5s during video playback
    LaunchedEffect(controlsVisible, controller.isPlaying, activeSheet, isLocked, controller.isAudioOnlyMode) {
        if (controlsVisible && controller.isPlaying && activeSheet == PlayerSheetType.NONE && !isLocked && !controller.isAudioOnlyMode) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    val onUltraBoostClicked: () -> Unit = {
        when {
            controller.ultraBoostActive -> {
                controller.setUltraBoost(false)
                Toast.makeText(context, "Ultra Boost HDR Paused", Toast.LENGTH_SHORT).show()
            }
            isUltraBoostUnlockedForMovie -> {
                controller.setUltraBoost(true)
                Toast.makeText(context, "Ultra Boost HDR Enabled", Toast.LENGTH_SHORT).show()
            }
            else -> {
                adNoticeMessage = null
                controller.pause()
                activeSheet = PlayerSheetType.ULTRA_BOOST_UNLOCK
            }
        }
    }

    val exoPlayer = controller.exoPlayer

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_player_screen")
    ) {
        if (controller.isWebEmbedMode && !controller.activeEmbedUrl.isNullOrBlank()) {
            val activeEmbedUrl = controller.activeEmbedUrl!!
            val isYoutubeEmbed = remember(activeEmbedUrl) { isYoutubeWebEmbedUrl(activeEmbedUrl) }
            var webLoading by remember(activeEmbedUrl, controller.embedReloadToken) {
                mutableStateOf(true)
            }
            var webError by remember(activeEmbedUrl, controller.embedReloadToken) {
                mutableStateOf<String?>(null)
            }
            var embedBarExpanded by remember { mutableStateOf(true) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("player_web_embed_container")
            ) {
                if (!isInPipMode && embedBarExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.94f))
                            .statusBarsPadding()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = exitPlayer,
                            modifier = Modifier.testTag("embed_player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit embed player",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${controller.activeServerOption?.label ?: "Server 1"} • Web Embed",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { activeSheet = PlayerSheetType.SERVERS },
                            shape = RoundedCornerShape(10.dp),
                            color = PlayerCrimson.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, PlayerCrimsonBright),
                            modifier = Modifier.testTag("embed_player_servers_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Dns,
                                    contentDescription = "Switch server",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (controller.serverOptions.size > 1) {
                                        "Servers (${controller.serverOptions.size})"
                                    } else {
                                        "Servers"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            onClick = { openWebEmbedExternally(context, activeEmbedUrl) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.testTag("embed_player_open_external_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = if (isYoutubeEmbed) "Open in YouTube" else "Open in Browser",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isYoutubeEmbed) "YouTube" else "Browser",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = { controller.reloadWebEmbed() },
                            modifier = Modifier.testTag("embed_player_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload embed player",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = toggleOrientation,
                            modifier = Modifier.testTag("embed_player_rotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = "Rotate screen",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { embedBarExpanded = false },
                            modifier = Modifier.testTag("embed_player_hide_bar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Hide top bar for full screen",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black)
                ) {
                    WebEmbedVideoView(
                        url = activeEmbedUrl,
                        reloadToken = controller.embedReloadToken,
                        onLoadingChanged = { loading ->
                            webLoading = loading
                            if (loading) webError = null
                        },
                        onError = { msg -> webError = msg },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (webLoading && webError == null) {
                        CircularProgressIndicator(
                            color = PlayerCrimson,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(42.dp)
                        )
                    }

                    if (webError != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PlayerSheetBg.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, PlayerCrimson.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Embed Player Notice",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = webError.orEmpty(),
                                    fontSize = 12.sp,
                                    color = Color(0xFFD4D4D8),
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (controller.serverOptions.size > 1) {
                                        OutlinedButton(
                                            onClick = { activeSheet = PlayerSheetType.SERVERS },
                                            border = BorderStroke(1.dp, PlayerAmber.copy(alpha = 0.7f))
                                        ) {
                                            Text("Switch Server", color = PlayerAmber, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Button(
                                        onClick = { controller.reloadWebEmbed() },
                                        colors = ButtonDefaults.buttonColors(containerColor = PlayerCrimson)
                                    ) {
                                        Text("Reload", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { openWebEmbedExternally(context, activeEmbedUrl) },
                                    border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.65f)),
                                    modifier = Modifier.testTag("embed_error_open_external_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = Color(0xFF93C5FD),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isYoutubeEmbed) "Open in YouTube / Browser" else "Open in Browser",
                                        color = Color(0xFFBFDBFE),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    if (!isInPipMode && !embedBarExpanded) {
                        Surface(
                            onClick = { embedBarExpanded = true },
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 8.dp, end = 10.dp)
                                .testTag("embed_player_show_bar_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Dns,
                                    contentDescription = "Show player controls",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Controls",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        } else if (controller.isAudioOnlyMode && !isInPipMode) {
            AudioOnlyPlayerOverlay(
                request = request,
                controller = controller,
                onSwitchToVideo = { controller.setAudioOnlyMode(false) },
                onOpenSleepTimer = { activeSheet = PlayerSheetType.SLEEP_TIMER },
                onOpenCast = { activeSheet = PlayerSheetType.CAST },
                onEnterInAppMiniPlayer = enterInAppPipCleanly,
                onExitPlayer = exitPlayer
            )
        } else {
            if (exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = controller.resizeMode.exoResizeMode
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            playerViewRef = this
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        if (view.resizeMode != controller.resizeMode.exoResizeMode) {
                            view.resizeMode = controller.resizeMode.exoResizeMode
                        }
                        if (playerViewRef !== view) {
                            playerViewRef = view
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (controller.ultraBoostActive && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color.Transparent, PlayerCrimson.copy(alpha = 0.08f))
                            )
                        )
                )
            }

            // Gesture Detection Layer
            if (!isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isLocked) {
                            detectTapGestures(
                                onTap = { controlsVisible = !controlsVisible },
                                onDoubleTap = { offset ->
                                    if (!isLocked && !request.liveStream) {
                                        val isLeft = offset.x < size.width / 2f
                                        controller.seekBy(if (isLeft) -10_000L else 10_000L)
                                        seekFeedbackText = if (isLeft) "⏪ -10s" else "+10s ⏩"
                                    }
                                }
                            )
                        }
                        .pointerInput(isLocked) {
                            detectVerticalDragGestures { change, dragAmount ->
                                if (isLocked) return@detectVerticalDragGestures
                                val isLeftHalf = change.position.x < size.width / 2f
                                val deltaFraction = (-dragAmount / size.height.coerceAtLeast(1)) * 1.4f
                                if (isLeftHalf) {
                                    brightnessLevel = (brightnessLevel + deltaFraction).coerceIn(0.05f, 1.0f)
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = brightnessLevel
                                        win.attributes = lp
                                    }
                                    hudLabel = "Brightness ${(brightnessLevel * 100).toInt()}%"
                                } else {
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val currentFrac = curVol.toFloat() / maxVol.toFloat()
                                    val nextFrac = (currentFrac + deltaFraction).coerceIn(0f, 1f)
                                    val nextVol = (nextFrac * maxVol).toInt().coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                    hudLabel = "Volume ${(nextFrac * 100).toInt()}%"
                                }
                            }
                        }
                )
            }

            if (controller.playbackError != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PlayerSheetBg.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, PlayerCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp)
                        .testTag("player_error_overlay")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (request.liveStream) "Live Stream Interrupted" else "Playback Error",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            text = controller.playbackError.orEmpty(),
                            fontSize = 12.sp,
                            color = Color(0xFFD4D4D8),
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = exitPlayer,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Text("Back", color = Color.White)
                            }
                            if (controller.serverOptions.size > 1) {
                                OutlinedButton(
                                    onClick = { activeSheet = PlayerSheetType.SERVERS },
                                    border = BorderStroke(1.dp, PlayerAmber.copy(alpha = 0.7f)),
                                    modifier = Modifier.testTag("player_error_switch_server_button")
                                ) {
                                    Text("Servers", color = PlayerAmber, fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = { controller.retryCurrentStream() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PlayerCrimson,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("player_retry_button")
                            ) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (controller.activeServerOption != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { controller.openCurrentServerInWebEmbed() },
                                    border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.65f)),
                                    modifier = Modifier.testTag("player_error_web_embed_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Language,
                                        contentDescription = null,
                                        tint = Color(0xFF93C5FD),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Web Player", color = Color(0xFFBFDBFE), fontWeight = FontWeight.SemiBold)
                                }
                                if (controller.isCodecUnsupportedError) {
                                    OutlinedButton(
                                        onClick = { controller.playActiveServerAudioOnlyFallback() },
                                        border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                                        modifier = Modifier.testTag("player_error_audio_mode_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Headphones,
                                            contentDescription = null,
                                            tint = Color(0xFF6EE7B7),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Audio Mode", color = Color(0xFFA7F3D0), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (controller.isBuffering || waitingForDailyAd) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = PlayerCrimson,
                        modifier = Modifier.size(46.dp)
                    )
                    if (waitingForDailyAd) {
                        Text(
                            text = "Loading daily sponsor preview...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = hudLabel != null && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, PlayerCrimson.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                hudLabel?.startsWith("Brightness") == true -> Icons.Filled.Brightness6
                                hudLabel?.startsWith("Screen") == true -> Icons.Filled.AspectRatio
                                hudLabel?.startsWith("Orientation") == true -> Icons.Filled.ScreenRotation
                                else -> Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = null,
                            tint = PlayerCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = hudLabel ?: "",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = seekFeedbackText != null && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = seekFeedbackText ?: "",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }

            if (isLocked && controlsVisible && !isInPipMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(20.dp)
                        .clickable { isLocked = false }
                        .testTag("player_unlock_button"),
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, PlayerCrimson)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Unlock player controls",
                            tint = PlayerCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tap to Unlock", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.82f),
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                ) {
                    // TOP BAR: Back, Title/Badges, Cast, Audio Mode, Sleep Timer, PiP (In-App + System), Rotate, Lock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = exitPlayer,
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit player",
                                tint = Color.White
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = request.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (request.liveStream) {
                                    LiveDotBadge()
                                }
                            }
                            if (request.subtitle.isNotBlank()) {
                                Text(
                                    text = request.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 3.dp)
                            ) {
                                if (controller.ultraBoostActive) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(PlayerCrimson, PlayerCrimsonBright)
                                                )
                                            )
                                            .testTag("ultra_boost_active_badge")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "ULTRA BOOST",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 9.sp
                                                ),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                if (controller.isSleepTimerActive) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = PlayerAmber.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, PlayerAmber.copy(alpha = 0.65f)),
                                        modifier = Modifier.clickable { activeSheet = PlayerSheetType.SLEEP_TIMER }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bedtime,
                                                contentDescription = null,
                                                tint = PlayerAmber,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = controller.formattedSleepTimer(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = PlayerAmber
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Cast to TV button
                        IconButton(
                            onClick = { activeSheet = PlayerSheetType.CAST },
                            modifier = Modifier.testTag("player_cast_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cast,
                                contentDescription = "Cast to TV",
                                tint = Color.White
                            )
                        }

                        // Audio Mode (Screen-off / Background Audio) button
                        IconButton(
                            onClick = { controller.setAudioOnlyMode(true) },
                            modifier = Modifier.testTag("player_audio_mode_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = "Audio Only Background Mode",
                                tint = Color.White
                            )
                        }

                        // Night Sleep Timer button
                        IconButton(
                            onClick = { activeSheet = PlayerSheetType.SLEEP_TIMER },
                            modifier = Modifier.testTag("player_sleep_timer_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = "Night Sleep Timer",
                                tint = if (controller.isSleepTimerActive) PlayerAmber else Color.White
                            )
                        }

                        // Dual PiP button (In-App Floating PiP + Phone Home Screen PiP)
                        IconButton(
                            onClick = { activeSheet = PlayerSheetType.PIP_CHOICE },
                            modifier = Modifier.testTag("player_pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = "Picture in Picture options",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = toggleOrientation,
                            modifier = Modifier.testTag("player_rotate_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = if (isLandscape) "Switch to Vertical" else "Switch to Horizontal",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { isLocked = true },
                            modifier = Modifier.testTag("player_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = "Lock screen controls",
                                tint = Color.White
                            )
                        }
                    }

                    // CENTER PLAY / PAUSE / SEEK CONTROLS
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        if (!request.liveStream) {
                            IconButton(
                                onClick = { controller.seekBy(-10_000L) },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .testTag("player_replay_10s_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { controller.togglePlayPause() },
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(PlayerCrimson)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        if (!request.liveStream) {
                            IconButton(
                                onClick = { controller.seekBy(10_000L) },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .testTag("player_forward_10s_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    // BOTTOM CONTROLS BAR
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!request.liveStream && controller.durationMs > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatMillis(controller.currentPositionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                Slider(
                                    value = controller.currentPositionMs.toFloat()
                                        .coerceIn(0f, controller.durationMs.toFloat()),
                                    onValueChange = { pos -> controller.seekTo(pos.toLong()) },
                                    valueRange = 0f..controller.durationMs.toFloat().coerceAtLeast(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = PlayerCrimson,
                                        activeTrackColor = PlayerCrimson,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = formatMillis(controller.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing Crimson "✨ Ultra Boost HDR" Button (Rule B)
                            Surface(
                                modifier = Modifier
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(14.dp),
                                        ambientColor = PlayerCrimson.copy(alpha = 0.7f),
                                        spotColor = PlayerCrimson.copy(alpha = 0.75f)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onUltraBoostClicked)
                                    .testTag("player_ultra_boost_hdr_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (controller.ultraBoostActive) PlayerCrimson else PlayerCrimson.copy(alpha = 0.22f),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (controller.ultraBoostActive) Color.White.copy(alpha = 0.85f) else PlayerCrimsonBright
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (controller.ultraBoostActive) "✨ Ultra Boost ON" else "✨ Ultra Boost HDR",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                }
                            }

                            // Multi-Server Switcher Chip (Direct CDN / MKV / HLS / Web Embed)
                            PlayerControlChip(
                                icon = Icons.Filled.Dns,
                                label = if (controller.serverOptions.size > 1) {
                                    "Server ${controller.activeServerIndex + 1}/${controller.serverOptions.size}"
                                } else {
                                    controller.activeServerOption?.detectedContainer
                                        ?.takeIf { it.isNotBlank() && it != "AUTO" }
                                        ?.let { "Server • $it" }
                                        ?: "Servers"
                                },
                                highlighted = controller.serverOptions.size > 1,
                                onClick = { activeSheet = PlayerSheetType.SERVERS },
                                tag = "player_servers_chip"
                            )

                            // Direct In-App Floating PiP Chip
                            PlayerControlChip(
                                icon = Icons.Filled.PictureInPictureAlt,
                                label = "In-App PiP",
                                onClick = enterInAppPipCleanly,
                                tag = "player_in_app_pip_chip"
                            )

                            // Audio Mode (Screen-Off Background Play) Chip
                            PlayerControlChip(
                                icon = Icons.Filled.Headphones,
                                label = "Audio Mode",
                                highlighted = controller.isAudioOnlyMode,
                                onClick = { controller.setAudioOnlyMode(true) },
                                tag = "player_audio_mode_chip"
                            )

                            // Night Sleep Timer Chip
                            PlayerControlChip(
                                icon = Icons.Filled.Bedtime,
                                label = if (controller.isSleepTimerActive) controller.formattedSleepTimer() else "Sleep Timer",
                                highlighted = controller.isSleepTimerActive,
                                onClick = { activeSheet = PlayerSheetType.SLEEP_TIMER },
                                tag = "player_sleep_timer_chip"
                            )

                            // Cast to TV Chip
                            PlayerControlChip(
                                icon = Icons.Filled.Cast,
                                label = "Cast",
                                onClick = { activeSheet = PlayerSheetType.CAST },
                                tag = "player_cast_chip"
                            )

                            // Fit / Full Zoom / Stretch Screen Mode Cycle Chip
                            PlayerControlChip(
                                icon = Icons.Filled.FitScreen,
                                label = controller.resizeMode.shortLabel,
                                highlighted = controller.resizeMode != PlayerResizeMode.FIT,
                                onClick = cycleResizeMode,
                                tag = "player_resize_mode_button"
                            )

                            // Full Screen (Horizontal Landscape) / Vertical (Portrait) Toggle Chip
                            PlayerControlChip(
                                icon = if (isLandscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                label = if (isLandscape) "Vertical" else "Full Screen",
                                highlighted = isLandscape,
                                onClick = toggleOrientation,
                                tag = "player_fullscreen_toggle_button"
                            )

                            PlayerControlChip(
                                icon = Icons.Filled.AspectRatio,
                                label = "Screen",
                                onClick = { activeSheet = PlayerSheetType.SCREEN_MODE },
                                tag = "player_screen_sheet_button"
                            )

                            PlayerControlChip(
                                icon = Icons.Filled.HighQuality,
                                label = when (controller.selectedQuality) {
                                    VideoQualityOption.AUTO -> "Auto"
                                    VideoQualityOption.P1080 -> "1080p"
                                    VideoQualityOption.P720 -> "720p"
                                    VideoQualityOption.P480 -> "480p"
                                },
                                onClick = { activeSheet = PlayerSheetType.QUALITY },
                                tag = "player_quality_button"
                            )

                            val langStreams = controller.availableLanguageStreams()
                            if (langStreams.isNotEmpty()) {
                                PlayerControlChip(
                                    icon = Icons.Filled.Language,
                                    label = controller.activeLanguageStream.ifBlank { "Language" },
                                    highlighted = true,
                                    onClick = { activeSheet = PlayerSheetType.TRACKS },
                                    tag = "player_language_stream_button"
                                )
                            }

                            PlayerControlChip(
                                icon = Icons.Filled.ClosedCaption,
                                label = "Audio/CC",
                                onClick = { activeSheet = PlayerSheetType.TRACKS },
                                tag = "player_tracks_button"
                            )

                            if (!request.liveStream) {
                                PlayerControlChip(
                                    icon = Icons.Filled.Speed,
                                    label = "${controller.playbackSpeed}x",
                                    onClick = { activeSheet = PlayerSheetType.SPEED },
                                    tag = "player_speed_button"
                                )
                            }
                        }

                        Text(
                            text = "Swipe Left: Brightness • Swipe Right: Volume • In-App PiP, Cast, Sleep Timer & Audio Mode ready",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (activeSheet != PlayerSheetType.NONE) {
        ModalBottomSheet(
            onDismissRequest = {
                val wasUltraBoost = activeSheet == PlayerSheetType.ULTRA_BOOST_UNLOCK
                activeSheet = PlayerSheetType.NONE
                if (wasUltraBoost && !controller.isPlaying) {
                    controller.play()
                }
            },
            containerColor = PlayerSheetBg,
            contentColor = Color.White
        ) {
            when (activeSheet) {
                PlayerSheetType.SERVERS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Switch Stream Server",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Direct CDN (R2/S3/MKV/MP4), HLS/DASH & Web Embed links supported with auto-failover.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                        controller.serverOptions.forEachIndexed { idx, opt ->
                            val isSelected = idx == controller.activeServerIndex
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        controller.switchServer(idx)
                                        activeSheet = PlayerSheetType.NONE
                                    }
                                    .testTag("player_server_option_$idx"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) PlayerCrimson.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) PlayerCrimson else Color.White.copy(alpha = 0.12f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) PlayerCrimsonBright else Color.White
                                        )
                                        Text(
                                            text = opt.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (opt.kind.isWebEmbed) Color(0xFF93C5FD) else Color(0xFF34D399)
                                        )
                                    }
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = PlayerCrimson
                                        ) {
                                            Text(
                                                text = if (controller.isWebEmbedMode) "EMBED" else "ACTIVE",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 9.sp
                                                ),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!controller.isWebEmbedMode && controller.activeServerOption != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    controller.openCurrentServerInWebEmbed()
                                    activeSheet = PlayerSheetType.NONE
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_force_web_embed_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open Active Link in Web Embed Player",
                                    color = Color(0xFFBFDBFE),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                PlayerSheetType.CAST -> {
                    PlayerCastSheetContent(
                        request = request,
                        onDismiss = { activeSheet = PlayerSheetType.NONE }
                    )
                }

                PlayerSheetType.SLEEP_TIMER -> {
                    PlayerSleepTimerSheetContent(
                        controller = controller,
                        onDismiss = { activeSheet = PlayerSheetType.NONE }
                    )
                }

                PlayerSheetType.PIP_CHOICE -> {
                    PlayerPipChoiceSheetContent(
                        supportsSystemPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null,
                        onSelectInAppPip = {
                            activeSheet = PlayerSheetType.NONE
                            enterInAppPipCleanly()
                        },
                        onSelectSystemPip = {
                            activeSheet = PlayerSheetType.NONE
                            launchSystemHomePip()
                        }
                    )
                }

                PlayerSheetType.QUALITY -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Video Quality", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "Adaptive ABR adjusts smoothly to your network speed, or lock a preferred resolution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                        VideoQualityOption.entries.forEach { option ->
                            val isSelected = option == controller.selectedQuality
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        controller.setQuality(option)
                                        activeSheet = PlayerSheetType.NONE
                                    }
                                    .testTag("player_quality_option_${option.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) PlayerCrimson.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) PlayerCrimson else Color.White.copy(alpha = 0.10f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) PlayerCrimsonBright else Color.White
                                    )
                                    if (isSelected) {
                                        Text("Active", style = MaterialTheme.typography.labelSmall, color = PlayerCrimsonBright)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                PlayerSheetType.SPEED -> {
                    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Playback Speed", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        speeds.forEach { speed ->
                            val isSelected = speed == controller.playbackSpeed
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        controller.setSpeed(speed)
                                        activeSheet = PlayerSheetType.NONE
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) PlayerCrimson.copy(alpha = 0.18f) else Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) PlayerCrimsonBright else Color.White
                                    )
                                    if (isSelected) {
                                        Text("Selected", style = MaterialTheme.typography.labelSmall, color = PlayerCrimsonBright)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                PlayerSheetType.TRACKS -> {
                    val languageStreams = remember(request.id, controller.activeRequest?.streamUrl, request.languageLinks) {
                        controller.availableLanguageStreams()
                    }
                    val audioTracks = remember(exoPlayer?.currentTracks) {
                        val discovered = exoPlayer?.currentTracks?.groups
                            ?.filter { it.type == C.TRACK_TYPE_AUDIO }
                            ?.mapNotNull { it.getTrackFormat(0).language?.uppercase(Locale.US) }
                            ?.distinct()
                            .orEmpty()
                        (listOf("Original (Auto)", "Hindi", "English") + discovered).distinct()
                    }
                    val subtitleTracks = listOf("Off", "English CC", "Hindi Subtitles")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Audio, Language & Subtitles", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        if (languageStreams.isNotEmpty()) {
                            Text("Video Language Versions", style = MaterialTheme.typography.labelLarge, color = PlayerCrimsonBright)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                languageStreams.forEach { (langName, langUrl) ->
                                    val chosen = controller.activeLanguageStream.equals(langName, ignoreCase = true) ||
                                        controller.activeRequest?.streamUrl?.trim() == langUrl.trim()
                                    Surface(
                                        modifier = Modifier
                                            .clickable {
                                                controller.switchLanguageStream(langName, langUrl)
                                                activeSheet = PlayerSheetType.NONE
                                            }
                                            .testTag("player_lang_stream_${langName.lowercase().replace(" ", "_")}"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (chosen) PlayerCrimson else Color.White.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, if (chosen) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f))
                                    ) {
                                        Text(
                                            text = langName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text("Embedded Audio Track", style = MaterialTheme.typography.labelLarge, color = PlayerCrimsonBright)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            audioTracks.take(4).forEach { track ->
                                val chosen = track == controller.selectedAudioTrack
                                Surface(
                                    modifier = Modifier.clickable {
                                        val lang = when (track) {
                                            "Hindi" -> "hi"
                                            "English" -> "en"
                                            else -> null
                                        }
                                        controller.setAudioLanguage(track, lang)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (chosen) PlayerCrimson else Color.White.copy(alpha = 0.08f)
                                ) {
                                    Text(
                                        text = track,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Text("Subtitles", style = MaterialTheme.typography.labelLarge, color = PlayerCrimsonBright)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            subtitleTracks.forEach { sub ->
                                val chosen = sub == controller.selectedSubtitleTrack
                                Surface(
                                    modifier = Modifier.clickable {
                                        val lang = when {
                                            sub == "Off" -> null
                                            sub.startsWith("Hindi") -> "hi"
                                            else -> "en"
                                        }
                                        controller.setSubtitleTrack(sub, lang)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (chosen) PlayerCrimson else Color.White.copy(alpha = 0.08f)
                                ) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                PlayerSheetType.ULTRA_BOOST_UNLOCK -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(16.dp, CircleShape, ambientColor = PlayerCrimson, spotColor = PlayerCrimson)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(PlayerCrimsonBright, PlayerCrimson))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "Unlock ✨ Ultra Boost HDR",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Watch 1 short Unity Rewarded Ad to activate real-time HDR contrast, visual sharpness & LoudnessEnhancer audio boost for \"${request.title}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA3A3A3),
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = PlayerCrimsonBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Real-Time HDR Contrast • Sharpness • LoudnessEnhancer",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerCrimsonBright
                            )
                        }

                        if (adNoticeMessage != null) {
                            Text(
                                text = adNoticeMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerCrimsonBright,
                                textAlign = TextAlign.Center
                            )
                        }

                        Button(
                            onClick = {
                                if (activity == null) {
                                    adNoticeMessage = "Unable to launch rewarded ad right now."
                                    return@Button
                                }
                                adNoticeMessage = null
                                UnityRewardedAdManager.showRewardedAd(
                                    activity = activity,
                                    config = adminAdsConfig,
                                    onRewardEarned = {
                                        onUnlockUltraBoostForMovie(request.id)
                                        controller.setUltraBoost(true)
                                        activeSheet = PlayerSheetType.NONE
                                        controller.play()
                                        Toast.makeText(
                                            context,
                                            "✨ Ultra Boost HDR Unlocked for this movie!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onAdDismissed = {
                                        adNoticeMessage = "Complete the short video ad to unlock Ultra Boost HDR."
                                    },
                                    onAdError = { msg ->
                                        adNoticeMessage = msg
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("watch_rewarded_ad_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayerCrimson,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "Watch Ad • Unlock Ultra Boost HDR",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                activeSheet = PlayerSheetType.NONE
                                controller.play()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            Text("Continue Standard Playback", color = Color(0xFFD4D4D8))
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                PlayerSheetType.SCREEN_MODE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Screen Fit & Orientation",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "ASPECT RATIO / FIT FULL SCREEN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = Color(0xFFA1A1AA)
                        )
                        PlayerResizeMode.entries.forEach { mode ->
                            val isSelected = mode == controller.resizeMode
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        controller.resizeMode = mode
                                        hudLabel = "Screen: ${mode.title}"
                                        activeSheet = PlayerSheetType.NONE
                                    }
                                    .testTag("player_resize_option_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) PlayerCrimson.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) PlayerCrimson else Color.White.copy(alpha = 0.12f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFA1A1AA)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "SCREEN ORIENTATION (HORIZONTAL / VERTICAL)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = Color(0xFFA1A1AA)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple("Horizontal", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, isLandscape),
                                Triple("Vertical", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, !isLandscape),
                                Triple("Auto Rotate", ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, false)
                            ).forEach { (label, orientationVal, selected) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            activity?.requestedOrientation = orientationVal
                                            hudLabel = "Orientation: $label"
                                            activeSheet = PlayerSheetType.NONE
                                        }
                                        .testTag("player_orient_${label.lowercase().replace(" ", "_")}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) PlayerCrimson else Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) PlayerCrimson else Color.White.copy(alpha = 0.14f)
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                PlayerSheetType.NONE -> Unit
            }
        }
    }
}

@Composable
private fun PlayerControlChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) PlayerCrimson.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
        border = if (highlighted) BorderStroke(1.dp, PlayerCrimsonBright) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
                ),
                color = Color.White
            )
        }
    }
}

private fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
