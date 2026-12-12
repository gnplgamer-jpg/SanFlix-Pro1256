package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EpisodeItem
import com.example.player.StreamLinkResolver
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

internal fun isEpisodicMediaFormat(collection: String, mediaFormat: String): Boolean {
    if (collection == "web_series") return true
    val fmt = mediaFormat.trim()
    return fmt.equals("Web Series", ignoreCase = true) ||
        fmt.equals("TV Show", ignoreCase = true) ||
        fmt.equals("TV Serial", ignoreCase = true) ||
        fmt.equals("Anime Series", ignoreCase = true)
}

/**
 * Dedicated Season & Episode Link Manager inside Admin Studio for Web Series,
 * TV Shows, TV Serials, and Anime Series.
 */
@Composable
internal fun AdminEpisodesManagerSection(
    mediaFormatLabel: String,
    seasonsCount: Int,
    episodes: List<EpisodeItem>,
    onEpisodesChange: (List<EpisodeItem>) -> Unit,
    onSeasonsCountChange: (Int) -> Unit,
    onTestEpisodeUrl: (label: String, url: String) -> Unit
) {
    // 0 = All Seasons, otherwise specific season number (1, 2, 3...)
    var selectedSeasonFilter by remember { mutableIntStateOf(0) }

    val availableSeasons = remember(seasonsCount, episodes) {
        val maxSeason = maxOf(
            seasonsCount.coerceAtLeast(1),
            episodes.maxOfOrNull { it.season.coerceAtLeast(1) } ?: 1
        )
        (1..maxSeason).toList()
    }

    val activeSeasonForNewEpisode = if (selectedSeasonFilter > 0) {
        selectedSeasonFilter
    } else {
        availableSeasons.lastOrNull() ?: 1
    }

    fun addEpisodeForSeason(targetSeason: Int) {
        val seasonEps = episodes.filter { it.season.coerceAtLeast(1) == targetSeason }
        val nextNumber = (seasonEps.maxOfOrNull { it.number } ?: 0) + 1
        val defaultDuration = if (mediaFormatLabel.contains("TV", ignoreCase = true)) "24m" else "42m"
        val updated = episodes + EpisodeItem(
            number = nextNumber,
            season = targetSeason,
            title = "Episode $nextNumber",
            durationLabel = defaultDuration,
            synopsis = "",
            streamUrl = "",
            backupStreamUrl = "",
            downloadUrl = ""
        )
        onEpisodesChange(updated)
        if (targetSeason > seasonsCount) {
            onSeasonsCountChange(targetSeason)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0D0D12),
        border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_episodes_manager_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Action Buttons (+ New Season, + Add Episode)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${mediaFormatLabel.uppercase()} EPISODES & LINKS",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.7.sp,
                        color = Color.White
                    )
                    Text(
                        text = "${availableSeasons.size} Season(s) • ${episodes.size} Episode(s) added",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 10.sp,
                        color = AdminPalette.TextSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            val nextSeason = (availableSeasons.maxOrNull() ?: 1) + 1
                            onSeasonsCountChange(nextSeason)
                            selectedSeasonFilter = nextSeason
                            addEpisodeForSeason(nextSeason)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AdminPalette.Border),
                        modifier = Modifier.testTag("admin_add_season_btn")
                    ) {
                        Text(
                            text = "+ Season",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFFE5E5E5),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        onClick = { addEpisodeForSeason(activeSeasonForNewEpisode) },
                        shape = RoundedCornerShape(8.dp),
                        color = AdminPalette.Crimson,
                        modifier = Modifier.testTag("admin_add_episode_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add Episode",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Add Episode",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Season Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SeasonFilterChip(
                    label = "All (${episodes.size})",
                    selected = selectedSeasonFilter == 0,
                    onClick = { selectedSeasonFilter = 0 }
                )
                availableSeasons.forEach { seasonNum ->
                    val count = episodes.count { it.season.coerceAtLeast(1) == seasonNum }
                    SeasonFilterChip(
                        label = "Season $seasonNum ($count)",
                        selected = selectedSeasonFilter == seasonNum,
                        onClick = { selectedSeasonFilter = seasonNum }
                    )
                }
            }

            val indexedVisibleEpisodes = remember(episodes, selectedSeasonFilter) {
                episodes.mapIndexedNotNull { originalIdx, ep ->
                    if (selectedSeasonFilter == 0 || ep.season.coerceAtLeast(1) == selectedSeasonFilter) {
                        originalIdx to ep
                    } else {
                        null
                    }
                }
            }

            if (indexedVisibleEpisodes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, AdminPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (selectedSeasonFilter == 0) {
                                "No episodes added yet for this $mediaFormatLabel"
                            } else {
                                "No episodes in Season $selectedSeasonFilter yet"
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Tap '+ Add Episode' to add Episode 1, Episode 2, and paste MKV / MP4 / M3U8 / R2 / Google Drive / Embed links.",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.5.sp,
                            color = AdminPalette.TextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    indexedVisibleEpisodes.forEach { (originalIdx, ep) ->
                        val resolvedLink = if (ep.streamUrl.isNotBlank()) {
                            StreamLinkResolver.classify(ep.streamUrl)
                        } else {
                            null
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, AdminPalette.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_episode_card_$originalIdx")
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Episode Card Top Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "S${ep.season} • EPISODE ${ep.number}",
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = AdminPalette.Crimson
                                        )
                                        if (resolvedLink != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (resolvedLink.kind.isWebEmbed) {
                                                    AdminPalette.BlueAccent.copy(alpha = 0.2f)
                                                } else {
                                                    AdminPalette.Emerald.copy(alpha = 0.2f)
                                                }
                                            ) {
                                                Text(
                                                    text = resolvedLink.badgeLabel,
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = if (resolvedLink.kind.isWebEmbed) {
                                                        Color(0xFF93C5FD)
                                                    } else {
                                                        Color(0xFF6EE7B7)
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TestPreviewPillButton(
                                            onClick = {
                                                onTestEpisodeUrl(
                                                    "S${ep.season} E${ep.number}",
                                                    ep.streamUrl.ifBlank { ep.backupStreamUrl }
                                                )
                                            }
                                        )
                                        Surface(
                                            onClick = {
                                                onEpisodesChange(
                                                    episodes.toMutableList().also { it.removeAt(originalIdx) }
                                                )
                                            },
                                            shape = RoundedCornerShape(7.dp),
                                            color = Color(0xFFEF4444).copy(alpha = 0.16f),
                                            modifier = Modifier.testTag("admin_remove_episode_$originalIdx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Remove episode",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier
                                                    .padding(5.dp)
                                                    .size(14.dp)
                                            )
                                        }
                                    }
                                }

                                // Season # | Episode # | Duration Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AdminLabeledInput(
                                        label = "Season #",
                                        value = ep.season.toString(),
                                        onValueChange = { raw ->
                                            val s = raw.filter { it.isDigit() }.take(2).toIntOrNull()?.coerceAtLeast(1) ?: 1
                                            onEpisodesChange(
                                                episodes.mapIndexed { i, item ->
                                                    if (i == originalIdx) item.copy(season = s) else item
                                                }
                                            )
                                            if (s > seasonsCount) onSeasonsCountChange(s)
                                        },
                                        placeholder = "1",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AdminLabeledInput(
                                        label = "Episode #",
                                        value = ep.number.toString(),
                                        onValueChange = { raw ->
                                            val n = raw.filter { it.isDigit() }.take(4).toIntOrNull()?.coerceAtLeast(1) ?: 1
                                            onEpisodesChange(
                                                episodes.mapIndexed { i, item ->
                                                    if (i == originalIdx) item.copy(number = n) else item
                                                }
                                            )
                                        },
                                        placeholder = "1",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AdminLabeledInput(
                                        label = "Duration",
                                        value = ep.durationLabel,
                                        onValueChange = { next ->
                                            onEpisodesChange(
                                                episodes.mapIndexed { i, item ->
                                                    if (i == originalIdx) item.copy(durationLabel = next) else item
                                                }
                                            )
                                        },
                                        placeholder = "42m",
                                        modifier = Modifier.weight(1.2f)
                                    )
                                }

                                // Episode Title
                                AdminLabeledInput(
                                    label = "Episode Title",
                                    value = ep.title,
                                    onValueChange = { next ->
                                        onEpisodesChange(
                                            episodes.mapIndexed { i, item ->
                                                if (i == originalIdx) item.copy(title = next) else item
                                            }
                                        )
                                    },
                                    placeholder = "e.g., Episode ${ep.number} - The Beginning",
                                    testTag = "admin_ep_title_$originalIdx"
                                )

                                // Primary Episode Stream Link
                                AdminLabeledInput(
                                    label = "Episode Link (Server 1 - MKV / MP4 / M3U8 / R2 / Drive / Embed)",
                                    value = ep.streamUrl,
                                    onValueChange = { next ->
                                        onEpisodesChange(
                                            episodes.mapIndexed { i, item ->
                                                if (i == originalIdx) item.copy(streamUrl = next) else item
                                            }
                                        )
                                    },
                                    placeholder = "https://...mkv or drive.google.com/file/d/... or embed URL",
                                    testTag = "admin_ep_stream_$originalIdx"
                                )

                                // Backup Episode Link (Server 2)
                                AdminLabeledInput(
                                    label = "Backup Episode Link (Server 2 - Optional)",
                                    value = ep.backupStreamUrl,
                                    onValueChange = { next ->
                                        onEpisodesChange(
                                            episodes.mapIndexed { i, item ->
                                                if (i == originalIdx) item.copy(backupStreamUrl = next) else item
                                            }
                                        )
                                    },
                                    placeholder = "Optional backup stream / embed link for auto-failover",
                                    testTag = "admin_ep_backup_$originalIdx"
                                )

                                // Optional Episode Download URL & Synopsis
                                AdminLabeledInput(
                                    label = "Episode Download URL (Optional)",
                                    value = ep.downloadUrl,
                                    onValueChange = { next ->
                                        onEpisodesChange(
                                            episodes.mapIndexed { i, item ->
                                                if (i == originalIdx) item.copy(downloadUrl = next) else item
                                            }
                                        )
                                    },
                                    placeholder = "Optional direct download link"
                                )

                                AdminLabeledInput(
                                    label = "Episode Description (Optional)",
                                    value = ep.synopsis,
                                    onValueChange = { next ->
                                        onEpisodesChange(
                                            episodes.mapIndexed { i, item ->
                                                if (i == originalIdx) item.copy(synopsis = next) else item
                                            }
                                        )
                                    },
                                    placeholder = "Short recap or episode summary..."
                                )
                            }
                        }
                    }
                }

                // Bottom Quick Add Next Episode Button
                Surface(
                    onClick = { addEpisodeForSeason(activeSeasonForNewEpisode) },
                    shape = RoundedCornerShape(10.dp),
                    color = AdminPalette.Crimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_add_next_episode_bottom_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Add Next Episode to Season $activeSeasonForNewEpisode",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) AdminPalette.Crimson else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            1.dp,
            if (selected) AdminPalette.Crimson else AdminPalette.Border
        )
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (selected) Color.White else AdminPalette.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
