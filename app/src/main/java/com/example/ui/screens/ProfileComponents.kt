package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.AppUpdateConfig
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.viewmodel.isRemoteVersionNewer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal object ProfilePalette {
    val PitchBlack = Color(0xFF000000)
    val SheetSurface = Color(0xFF111116)
    val LiteCardSurface = Color(0xFF0D0D10)
    val GlassTop = Color(0xD916161C)
    val GlassBottom = Color(0xF00B0B0E)
    val AvatarInner = Color(0xFF121216)
    val Crimson = Color(0xFFE50914)
    val CrimsonBright = Color(0xFFFF3B47)
    val CrimsonGlowText = Color(0xFFFF4D5A)
    val CrimsonDark = Color(0xFFB80710)
    val CrimsonDeep = Color(0xFF990008)
    val Amber = Color(0xFFF59E0B)
    val AmberLight = Color(0xFFFCD34D)
    val AmberIcon = Color(0xFFFBBF24)
    val Emerald = Color(0xFF10B981)
    val EmeraldDark = Color(0xFF059669)
    val EmeraldLight = Color(0xFF6EE7B7)
    val EmeraldBright = Color(0xFF34D399)
    val SkyBlue = Color(0xFF38BDF8)
    val Neutral300 = Color(0xFFD4D4D8)
    val Neutral400 = Color(0xFFA3A3A3)
    val Neutral500 = Color(0xFF737373)
    val Neutral600 = Color(0xFF525252)
    val ToastBg = Color(0xFF18181F)
    val TrackInactive = Color(0xFF1E1E24)
}

@Composable
internal fun SanFlixProfileMiniEmblem(
    modifier: Modifier = Modifier,
    liteMode: Boolean = false
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = if (liteMode) 0.dp else 12.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = ProfilePalette.Crimson.copy(alpha = 0.55f),
                spotColor = ProfilePalette.Crimson.copy(alpha = 0.65f)
            )
            .clip(RoundedCornerShape(12.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val sx = size.width / 240f
            val sy = size.height / 240f

            val frameBrush = Brush.linearGradient(
                colors = listOf(Color(0xFFFF6B75), ProfilePalette.Crimson, Color(0xFF5E0005)),
                start = Offset(0f, 0f),
                end = Offset(240f, 240f)
            )
            val sBrush = Brush.linearGradient(
                colors = listOf(Color(0xFF990008), Color(0xFFFF4754), ProfilePalette.Crimson),
                start = Offset(0f, 0f),
                end = Offset(240f, 240f)
            )

            withTransform({ scale(sx, sy, Offset.Zero) }) {
                drawRoundRect(
                    color = Color.Black,
                    topLeft = Offset(4f, 4f),
                    size = Size(232f, 232f),
                    cornerRadius = CornerRadius(52f, 52f)
                )
                drawRoundRect(
                    brush = frameBrush,
                    topLeft = Offset(10f, 10f),
                    size = Size(220f, 220f),
                    cornerRadius = CornerRadius(48f, 48f),
                    style = Stroke(width = 6f)
                )

                val upperS = Path().apply {
                    moveTo(188f, 43f)
                    cubicTo(150f, 40f, 90f, 39f, 64f, 55f)
                    cubicTo(40f, 70f, 42f, 105f, 74f, 118f)
                    cubicTo(86f, 123f, 97f, 126f, 104f, 128f)
                    cubicTo(80f, 113f, 76f, 86f, 100f, 76f)
                    cubicTo(124f, 66f, 160f, 70f, 176f, 66f)
                    cubicTo(184f, 63f, 190f, 53f, 188f, 43f)
                    close()
                }
                drawPath(path = upperS, brush = sBrush)

                val lowerS = Path().apply {
                    moveTo(52f, 196f)
                    cubicTo(90f, 198f, 150f, 200f, 176f, 183f)
                    cubicTo(200f, 167f, 199f, 131f, 166f, 117f)
                    cubicTo(152f, 111f, 140f, 108f, 132f, 106f)
                    cubicTo(158f, 121f, 163f, 150f, 138f, 161f)
                    cubicTo(114f, 172f, 78f, 167f, 62f, 172f)
                    cubicTo(54f, 175f, 49f, 186f, 52f, 196f)
                    close()
                }
                drawPath(path = lowerS, brush = sBrush)

                val playIcon = Path().apply {
                    moveTo(102f, 89f)
                    cubicTo(102f, 85.2f, 106.5f, 83f, 109.8f, 85f)
                    lineTo(154f, 113.2f)
                    cubicTo(157.2f, 115.2f, 157.2f, 119.8f, 154f, 121.8f)
                    lineTo(109.8f, 150f)
                    cubicTo(106.5f, 152f, 102f, 149.8f, 102f, 146f)
                    close()
                }
                drawPath(path = playIcon, color = Color.White)
            }
        }
    }
}

