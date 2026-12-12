package com.example.ui.player

import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.auth.findActivity
import com.example.ui.screens.HomeAsyncImage
import kotlin.math.roundToInt

private val MiniCrimson = Color(0xFFE50914)
private val MiniAmber = Color(0xFFF59E0B)
private val MiniBg = Color(0xFF111116)

/**
 * Draggable Floating In-App PiP (Mini-Player) that stays visible inside SanFlix
 * while the user browses Home, Live TV, Movies, Explore, or Profile.
 * Supports both live floating video PiP and compact Audio-Only Mode bar,
 * plus one-tap expand to full screen or pop-out to Android Home Screen PiP.
 */
@OptIn(UnstableApi::class)
@Composable
fun InAppMiniPlayerOverlay(
    controller: SanFlixPlaybackController,
    modifier: Modifier = Modifier
) {
    val request = controller.activeRequest ?: return
    val exoPlayer = controller.exoPlayer ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current

    val cardWidthDp = if (controller.isAudioOnlyMode) 254.dp else 224.dp
    val cardEstimatedHeightDp = if (controller.isAudioOnlyMode) 82.dp else 174.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val cardW = with(density) { cardWidthDp.toPx() }
        val cardH = with(density) { cardEstimatedHeightDp.toPx() }
        val edgePad = with(density) { 12.dp.toPx() }
        val bottomNavReserve = with(density) { 86.dp.toPx() }

        val minX = edgePad
        val maxX = (maxW - cardW - edgePad).coerceAtLeast(minX)
        val minY = with(density) { 54.dp.toPx() }
        val maxY = (maxH - cardH - bottomNavReserve).coerceAtLeast(minY)

        var offsetX by remember(maxW, cardWidthDp) { mutableFloatStateOf(maxX) }
        var offsetY by remember(maxH, cardEstimatedHeightDp) { mutableFloatStateOf(maxY) }

        val clampedX = offsetX.coerceIn(minX, maxX)
        val clampedY = offsetY.coerceIn(minY, maxY)

        Surface(
            modifier = Modifier
                .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                .width(cardWidthDp)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = Color.Black,
                    spotColor = MiniCrimson.copy(alpha = 0.45f)
                )
                .pointerInput(maxW, maxH, cardW, cardH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(minX, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(minY, maxY)
                    }
                }
                .testTag("in_app_pip_overlay"),
            shape = RoundedCornerShape(16.dp),
            color = MiniBg,
            border = BorderStroke(1.2.dp, MiniCrimson.copy(alpha = 0.72f))
        ) {
            if (controller.isAudioOnlyMode) {
                MiniAudioFloatingBar(
                    controller = controller,
                    title = request.title,
                    subtitle = request.subtitle,
                    artworkUrl = request.artworkUrl.ifBlank { request.catalogTitle?.posterUrl.orEmpty() },
                    onExpand = { controller.expandFromMiniPlayer() },
                    onClose = { controller.stopAndClose() }
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Live 16:9 Floating Video Stage
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                            .clickable { controller.expandFromMiniPlayer() }
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) {
                                    view.player = exoPlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top scrim badges & quick close / expand
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (request.liveStream) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MiniCrimson)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                                if (controller.isSleepTimerActive) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bedtime,
                                            contentDescription = null,
                                            tint = MiniAmber,
                                            modifier = Modifier.size(9.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = controller.formattedSleepTimer(),
                                            color = MiniAmber,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                // Pop-out to Phone Home Screen PiP
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable {
                                                controller.expandFromMiniPlayer()
                                                try {
                                                    val params = PictureInPictureParams.Builder()
                                                        .setAspectRatio(Rational(16, 9))
                                                        .build()
                                                    activity.enterPictureInPictureMode(params)
                                                } catch (_: Exception) {
                                                    Toast.makeText(
                                                        context,
                                                        "System PiP unavailable on this device",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            .testTag("in_app_pip_to_system_pip"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureInPictureAlt,
                                            contentDescription = "Pop out to Home Screen PiP",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { controller.expandFromMiniPlayer() }
                                        .testTag("in_app_pip_expand_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = "Expand to full screen",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { controller.stopAndClose() }
                                        .testTag("in_app_pip_close_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close mini player",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!request.liveStream && controller.durationMs > 0L) {
                        val progress = (controller.currentPositionMs.toFloat() / controller.durationMs.toFloat())
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            color = MiniCrimson,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                        )
                    }

                    // Compact title + Play/Pause + Audio Mode toggle bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { controller.expandFromMiniPlayer() }
                        ) {
                            Text(
                                text = request.title,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Drag • Tap to expand",
                                color = Color(0xFFA1A1AA),
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { controller.setAudioOnlyMode(true) }
                                .testTag("in_app_pip_audio_mode_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = "Switch to Audio Mode",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MiniCrimson)
                                .clickable { controller.togglePlayPause() }
                                .testTag("in_app_pip_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAudioFloatingBar(
    controller: SanFlixPlaybackController,
    title: String,
    subtitle: String,
    artworkUrl: String,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "mini_eq")
    val eqPhase by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF1A0B0E), MiniBg)
                )
            )
            .clickable(onClick = onExpand)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MiniCrimson.copy(alpha = 0.22f))
                .border(1.dp, MiniCrimson.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (artworkUrl.startsWith("https://")) {
                HomeAsyncImage(
                    url = artworkUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = "Audio Mode",
                    tint = MiniCrimson,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (controller.isPlaying) {
                    Canvas(modifier = Modifier.size(width = 14.dp, height = 10.dp)) {
                        val barW = size.width / 5f
                        val heights = listOf(0.45f * eqPhase, 0.95f * eqPhase, 0.65f * eqPhase)
                        heights.forEachIndexed { idx, frac ->
                            val bh = (size.height * frac).coerceAtLeast(3f)
                            drawRoundRect(
                                color = MiniCrimson,
                                topLeft = Offset(idx * (barW * 1.6f), size.height - bh),
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (controller.isSleepTimerActive) {
                    "Audio • Timer ${controller.formattedSleepTimer()}"
                } else {
                    "Audio Mode • ${subtitle.ifBlank { "Background ON" }}"
                },
                color = if (controller.isSleepTimerActive) MiniAmber else Color(0xFFA1A1AA),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = { controller.setAudioOnlyMode(false) },
            modifier = Modifier
                .size(30.dp)
                .testTag("mini_audio_to_video_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Videocam,
                contentDescription = "Switch to Video",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MiniCrimson)
                .clickable { controller.togglePlayPause() }
                .testTag("mini_audio_play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (controller.isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(28.dp)
                .testTag("mini_audio_close_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Stop Audio",
                tint = Color(0xFFA1A1AA),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
