package com.example.ui.admin

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.ui.screens.StudioSpringToggle
import com.example.ui.theme.PlusJakartaFontFamily

internal object AdminPalette {
    val Background = Color(0xFF000000)
    val CardBg = Color(0xFF111111)
    val InputBg = Color(0xFF181818)
    val Border = Color(0xFF262626)
    val Crimson = Color(0xFFE50914)
    val CrimsonDark = Color(0xFFAD060E)
    val BlueAccent = Color(0xFF2563EB)
    val Emerald = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA3A3A3)
    val TextMuted = Color(0xFF737373)
}

@Composable
internal fun AdminSectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = AdminPalette.Border,
    backgroundColor: Color = AdminPalette.CardBg,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        content()
    }
}

@Composable
internal fun AdminLabeledInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    testTag: String = ""
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = AdminPalette.TextSecondary
        )
        AdminInputField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = singleLine,
            minLines = minLines,
            testTag = testTag
        )
    }
}

@Composable
internal fun AdminInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    testTag: String = ""
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(AdminPalette.InputBg)
            .border(1.dp, AdminPalette.Border, RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 12.sp,
                color = AdminPalette.TextMuted,
                maxLines = if (singleLine) 1 else minLines,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            cursorBrush = SolidColor(AdminPalette.Crimson),
            textStyle = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontSize = 12.sp,
                color = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun AdminDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = AdminPalette.TextSecondary
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(AdminPalette.InputBg)
                    .border(1.dp, AdminPalette.Border, RoundedCornerShape(11.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 11.dp)
                    .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedValue,
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Select $label",
                    tint = AdminPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = Color(0xFF1A1A1F)
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (opt == selectedValue) FontWeight.Bold else FontWeight.Normal,
                                color = if (opt == selectedValue) AdminPalette.Crimson else Color.White
                            )
                        },
                        onClick = {
                            onSelect(opt)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdminCheckboxRow(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color = AdminPalette.Crimson,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) accentColor.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) accentColor else AdminPalette.InputBg)
                .border(
                    1.dp,
                    if (checked) accentColor else Color(0xFF3F3F46),
                    RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 10.sp,
                    color = AdminPalette.TextMuted
                )
            }
        }
    }
}

@Composable
internal fun AdminSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 12.sp,
            color = Color(0xFFD4D4D8)
        )
        StudioSpringToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            isEmerald = false,
            testTag = testTag
        )
    }
}

@Composable
internal fun AdminCrimsonButton(
    text: String,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(AdminPalette.Crimson, AdminPalette.CrimsonDark)
                )
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            letterSpacing = 0.7.sp,
            color = Color.White
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun AdminMiniPlayerPreview(
    label: String,
    streamUrl: String,
    validationStatus: String?,
    isReachable: Boolean?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val resolved = remember(streamUrl) {
        com.example.player.StreamLinkResolver.classify(streamUrl)
    }
    var useWebEmbedPreview by remember(streamUrl) {
        mutableStateOf(resolved.kind.isWebEmbed)
    }
    var playbackError by remember(streamUrl, useWebEmbedPreview) { mutableStateOf<String?>(null) }
    var isBuffering by remember(streamUrl, useWebEmbedPreview) { mutableStateOf(true) }
    var webReloadToken by remember(streamUrl) { mutableStateOf(0) }

    val exoPlayer = remember(resolved.url, useWebEmbedPreview) {
        if (useWebEmbedPreview || resolved.url.isBlank()) {
            null
        } else {
            val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(resolved.url))
            when (resolved.kind) {
                com.example.player.StreamLinkKind.DIRECT_HLS ->
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                com.example.player.StreamLinkKind.DIRECT_DASH ->
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
                else -> Unit
            }
            com.example.player.SanFlixExoPlayerFactory.buildPlayer(
                context = context,
                forMiniPreview = true
            ).apply {
                setMediaItem(mediaItemBuilder.build())
                playWhenReady = true
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playbackError = null
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    val isUnrecognized = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED
                    val isCodecUnsupported =
                        com.example.player.SanFlixExoPlayerFactory.isVideoDecoderUnsupportedError(error)
                    if (resolved.kind == com.example.player.StreamLinkKind.GOOGLE_DRIVE_DIRECT &&
                        !resolved.fallbackEmbedUrl.isNullOrBlank()
                    ) {
                        playbackError = null
                        useWebEmbedPreview = true
                    } else if (isUnrecognized && resolved.detectedContainer !in setOf("MKV", "MP4", "WEBM", "HLS", "DASH")) {
                        useWebEmbedPreview = true
                    } else if (resolved.isLikelyExpired && error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                        playbackError = "Signed Cloudflare R2 / S3 link has expired (X-Amz-Expires elapsed). Generate a fresh link."
                    } else if (isCodecUnsupported) {
                        playbackError = "10-bit HEVC (x265) video exceeds this device/emulator's decoder. Phones with hardware HEVC will play it — add an x264 / Embed / Google Drive mirror in Server 2."
                    } else {
                        playbackError = error.errorCodeName
                    }
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                try {
                    exoPlayer.removeListener(listener)
                    exoPlayer.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    AdminSectionCard(
        borderColor = when (isReachable) {
            true -> AdminPalette.Emerald.copy(alpha = 0.5f)
            false -> AdminPalette.Crimson.copy(alpha = 0.6f)
            null -> AdminPalette.Border
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = AdminPalette.Crimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Preview • $label (${resolved.badgeLabel})",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            useWebEmbedPreview = !useWebEmbedPreview
                            if (useWebEmbedPreview) webReloadToken++
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AdminPalette.BlueAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("admin_preview_mode_toggle")
                    ) {
                        Text(
                            text = if (useWebEmbedPreview) "Native" else "Web Embed",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = Color(0xFF93C5FD),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onClose)
                            .testTag("admin_mini_player_close"),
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

            if (!validationStatus.isNullOrBlank()) {
                val badgeColor = when (isReachable) {
                    true -> AdminPalette.Emerald
                    false -> AdminPalette.Crimson
                    null -> AdminPalette.Amber
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = validationStatus,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, AdminPalette.Border, RoundedCornerShape(12.dp))
            ) {
                if (useWebEmbedPreview && resolved.url.isNotBlank()) {
                    com.example.ui.player.WebEmbedVideoView(
                        url = resolved.fallbackEmbedUrl ?: resolved.url,
                        reloadToken = webReloadToken,
                        onLoadingChanged = { loading -> isBuffering = loading },
                        onError = { msg -> playbackError = msg },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (exoPlayer != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { view ->
                            if (view.player != exoPlayer) {
                                view.player = exoPlayer
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (playbackError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Player Notice: $playbackError\nTry Web Embed preview or check link expiry",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFFCA5A5)
                            )
                            if (!useWebEmbedPreview && resolved.url.isNotBlank()) {
                                Surface(
                                    onClick = {
                                        playbackError = null
                                        useWebEmbedPreview = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = AdminPalette.BlueAccent.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, AdminPalette.BlueAccent)
                                ) {
                                    Text(
                                        text = "Try Web Embed Preview",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color(0xFFBFDBFE),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (isBuffering) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (useWebEmbedPreview) "LOADING EMBED..." else "BUFFERING...",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = AdminPalette.Amber
                        )
                    }
                }
            }
        }
    }
}