@Composable
internal fun SanFlixBrandLogo(
    modifier: Modifier = Modifier,
    liteMode: Boolean = false,
    emblemModifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SanFlixProfileMiniEmblem(
            modifier = emblemModifier.size(36.dp),
            liteMode = liteMode
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "SanFlix",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                letterSpacing = 0.6.sp,
                color = Color.White
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = ProfilePalette.Crimson
            ) {
                Text(
                    text = "PRO",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        withTransform({ scale(sx, sy, Offset.Zero) }) {
            val redPath = Path().apply {
                moveTo(12f, 5f)
                cubicTo(13.6f, 5f, 15f, 5.6f, 16.1f, 6.6f)
                lineTo(19.2f, 3.5f)
                cubicTo(17.3f, 1.7f, 14.8f, 1f, 12f, 1f)
                cubicTo(7.4f, 1f, 3.5f, 3.6f, 1.6f, 7.4f)
                lineTo(5.3f, 10.2f)
                cubicTo(6.2f, 7.2f, 8.9f, 5f, 12f, 5f)
                close()
            }
            drawPath(redPath, Color(0xFFEA4335))

            val bluePath = Path().apply {
                moveTo(23.5f, 12.3f)
                cubicTo(23.5f, 11.5f, 23.4f, 10.7f, 23.3f, 10f)
                lineTo(12f, 10f)
                lineTo(12f, 14.5f)
                lineTo(18.5f, 14.5f)
                cubicTo(18.2f, 16f, 17.4f, 17.3f, 16.1f, 18.1f)
                lineTo(19.8f, 21f)
                cubicTo(22f, 19f, 23.5f, 16f, 23.5f, 12.3f)
                close()
            }
            drawPath(bluePath, Color(0xFF4285F4))

            val yellowPath = Path().apply {
                moveTo(5.3f, 14.8f)
                cubicTo(5.1f, 14f, 4.9f, 13.2f, 4.9f, 12.3f)
                cubicTo(4.9f, 11.4f, 5.1f, 10.6f, 5.3f, 9.8f)
                lineTo(1.6f, 7f)
                cubicTo(0.6f, 9f, 0f, 11.2f, 0f, 13.5f)
                cubicTo(0f, 15.8f, 0.6f, 18f, 1.6f, 20f)
                lineTo(5.3f, 17.2f)
                close()
            }
            drawPath(yellowPath, Color(0xFFFBBC05))

            val greenPath = Path().apply {
                moveTo(12f, 24f)
                cubicTo(15.2f, 24f, 18f, 22.9f, 20f, 21f)
                lineTo(16.3f, 18.1f)
                cubicTo(15.2f, 18.8f, 13.8f, 19.3f, 12f, 19.3f)
                cubicTo(8.9f, 19.3f, 6.2f, 17.2f, 5.3f, 14.3f)
                lineTo(1.6f, 17.1f)
                cubicTo(3.5f, 21.1f, 7.4f, 24f, 12f, 24f)
                close()
            }
            drawPath(greenPath, Color(0xFF34A853))
        }
    }
}

@Composable
internal fun TelegramPaperPlaneIcon(
    modifier: Modifier = Modifier,
    tint: Color = ProfilePalette.SkyBlue
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        withTransform({ scale(sx, sy, Offset.Zero) }) {
            drawCircle(color = tint, radius = 11.8f, center = Offset(12f, 12f))
            val plane = Path().apply {
                moveTo(17.1f, 7.2f)
                lineTo(15.2f, 16.5f)
                cubicTo(15.0f, 17.3f, 14.5f, 17.5f, 13.8f, 17.1f)
                lineTo(10.6f, 14.7f)
                lineTo(9.0f, 16.2f)
                cubicTo(8.8f, 16.4f, 8.6f, 16.6f, 8.3f, 16.6f)
                lineTo(8.5f, 13.4f)
                lineTo(14.5f, 8.0f)
                cubicTo(14.8f, 7.8f, 14.4f, 7.6f, 14.1f, 7.8f)
                lineTo(6.7f, 12.5f)
                lineTo(3.5f, 11.5f)
                cubicTo(2.8f, 11.3f, 2.8f, 10.8f, 3.6f, 10.5f)
                lineTo(16.1f, 5.7f)
                cubicTo(16.7f, 5.5f, 17.3f, 5.9f, 17.1f, 7.2f)
                close()
            }
            drawPath(path = plane, color = Color(0xFF0A0A0E))
        }
    }
}

