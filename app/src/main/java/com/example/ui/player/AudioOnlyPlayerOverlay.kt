package com.example.ui.player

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PlaybackRequest
import com.example.ui.components.LiveDotBadge
import com.example.ui.screens.HomeAsyncImage
import com.example.ui.theme.OutfitFontFamily
import java.util.Locale

private val AudioCrimson = Color(0xFFE50914)
private val AudioCrimsonBright = Color(0xFFFF3B47)
private val AudioAmber = Color(0xFFF59E0B)

/**
 * Dedicated full-screen Audio-Only / Screen-Off Background Listening UI.
 * Saves battery & data while keeping music, live TV audio, or movie audio playing
 * even when the user turns off the screen or switches apps.
 */
@Composable
fun AudioOnlyPlayerOverlay(
    request: PlaybackRequest,
    controller: SanFlixPlaybackController,
    onSwitchToVideo: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenCast: () -> Unit,
    onEnterInAppMiniPlayer: () -> Unit,
    onExitPlayer: () -> Unit
) {
    val artworkUrl = request.artworkUrl.ifBlank { request.catalogTitle?.posterUrl.orEmpty() }
    val infiniteTransition = rememberInfiniteTransition(label = "audio_eq")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wave1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(640, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wave2"
    )
    val wave3 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wave3"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B0A0F),
                        Color(0xFF0E090C),
                        Color.Black
                    )
                )
            )
            .testTag("audio_only_mode_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onExitPlayer,
                    modifier = Modifier.testTag("audio_mode_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Exit player",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = AudioCrimson.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, AudioCrimsonBright.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = AudioCrimsonBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "AUDIO MODE • BACKGROUND ON",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onEnterInAppMiniPlayer,
                    modifier = Modifier.testTag("audio_mode_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureInPictureAlt,
                        contentDescription = "Minimize to floating bar",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Glowing Artwork / Original Logo Medallion
            Box(
                modifier = Modifier
                    .size(188.dp)
                    .shadow(
                        elevation = 28.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = AudioCrimson,
                        spotColor = AudioCrimson
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF16161C))
                    .border(1.5.dp, AudioCrimson.copy(alpha = 0.65f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (artworkUrl.startsWith("https://")) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (request.liveStream) Color.White.copy(alpha = 0.95f) else Color.Black)
                            .padding(if (request.liveStream) 18.dp else 0.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HomeAsyncImage(
                            url = artworkUrl,
                            contentDescription = request.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = if (request.liveStream) ContentScale.Fit else ContentScale.Crop
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = null,
                        tint = AudioCrimsonBright,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Animated Audio Equalizer Visualizer
            Canvas(
                modifier = Modifier
                    .width(140.dp)
                    .height(28.dp)
            ) {
                val barCount = 11
                val spacing = size.width / (barCount * 1.8f)
                val barW = spacing * 0.85f
                val totalW = barCount * barW + (barCount - 1) * spacing
                val startX = (size.width - totalW) / 2f

                for (i in 0 until barCount) {
                    val factor = if (!controller.isPlaying) {
                        0.18f
                    } else {
                        when (i % 3) {
                            0 -> wave1
                            1 -> wave2
                            else -> wave3
                        } * (1f - kotlin.math.abs(i - 5) * 0.08f)
                    }
                    val bh = (size.height * factor).coerceIn(5f, size.height)
                    val x = startX + i * (barW + spacing)
                    drawRoundRect(
                        color = if (i % 2 == 0) AudioCrimsonBright else AudioAmber,
                        topLeft = Offset(x, (size.height - bh) / 2f),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = request.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (request.liveStream) {
                    LiveDotBadge()
                }
            }

            if (request.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = request.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA1A1AA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "You can lock your phone screen or switch apps — audio stays on",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF4ADE80),
                textAlign = TextAlign.Center
            )

            if (controller.isSleepTimerActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AudioAmber.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AudioAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable(onClick = onOpenSleepTimer)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = AudioAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Sleep Timer: ${controller.formattedSleepTimer()}",
                            color = AudioAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.7f))

            // Seek bar for non-live movies/shows
            if (!request.liveStream && controller.durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatAudioMillis(controller.currentPositionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                    Slider(
                        value = controller.currentPositionMs.toFloat()
                            .coerceIn(0f, controller.durationMs.toFloat()),
                        onValueChange = { pos -> controller.seekTo(pos.toLong()) },
                        valueRange = 0f..controller.durationMs.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = AudioCrimsonBright,
                            activeTrackColor = AudioCrimson,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = formatAudioMillis(controller.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Main Play / Pause / Seek Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                if (!request.liveStream) {
                    IconButton(
                        onClick = { controller.seekBy(-10_000L) },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { controller.togglePlayPause() },
                    modifier = Modifier
                        .size(74.dp)
                        .shadow(18.dp, CircleShape, ambientColor = AudioCrimson, spotColor = AudioCrimson)
                        .clip(CircleShape)
                        .background(AudioCrimson)
                        .testTag("audio_mode_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (controller.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                if (!request.liveStream) {
                    IconButton(
                        onClick = { controller.seekBy(10_000L) },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Bottom Action Row: Switch to Video, Sleep Timer, Cast
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onSwitchToVideo)
                        .testTag("audio_mode_switch_video_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = AudioCrimson
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Switch to Video",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Switch to Video",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSleepTimer)
                        .testTag("audio_mode_sleep_timer_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (controller.isSleepTimerActive) AudioAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (controller.isSleepTimerActive) AudioAmber else Color.White.copy(alpha = 0.18f)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = "Sleep Timer",
                            tint = if (controller.isSleepTimerActive) AudioAmber else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (controller.isSleepTimerActive) controller.formattedSleepTimer() else "Timer",
                            color = if (controller.isSleepTimerActive) AudioAmber else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenCast)
                        .testTag("audio_mode_cast_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Cast,
                            contentDescription = "Cast Audio / Video",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatAudioMillis(ms: Long): String {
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
