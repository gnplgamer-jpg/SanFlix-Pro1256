package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.live.LiveTvFeedRepository
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

private const val VERIFIED_JSON_SAMPLE = """[
  {
    "channel_name": "B4U Movies",
    "category": "Movies",
    "region": "India",
    "language": "Hindi",
    "featured": true,
    "logo_url": "https://i.imgur.com/M9kMFJl.png",
    "stream_url": "https://cdnb4u.wiseplayout.com/B4U_Movies/HD1080/HD1080.m3u8"
  }
]"""

@Composable
internal fun AdminLiveTvCmsTab(
    activeLiveCount: Int,
    firestoreLiveCount: Int,
    onRefreshLiveFeeds: () -> Unit,
    onSyncOfficialLiveToCms: (onResult: (Boolean, String) -> Unit) -> Unit,
    onImportM3uToCms: (playlistUrl: String, defaultRegion: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onImportJsonToCms: (jsonText: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    var m3uUrl by remember { mutableStateOf(LiveTvFeedRepository.IPTV_INDIA_URL) }
    var selectedRegion by remember { mutableStateOf("India") }
    var jsonPayload by remember { mutableStateOf("") }
    var isSyncingOfficial by remember { mutableStateOf(false) }
    var isImportingM3u by remember { mutableStateOf(false) }
    var isImportingJson by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. LIVE TV DYNAMIC CMS OVERVIEW CARD
        AdminSectionCard(borderColor = AdminPalette.Crimson.copy(alpha = 0.45f)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = "Live TV CMS",
                            tint = AdminPalette.Crimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "DYNAMIC LIVE TV CMS",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.5.sp,
                                letterSpacing = 0.8.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Firebase Firestore /live_tv • Official Logos & Verified HTTPS HLS Only",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 10.5.sp,
                                color = AdminPalette.TextSecondary
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            onRefreshLiveFeeds()
                            onToast("Refreshing live official FTA feeds...")
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = AdminPalette.InputBg,
                        border = BorderStroke(1.dp, AdminPalette.Border),
                        modifier = Modifier.testTag("admin_live_cms_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh live feeds",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(16.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CmsMetricBox(
                        label = "FIRESTORE CMS",
                        value = "$firestoreLiveCount",
                        accent = AdminPalette.Emerald,
                        modifier = Modifier.weight(1f)
                    )
                    CmsMetricBox(
                        label = "ACTIVE VERIFIED",
                        value = "$activeLiveCount",
                        accent = AdminPalette.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }

                AdminCrimsonButton(
                    text = if (isSyncingOfficial) "SYNCING OFFICIAL CHANNELS..."
                    else "SYNC OFFICIAL FTA CHANNELS TO FIRESTORE",
                    enabled = !isSyncingOfficial,
                    testTag = "admin_sync_official_live_btn",
                    onClick = {
                        isSyncingOfficial = true
                        onSyncOfficialLiveToCms { _, msg ->
                            isSyncingOfficial = false
                            onToast(msg)
                        }
                    }
                )
            }
        }

        // 2. M3U PLAYLIST URL CMS IMPORTER
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "M3U PLAYLIST URL IMPORTER",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFE5E5E5)
                    )
                }

                Text(
                    text = "Tap a verified official FTA feed or paste any licensed HTTPS .m3u playlist URL. Only channels with valid official logos and HTTPS HLS streams are imported.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.5.sp,
                    color = AdminPalette.TextSecondary
                )

                // Quick Preset Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf(
                        Triple("India FTA", LiveTvFeedRepository.IPTV_INDIA_URL, "India"),
                        Triple("Nepal FTA", LiveTvFeedRepository.IPTV_NEPAL_URL, "Nepal"),
                        Triple("Music FTA", LiveTvFeedRepository.IPTV_MUSIC_URL, "India"),
                        Triple("Sports FTA", LiveTvFeedRepository.IPTV_SPORTS_URL, "India"),
                        Triple("Kids FTA", LiveTvFeedRepository.IPTV_KIDS_URL, "India")
                    ).forEach { (label, url, region) ->
                        val active = m3uUrl.equals(url, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (active) AdminPalette.Crimson.copy(alpha = 0.22f)
                                    else AdminPalette.InputBg
                                )
                                .border(
                                    1.dp,
                                    if (active) AdminPalette.Crimson else AdminPalette.Border,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    m3uUrl = url
                                    selectedRegion = region
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = if (active) Color.White else AdminPalette.TextSecondary
                            )
                        }
                    }
                }

                AdminLabeledInput(
                    label = "M3U Playlist HTTPS URL",
                    value = m3uUrl,
                    onValueChange = { m3uUrl = it },
                    placeholder = "https://.../playlist.m3u",
                    testTag = "admin_cms_m3u_url"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Nepal", "India", "Global").forEach { region ->
                        val selected = selectedRegion == region
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.14f)
                                    else AdminPalette.InputBg
                                )
                                .border(
                                    1.dp,
                                    if (selected) Color.White.copy(alpha = 0.45f) else AdminPalette.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedRegion = region }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = region,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (selected) Color.White else AdminPalette.TextSecondary
                            )
                        }
                    }
                }

                AdminCrimsonButton(
                    text = if (isImportingM3u) "IMPORTING M3U PLAYLIST..." else "IMPORT M3U TO FIRESTORE CMS",
                    enabled = !isImportingM3u,
                    testTag = "admin_import_m3u_btn",
                    onClick = {
                        if (m3uUrl.isBlank()) {
                            onToast("Enter an HTTPS M3U playlist URL")
                            return@AdminCrimsonButton
                        }
                        isImportingM3u = true
                        onImportM3uToCms(m3uUrl, selectedRegion) { _, msg ->
                            isImportingM3u = false
                            onToast(msg)
                        }
                    }
                )
            }
        }

        // 3. BULK JSON CMS IMPORTER
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BULK JSON CMS IMPORTER",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFE5E5E5)
                    )
                    Surface(
                        onClick = { jsonPayload = VERIFIED_JSON_SAMPLE },
                        shape = RoundedCornerShape(8.dp),
                        color = AdminPalette.InputBg,
                        border = BorderStroke(1.dp, AdminPalette.Border),
                        modifier = Modifier.testTag("admin_cms_load_json_sample")
                    ) {
                        Text(
                            text = "Load Template",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = "Paste a JSON array with channel_name, logo_url (official PNG/JPG), stream_url (working HTTPS .m3u8), category, region, language, and featured.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.5.sp,
                    color = AdminPalette.TextSecondary
                )

                HorizontalDivider(color = AdminPalette.Border)

                AdminInputField(
                    value = jsonPayload,
                    onValueChange = { jsonPayload = it },
                    placeholder = "[{\"channel_name\":\"...\",\"logo_url\":\"https://...\",\"stream_url\":\"https://.../index.m3u8\"}]",
                    singleLine = false,
                    minLines = 5,
                    testTag = "admin_cms_json_input"
                )

                AdminCrimsonButton(
                    text = if (isImportingJson) "IMPORTING JSON..." else "IMPORT JSON TO FIRESTORE CMS",
                    enabled = !isImportingJson,
                    testTag = "admin_import_json_btn",
                    onClick = {
                        if (jsonPayload.isBlank()) {
                            onToast("Paste a JSON channel array first")
                            return@AdminCrimsonButton
                        }
                        isImportingJson = true
                        onImportJsonToCms(jsonPayload) { ok, msg ->
                            isImportingJson = false
                            if (ok) jsonPayload = ""
                            onToast(msg)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CmsMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            letterSpacing = 0.7.sp,
            color = AdminPalette.TextMuted
        )
        Text(
            text = value,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 20.sp,
            color = accent
        )
    }
}