@Composable
internal fun ProfileGlassCard(
    liteMode: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val cardModifier = if (liteMode) {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ProfilePalette.LiteCardSurface, shape)
            .border(1.dp, Color.White.copy(alpha = 0.075f), shape)
    } else {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(ProfilePalette.GlassTop, ProfilePalette.GlassBottom),
                    start = Offset(0f, 0f),
                    end = Offset(600f, 900f)
                ),
                shape = shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.075f), shape)
    }

    Column(
        modifier = cardModifier,
        content = content
    )
}

@Composable
internal fun StudioSpringToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isEmerald: Boolean = false,
    liteMode: Boolean = false,
    testTag: String
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "spring_toggle_thumb"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked && isEmerald -> Color(0x736EE7B7)
            checked -> Color(0x73FF7882)
            else -> Color.White.copy(alpha = 0.10f)
        },
        animationSpec = tween(250),
        label = "spring_toggle_border"
    )
    val glowColor = if (isEmerald) ProfilePalette.Emerald else ProfilePalette.Crimson
    val trackShape = RoundedCornerShape(50)

    Box(
        modifier = Modifier
            .size(width = 50.dp, height = 28.dp)
            .testTag(testTag)
            .then(
                if (checked && !liteMode) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = trackShape,
                        ambientColor = glowColor.copy(alpha = 0.55f),
                        spotColor = glowColor.copy(alpha = 0.6f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(trackShape)
            .background(
                brush = when {
                    checked && isEmerald -> Brush.linearGradient(
                        listOf(ProfilePalette.Emerald, ProfilePalette.EmeraldDark)
                    )
                    checked -> Brush.linearGradient(
                        listOf(Color(0xFFFF2E3B), ProfilePalette.Crimson, ProfilePalette.CrimsonDeep)
                    )
                    else -> Brush.linearGradient(
                        listOf(ProfilePalette.TrackInactive, ProfilePalette.TrackInactive)
                    )
                },
                shape = trackShape
            )
            .border(1.dp, borderColor, trackShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
internal fun StaggeredReveal(
    delayMillis: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(460, easing = FastOutSlowInEasing)) +
            slideInVertically(
                initialOffsetY = { 24 },
                animationSpec = tween(500, easing = FastOutSlowInEasing)
            )
    ) {
        content()
    }
}

// =====================================================================
// MODAL 1: INSTAGRAM-STYLE LITE MODE BOTTOM SHEET
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiteModeActivatedSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ProfilePalette.SheetSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.78f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.20f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ProfilePalette.Amber.copy(alpha = 0.20f))
                        .border(1.dp, ProfilePalette.AmberIcon.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = ProfilePalette.AmberIcon,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Lite Mode Activated",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Up to 60% Mobile Data & Battery Saved",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = ProfilePalette.AmberLight
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.035f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    "Disables auto-playing video banners on Home screen",
                    "Turns off heavy blur & glow animations to keep phone cool",
                    "Defaults video playback to Data Saver (480p)"
                ).forEach { bullet ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "✓",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = ProfilePalette.EmeraldBright
                        )
                        Text(
                            text = bullet,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = ProfilePalette.Neutral300
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("lite_sheet_got_it_button")
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = ProfilePalette.Crimson.copy(alpha = 0.45f),
                        spotColor = ProfilePalette.Crimson.copy(alpha = 0.50f)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(ProfilePalette.Crimson, ProfilePalette.CrimsonDark)
                        )
                    )
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Got It",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
        }
    }
}

