package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.UnityRewardedAdManager
import com.example.auth.findActivity
import com.example.data.model.AdminAdsConfig
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.delay

private enum class SessionUnlockPhase {
    READY,
    LOADING_SDK_AD,
    SPONSOR_TIMER,
    UNLOCKED
}

private const val FALLBACK_AD_DURATION_SEC = 20

@Composable
fun OneTimeSessionUnlockModal(
    targetContentTitle: String,
    adminAdsConfig: AdminAdsConfig,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var appeared by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(SessionUnlockPhase.READY) }
    var remainingSeconds by remember { mutableIntStateOf(FALLBACK_AD_DURATION_SEC) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        appeared = true
    }

    val cardScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "session_unlock_card_scale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "session_unlock_card_alpha"
    )

    val pulseTransition = rememberInfiniteTransition(label = "session_unlock_cta_pulse")
    val ctaGlowElevation by pulseTransition.animateFloat(
        initialValue = 10f,
        targetValue = 24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_pulse_elevation"
    )
    val badgeShimmerAlpha by pulseTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_glow_alpha"
    )

    // 20-second automatic sponsor countdown when running in Safe Test Mode or when SDK ad is warming up
    LaunchedEffect(phase) {
        if (phase == SessionUnlockPhase.SPONSOR_TIMER) {
            remainingSeconds = FALLBACK_AD_DURATION_SEC
            while (remainingSeconds > 0 && phase == SessionUnlockPhase.SPONSOR_TIMER) {
                delay(1_000L)
                remainingSeconds--
            }
            if (phase == SessionUnlockPhase.SPONSOR_TIMER) {
                phase = SessionUnlockPhase.UNLOCKED
            }
        } else if (phase == SessionUnlockPhase.UNLOCKED) {
            delay(480L)
            onUnlocked()
        }
    }

    val canDismiss = phase == SessionUnlockPhase.READY
    BackHandler(enabled = true) {
        if (canDismiss) onDismiss()
    }

    val startUnlockFlow: () -> Unit = {
        statusNotice = null
        val act = activity
        if (adminAdsConfig.enableRealAds && act != null) {
            phase = SessionUnlockPhase.LOADING_SDK_AD
            UnityRewardedAdManager.showRewardedAd(
                activity = act,
                config = adminAdsConfig,
                onRewardEarned = {
                    phase = SessionUnlockPhase.UNLOCKED
                },
                onAdDismissed = {
                    phase = SessionUnlockPhase.READY
                    statusNotice = "Finish the short ad to unlock ad-free streaming."
                },
                onAdError = {
                    // Smooth seamless fallback to 20s in-app sponsor verification timer so user is never stuck
                    statusNotice = null
                    phase = SessionUnlockPhase.SPONSOR_TIMER
                }
            )
        } else {
            // Safe Test Mode or preview: seamless 20-second sponsor verification timer with automatic unlock
            phase = SessionUnlockPhase.SPONSOR_TIMER
        }
    }

    // Full-screen pitch-black vignette overlay floating over blurred content grid
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xD905050A),
                        0.65f to Color(0xE805050A),
                        1.0f to Color(0xF5020205)
                    ),
                    center = Offset(540f, 700f),
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (canDismiss) onDismiss() }
            )
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .testTag("session_unlock_modal_backdrop"),
        contentAlignment = Alignment.Center
    ) {
        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFE50914).copy(alpha = 0.85f),
                Color(0xFFF59E0B).copy(alpha = 0.90f),
                Color(0xFFE50914).copy(alpha = 0.60f)
            )
        )

        Box(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .scale(cardScale)
                .alpha(cardAlpha)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0xFFE50914).copy(alpha = 0.35f),
                    spotColor = Color(0xFFF59E0B).copy(alpha = 0.25f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF10131F),
                            Color(0xFF0B0D14),
                            Color(0xFF07080D)
                        )
                    )
                )
                .border(1.dp, borderBrush, RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("session_unlock_modal_card")
        ) {
            // Subtle Top Crimson-Gold Cinema Spotlight Wash
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFE50914).copy(alpha = 0.22f),
                                0.50f to Color(0xFFF59E0B).copy(alpha = 0.08f),
                                1.0f to Color.Transparent
                            ),
                            center = Offset(500f, 0f),
                            radius = 650f
                        )
                    )
            )

            // Close Button (top-right, enabled when idle)
            if (canDismiss) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .testTag("session_unlock_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close unlock dialog",
                        tint = Color(0xFFA1A1AA),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Sleek Pill Badge: ⚡ 1-TIME SESSION UNLOCK
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF1A1412),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFE50914).copy(alpha = 0.85f),
                                Color(0xFFFBBF24).copy(alpha = 0.90f)
                            )
                        )
                    ),
                    modifier = Modifier
                        .alpha(badgeShimmerAlpha)
                        .testTag("session_unlock_top_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "1-TIME SESSION UNLOCK",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                            color = Color(0xFFFDE68A)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Headline
                Text(
                    text = "Unlock Full Ad-Free Cinema",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.4).sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                // Subtext
                Text(
                    text = "Watch just 1 short ad to unlock unlimited Movies, Shows & Live TV without interruptions.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFFB4B8C5),
                    textAlign = TextAlign.Center
                )

                if (targetContentTitle.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Text(
                            text = "Up Next: $targetContentTitle",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color(0xFFE4E4E7),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Clean Horizontal 3-Step Visual Stepper
                val activeStep = when (phase) {
                    SessionUnlockPhase.READY -> 1
                    SessionUnlockPhase.LOADING_SDK_AD, SessionUnlockPhase.SPONSOR_TIMER -> 2
                    SessionUnlockPhase.UNLOCKED -> 3
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnlockStepCard(
                        stepNumber = "1",
                        title = "Tap Unlock",
                        subtitle = "Watch 1 quick sponsor ad",
                        icon = Icons.Rounded.SmartDisplay,
                        isActive = activeStep == 1,
                        isCompleted = activeStep > 1,
                        modifier = Modifier.weight(1f)
                    )
                    UnlockStepCard(
                        stepNumber = "2",
                        title = "Auto-Verify",
                        subtitle = "Instant unlock, no reload",
                        icon = Icons.Rounded.VerifiedUser,
                        isActive = activeStep == 2,
                        isCompleted = activeStep > 2,
                        modifier = Modifier.weight(1f)
                    )
                    UnlockStepCard(
                        stepNumber = "3",
                        title = "Enjoy Ad-Free",
                        subtitle = "Zero mid-roll ads",
                        icon = if (activeStep == 3) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                        isActive = activeStep == 3,
                        isCompleted = activeStep == 3,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(20.dp))

                // Action Area: CTA Button OR Live Sponsor Countdown / Auto-Unlock State
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "session_unlock_action_area",
                    modifier = Modifier.fillMaxWidth()
                ) { currentPhase ->
                    when (currentPhase) {
                        SessionUnlockPhase.READY -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .shadow(
                                            elevation = ctaGlowElevation.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = Color(0xFFE50914),
                                            spotColor = Color(0xFFE50914)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFFE50914),
                                                    Color(0xFFD60812),
                                                    Color(0xFFB20710)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.35f),
                                                    Color.Transparent
                                                )
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(onClick = startUnlockFlow)
                                        .testTag("session_unlock_cta_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Watch 1 Ad & Unlock All",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                            letterSpacing = 0.2.sp,
                                            color = Color.White
                                        )
                                    }
                                }

                                if (statusNotice != null) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = statusNotice.orEmpty(),
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = Color(0xFFFBBF24),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        SessionUnlockPhase.LOADING_SDK_AD -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFE50914),
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "Preparing 1-time sponsor ad...",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        SessionUnlockPhase.SPONSOR_TIMER -> {
                            val progress = ((FALLBACK_AD_DURATION_SEC - remainingSeconds).toFloat() /
                                FALLBACK_AD_DURATION_SEC.toFloat()).coerceIn(0f, 1f)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF141826),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.40f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("session_unlock_timer_box")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFF59E0B))
                                            )
                                            Text(
                                                text = "Sponsor Verification",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color.White
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFE50914).copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "${remainingSeconds}s",
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 13.sp,
                                                color = Color(0xFFFDE68A),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = Color(0xFFE50914),
                                        trackColor = Color.White.copy(alpha = 0.10f)
                                    )

                                    Text(
                                        text = "Auto-unlocking & starting playback automatically — no page reload needed.",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFFA1A1AA)
                                    )
                                }
                            }
                        }

                        SessionUnlockPhase.UNLOCKED -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 15.dp, horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Unlocked! Launching Cinema...",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFFA7F3D0)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Subtle & Classy Support Footer Note
                Text(
                    text = "Your 1-ad support keeps SanFlix-Pro free and fast for everyone.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFF71717A),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun UnlockStepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    isActive: Boolean,
    isCompleted: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor = when {
        isCompleted -> Color(0xFF34D399)
        isActive -> Color(0xFFFBBF24)
        else -> Color(0xFFA1A1AA)
    }
    val borderColor = when {
        isCompleted -> Color(0xFF10B981).copy(alpha = 0.45f)
        isActive -> Color(0xFFE50914).copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val containerColor = when {
        isCompleted -> Color(0xFF10B981).copy(alpha = 0.10f)
        isActive -> Color(0xFF181520)
        else -> Color.White.copy(alpha = 0.03f)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = "$stepNumber. $title",
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            color = Color(0xFF9CA3AF),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SessionUnlockedToastBanner(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { -40 }),
        exit = fadeOut(tween(260)) + slideOutVertically(targetOffsetY = { -40 }),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp)
            .testTag("session_unlocked_toast")
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFF071D14),
            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.70f)),
            shadowElevation = 16.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Unlocked! Enjoy Ad-Free Streaming",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFFD1FAE5)
                )
            }
        }
    }
}
