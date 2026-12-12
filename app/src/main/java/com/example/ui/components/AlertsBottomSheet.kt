package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.AdminNotificationItem
import com.example.notifications.NotificationTopicManager
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAlertsBottomSheet(
    notifications: List<AdminNotificationItem>,
    pushEnabled: Boolean,
    notifyNewMovies: Boolean = true,
    notifySeriesAndEpisodes: Boolean = true,
    notifyLiveTvUpdates: Boolean = true,
    notifyAppUpdates: Boolean = true,
    onTogglePush: (Boolean) -> Unit,
    onToggleNewMovies: (Boolean) -> Unit = {},
    onToggleSeriesAndEpisodes: (Boolean) -> Unit = {},
    onToggleLiveTvUpdates: (Boolean) -> Unit = {},
    onToggleAppUpdates: (Boolean) -> Unit = {},
    onNotificationClicked: (AdminNotificationItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hasPermission by remember {
        mutableStateOf(NotificationTopicManager.hasNotificationPermission(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var showCategoryPrefs by remember { mutableStateOf(true) }
    val effectivePush = pushEnabled && hasPermission

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || NotificationTopicManager.hasNotificationPermission(context)
        if (!granted) permissionDeniedOnce = true
        onTogglePush(granted)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF111116),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.80f),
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
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (effectivePush) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsNone
                        },
                        contentDescription = null,
                        tint = Color(0xFFFF3B47),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Notifications & Alerts",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                }

                Switch(
                    checked = effectivePush,
                    onCheckedChange = { want ->
                        if (want && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !NotificationTopicManager.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onTogglePush(want)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFFE50914),
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF26262E)
                    ),
                    modifier = Modifier.testTag("home_alerts_push_switch")
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE50914).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Notification Permission Required",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Allow alerts for new movies, Live TV channels & app updates.",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFD4D4D8)
                            )
                        }
                        Button(
                            onClick = {
                                if (permissionDeniedOnce) {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                } else {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("alerts_sheet_allow_permission_button")
                        ) {
                            Text(
                                text = if (permissionDeniedOnce) "Settings" else "Allow",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // 4 Granular Category Notification Preferences
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.04f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCategoryPrefs = !showCategoryPrefs },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NOTIFICATION PREFERENCES",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            color = Color(0xFFD4D4D8)
                        )
                        Text(
                            text = if (showCategoryPrefs) "Hide" else "Customize",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color(0xFFFF3B47)
                        )
                    }

                    if (showCategoryPrefs) {
                        NotificationPreferenceToggleRow(
                            title = "New Movies",
                            subtitle = "Alerts when new movies are published",
                            checked = effectivePush && notifyNewMovies,
                            enabled = effectivePush,
                            testTag = "pref_notify_new_movies",
                            onCheckedChange = onToggleNewMovies
                        )
                        NotificationPreferenceToggleRow(
                            title = "Web Series & Episodes",
                            subtitle = "New series, seasons & episode releases",
                            checked = effectivePush && notifySeriesAndEpisodes,
                            enabled = effectivePush,
                            testTag = "pref_notify_series_episodes",
                            onCheckedChange = onToggleSeriesAndEpisodes
                        )
                        NotificationPreferenceToggleRow(
                            title = "Live TV Updates",
                            subtitle = "New Live TV channels added to SanFlix Pro",
                            checked = effectivePush && notifyLiveTvUpdates,
                            enabled = effectivePush,
                            testTag = "pref_notify_live_tv",
                            onCheckedChange = onToggleLiveTvUpdates
                        )
                        NotificationPreferenceToggleRow(
                            title = "Important App Updates",
                            subtitle = "New versions, fixes & playback upgrades",
                            checked = effectivePush && notifyAppUpdates,
                            enabled = effectivePush,
                            testTag = "pref_notify_app_updates",
                            onCheckedChange = onToggleAppUpdates
                        )
                    }
                }
            }

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No Alerts Published Yet",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                        Text(
                            text = "New uploads, Live TV channels & App Updates will appear here.",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFA3A3A3)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications.take(12), key = { it.id }) { alert ->
                        val cat = alert.category.uppercase()
                        val icon = when {
                            cat.contains("UPDATE") -> Icons.Outlined.SystemUpdate
                            cat.contains("LIVE") -> Icons.Outlined.LiveTv
                            else -> Icons.Outlined.Movie
                        }
                        val timeText = alert.createdAt?.toDate()?.time?.let { ts ->
                            DateUtils.getRelativeTimeSpanString(
                                ts,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS
                            ).toString()
                        }.orEmpty()

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onNotificationClicked(alert)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (alert.posterUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = alert.posterUrl,
                                        contentDescription = alert.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFE50914).copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = Color(0xFFFF3B47),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = alert.title,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = alert.message,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = Color(0xFFA3A3A3),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (timeText.isNotBlank()) {
                                        Text(
                                            text = timeText,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 10.sp,
                                            color = Color(0xFF737373)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SanFlixNotificationPermissionDialog(
    onAllowClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    Dialog(onDismissRequest = onDismissClick) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF111116),
            border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.35f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("notification_permission_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFE50914), Color(0xFFF43F5E))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Allow Notifications",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Stay Updated on SanFlix-Pro",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Allow notification permission to receive instant alerts for new Movies, Live TV channels, and important updates.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFFA1A1AA),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionBenefitRow(
                        icon = Icons.Outlined.Movie,
                        text = "Instant alerts when new Movies & Series drop"
                    )
                    PermissionBenefitRow(
                        icon = Icons.Outlined.LiveTv,
                        text = "Live TV channel updates & special streams"
                    )
                    PermissionBenefitRow(
                        icon = Icons.Outlined.SystemUpdate,
                        text = "Important app updates & playback fixes"
                    )
                }

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onAllowClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permission_allow_notifications_button")
                ) {
                    Text(
                        text = "Allow Notifications",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(6.dp))

                TextButton(
                    onClick = onDismissClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("permission_not_now_button")
                ) {
                    Text(
                        text = "Not Now",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = Color(0xFFA1A1AA)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBenefitRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFFF3B47),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 12.sp,
            color = Color(0xFFE4E4E7)
        )
    }
}

@Composable
private fun NotificationPreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = if (enabled) Color.White else Color(0xFF737373)
            )
            Text(
                text = subtitle,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 10.5.sp,
                color = Color(0xFF8E8E98)
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFFE50914),
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF26262E)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