// =====================================================================
// MODAL 2: SAFE KIDS MODE 4-DIGIT USER-DEFINED PASSCODE PAD
// =====================================================================
internal enum class KidsPinMode {
    CREATE_PASSCODE,
    VERIFY_TO_DISABLE,
    CHANGE_PASSCODE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ParentalPinBottomSheet(
    mode: KidsPinMode,
    savedPin: String,
    onPinCreated: (String) -> Unit,
    onPinVerified: () -> Unit,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    var verifiedCurrentForChange by remember { mutableStateOf(false) }
    var firstEntryForCreate by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    val isEnteringCurrent = mode == KidsPinMode.VERIFY_TO_DISABLE ||
        (mode == KidsPinMode.CHANGE_PASSCODE && !verifiedCurrentForChange)
    val isConfirmingNew = !isEnteringCurrent && firstEntryForCreate != null

    val titleText = when {
        mode == KidsPinMode.VERIFY_TO_DISABLE -> "Enter Kids Passcode"
        mode == KidsPinMode.CHANGE_PASSCODE && !verifiedCurrentForChange -> "Enter Current Passcode"
        isConfirmingNew -> "Confirm Your Passcode"
        mode == KidsPinMode.CHANGE_PASSCODE -> "Create New Passcode"
        else -> "Create Kids Passcode"
    }

    val subtitleText = when {
        mode == KidsPinMode.VERIFY_TO_DISABLE ->
            "Enter your 4-digit passcode to turn OFF Safe Kids Mode."
        mode == KidsPinMode.CHANGE_PASSCODE && !verifiedCurrentForChange ->
            "Verify your existing 4-digit passcode before setting a new one."
        isConfirmingNew ->
            "Re-enter the same 4-digit passcode to confirm & lock Kids Mode."
        mode == KidsPinMode.CHANGE_PASSCODE ->
            "Choose a new 4-digit passcode for Safe Kids Mode."
        else ->
            "Set your own 4-digit passcode for the first time. You will need it to turn OFF Kids Mode."
    }

    suspend fun triggerShakeAndReset(clearFirstEntry: Boolean = false) {
        for (dx in listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)) {
            shakeOffset.animateTo(dx, tween(45))
        }
        pinInput = ""
        if (clearFirstEntry) {
            firstEntryForCreate = null
        }
    }

