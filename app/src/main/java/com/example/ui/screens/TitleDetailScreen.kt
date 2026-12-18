package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.window.Dialog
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ActressProfile
import com.example.data.model.CatalogTitle
import com.example.data.model.EpisodeItem
import com.example.data.model.WatchHistoryEntry
import com.example.data.tmdb.CastCrewMember
import com.example.ui.components.InAppTrailerDialog
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.util.ContentSuggestionEngine
import com.example.util.DownloadDispatchResult
import com.example.util.SanFlixDownloadHelper
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TitleDetailScreen(
    title: CatalogTitle,
    allTitles: List<CatalogTitle>,
    allActresses: List<ActressProfile>,
    watchHistory: List<WatchHistoryEntry> = emptyList(),
    recentSearches: List<String> = emptyList(),
    initialSeasonNumber: Int? = null,
    highlightedEpisodeNumber: Int? = null,
    isSavedInMyList: Boolean,
    onBack: () -> Unit,
    onWatchNow: (CatalogTitle, EpisodeItem?) -> Unit,
    onToggleMyList: (CatalogTitle) -> Unit,
    onSubmitBrokenLinkReport: (CatalogTitle, String, String) -> Unit,
    onActressClicked: (ActressProfile) -> Unit,
    onRelatedTitleClicked: (CatalogTitle) -> Unit,
    onResolveTrailer: (suspend (CatalogTitle) -> String?)? = null,
    onAiMagicClicked: (CatalogTitle) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val availableSeasons = remember(title.id, title.episodes) {
        title.episodes.map { it.season.coerceAtLeast(1) }.distinct().sorted().ifEmpty { listOf(1) }
    }
    var selectedSeason by remember(title.id, initialSeasonNumber) {
        val targetSeason = initialSeasonNumber?.takeIf { it in availableSeasons }
        mutableStateOf(targetSeason ?: availableSeasons.first())
    }
    val seasonEpisodes = remember(title.episodes, selectedSeason) {
        val filtered = title.episodes.filter { it.season.coerceAtLeast(1) == selectedSeason }
        filtered.ifEmpty { title.episodes }
    }
    val primaryEpisodeToPlay = remember(title.episodes, initialSeasonNumber, highlightedEpisodeNumber, seasonEpisodes) {
        if (highlightedEpisodeNumber != null && highlightedEpisodeNumber > 0) {
            title.episodes.firstOrNull { ep ->
                ep.number == highlightedEpisodeNumber &&
                    (initialSeasonNumber == null || initialSeasonNumber <= 0 || ep.season == initialSeasonNumber)
            } ?: seasonEpisodes.firstOrNull()
        } else {
            seasonEpisodes.firstOrNull()
        }
    }

    val availableServers = remember(
        title.id,
        title.streamUrl,
        title.backupStreamUrls,
        title.downloadHdr,
        title.download1080p,
        title.download720p,
        title.download480p,
        title.streamType
    ) {
        val resolvedServers = com.example.player.StreamLinkResolver.buildServerOptions(
            primaryUrl = title.streamUrl,
            backupUrls = title.backupStreamUrls,
            downloadHdr = title.downloadHdr,
            download1080p = title.download1080p,
            download720p = title.download720p,
            download480p = title.download480p,
            streamTypeHint = title.streamType
        )
        if (resolvedServers.isNotEmpty()) {
            resolvedServers.mapIndexed { idx, opt ->
                AlternateServerOption(
                    id = "srv_${idx + 1}",
                    name = opt.label,
                    subtitle = if (opt.kind.isWebEmbed) {
                        "${opt.badgeLabel} • In-App Web Player"
                    } else {
                        "${opt.badgeLabel} • Native Media3"
                    },
                    latencyLabel = if (opt.kind.isWebEmbed) "Embed" else "Direct",
                    streamUrl = opt.url
                )
            }
        } else {
            listOf(
                AlternateServerOption(
                    id = "srv_1",
                    name = "Server 1",
                    subtitle = "Primary Stream • Auto-Detect",
                    latencyLabel = "Auto",
                    streamUrl = title.streamUrl
                )
            )
        }
    }

    val downloadOptions = remember(
        title.id,
        title.download480p,
        title.download720p,
        title.download1080p,
        title.downloadHdr,
        title.streamUrl
    ) {
        buildList {
            add(DownloadQualityOption("480p", "SD", "420 MB", title.download480p.ifBlank { title.streamUrl }))
            add(DownloadQualityOption("720p", "HD", "980 MB", title.download720p.ifBlank { title.streamUrl }))
            add(DownloadQualityOption("1080p", "FHD", "2.1 GB", title.download1080p.ifBlank { title.streamUrl }))
            if (title.downloadHdr.isNotBlank()) {
                add(DownloadQualityOption("HDR", "4K", "3.8 GB", title.downloadHdr))
            }
        }
    }

    val isLoadingDetails = false
    var selectedServer by remember(title.id, availableServers) { mutableStateOf(availableServers.first()) }
    var selectedDownloadQuality by remember(title.id) { mutableStateOf<String?>(null) }
    var pendingDownloadQuality by remember(title.id) { mutableStateOf<String?>(null) }
    var isSynopsisExpanded by remember(title.id) { mutableStateOf(false) }
    var showReportDialog by remember(title.id) { mutableStateOf(false) }
    var showTrailerDialog by remember(title.id) { mutableStateOf(false) }
    var reportDescription by remember(title.id) { mutableStateOf("") }
    var hasReportedLink by remember(title.id) { mutableStateOf(false) }

    val resolvedTitleForPlayback = remember(title, selectedServer) {
        val activeUrl = selectedServer.streamUrl.ifBlank { title.streamUrl }
        if (activeUrl == title.streamUrl) {
            title
        } else {
            val remainingBackups = (listOf(title.streamUrl) + title.backupStreamUrls)
                .map { it.trim() }
                .filter { it.isNotBlank() && it != activeUrl }
                .distinct()
            title.copy(
                streamUrl = activeUrl,
                backupStreamUrls = remainingBackups
            )
        }
    }

    val startQualityDownload: (String) -> Unit = { requestedQuality ->
        Toast.makeText(
            context,
            "Preparing $requestedQuality download...",
            Toast.LENGTH_SHORT
        ).show()
        coroutineScope.launch {
            when (
                val dispatch = SanFlixDownloadHelper.enqueueSmartDownloadWithFallback(
                    context = context,
                    catalogTitle = resolvedTitleForPlayback,
                    requestedQuality = requestedQuality
                )
            ) {
                is DownloadDispatchResult.Enqueued -> {
                    val msg = if (dispatch.usedFallback) {
                        "$requestedQuality unavailable — Auto-downloading ${dispatch.effectiveQuality} (${dispatch.fileName})"
                    } else {
                        "Downloading ${dispatch.effectiveQuality} to Downloads (${dispatch.fileName})"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                is DownloadDispatchResult.OpenedExternal -> {
                    Toast.makeText(context, dispatch.reason, Toast.LENGTH_SHORT).show()
                }
                is DownloadDispatchResult.Unavailable -> {
                    Toast.makeText(context, dispatch.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val queuedQuality = pendingDownloadQuality
        pendingDownloadQuality = null
        if (granted && queuedQuality != null) {
            startQualityDownload(queuedQuality)
        } else if (!granted) {
            Toast.makeText(
                context,
                "Storage permission is required on Android 6-10 to save videos to Downloads.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val castAndCrewMembers = remember(title, allActresses) {
        run {
            val matchedActresses = allActresses.filter { act ->
                act.id in title.actressIds || title.castNames.any { it.equals(act.name, ignoreCase = true) }
            }
            val fromActresses = matchedActresses.map { act ->
                CastCrewMember(
                    id = act.id,
                    name = act.name,
                    role = act.knownFor.ifBlank { "Lead Cast" },
                    avatarUrl = act.avatarUrl
                )
            }
            val existingNames = fromActresses.map { it.name.lowercase() }.toSet()
            val extraCast = title.castNames
                .filter { it.isNotBlank() && it.lowercase() !in existingNames }
                .mapIndexed { idx, name ->
                    CastCrewMember(
                        id = "cast_text_${title.id}_$idx",
                        name = name,
                        role = if (idx == 0) "Lead Cast" else "Cast",
                        avatarUrl = ""
                    )
                }
            (fromActresses + extraCast).ifEmpty {
                listOf(
                    CastCrewMember(
                        id = "dir_default_${title.id}",
                        name = title.network.ifBlank { "SanFlix Studio" },
                        role = "Production",
                        avatarUrl = ""
                    )
                )
            }
        }
    }

    val relatedTitles = remember(title, allTitles, watchHistory, recentSearches) {
        ContentSuggestionEngine.buildRelatedTitles(
            target = title,
            allTitles = allTitles,
            watchHistory = watchHistory,
            recentSearches = recentSearches,
            limit = 12
        )
    }

    Crossfade(
        targetState = isLoadingDetails,
        animationSpec = tween(durationMillis = 280),
        label = "movie_details_crossfade"
    ) { loading ->
        if (loading) {
            MovieDetailsSkeletonLoader()
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DetailPalette.Background)
                    .navigationBarsPadding()
                    .testTag("title_detail_screen"),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // 1. HERO PREVIEW HEADER
                item(key = "detail_hero_preview") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(324.dp)
                    ) {
                        HomeAsyncImage(
                            url = title.bannerUrl.ifBlank { title.posterUrl },
                            contentDescription = title.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle cyberpunk pitch-black gradient fade
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.55f),
                                        0.38f to Color.Black.copy(alpha = 0.18f),
                                        0.74f to DetailPalette.Background.copy(alpha = 0.88f),
                                        1.0f to DetailPalette.Background
                                    )
                                )
                        )

                        // Top Bar Controls: Close/Back (Left) & My List Heart (Right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .testTag("detail_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close movie details",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = { onToggleMyList(title) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .border(
                                        1.dp,
                                        if (isSavedInMyList) DetailPalette.Crimson.copy(alpha = 0.7f)
                                        else Color.White.copy(alpha = 0.14f),
                                        CircleShape
                                    )
                                    .testTag("detail_my_list_button")
                            ) {
                                Icon(
                                    imageVector = if (isSavedInMyList) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isSavedInMyList) "Remove from My List" else "Add to My List",
                                    tint = if (isSavedInMyList) DetailPalette.Crimson else Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        // Subtle Center Play Preview Trigger
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(62.dp)
                                .shadow(
                                    elevation = 18.dp,
                                    shape = CircleShape,
                                    ambientColor = DetailPalette.Crimson,
                                    spotColor = DetailPalette.Crimson
                                )
                                .clip(CircleShape)
                                .background(DetailPalette.Crimson.copy(alpha = 0.90f))
                                .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .testTag("detail_hero_play_button")
                                .bounceClick(0.92f) {
                                    onWatchNow(resolvedTitleForPlayback, title.episodes.firstOrNull())
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play ${title.title}",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        // Overlaid Title + Metadata Tags (Year, Rating, Genre)
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = title.title,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 27.sp,
                                lineHeight = 31.sp,
                                color = DetailPalette.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Rating Tag
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = DetailPalette.Gold.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, DetailPalette.Gold.copy(alpha = 0.42f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = DetailPalette.Gold,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (title.rating > 0.0) {
                                                String.format(Locale.US, "%.1f", title.rating)
                                            } else "8.4",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = DetailPalette.Gold
                                        )
                                    }
                                }

                                // Year Tag
                                DetailMetaTag(text = title.releaseYear.toString())

                                // Quality Badge Tag
                                DetailMetaTag(
                                    text = title.qualityBadge.ifBlank { "HD" },
                                    highlighted = true
                                )

                                // Primary Genre + Duration
                                val runtime = title.durationLabel.ifBlank { null }
                                val primaryGenre = title.genres.firstOrNull {
                                    !it.equals("Popular", ignoreCase = true) && !it.equals("Show", ignoreCase = true)
                                } ?: title.genres.firstOrNull().orEmpty()
                                val extraMeta = listOfNotNull(
                                    primaryGenre.ifBlank { null },
                                    runtime
                                ).joinToString(" • ")
                                if (extraMeta.isNotBlank()) {
                                    Text(
                                        text = extraMeta,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = DetailPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. ACTION BUTTONS: Full-width Crimson 'Watch Now' + In-App Trailer / Report Broken Link / Share
                item(key = "detail_action_buttons") {
                    DetailActionButtonsBlock(
                        isReported = hasReportedLink,
                        onWatchNow = { onWatchNow(resolvedTitleForPlayback, primaryEpisodeToPlay) },
                        onTrailerClick = {
                            showTrailerDialog = true
                        },
                        onReportBrokenLink = {
                            showReportDialog = true
                        },
                        onShareClick = {
                            val shareText = "Watch \"${title.title}\" (${title.releaseYear}) in ${title.qualityBadge.ifBlank { "HD" }} on SanFlix-Pro!"
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            try {
                                context.startActivity(Intent.createChooser(shareIntent, "Share ${title.title}"))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Unable to open share menu", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onAiMagicClick = { onAiMagicClicked(title) }
                    )
                }

                // 3. DOWNLOAD OPTIONS: 480p / 720p / 1080p (+ HDR) with Auto-Resolution Fallback & Scoped Storage
                item(key = "detail_download_options") {
                    DownloadOptionsSection(
                        options = downloadOptions,
                        selectedQuality = selectedDownloadQuality,
                        onSelectQuality = { option ->
                            selectedDownloadQuality = option.quality
                            if (SanFlixDownloadHelper.needsLegacyStoragePermission(context)) {
                                pendingDownloadQuality = option.quality
                                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                startQualityDownload(option.quality)
                            }
                        }
                    )
                }

                // 4. SYNOPSIS
                item(key = "detail_synopsis") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailSectionTitle(title = "Synopsis")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DetailPalette.SurfaceCard,
                            border = BorderStroke(1.dp, DetailPalette.Border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isSynopsisExpanded = !isSynopsisExpanded }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = title.synopsis.ifBlank {
                                        "Stream ${title.title} in crisp HD & 4K cinema quality exclusively on SanFlix-Pro."
                                    },
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.sp,
                                    color = DetailPalette.TextSecondary,
                                    maxLines = if (isSynopsisExpanded) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (title.genres.isNotEmpty()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        title.genres.take(4).forEach { genre ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = DetailPalette.SurfaceElevated,
                                                border = BorderStroke(1.dp, DetailPalette.Border)
                                            ) {
                                                Text(
                                                    text = genre,
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 10.sp,
                                                    color = DetailPalette.TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. CAST & CREW
                item(key = "detail_cast_crew") {
                    CastAndCrewSection(
                        members = castAndCrewMembers,
                        onMemberClicked = { member ->
                            val matchedActress = allActresses.firstOrNull {
                                it.id == member.id || it.name.equals(member.name, ignoreCase = true)
                            }
                            if (matchedActress != null) {
                                onActressClicked(matchedActress)
                            } else {
                                Toast.makeText(
                                    context,
                                    "${member.name} • ${member.role}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }

                // 6. ALTERNATE SERVERS
                item(key = "detail_alternate_servers") {
                    AlternateServersSection(
                        servers = availableServers,
                        selectedServer = selectedServer,
                        onSelectServer = { server ->
                            selectedServer = server
                            Toast.makeText(
                                context,
                                "Switched source to ${server.name}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

                // Optional Episodes List (when Web Series has episodes)
                if (title.episodes.isNotEmpty()) {
                    item(key = "detail_episodes_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DetailSectionTitle(
                                title = "Season $selectedSeason • Episodes (${seasonEpisodes.size})"
                            )
                            if (availableSeasons.size > 1) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(availableSeasons, key = { "season_tab_$it" }) { seasonNum ->
                                        val isSelected = seasonNum == selectedSeason
                                        Surface(
                                            onClick = { selectedSeason = seasonNum },
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) DetailPalette.Crimson else DetailPalette.SurfaceElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) DetailPalette.Crimson else DetailPalette.Border
                                            ),
                                            modifier = Modifier.testTag("detail_season_tab_$seasonNum")
                                        ) {
                                            Text(
                                                text = "Season $seasonNum",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(seasonEpisodes, key = { idx, ep -> "${ep.season}_${ep.number}_$idx" }) { _, episode ->
                        val isHighlighted = highlightedEpisodeNumber != null &&
                            episode.number == highlightedEpisodeNumber &&
                            episode.season.coerceAtLeast(1) == selectedSeason
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable { onWatchNow(title, episode) }
                                .testTag("detail_episode_s${episode.season}_e${episode.number}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isHighlighted) {
                                DetailPalette.Crimson.copy(alpha = 0.14f)
                            } else {
                                DetailPalette.SurfaceCard
                            },
                            border = BorderStroke(
                                width = if (isHighlighted) 1.5.dp else 1.dp,
                                color = if (isHighlighted) DetailPalette.Crimson else DetailPalette.Border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(DetailPalette.Crimson.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play episode ${episode.number}",
                                        tint = DetailPalette.Crimson
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "S${episode.season} E${episode.number} • ${episode.title.ifBlank { "Episode ${episode.number}" }}",
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = DetailPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isHighlighted) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = DetailPalette.Crimson
                                            ) {
                                                Text(
                                                    text = "NEW",
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 9.sp,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = episode.synopsis.ifBlank {
                                            "Tap to watch Season ${episode.season} Episode ${episode.number}"
                                        },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = DetailPalette.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = episode.durationLabel.ifBlank { "HD" },
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = DetailPalette.Crimson
                                )
                            }
                        }
                    }
                }

                // 7. NETMIRROR-STYLE 'MORE LIKE THIS' SECTION
                if (relatedTitles.isNotEmpty()) {
                    item(key = "detail_more_like_this") {
                        NetMirrorMoreLikeThisSection(
                            relatedTitles = relatedTitles,
                            onRelatedTitleClicked = onRelatedTitleClicked
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        Dialog(onDismissRequest = { showReportDialog = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF111111),
                border = BorderStroke(1.dp, Color(0xFF262626)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_broken_link_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Report Broken Link",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Reporting \"${title.title}\" (${selectedServer.name}). Your report goes directly to the SanFlix Admin panel.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = DetailPalette.TextSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Issue Description (Optional)",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color(0xFFD4D4D8)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF181818))
                                .border(1.dp, Color(0xFF262626), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                                .testTag("report_issue_description_input")
                        ) {
                            if (reportDescription.isEmpty()) {
                                Text(
                                    text = "e.g., Video is not loading, audio is out of sync, wrong episode...",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.sp,
                                    color = DetailPalette.TextMuted
                                )
                            }
                            BasicTextField(
                                value = reportDescription,
                                onValueChange = { reportDescription = it },
                                cursorBrush = SolidColor(DetailPalette.Crimson),
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.5.sp,
                                    color = Color.White
                                ),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showReportDialog = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_cancel_button")
                        ) {
                            Text(
                                text = "Cancel",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = DetailPalette.TextSecondary
                            )
                        }
                        Button(
                            onClick = {
                                val failedUrl = selectedServer.streamUrl.ifBlank { title.streamUrl }
                                onSubmitBrokenLinkReport(title, failedUrl, reportDescription)
                                hasReportedLink = true
                                reportDescription = ""
                                showReportDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DetailPalette.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("report_submit_button")
                        ) {
                            Text(
                                text = "Submit Report",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTrailerDialog) {
        InAppTrailerDialog(
            movieTitle = title.title,
            releaseYear = title.releaseYear,
            youtubeKeyOrUrl = title.trailerYoutubeId,
            onResolveTrailer = onResolveTrailer?.let { resolver ->
                { resolver(title) }
            },
            onDismiss = { showTrailerDialog = false }
        )
    }
}

@Composable
private fun DetailMetaTag(
    text: String,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) DetailPalette.Crimson else DetailPalette.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (highlighted) DetailPalette.Crimson else DetailPalette.Border
        )
    ) {
        Text(
            text = text,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
