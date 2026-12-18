package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.local.LocalAppPreferences
import com.example.data.model.AppUpdateConfig
import com.example.data.model.SupportConfig
import com.example.ui.components.TikTokSupportCard
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.viewmodel.isRemoteVersionNewer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    displayName: String,
    email: String?,
    myListCount: Int,
    watchHistoryCount: Int,
    liveChannelsCount: Int = 0,
    appUpdateConfig: AppUpdateConfig?,
    supportConfig: SupportConfig,
    localPrefs: LocalAppPreferences,
    isSignedIn: Boolean,
    openUpdateSheetTrigger: Boolean = false,
    onConsumeUpdateSheetTrigger: () -> Unit = {},
    onToggleLiteMode: (Boolean) -> Unit,
    onToggleKidsMode: (Boolean) -> Unit,
    onSaveKidsPin: (String) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onActivateAiPass: () -> Unit,
    onClearCache: () -> Unit,
    onOpenMyList: () -> Unit,
    onOpenLiveTv: () -> Unit = {},
    onSignInWithGoogle: () -> Unit,
    onSignInWithGoogleWeb: () -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccountData: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(false, "Sign in first") },
    onUnlockAdminStudio: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val isLiteMode = localPrefs.dataSaverEnabled
    val isKidsMode = localPrefs.kidsModeEnabled
    val savedKidsPin = localPrefs.kidsModePin

    var showLiteSheet by remember { mutableStateOf(false) }
    var kidsPinSheetMode by remember { mutableStateOf<KidsPinMode?>(null) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showSecretPinSheet by remember { mutableStateOf(false) }
    var showPrivacyNoticeDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var isCleaningCache by remember { mutableStateOf(false) }
    var cacheRefreshTick by remember { mutableIntStateOf(0) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    // Completely Invisible Two-Step Secret Gesture State (ZERO UI feedback on taps 1-5)
    val privacyTapTimestamps = remember { mutableListOf<Long>() }
    var secretWindowUntil by remember { mutableLongStateOf(0L) }

    val showToast: (String) -> Unit = { msg -> toastMessage = msg }

    LaunchedEffect(openUpdateSheetTrigger) {
        if (openUpdateSheetTrigger) {
            showUpdateSheet = true
            onConsumeUpdateSheetTrigger()
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2400L)
            toastMessage = null
        }
    }

    // Real-time cache size computation in MB
    val cacheBytes = remember(cacheRefreshTick, isCleaningCache) {
        runCatching {
            context.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)
    }
    val cacheLabel = remember(cacheBytes, isCleaningCache) {
        if (isCleaningCache) {
            "Cleaning..."
        } else {
            val mb = cacheBytes / (1024.0 * 1024.0)
            if (mb < 0.05) "0 MB" else String.format(Locale.US, "%.1f MB", mb)
        }
    }

    // Daily Pass & Ultra HDR Status Pill
    val nowMs = System.currentTimeMillis()
    val hasActive24hPass = localPrefs.enhanceExpiryTimestamp > nowMs
    val passPillLabel = remember(hasActive24hPass, localPrefs.enhanceExpiryTimestamp) {
        if (hasActive24hPass) {
            val remainingMin = ((localPrefs.enhanceExpiryTimestamp - nowMs) / 60_000L).coerceAtLeast(1L)
            val hrs = remainingMin / 60L
            val mins = remainingMin % 60L
            "Daily Pass Active • Ultra HDR (${hrs}h ${mins}m)"
        } else {
            "Daily Pass: 1 Ad / 24h • Ultra HDR Ready"
        }
    }

    // Remote OTA App Update check
    val currentVersion = BuildConfig.VERSION_NAME
    val remoteVersion = appUpdateConfig?.latestVersion?.ifBlank { currentVersion } ?: currentVersion
    val hasNewerUpdate = isRemoteVersionNewer(remoteVersion, currentVersion)

    // Continuous smooth avatar ring rotation & live dot pulse (pauses automatically in Lite Mode)
    val infiniteTransition = rememberInfiniteTransition(label = "profile_live_anims")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_ring_spin"
    )
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_pass_dot_alpha"
    )
    val liveDotScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_pass_dot_scale"
    )

    val auraAlpha by animateFloatAsState(
        targetValue = if (isLiteMode) 0.12f else 1f,
        animationSpec = tween(500),
        label = "aura_alpha"
    )
    val auraScale by animateFloatAsState(
        targetValue = if (isLiteMode) 0.9f else 1f,
        animationSpec = tween(500),
        label = "aura_scale"
    )

    val resolvedInitials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "SF" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfilePalette.PitchBlack)
            .testTag("profile_screen")
    ) {
        // Ambient Top Studio Crimson Aura
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .scale(auraScale)
                .alpha(auraAlpha)
                .background(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to ProfilePalette.Crimson.copy(alpha = 0.24f),
                            0.45f to Color(0xFF780008).copy(alpha = 0.06f),
                            0.75f to Color.Transparent
                        ),
                        center = Offset(540f, 0f),
                        radius = 950f
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. TOP APP BAR (Secret Step 2: >=700ms long-press on SanFlix PRO logo within 5s of Step 1)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ProfilePalette.PitchBlack.copy(alpha = 0.88f))
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SanFlixBrandLogo(
                        liteMode = isLiteMode,
                        modifier = Modifier
                            .testTag("secret_brand_logo")
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val holdStart = System.currentTimeMillis()
                                    if (holdStart <= secretWindowUntil) {
                                        val releasedEarly = this.withTimeoutOrNull(700L) {
                                            waitForUpOrCancellation()
                                            true
                                        }
                                        if (releasedEarly == null) {
                                            secretWindowUntil = 0L
                                            showSecretPinSheet = true
                                            waitForUpOrCancellation()
                                        }
                                    } else {
                                        waitForUpOrCancellation()
                                    }
                                }
                            }
                    )

                    // Dynamic Active Mode Badges (⚡ LITE / 🧸 KIDS)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedVisibility(visible = isLiteMode, enter = fadeIn(), exit = fadeOut()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ProfilePalette.Amber.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, ProfilePalette.AmberIcon.copy(alpha = 0.30f)),
                                modifier = Modifier.testTag("profile_badge_lite")
                            ) {
                                Text(
                                    text = "⚡ LITE",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.7.sp,
                                    color = ProfilePalette.AmberLight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        AnimatedVisibility(visible = isKidsMode, enter = fadeIn(), exit = fadeOut()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ProfilePalette.Emerald.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, ProfilePalette.EmeraldBright.copy(alpha = 0.30f)),
                                modifier = Modifier.testTag("profile_badge_kids")
                            ) {
                                Text(
                                    text = "🧸 KIDS",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.7.sp,
                                    color = ProfilePalette.EmeraldLight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)
            }

            // MAIN SCROLLABLE CONTENT
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 2. GUEST PROFILE CARD + OPTIONAL GOOGLE SIGN-IN
                StaggeredReveal(delayMillis = 50) {
                    ProfileGlassCard(liteMode = isLiteMode) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (!isLiteMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(160.dp)
                                        .background(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    ProfilePalette.Crimson.copy(alpha = 0.16f),
                                                    Color.Transparent
                                                ),
                                                center = Offset(340f, 30f),
                                                radius = 290f
                                            )
                                        )
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Avatar with Animated Rotating Crimson Ring
                                    Box(
                                        modifier = Modifier.size(64.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .rotate(if (isLiteMode) 0f else ringRotation)
                                                .clip(CircleShape)
                                                .then(
                                                    if (isLiteMode) {
                                                        Modifier.background(ProfilePalette.Crimson)
                                                    } else {
                                                        Modifier.background(
                                                            Brush.sweepGradient(
                                                                listOf(
                                                                    ProfilePalette.Crimson,
                                                                    Color(0xFFFF5A65),
                                                                    Color(0xFF4A0004),
                                                                    ProfilePalette.Crimson
                                                                )
                                                            )
                                                        )
                                                    }
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.5.dp)
                                                .clip(CircleShape)
                                                .background(ProfilePalette.AvatarInner),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSignedIn) {
                                                Text(
                                                    text = resolvedInitials,
                                                    fontFamily = OutfitFontFamily,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 20.sp,
                                                    letterSpacing = 1.sp,
                                                    color = Color.White
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.PersonOutline,
                                                    contentDescription = "Guest avatar",
                                                    tint = ProfilePalette.Neutral300,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                        }
                                    }

                                    // User Identity & Daily Pass Pill
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isSignedIn) displayName else "Guest Viewer",
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 20.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isSignedIn) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = ProfilePalette.Emerald.copy(alpha = 0.20f),
                                                    border = BorderStroke(1.dp, ProfilePalette.Emerald.copy(alpha = 0.30f))
                                                ) {
                                                    Text(
                                                        text = "✓ Synced",
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = ProfilePalette.EmeraldLight,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = if (isSignedIn) {
                                                email ?: "Cloud Watchlist Sync Enabled"
                                            } else {
                                                "Instant Guest Access • Zero Login Wall"
                                            },
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 12.sp,
                                            color = ProfilePalette.Neutral400,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(Modifier.height(4.dp))

                                        Surface(
                                            onClick = {
                                                if (!hasActive24hPass) {
                                                    onActivateAiPass()
                                                    showToast("Daily Pass Active • Ultra HDR Ready")
                                                } else {
                                                    showToast("Daily Pass Active • Per-Movie HDR Unlocked")
                                                }
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = ProfilePalette.Crimson.copy(alpha = 0.15f),
                                            border = BorderStroke(1.dp, ProfilePalette.Crimson.copy(alpha = 0.40f)),
                                            modifier = Modifier.testTag("profile_ai_pass_pill")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .scale(if (isLiteMode) 1f else liveDotScale)
                                                        .alpha(if (isLiteMode) 1f else liveDotAlpha)
                                                        .clip(CircleShape)
                                                        .background(ProfilePalette.Crimson)
                                                )
                                                Text(
                                                    text = passPillLabel,
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFFFECACA),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(16.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
                                Spacer(Modifier.height(14.dp))

                                // Optional Google Sign-In Bar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val hintAnnotated = if (isSignedIn) {
                                        buildAnnotatedString {
                                            withStyle(
                                                SpanStyle(
                                                    color = ProfilePalette.EmeraldBright,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            ) {
                                                append("Watchlist & history synced")
                                            }
                                            append(" to account.")
                                        }
                                    } else {
                                        buildAnnotatedString {
                                            append("Optional: Sign in to backup ")
                                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                                                append("My List")
                                            }
                                            append(" & ")
                                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                                                append("Watch History")
                                            }
                                            append(".")
                                        }
                                    }

                                    Text(
                                        text = hintAnnotated,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = ProfilePalette.Neutral400,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (isSignedIn) {
                                        Surface(
                                            onClick = {
                                                onSignOut()
                                                showToast("Switched back to Guest Mode")
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White.copy(alpha = 0.08f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                            modifier = Modifier.testTag("profile_sign_out_button")
                                        ) {
                                            Text(
                                                text = "Sign Out",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = ProfilePalette.Neutral300,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                            )
                                        }
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                onClick = onSignInWithGoogle,
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color.White,
                                                shadowElevation = 6.dp,
                                                modifier = Modifier.testTag("profile_google_sign_in_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    GoogleGLogo(modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = "Google Sign-In",
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                        color = Color.Black
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = onSignInWithGoogleWeb,
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.White.copy(alpha = 0.08f),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                                modifier = Modifier.testTag("profile_google_web_sign_in_button")
                                            ) {
                                                Text(
                                                    text = "Gmail Web Login / Create",
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 10.5.sp,
                                                    color = ProfilePalette.Neutral300,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(16.dp))

                                // 3 Quick Stats (My List, History, Offline)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ProfileStatTile(
                                        value = myListCount.toString(),
                                        label = "My List",
                                        valueColor = Color.White,
                                        testTag = "profile_stat_my_list",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            showToast("My List ($myListCount)")
                                            onOpenMyList()
                                        }
                                    )
                                    ProfileStatTile(
                                        value = watchHistoryCount.toString(),
                                        label = "History",
                                        valueColor = Color.White,
                                        testTag = "profile_stat_history",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            showToast("Watch History ($watchHistoryCount)")
                                            onOpenMyList()
                                        }
                                    )
                                    ProfileStatTile(
                                        value = liveChannelsCount.toString(),
                                        label = "Live TV",
                                        valueColor = ProfilePalette.CrimsonBright,
                                        testTag = "profile_stat_live_tv",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            showToast("Live TV Channels ($liveChannelsCount)")
                                            onOpenLiveTv()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. DATA SAVER & FAMILY SAFETY
                StaggeredReveal(delayMillis = 120) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileSectionLabel("DATA SAVER & FAMILY SAFETY")

                        ProfileGlassCard(liteMode = isLiteMode) {
                            // Lite Mode Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(ProfilePalette.Amber.copy(alpha = 0.15f))
                                            .border(
                                                1.dp,
                                                ProfilePalette.AmberIcon.copy(alpha = 0.25f),
                                                RoundedCornerShape(16.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Bolt,
                                            contentDescription = null,
                                            tint = ProfilePalette.AmberIcon,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Lite Mode",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = Color.White
                                            )
                                            if (isLiteMode) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ProfilePalette.Amber.copy(alpha = 0.20f)
                                                ) {
                                                    Text(
                                                        text = "Data & Battery Saver",
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = ProfilePalette.AmberLight,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Instagram-style lightweight mode: disables auto-previews, reduces heavy glow, and saves data & battery.",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = ProfilePalette.Neutral400
                                        )
                                    }
                                }

                                StudioSpringToggle(
                                    checked = isLiteMode,
                                    onCheckedChange = { wantEnable ->
                                        onToggleLiteMode(wantEnable)
                                        if (wantEnable) {
                                            showLiteSheet = true
                                        } else {
                                            showToast("Lite Mode OFF • Standard Effects Restored")
                                        }
                                    },
                                    isEmerald = false,
                                    liteMode = isLiteMode,
                                    testTag = "profile_lite_mode_toggle"
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                            // Safe Kids Mode Row (User-defined 4-digit passcode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(ProfilePalette.Emerald.copy(alpha = 0.15f))
                                            .border(
                                                1.dp,
                                                ProfilePalette.EmeraldBright.copy(alpha = 0.25f),
                                                RoundedCornerShape(16.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VerifiedUser,
                                            contentDescription = null,
                                            tint = ProfilePalette.EmeraldBright,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Safe Kids Mode",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = Color.White
                                            )
                                            if (isKidsMode) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ProfilePalette.Emerald.copy(alpha = 0.20f)
                                                ) {
                                                    Text(
                                                        text = "🔒 PIN Locked",
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = ProfilePalette.EmeraldLight,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (savedKidsPin.isBlank()) {
                                                "Filters to family-friendly & kids titles. Set your own 4-digit passcode on first use."
                                            } else {
                                                "Filters to family-friendly & kids titles. Protected by your personal 4-digit passcode."
                                            },
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = ProfilePalette.Neutral400
                                        )
                                        if (savedKidsPin.isNotBlank()) {
                                            Text(
                                                text = "Change Kids Passcode →",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.5.sp,
                                                color = ProfilePalette.EmeraldBright,
                                                modifier = Modifier
                                                    .padding(top = 4.dp)
                                                    .testTag("profile_change_kids_pin_button")
                                                    .clickable {
                                                        kidsPinSheetMode = KidsPinMode.CHANGE_PASSCODE
                                                    }
                                            )
                                        }
                                    }
                                }

                                StudioSpringToggle(
                                    checked = isKidsMode,
                                    onCheckedChange = { wantEnable ->
                                        if (wantEnable) {
                                            if (savedKidsPin.isBlank()) {
                                                kidsPinSheetMode = KidsPinMode.CREATE_PASSCODE
                                            } else {
                                                onToggleKidsMode(true)
                                                showToast("Safe Kids Mode ON • Family Filter Active")
                                            }
                                        } else {
                                            if (savedKidsPin.isBlank()) {
                                                onToggleKidsMode(false)
                                                showToast("Safe Kids Mode Turned OFF")
                                            } else {
                                                kidsPinSheetMode = KidsPinMode.VERIFY_TO_DISABLE
                                            }
                                        }
                                    },
                                    isEmerald = true,
                                    liteMode = isLiteMode,
                                    testTag = "profile_kids_mode_toggle"
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                            // Notification Preferences Row (Movies, Web Series & Episodes, Live TV, App Updates)
                            val activeNotifCategories = listOf(
                                localPrefs.notifyNewMovies,
                                localPrefs.notifySeriesAndEpisodes,
                                localPrefs.notifyLiveTvUpdates,
                                localPrefs.notifyAppUpdates
                            ).count { it }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_notification_prefs_row")
                                    .clickable { onOpenNotificationSettings() }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ProfilePalette.Crimson.copy(alpha = 0.15f))
                                        .border(
                                            1.dp,
                                            ProfilePalette.Crimson.copy(alpha = 0.30f),
                                            RoundedCornerShape(16.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = ProfilePalette.CrimsonBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Notification Preferences",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (localPrefs.pushNotificationsEnabled) {
                                            "$activeNotifCategories/4 categories active • Movies, Series, Live TV & Updates"
                                        } else {
                                            "Push notifications paused • Tap to enable"
                                        },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = ProfilePalette.Neutral400
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Open notification preferences",
                                    tint = ProfilePalette.Neutral500,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // 4. APP UPDATE & STORAGE
                StaggeredReveal(delayMillis = 190) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileSectionLabel("APP UPDATE & STORAGE")

                        ProfileGlassCard(liteMode = isLiteMode) {
                            // Latest Version OTA Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_app_version_row")
                                    .clickable { showUpdateSheet = true }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ProfilePalette.Crimson.copy(alpha = 0.15f))
                                        .border(
                                            1.dp,
                                            ProfilePalette.Crimson.copy(alpha = 0.35f),
                                            RoundedCornerShape(16.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = null,
                                        tint = ProfilePalette.CrimsonBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Latest Version",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = Color.White
                                        )
                                        if (hasNewerUpdate) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = ProfilePalette.Crimson,
                                                shadowElevation = if (isLiteMode) 0.dp else 8.dp
                                            ) {
                                                Text(
                                                    text = "NEW v$remoteVersion",
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.7.sp,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = ProfilePalette.Emerald.copy(alpha = 0.20f),
                                                border = BorderStroke(1.dp, ProfilePalette.Emerald.copy(alpha = 0.30f))
                                            ) {
                                                Text(
                                                    text = "UPDATED",
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.7.sp,
                                                    color = ProfilePalette.EmeraldLight,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = if (hasNewerUpdate) {
                                            "Installed: v$currentVersion • Tap for OTA update"
                                        } else {
                                            "Installed: v$currentVersion • Latest release active"
                                        },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = ProfilePalette.Neutral400
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Check app update",
                                    tint = ProfilePalette.Neutral500,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                            // Clear Cache Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_clear_cache_row")
                                    .clickable {
                                        if (isCleaningCache) return@clickable
                                        if (cacheBytes == 0L) {
                                            showToast("Cache is already clean (0 MB)")
                                            return@clickable
                                        }
                                        val prev = cacheLabel
                                        isCleaningCache = true
                                        onClearCache()
                                        scope.launch {
                                            delay(450L)
                                            isCleaningCache = false
                                            cacheRefreshTick++
                                            showToast("Cleared $prev of temporary cache")
                                        }
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.09f),
                                            RoundedCornerShape(16.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = ProfilePalette.Neutral300,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Clear Cache",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Free temporary image & player buffer",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = ProfilePalette.Neutral400
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                                ) {
                                    Text(
                                        text = cacheLabel,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFFE5E5E5),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. LEGAL & SUPPORT (Stylish TikTok Support Card + Completely Invisible Secret Step 1)
                StaggeredReveal(delayMillis = 260) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProfileSectionLabel("LEGAL & SUPPORT")

                        // Stylish Polished TikTok Official Support Card View
                        TikTokSupportCard(
                            supportConfig = supportConfig,
                            onOpenTikTok = { url ->
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    )
                                    showToast("Opening SanFlix Pro TikTok Support...")
                                }.onFailure {
                                    showToast("Unable to open TikTok link on this device")
                                }
                            }
                        )

                        ProfileGlassCard(liteMode = isLiteMode) {
                            // Share SanFlix-Pro
                            val activeInviteLink = appUpdateConfig?.inviteLink?.trim().orEmpty()
                                .ifBlank { appUpdateConfig?.downloadUrl?.trim().orEmpty() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_share_row")
                                    .clickable {
                                        val shareBody = if (activeInviteLink.isNotBlank()) {
                                            "Watch HD Movies, Web Series & Live TV on SanFlix-Pro!\nDownload & Join: $activeInviteLink"
                                        } else {
                                            "Watch HD Movies, Web Series & Live TV on SanFlix-Pro!"
                                        }
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareBody)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share SanFlix-Pro")
                                            )
                                        }
                                        showToast(
                                            if (activeInviteLink.isNotBlank()) "Invite link ready to share"
                                            else "Share invite opened"
                                        )
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        tint = ProfilePalette.Neutral300,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Share SanFlix-Pro",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = if (activeInviteLink.isNotBlank()) "Invite Link" else "Invite",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.sp,
                                    color = if (activeInviteLink.isNotBlank()) ProfilePalette.EmeraldLight else ProfilePalette.Neutral500
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                            // Privacy Policy & Terms (Silent Step 1: 5 taps within 4 seconds — ZERO visual hint/toast)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_privacy_row")
                                    .clickable {
                                        val now = System.currentTimeMillis()
                                        privacyTapTimestamps.add(now)
                                        privacyTapTimestamps.removeAll { now - it > 4000L }
                                        if (privacyTapTimestamps.size >= 5) {
                                            privacyTapTimestamps.clear()
                                            secretWindowUntil = now + 5000L
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = ProfilePalette.Neutral300,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Privacy Policy & Terms",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Privacy Policy and Terms",
                                    tint = ProfilePalette.Neutral500,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                            // Readable Data & Privacy Notice Row (separate from silent 5-tap secret gesture)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_privacy_notice_row")
                                    .clickable { showPrivacyNoticeDialog = true }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Policy,
                                        contentDescription = null,
                                        tint = ProfilePalette.Neutral300,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Data & Privacy Notice",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "View",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = ProfilePalette.Neutral400
                                )
                            }

                            if (isSignedIn) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 1.dp)

                                // Delete Account & Cloud Data Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_delete_account_row")
                                        .clickable { showDeleteAccountDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteForever,
                                            contentDescription = null,
                                            tint = ProfilePalette.CrimsonBright,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Delete Account & Cloud Data",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = Color(0xFFFF8A92)
                                            )
                                            Text(
                                                text = "Permanently remove synced watchlist & history",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 11.sp,
                                                color = ProfilePalette.Neutral400
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = "Delete account data",
                                        tint = ProfilePalette.CrimsonBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // FLOATING STUDIO TOAST NOTIFICATION
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { 16 }),
            exit = fadeOut(tween(240)) + slideOutVertically(targetOffsetY = { 16 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = ProfilePalette.ToastBg,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                shadowElevation = 14.dp
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }

    // SHEET 1: LITE MODE ACTIVATED
    if (showLiteSheet) {
        LiteModeActivatedSheet(onDismiss = { showLiteSheet = false })
    }

    // SHEET 2: SAFE KIDS MODE USER-DEFINED PASSCODE SETUP / VERIFY / CHANGE
    val activeKidsPinMode = kidsPinSheetMode
    if (activeKidsPinMode != null) {
        ParentalPinBottomSheet(
            mode = activeKidsPinMode,
            savedPin = savedKidsPin,
            onPinCreated = { newPin ->
                onSaveKidsPin(newPin)
                kidsPinSheetMode = null
                if (activeKidsPinMode == KidsPinMode.CREATE_PASSCODE) {
                    onToggleKidsMode(true)
                    showToast("Passcode saved • Safe Kids Mode ON")
                } else {
                    showToast("Kids Mode passcode updated")
                }
            },
            onPinVerified = {
                kidsPinSheetMode = null
                onToggleKidsMode(false)
                showToast("Safe Kids Mode Turned OFF")
            },
            onFeedback = { msg -> showToast(msg) },
            onDismiss = { kidsPinSheetMode = null }
        )
    }

    // SHEET 3: OTA APP UPDATE & PROGRESS
    if (showUpdateSheet) {
        AppVersionReleaseSheet(
            appUpdateConfig = appUpdateConfig,
            onActionFeedback = { msg -> showToast(msg) },
            onDismiss = { showUpdateSheet = false }
        )
    }

    // SHEET 4: SECRET SECURITY PIN (2580 — ZERO HINTS)
    if (showSecretPinSheet) {
        SecretSecurityPinSheet(
            onUnlocked = {
                showSecretPinSheet = false
                onUnlockAdminStudio()
            },
            onDismiss = { showSecretPinSheet = false }
        )
    }

    // DIALOG 5: DATA & PRIVACY NOTICE
    if (showPrivacyNoticeDialog) {
        Dialog(onDismissRequest = { showPrivacyNoticeDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF111116),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_privacy_notice_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SanFlix-Pro Privacy & Data",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        color = Color.White
                    )
                    Text(
                        text = "• Guest Mode works locally with zero mandatory sign-in.\n" +
                            "• Optional Google Sign-In syncs only your Display Name, My List bookmarks, and Watch History securely in Firebase.\n" +
                            "• Notification permission is used strictly for new content, Live TV, and app update alerts.\n" +
                            "• You can clear temporary cache or delete your cloud account data anytime from Profile.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFFD4D4D8)
                    )
                    Button(
                        onClick = { showPrivacyNoticeDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfilePalette.Crimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = "Got It",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    // DIALOG 6: DELETE ACCOUNT & CLOUD DATA CONFIRMATION
    if (showDeleteAccountDialog) {
        Dialog(onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF111116),
                border = BorderStroke(1.dp, ProfilePalette.Crimson.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_delete_account_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Delete Account Data?",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        color = Color.White
                    )
                    Text(
                        text = "This permanently deletes your cloud-synced My List, Watch History, and profile record and signs you out back to Guest Mode.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFA1A1AA)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(
                            onClick = { showDeleteAccountDialog = false },
                            enabled = !isDeletingAccount,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD4D4D8)
                            )
                        }
                        Button(
                            onClick = {
                                isDeletingAccount = true
                                onDeleteAccountData { ok, msg ->
                                    isDeletingAccount = false
                                    showDeleteAccountDialog = false
                                    showToast(msg)
                                    if (ok) onSignOut()
                                }
                            },
                            enabled = !isDeletingAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = ProfilePalette.Crimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("profile_confirm_delete_account_button")
                        ) {
                            Text(
                                text = if (isDeletingAccount) "Deleting..." else "Delete",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Text(
        text = text,
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 1.8.sp,
        color = ProfilePalette.Neutral400,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    valueColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.03f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = valueColor
            )
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = ProfilePalette.Neutral400
            )
        }
    }
}