    fun pressDigit(digit: String) {
        if (pinInput.length >= 4) return
        val next = pinInput + digit
        pinInput = next
        if (next.length == 4) {
            scope.launch {
                delay(160L)
                when {
                    mode == KidsPinMode.VERIFY_TO_DISABLE -> {
                        if (savedPin.isBlank() || next == savedPin) {
                            onPinVerified()
                        } else {
                            onFeedback("Incorrect passcode")
                            triggerShakeAndReset()
                        }
                    }
                    mode == KidsPinMode.CHANGE_PASSCODE && !verifiedCurrentForChange -> {
                        if (next == savedPin) {
                            verifiedCurrentForChange = true
                            pinInput = ""
                        } else {
                            onFeedback("Current passcode is incorrect")
                            triggerShakeAndReset()
                        }
                    }
                    firstEntryForCreate == null -> {
                        firstEntryForCreate = next
                        pinInput = ""
                    }
                    else -> {
                        if (next == firstEntryForCreate) {
                            onPinCreated(next)
                        } else {
                            onFeedback("Passcodes did not match. Try again.")
                            triggerShakeAndReset(clearFirstEntry = true)
                        }
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ProfilePalette.SheetSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.82f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.20f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ProfilePalette.Emerald.copy(alpha = 0.15f))
                        .border(1.dp, ProfilePalette.EmeraldBright.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = ProfilePalette.EmeraldBright,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = titleText,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.White
                )

                Text(
                    text = subtitleText,
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = ProfilePalette.Neutral400,
                    textAlign = TextAlign.Center
                )
            }

            // 4 PIN Dots with horizontal shake feedback
            Row(
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val filled = index < pinInput.length
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.15f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f),
                        label = "pin_dot_scale_$index"
                    )
                    Box(
                        modifier = Modifier
                            .scale(dotScale)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) ProfilePalette.EmeraldBright else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (filled) ProfilePalette.EmeraldBright else ProfilePalette.Neutral600,
                                shape = CircleShape
                            )
                    )
                }
            }

            // 3x4 Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Cancel", "0", "⌫")
            )

            Column(
                modifier = Modifier.widthIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { key ->
                            val isCancel = key == "Cancel"
                            val isBackspace = key == "⌫"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pin_key_$key")
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isCancel) Color.Transparent
                                        else Color.White.copy(alpha = 0.055f)
                                    )
                                    .clickable {
                                        when {
                                            isCancel -> onDismiss()
                                            isBackspace -> {
                                                if (pinInput.isNotEmpty()) {
                                                    pinInput = pinInput.dropLast(1)
                                                }
                                            }
                                            else -> pressDigit(key)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    fontFamily = if (isCancel) PlusJakartaFontFamily else OutfitFontFamily,
                                    fontWeight = if (isCancel) FontWeight.SemiBold else FontWeight.Bold,
                                    fontSize = if (isCancel) 12.sp else 18.sp,
                                    color = when {
                                        isCancel -> ProfilePalette.Neutral400
                                        isBackspace -> ProfilePalette.Neutral300
                                        else -> Color.White
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// MODAL 3: IN-APP OTA LATEST VERSION UPDATER & PROGRESS BAR
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppVersionReleaseSheet(
    appUpdateConfig: AppUpdateConfig?,
    onActionFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentVersion = BuildConfig.VERSION_NAME
    val latestVersion = appUpdateConfig?.latestVersion?.ifBlank { currentVersion } ?: currentVersion
    val hasNewerRelease = isRemoteVersionNewer(latestVersion, currentVersion)
    val releaseNotes = appUpdateConfig?.releaseNotes.orEmpty()
    val downloadUrl = appUpdateConfig?.downloadUrl.orEmpty()
    val inviteLink = appUpdateConfig?.inviteLink?.trim().orEmpty()

    var isDownloading by remember { mutableStateOf(false) }
    var progressPercent by remember { mutableStateOf(0) }
    var statusLabel by remember { mutableStateOf("Downloading update...") }

    ModalBottomSheet(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        sheetState = sheetState,
        containerColor = ProfilePalette.SheetSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.82f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.20f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (hasNewerRelease) {
                            ProfilePalette.Crimson.copy(alpha = 0.20f)
                        } else {
                            ProfilePalette.Emerald.copy(alpha = 0.20f)
                        }
                    ) {
                        Text(
                            text = if (hasNewerRelease) "OTA PACKAGE" else "UP TO DATE",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = if (hasNewerRelease) ProfilePalette.CrimsonGlowText else ProfilePalette.EmeraldLight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "SanFlix-Pro v$latestVersion",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                }

                Text(
                    text = if (hasNewerRelease) "APK Ready" else "v$currentVersion",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ProfilePalette.Neutral300
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.035f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (releaseNotes.isEmpty()) {
                    Text(
                        text = "Performance improvements, faster stream loading, and updated player stability.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = ProfilePalette.Neutral300
                    )
                } else {
                    releaseNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = ProfilePalette.Neutral300
                        )
                    }
                }
            }

            if (inviteLink.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ProfilePalette.Emerald.copy(alpha = 0.12f))
                        .border(1.dp, ProfilePalette.Emerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("SanFlix-Pro Invite", inviteLink))
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Watch HD Movies, Web Series & Live TV on SanFlix-Pro!\nDownload & Join: $inviteLink"
                                )
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share SanFlix-Pro Invite"))
                            }
                            onActionFeedback("Invite link copied & ready to share")
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .testTag("ota_share_invite_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Official Invite Link",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ProfilePalette.EmeraldLight
                        )
                        Text(
                            text = inviteLink,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.sp,
                            color = ProfilePalette.Neutral300,
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ProfilePalette.Emerald
                    ) {
                        Text(
                            text = "Share",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = statusLabel,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = ProfilePalette.Neutral300
                        )
                        Text(
                            text = "$progressPercent%",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ProfilePalette.CrimsonBright
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = (progressPercent / 100f).coerceIn(0f, 1f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(ProfilePalette.Crimson)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Close",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = ProfilePalette.Neutral300
                        )
                    }

                    if (hasNewerRelease) {
                        Box(
                            modifier = Modifier
                                .weight(2f)
                                .height(50.dp)
                                .testTag("start_update_button")
                                .clip(RoundedCornerShape(16.dp))
                                .background(ProfilePalette.Crimson)
                                .clickable {
                                    if (!downloadUrl.startsWith("https://")) {
                                        onActionFeedback("Release link not configured yet in admin_config/app_update")
                                        onDismiss()
                                        return@clickable
                                    }
                                    isDownloading = true
                                    progressPercent = 0
                                    statusLabel = "Preparing v$latestVersion package..."
                                    scope.launch {
                                        for (pct in listOf(24, 52, 78, 100)) {
                                            delay(180L)
                                            progressPercent = pct
                                        }
                                        statusLabel = "Opening installer package..."
                                        delay(280L)
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                                            )
                                            onActionFeedback("Opening SanFlix-Pro v$latestVersion release")
                                        }.onFailure {
                                            onActionFeedback("Unable to open release link")
                                        }
                                        isDownloading = false
                                        onDismiss()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Download & Install",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// MODAL 4: SECRET SECURITY PIN GATE (PIN: 2580 — ZERO HINTS)
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SecretSecurityPinSheet(
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    val shakeOffset = remember { Animatable(0f) }

    fun pressDigit(digit: String) {
        if (pinInput.length >= 4) return
        val next = pinInput + digit
        pinInput = next
        if (next.length == 4) {
            scope.launch {
                delay(140L)
                if (next == "2580") {
                    pinInput = ""
                    onUnlocked()
                } else {
                    for (dx in listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)) {
                        shakeOffset.animateTo(dx, tween(45))
                    }
                    pinInput = ""
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0D0D11),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.86f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.20f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Enter Security PIN",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.White
                )
                Text(
                    text = "4-digit access code required",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.sp,
                    color = ProfilePalette.Neutral400
                )
            }

            // 4 Crimson PIN Dots with silent shake on wrong entry
            Row(
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val filled = index < pinInput.length
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.15f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f),
                        label = "sec_pin_dot_scale_$index"
                    )
                    Box(
                        modifier = Modifier
                            .scale(dotScale)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) ProfilePalette.Crimson else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (filled) ProfilePalette.Crimson else ProfilePalette.Neutral600,
                                shape = CircleShape
                            )
                    )
                }
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Cancel", "0", "⌫")
            )

            Column(
                modifier = Modifier.widthIn(max = 270.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { key ->
                            val isCancel = key == "Cancel"
                            val isBackspace = key == "⌫"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("secret_pin_key_$key")
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isCancel) Color.Transparent
                                        else Color.White.copy(alpha = 0.055f)
                                    )
                                    .clickable {
                                        when {
                                            isCancel -> onDismiss()
                                            isBackspace -> {
                                                if (pinInput.isNotEmpty()) {
                                                    pinInput = pinInput.dropLast(1)
                                                }
                                            }
                                            else -> pressDigit(key)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    fontFamily = if (isCancel) PlusJakartaFontFamily else OutfitFontFamily,
                                    fontWeight = if (isCancel) FontWeight.SemiBold else FontWeight.Bold,
                                    fontSize = if (isCancel) 12.sp else 18.sp,
                                    color = when {
                                        isCancel -> ProfilePalette.Neutral400
                                        isBackspace -> ProfilePalette.Neutral300
                                        else -> Color.White
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
