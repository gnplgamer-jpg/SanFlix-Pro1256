package com.example.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaRouter
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PlaybackRequest
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.roundToInt

private val SheetCrimson = Color(0xFFE50914)
private val SheetCrimsonBright = Color(0xFFFF3B47)
private val SheetAmber = Color(0xFFF59E0B)
private val SheetEmerald = Color(0xFF10B981)

private data class DiscoveredCastRoute(
    val name: String,
    val description: String,
    val isVideoRoute: Boolean
)

@Composable
fun PlayerCastSheetContent(
    request: PlaybackRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var scanTick by remember { mutableIntStateOf(0) }

    val discoveredRoutes = remember(scanTick, context) {
        scanSystemMediaRoutes(context)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SheetCrimson.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cast,
                        contentDescription = "Cast to TV",
                        tint = SheetCrimsonBright,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Cast to TV & Wireless Display",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        color = Color.White
                    )
                    Text(
                        text = request.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = { scanTick++ },
                modifier = Modifier.testTag("cast_rescan_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh nearby cast devices",
                    tint = Color.White
                )
            }
        }

        // Active / Detected System Wireless & Audio Routes
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.05f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "DETECTED OUTPUTS (${discoveredRoutes.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = Color(0xFFA1A1AA)
                )
                if (discoveredRoutes.isEmpty()) {
                    Text(
                        text = "Connect your phone & Smart TV to the same Wi-Fi, then tap Wireless Display Cast below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD4D4D8)
                    )
                } else {
                    discoveredRoutes.forEach { route ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable {
                                    openSystemCastSettings(context)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (route.isVideoRoute) Icons.Filled.Tv else Icons.Filled.CastConnected,
                                contentDescription = route.name,
                                tint = SheetEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = route.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = route.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Option 1: Wireless Display / Smart TV / Chromecast Screen Cast
        CastActionTile(
            icon = Icons.Filled.Tv,
            title = "Wireless Display / Smart TV Cast",
            subtitle = "Connect directly to Android TV, Chromecast, Fire TV, Samsung or Mi TV on Wi-Fi",
            accent = SheetCrimson,
            tag = "cast_wireless_display_button",
            onClick = {
                openSystemCastSettings(context)
                onDismiss()
            }
        )

        // Primary Option 2: Direct Stream Cast via External Cast Apps (Web Video Caster, VLC, BubbleUPnP)
        CastActionTile(
            icon = Icons.Filled.OpenInNew,
            title = "Cast Stream to TV App (DLNA / Chromecast)",
            subtitle = "Send live HLS/MP4 stream directly to Web Video Caster, BubbleUPnP or VLC",
            accent = Color(0xFF2563EB),
            tag = "cast_external_app_button",
            onClick = {
                launchExternalStreamCast(context, request)
                onDismiss()
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText(request.title, request.streamUrl))
                    Toast.makeText(context, "Stream URL copied for Smart TV", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("cast_copy_url_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy stream link",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Copy URL", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, request.title)
                        putExtra(Intent.EXTRA_TEXT, "Watch ${request.title} on SanFlix:\n${request.streamUrl}")
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share Stream to TV / Device"))
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("cast_share_url_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share stream link",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Share", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun CastActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.50f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD4D4D8)
                )
            }
        }
    }
}

private fun scanSystemMediaRoutes(context: Context): List<DiscoveredCastRoute> {
    val routes = mutableListOf<DiscoveredCastRoute>()
    try {
        val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter ?: return emptyList()
        val count = router.routeCount
        for (i in 0 until count) {
            val info = router.getRouteAt(i) ?: continue
            val name = info.name?.toString().orEmpty().trim()
            if (name.isBlank()) continue
            val desc = info.description?.toString().orEmpty().ifBlank { "Wireless / Media Audio Output" }
            val isVideo = (info.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) != 0
            routes.add(DiscoveredCastRoute(name = name, description = desc, isVideoRoute = isVideo))
        }
    } catch (_: Exception) {
    }
    return routes.distinctBy { it.name.lowercase() }
}

private fun openSystemCastSettings(context: Context) {
    val intents = listOf(
        Intent(Settings.ACTION_CAST_SETTINGS),
        Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in intents) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
    Toast.makeText(context, "Open Phone Quick Settings -> Cast / Smart View", Toast.LENGTH_LONG).show()
}

private fun launchExternalStreamCast(context: Context, request: PlaybackRequest) {
    val url = request.streamUrl.trim()
    if (url.isBlank()) {
        Toast.makeText(context, "No stream URL available to cast", Toast.LENGTH_SHORT).show()
        return
    }
    val mimeType = when {
        url.lowercase().contains(".m3u8") || request.liveStream -> "application/x-mpegURL"
        url.lowercase().contains(".mpd") -> "application/dash+xml"
        else -> "video/*"
    }
    try {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), mimeType)
            putExtra("title", request.title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(viewIntent, "Cast \"${request.title}\" via TV / Cast App")
        context.startActivity(chooser)
    } catch (_: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(fallback, "Open Stream in Cast App"))
        } catch (_: Exception) {
            Toast.makeText(context, "No external Cast app found. Use Wireless Display Cast.", Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerSleepTimerSheetContent(
    controller: SanFlixPlaybackController,
    onDismiss: () -> Unit
) {
    val presets = listOf(5, 10, 15, 30, 45, 60, 90, 120)
    var customMinutes by remember {
        mutableFloatStateOf(
            controller.sleepTimerMinutesSelected.takeIf { it > 0 }?.toFloat() ?: 30f
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SheetAmber.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Bedtime,
                    contentDescription = "Night Sleep Timer",
                    tint = SheetAmber,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Night Sleep Timer",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    color = Color.White
                )
                Text(
                    text = "Auto-pause movie, live TV or music after set time",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA1A1AA)
                )
            }
        }

        if (controller.isSleepTimerActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SheetAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, SheetAmber.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "PAUSING IN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = SheetAmber
                        )
                        Text(
                            text = controller.formattedSleepTimer(),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 26.sp,
                            color = Color.White
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { controller.extendSleepTimer(5) }
                                .testTag("sleep_timer_extend_5m_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add 5 minutes",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("5m", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    controller.cancelSleepTimer(showToast = true)
                                    onDismiss()
                                }
                                .testTag("sleep_timer_cancel_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = SheetCrimson.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TimerOff,
                                    contentDescription = "Turn off sleep timer",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Off", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "QUICK NIGHT PRESETS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = Color(0xFFA1A1AA)
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { mins ->
                val isSelected = controller.isSleepTimerActive && controller.sleepTimerMinutesSelected == mins
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            controller.startSleepTimer(mins)
                            onDismiss()
                        }
                        .testTag("sleep_timer_preset_${mins}m"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) SheetAmber else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) SheetAmber else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    Text(
                        text = if (mins >= 60) {
                            val h = mins / 60
                            val rem = mins % 60
                            if (rem == 0) "${h} hr" else "${h}h ${rem}m"
                        } else {
                            "$mins min"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) Color.Black else Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Custom Duration Slider
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.05f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Duration",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "${customMinutes.roundToInt()} min",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = SheetAmber
                    )
                }
                Slider(
                    value = customMinutes,
                    onValueChange = { customMinutes = it },
                    valueRange = 1f..180f,
                    colors = SliderDefaults.colors(
                        thumbColor = SheetAmber,
                        activeTrackColor = SheetAmber,
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                    )
                )
                Button(
                    onClick = {
                        controller.startSleepTimer(customMinutes.roundToInt())
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("sleep_timer_custom_start_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SheetAmber,
                        contentColor = Color.Black
                    )
                ) {
                    Text(
                        text = "Start ${customMinutes.roundToInt()} Min Sleep Timer",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Smooth Audio Fade-Out Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Smooth Audio Fade-Out",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = "Gently lowers volume in last 5 seconds before pausing",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA1A1AA)
                )
            }
            Switch(
                checked = controller.sleepTimerFadeOut,
                onCheckedChange = { controller.sleepTimerFadeOut = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = SheetAmber
                )
            )
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun PlayerPipChoiceSheetContent(
    supportsSystemPip: Boolean,
    onSelectInAppPip: () -> Unit,
    onSelectSystemPip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Picture-in-Picture (PiP) Mode",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 19.sp,
            color = Color.White
        )
        Text(
            text = "Choose where you want the floating mini-player to appear:",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA1A1AA)
        )

        CastActionTile(
            icon = Icons.Filled.PictureInPictureAlt,
            title = "Floating PiP Inside App (Recommended)",
            subtitle = "Draggable mini player stays inside SanFlix while you browse Home, Live TV & Movies",
            accent = SheetCrimson,
            tag = "pip_choice_in_app_button",
            onClick = onSelectInAppPip
        )

        if (supportsSystemPip) {
            CastActionTile(
                icon = Icons.Filled.PhoneAndroid,
                title = "Phone Home Screen PiP",
                subtitle = "Pop video out onto your phone home screen while using other apps",
                accent = Color(0xFF2563EB),
                tag = "pip_choice_system_home_button",
                onClick = onSelectSystemPip
            )
        }

        Spacer(Modifier.height(14.dp))
    }
}
