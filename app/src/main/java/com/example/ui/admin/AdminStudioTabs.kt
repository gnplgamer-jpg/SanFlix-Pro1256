package com.example.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminAdsConfig
import com.example.data.model.AdminNotificationItem
import com.example.data.model.AppUpdateConfig
import com.example.data.model.BrokenLinkReport
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.ui.screens.StudioSpringToggle
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

// =====================================================================
// TAB 3: USERS DIRECTORY
// =====================================================================
@Composable
internal fun AdminUsersTab(
    users: List<UserProfile>,
    onUpdateUser: (
        userId: String,
        displayName: String,
        blocked: Boolean,
        dataSaverEnabled: Boolean,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onToast: (String) -> Unit
) {
    val blockedCount = remember(users) { users.count { it.blocked } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "REGISTERED USERS",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                    Text(
                        text = if (blockedCount > 0) {
                            "${users.size} synced users • $blockedCount blocked • Edit name, HD/Lite mode, or Block access."
                        } else {
                            "Google-synced profiles from /users • Edit name, switch HD/Lite mode, or Block access."
                        },
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 11.sp,
                        color = AdminPalette.TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AdminPalette.Crimson.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${users.size}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (users.isEmpty()) {
            AdminEmptyPlaceholder(
                title = "No Synced Accounts Yet",
                subtitle = "Users who sign in via Google inside the Profile tab will appear here in real time."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                users.forEach { user ->
                    var isEditing by remember(user.id) { mutableStateOf(false) }
                    var draftName by remember(user.id, user.displayName) {
                        mutableStateOf(user.displayName.ifBlank { "SanFlix Viewer" })
                    }
                    var isUpdating by remember(user.id) { mutableStateOf(false) }

                    AdminSectionCard(
                        borderColor = if (user.blocked) AdminPalette.Crimson.copy(alpha = 0.55f)
                        else AdminPalette.Border
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (user.blocked) Color(0xFFEF4444).copy(alpha = 0.25f)
                                            else AdminPalette.Crimson.copy(alpha = 0.18f)
                                        )
                                        .border(
                                            1.dp,
                                            if (user.blocked) Color(0xFFEF4444) else AdminPalette.Crimson.copy(alpha = 0.45f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (user.blocked) Icons.Filled.Block else Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = if (user.blocked) Color(0xFFFCA5A5) else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName.ifBlank { "SanFlix Viewer" },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = if (user.blocked) Color(0xFFFCA5A5) else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = user.email.ifBlank { user.id },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        color = AdminPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (user.blocked) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = AdminPalette.Crimson.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "BLOCKED",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            color = Color(0xFFFCA5A5),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (user.dataSaverEnabled) AdminPalette.Emerald.copy(alpha = 0.18f)
                                        else Color.White.copy(alpha = 0.07f)
                                    ) {
                                        Text(
                                            text = if (user.dataSaverEnabled) "LITE MODE" else "HD MODE",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            color = if (user.dataSaverEnabled) AdminPalette.Emerald else AdminPalette.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            if (isEditing) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AdminInputField(
                                        value = draftName,
                                        onValueChange = { draftName = it },
                                        placeholder = "User display name",
                                        modifier = Modifier.weight(1f),
                                        testTag = "admin_user_name_input_${user.id}"
                                    )
                                    Surface(
                                        onClick = {
                                            if (isUpdating) return@Surface
                                            isUpdating = true
                                            onUpdateUser(
                                                user.id,
                                                draftName,
                                                user.blocked,
                                                user.dataSaverEnabled
                                            ) { ok, msg ->
                                                isUpdating = false
                                                if (ok) isEditing = false
                                                onToast(msg)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = AdminPalette.Emerald,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("admin_user_save_${user.id}")
                                    ) {
                                        Text(
                                            text = if (isUpdating) "..." else "Save",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = Color.Black,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = AdminPalette.Border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { isEditing = !isEditing },
                                    shape = RoundedCornerShape(9.dp),
                                    color = AdminPalette.BlueAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, AdminPalette.BlueAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_user_edit_${user.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit user name",
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (isEditing) " Cancel" else " Edit",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            color = Color(0xFFDBEAFE)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        if (isUpdating) return@Surface
                                        isUpdating = true
                                        val nextLite = !user.dataSaverEnabled
                                        onUpdateUser(
                                            user.id,
                                            user.displayName.ifBlank { "SanFlix Viewer" },
                                            user.blocked,
                                            nextLite
                                        ) { _, msg ->
                                            isUpdating = false
                                            onToast(msg)
                                        }
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, AdminPalette.Border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_user_mode_${user.id}")
                                ) {
                                    Text(
                                        text = if (user.dataSaverEnabled) "Set HD" else "Set Lite",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = Color(0xFFE4E4E7),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
                                    )
                                }

                                Surface(
                                    onClick = {
                                        if (isUpdating) return@Surface
                                        isUpdating = true
                                        val nextBlocked = !user.blocked
                                        onUpdateUser(
                                            user.id,
                                            user.displayName.ifBlank { "SanFlix Viewer" },
                                            nextBlocked,
                                            user.dataSaverEnabled
                                        ) { _, msg ->
                                            isUpdating = false
                                            onToast(msg)
                                        }
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (user.blocked) AdminPalette.Emerald.copy(alpha = 0.18f)
                                    else AdminPalette.Crimson.copy(alpha = 0.18f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (user.blocked) AdminPalette.Emerald.copy(alpha = 0.5f)
                                        else AdminPalette.Crimson.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_user_block_${user.id}")
                                ) {
                                    Text(
                                        text = if (user.blocked) "Unblock" else "Block",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.5.sp,
                                        color = if (user.blocked) AdminPalette.Emerald else Color(0xFFFCA5A5),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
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

// =====================================================================
// TAB 4: NOTIFICATIONS (PUSH ALERT & NOTIFICATIONS SENDER)
// =====================================================================
@Composable
internal fun AdminAlertsTab(
    notifications: List<AdminNotificationItem>,
    onSendManualAlert: (
        title: String,
        message: String,
        posterUrl: String,
        targetContentId: String,
        type: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onDeleteNotification: (AdminNotificationItem, (Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var posterUrl by remember { mutableStateOf("") }
    var targetContentId by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("CONTENT") }
    var isSending by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(
                    text = "PUSH ALERT & NOTIFICATIONS SENDER",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                AdminInputField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Alert Title",
                    testTag = "admin_n_title"
                )
                AdminInputField(
                    value = message,
                    onValueChange = { message = it },
                    placeholder = "Notification message body",
                    singleLine = false,
                    minLines = 2,
                    testTag = "admin_n_message"
                )
                AdminInputField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    placeholder = "posterUrl (BigPicture preview)",
                    testTag = "admin_n_poster"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdminInputField(
                        value = targetContentId,
                        onValueChange = { targetContentId = it },
                        placeholder = "targetContentId",
                        modifier = Modifier.weight(1.2f),
                        testTag = "admin_n_target"
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("CONTENT", "UPDATE").forEach { opt ->
                            val active = type == opt
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (active) AdminPalette.Crimson.copy(alpha = 0.22f)
                                        else AdminPalette.InputBg
                                    )
                                    .border(
                                        1.dp,
                                        if (active) AdminPalette.Crimson else AdminPalette.Border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { type = opt }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = opt,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (active) Color.White else AdminPalette.TextSecondary
                                )
                            }
                        }
                    }
                }

                AdminCrimsonButton(
                    text = if (isSending) "SENDING..." else "SEND ALERT TO SANFLIX_ALL_USERS",
                    enabled = !isSending,
                    testTag = "admin_send_alert_btn",
                    onClick = {
                        if (title.trim().isEmpty() || message.trim().isEmpty()) {
                            onToast("Enter alert title & message")
                            return@AdminCrimsonButton
                        }
                        isSending = true
                        onSendManualAlert(title, message, posterUrl, targetContentId, type) { ok, msg ->
                            isSending = false
                            if (ok) {
                                title = ""
                                message = ""
                                posterUrl = ""
                                targetContentId = ""
                            }
                            onToast(msg)
                        }
                    }
                )
            }
        }

        if (notifications.isEmpty()) {
            AdminEmptyPlaceholder(
                title = "No Alerts Sent Yet",
                subtitle = "Manual broadcasts and auto-published release alerts appear here."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "NOTIFICATION HISTORY (${notifications.size})",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.8.sp,
                    color = AdminPalette.TextSecondary
                )
                notifications.forEach { alert ->
                    AdminSectionCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = alert.title,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White.copy(alpha = 0.09f)
                                    ) {
                                        Text(
                                            text = alert.category,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            color = Color(0xFFD4D4D8),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = alert.message,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 11.sp,
                                    color = AdminPalette.TextSecondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    onDeleteNotification(alert) { _, msg -> onToast(msg) }
                                },
                                modifier = Modifier.testTag("admin_delete_alert_${alert.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete notification ${alert.title}",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(18.dp)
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
// TAB 5: BROKEN LINK REPORTS MANAGEMENT
// =====================================================================
@Composable
internal fun AdminReportsTab(
    reports: List<BrokenLinkReport>,
    onResolveReport: (report: BrokenLinkReport, newStreamUrl: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onDeleteReport: (report: BrokenLinkReport, onResult: (Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    val openCount = remember(reports) { reports.count { !it.resolved } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BROKEN LINK REPORTS",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                    Text(
                        text = "User-submitted playback/download reports. Paste a fixed stream URL to Quick Update & Resolve in one tap.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 11.sp,
                        color = AdminPalette.TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (openCount > 0) AdminPalette.Crimson else AdminPalette.Emerald.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = if (openCount > 0) "$openCount OPEN" else "ALL CLEAR",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        color = if (openCount > 0) Color.White else AdminPalette.Emerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (reports.isEmpty()) {
            AdminEmptyPlaceholder(
                title = "No Broken Link Reports",
                subtitle = "When users tap 'Report Broken Link' on any Movie or Series, the report arrives here immediately."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                reports.forEach { report ->
                    var quickUpdateUrl by remember(report.id) { mutableStateOf(report.updatedUrl) }
                    var isResolving by remember(report.id) { mutableStateOf(false) }

                    AdminSectionCard(
                        borderColor = if (report.resolved) AdminPalette.Emerald.copy(alpha = 0.35f)
                        else AdminPalette.Crimson.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (report.resolved) Icons.Filled.CheckCircle else Icons.Filled.ReportProblem,
                                        contentDescription = null,
                                        tint = if (report.resolved) AdminPalette.Emerald else AdminPalette.Crimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = report.contentTitle,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (report.resolved) AdminPalette.Emerald.copy(alpha = 0.16f)
                                        else AdminPalette.Crimson.copy(alpha = 0.18f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (report.resolved) AdminPalette.Emerald.copy(alpha = 0.4f)
                                            else AdminPalette.Crimson.copy(alpha = 0.5f)
                                        )
                                    ) {
                                        Text(
                                            text = if (report.resolved) "RESOLVED" else "PENDING",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 9.sp,
                                            color = if (report.resolved) AdminPalette.Emerald else Color(0xFFFCA5A5),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onDeleteReport(report) { _, msg -> onToast(msg) }
                                        },
                                        modifier = Modifier.testTag("admin_delete_report_${report.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete report ${report.contentTitle}",
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Failed URL pill box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .border(1.dp, AdminPalette.Border, RoundedCornerShape(9.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Failed URL: ${report.failedUrl.ifBlank { "(empty / missing streamUrl)" }}",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFCA5A5),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // User Comment
                            if (report.description.isNotBlank()) {
                                Text(
                                    text = "User Comment: \"${report.description}\"",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFE5E5E5)
                                )
                            }

                            if (!report.resolved) {
                                HorizontalDivider(color = AdminPalette.Border)

                                AdminLabeledInput(
                                    label = "Quick Update Stream URL",
                                    value = quickUpdateUrl,
                                    onValueChange = { quickUpdateUrl = it },
                                    placeholder = "https://cdn.../fixed-stream.m3u8",
                                    testTag = "admin_report_fix_url_${report.id}"
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            if (isResolving) return@Surface
                                            if (quickUpdateUrl.isBlank()) {
                                                onToast("Paste a working stream URL first")
                                                return@Surface
                                            }
                                            isResolving = true
                                            onResolveReport(report, quickUpdateUrl) { _, msg ->
                                                isResolving = false
                                                onToast(msg)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = AdminPalette.Crimson,
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .testTag("admin_report_update_resolve_${report.id}")
                                    ) {
                                        Text(
                                            text = if (isResolving) "Updating..." else "Update & Resolve",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                        )
                                    }

                                    Surface(
                                        onClick = {
                                            if (isResolving) return@Surface
                                            isResolving = true
                                            onResolveReport(report, "") { _, msg ->
                                                isResolving = false
                                                onToast(msg)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = AdminPalette.InputBg,
                                        border = BorderStroke(1.dp, AdminPalette.Border),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_report_mark_resolved_${report.id}")
                                    ) {
                                        Text(
                                            text = "Mark Resolved",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color(0xFFD4D4D8),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                        )
                                    }
                                }
                            } else if (report.updatedUrl.isNotBlank()) {
                                Text(
                                    text = "Fixed URL: ${report.updatedUrl}",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    color = AdminPalette.Emerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
// TAB 6: APP UPDATE + UNITY ADS SWITCHBOARD + WHATSAPP SUPPORT
// =====================================================================
@Composable
internal fun AdminAppUpdateTab(
    adsConfig: AdminAdsConfig,
    appUpdateConfig: AppUpdateConfig?,
    supportConfig: SupportConfig,
    onSaveAdsConfig: (
        enableRealAds: Boolean,
        unityGameId: String,
        rewardedPlacementId: String,
        interstitialPlacementId: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onPublishOtaRelease: (
        latestVersion: String,
        apkUrl: String,
        releaseNotes: String,
        inviteLink: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onSaveTikTokSupport: (
        tiktokUrl: String,
        supportMessage: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onToast: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var latestVersion by remember {
        mutableStateOf(appUpdateConfig?.latestVersion?.ifBlank { com.example.BuildConfig.VERSION_NAME } ?: com.example.BuildConfig.VERSION_NAME)
    }
    var apkUrl by remember { mutableStateOf(appUpdateConfig?.downloadUrl.orEmpty()) }
    var inviteLink by remember { mutableStateOf(appUpdateConfig?.inviteLink.orEmpty()) }
    var releaseNotes by remember {
        mutableStateOf(appUpdateConfig?.releaseNotes?.joinToString("\n").orEmpty())
    }
    var isSavingOta by remember { mutableStateOf(false) }

    var realAdsEnabled by remember { mutableStateOf(adsConfig.enableRealAds) }
    var gameId by remember { mutableStateOf(adsConfig.unityGameId) }
    var rewardedId by remember { mutableStateOf(adsConfig.rewardedPlacementId) }
    var interstitialId by remember { mutableStateOf(adsConfig.interstitialPlacementId) }
    var isSavingAds by remember { mutableStateOf(false) }

    var tiktokUrl by remember { mutableStateOf(supportConfig.tiktokUrl) }
    var supportMessage by remember { mutableStateOf(supportConfig.supportMessage) }
    var isSavingSupport by remember { mutableStateOf(false) }

    LaunchedEffect(appUpdateConfig) {
        if (appUpdateConfig != null) {
            if (appUpdateConfig.latestVersion.isNotBlank()) latestVersion = appUpdateConfig.latestVersion
            if (appUpdateConfig.downloadUrl.isNotBlank()) apkUrl = appUpdateConfig.downloadUrl
            if (appUpdateConfig.inviteLink.isNotBlank()) inviteLink = appUpdateConfig.inviteLink
            if (appUpdateConfig.releaseNotes.isNotEmpty()) {
                releaseNotes = appUpdateConfig.releaseNotes.joinToString("\n")
            }
        }
    }

    LaunchedEffect(adsConfig) {
        realAdsEnabled = adsConfig.enableRealAds
        if (adsConfig.unityGameId.isNotBlank()) gameId = adsConfig.unityGameId
        if (adsConfig.rewardedPlacementId.isNotBlank()) rewardedId = adsConfig.rewardedPlacementId
        if (adsConfig.interstitialPlacementId.isNotBlank()) interstitialId = adsConfig.interstitialPlacementId
    }

    LaunchedEffect(supportConfig) {
        if (supportConfig.tiktokUrl.isNotBlank()) tiktokUrl = supportConfig.tiktokUrl
        if (supportConfig.supportMessage.isNotBlank()) supportMessage = supportConfig.supportMessage
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. OTA App Update Publisher
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "OTA APP UPDATE PUBLISHER",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )
                Text(
                    text = "Current APK: v${com.example.BuildConfig.VERSION_NAME} (Code ${com.example.BuildConfig.VERSION_CODE})",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 11.sp,
                    color = AdminPalette.TextSecondary
                )

                AdminLabeledInput(
                    label = "latest_version",
                    value = latestVersion,
                    onValueChange = { latestVersion = it },
                    placeholder = "2.0.0",
                    testTag = "admin_ota_version"
                )
                AdminLabeledInput(
                    label = "apk_url",
                    value = apkUrl,
                    onValueChange = { apkUrl = it },
                    placeholder = "https://.../sanflix-pro-latest.apk",
                    testTag = "admin_ota_url"
                )
                AdminLabeledInput(
                    label = "invite_link (Used by Share SanFlix-Pro in Profile)",
                    value = inviteLink,
                    onValueChange = { inviteLink = it },
                    placeholder = "https://sanflix.pro/download or Telegram/Drive invite link",
                    testTag = "admin_ota_invite_link"
                )
                if (inviteLink.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("SanFlix-Pro Invite", inviteLink.trim()))
                                onToast("Invite link copied to clipboard")
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = AdminPalette.Emerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, AdminPalette.Emerald.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("admin_ota_copy_invite_btn")
                        ) {
                            Text(
                                text = "Copy Invite Link",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = AdminPalette.Emerald,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Watch HD Movies, Web Series & Live TV on SanFlix-Pro!\nDownload & Join: ${inviteLink.trim()}"
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Invite Link"))
                                }.onFailure {
                                    onToast("Unable to open share menu")
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = AdminPalette.BlueAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, AdminPalette.BlueAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("admin_ota_share_invite_btn")
                        ) {
                            Text(
                                text = "Test Share",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFFDBEAFE),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp)
                            )
                        }
                    }
                }
                AdminLabeledInput(
                    label = "release_notes",
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it },
                    placeholder = "What changed in this build...",
                    singleLine = false,
                    minLines = 3,
                    testTag = "admin_ota_notes"
                )

                AdminCrimsonButton(
                    text = if (isSavingOta) "PUBLISHING..." else "PUBLISH OTA RELEASE",
                    enabled = !isSavingOta,
                    testTag = "admin_publish_ota_btn",
                    onClick = {
                        if (latestVersion.trim().isEmpty()) {
                            onToast("Enter latest version")
                            return@AdminCrimsonButton
                        }
                        isSavingOta = true
                        onPublishOtaRelease(latestVersion, apkUrl, releaseNotes, inviteLink) { _, msg ->
                            isSavingOta = false
                            onToast(msg)
                        }
                    }
                )
            }
        }

        // 2. Unity Ads Switchboard
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "UNITY ADS SWITCHBOARD",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (realAdsEnabled) "Live Mode (enable_real_ads = true)"
                            else "Test Mode (enable_real_ads = false)",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Switch ON only when ready for live Unity Ads",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.5.sp,
                            color = AdminPalette.TextSecondary
                        )
                    }
                    StudioSpringToggle(
                        checked = realAdsEnabled,
                        onCheckedChange = { realAdsEnabled = it },
                        isEmerald = false,
                        testTag = "admin_ads_real_switch"
                    )
                }

                HorizontalDivider(color = AdminPalette.Border)

                AdminLabeledInput(
                    label = "unity_game_id",
                    value = gameId,
                    onValueChange = { gameId = it },
                    placeholder = "Unity Game ID",
                    testTag = "admin_ads_game_id"
                )
                AdminLabeledInput(
                    label = "rewarded_placement_id (Ultra Boost HDR)",
                    value = rewardedId,
                    onValueChange = { rewardedId = it },
                    placeholder = "Rewarded_Android",
                    testTag = "admin_ads_rewarded_id"
                )
                AdminLabeledInput(
                    label = "interstitial_placement_id (Daily 1-Ad)",
                    value = interstitialId,
                    onValueChange = { interstitialId = it },
                    placeholder = "Interstitial_Android",
                    testTag = "admin_ads_interstitial_id"
                )

                AdminCrimsonButton(
                    text = if (isSavingAds) "SAVING..." else "SAVE ADS CONFIG",
                    enabled = !isSavingAds,
                    testTag = "admin_save_ads_btn",
                    onClick = {
                        isSavingAds = true
                        onSaveAdsConfig(realAdsEnabled, gameId, rewardedId, interstitialId) { _, msg ->
                            isSavingAds = false
                            onToast(msg)
                        }
                    }
                )
            }
        }

        // 3. Dynamic TikTok Help & Support Configurator
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "TIKTOK HELP & SUPPORT",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                AdminLabeledInput(
                    label = "Official TikTok Profile / Support Link",
                    value = tiktokUrl,
                    onValueChange = { tiktokUrl = it },
                    placeholder = SupportConfig.DEFAULT_TIKTOK_URL,
                    testTag = "admin_tiktok_url"
                )
                AdminLabeledInput(
                    label = "Support Card Description",
                    value = supportMessage,
                    onValueChange = { supportMessage = it },
                    placeholder = SupportConfig.DEFAULT_SUPPORT_MESSAGE,
                    testTag = "admin_tiktok_message"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("admin_save_tiktok_btn")
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFE2C55), Color(0xFFE50914))
                            )
                        )
                        .clickable(enabled = !isSavingSupport) {
                            isSavingSupport = true
                            onSaveTikTokSupport(tiktokUrl, supportMessage) { _, msg ->
                                isSavingSupport = false
                                onToast(msg)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSavingSupport) "SAVING..." else "SAVE TIKTOK SUPPORT",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.9.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminEmptyPlaceholder(
    title: String,
    subtitle: String
) {
    AdminSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 11.5.sp,
                color = AdminPalette.TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
