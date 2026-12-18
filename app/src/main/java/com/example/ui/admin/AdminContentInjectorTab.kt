package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.AdminContentPackage
import com.example.data.model.AdminPublishedItem
import com.example.data.model.EpisodeItem
import com.example.data.tmdb.StreamValidationResult
import com.example.data.tmdb.TmdbAutoFillResult
import com.example.notifications.NotificationTopicManager
import com.example.ui.screens.HomeAsyncImage
import com.example.ui.screens.StudioSpringToggle
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.launch

private val QUICK_ADD_TAGS = listOf(
    "Bollywood", "Hollywood", "South Indian", "Tollywood", "Bhojpuri",
    "TV Show", "Serial", "Romantic", "Horror", "Action", "Thriller", "Sci-Fi",
    "Crime", "Comedy", "Anime", "Kids",
    "Netflix", "Prime Video", "JioHotstar", "SonyLIV", "ZEE5", "Disney+",
    "Max (HBO)", "MX Player", "Apple TV+", "Crunchyroll", "YouTube", "ULLU"
)

private val MEDIA_FORMAT_OPTIONS = listOf(
    "Movie", "Web Series", "TV Show", "TV Serial", "Anime Series", "Live TV", "Documentary", "Short Film"
)

private val STREAM_TYPE_OPTIONS = listOf(
    "Auto-Detect (Recommended)",
    "Direct CDN / MKV / MP4",
    "Web Embed / Watch Page",
    "HLS (.m3u8)",
    "DASH (.mpd)",
    "Live Stream"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminContentInjectorTab(
    publishedItems: List<AdminPublishedItem>,
    incomingDraft: AdminContentPackage?,
    savedTmdbApiKey: String = "",
    onSaveTmdbApiKey: (String) -> Unit = {},
    onConsumeIncomingDraft: () -> Unit,
    onScrapeTmdb: suspend (query: String, preferSeries: Boolean) -> TmdbAutoFillResult?,
    onValidateStreamUrl: suspend (url: String) -> StreamValidationResult,
    onPublishPackage: (pkg: AdminContentPackage, onResult: (Boolean, String) -> Unit) -> Unit,
    onToggleFeatured: (collection: String, docId: String, nextFeatured: Boolean, onResult: (Boolean, String) -> Unit) -> Unit,
    onDeleteItem: (collection: String, docId: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(NotificationTopicManager.hasNotificationPermission(context))
    }
    val adminNotifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || NotificationTopicManager.hasNotificationPermission(context)
        if (hasNotifPermission) {
            NotificationTopicManager.ensureChannel(context)
            onToast("Push notifications enabled — uploads will notify immediately")
        }
    }

    var editDocId by remember { mutableStateOf("") }
    var collection by remember { mutableStateOf("movies") }
    var scrapeQuery by remember { mutableStateOf("") }
    var isScraping by remember { mutableStateOf(false) }
    var showTmdbKeyEditor by remember { mutableStateOf(false) }
    var tmdbKeyDraft by remember(savedTmdbApiKey) { mutableStateOf(savedTmdbApiKey) }

    var title by remember { mutableStateOf("") }
    var tmdbId by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var castCrew by remember { mutableStateOf("") }
    var ratingText by remember { mutableStateOf("8.5") }
    var language by remember { mutableStateOf("Hindi") }
    var posterUrl by remember { mutableStateOf("") }
    var backdropUrl by remember { mutableStateOf("") }

    var matureRestricted by remember { mutableStateOf(false) }
    var mediaFormat by remember { mutableStateOf("Movie") }
    var selectedTags by remember { mutableStateOf<List<String>>(listOf("Bollywood", "Action")) }
    var customTagInput by remember { mutableStateOf("") }
    var releaseYearText by remember { mutableStateOf("2026") }
    var seasonsText by remember { mutableStateOf("1") }
    var episodesCountText by remember { mutableStateOf("0") }

    var episodes by remember { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var streamType by remember { mutableStateOf(STREAM_TYPE_OPTIONS.first()) }
    var server1Url by remember { mutableStateOf("") }
    var server2Url by remember { mutableStateOf("") }
    var server3Url by remember { mutableStateOf("") }
    var server4Url by remember { mutableStateOf("") }

    var directStreamingMode by remember { mutableStateOf(true) }
    var languageLinks by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var langInputName by remember { mutableStateOf("Hindi") }
    var langInputUrl by remember { mutableStateOf("") }
    var trailerYoutubeId by remember { mutableStateOf("") }
    var download480p by remember { mutableStateOf("") }
    var download720p by remember { mutableStateOf("") }
    var download1080p by remember { mutableStateOf("") }
    var downloadHdr by remember { mutableStateOf("") }

    var isPremium by remember { mutableStateOf(false) }
    var isMatureLive by remember { mutableStateOf(false) }
    var isFeatured by remember { mutableStateOf(false) }
    var autoPushAlert by remember { mutableStateOf(true) }

    var savedDraft by remember { mutableStateOf<AdminContentPackage?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var libraryQuery by remember { mutableStateOf("") }

    // Inline Mini-Player Preview + Live HTTP Validator state
    var previewLabel by remember { mutableStateOf<String?>(null) }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    var validationResult by remember { mutableStateOf<StreamValidationResult?>(null) }
    var isValidating by remember { mutableStateOf(false) }

    fun loadPackageIntoForm(pkg: AdminContentPackage) {
        editDocId = pkg.editDocId
        collection = pkg.collection
        title = pkg.title
        tmdbId = pkg.tmdbId
        synopsis = pkg.synopsis
        castCrew = pkg.castCrew
        ratingText = if (pkg.rating > 0.0) pkg.rating.toString() else "8.5"
        language = pkg.language.ifBlank { "Hindi" }
        posterUrl = pkg.posterUrl
        backdropUrl = pkg.bannerUrl
        matureRestricted = pkg.matureRestricted
        mediaFormat = pkg.mediaFormat.ifBlank {
            when (pkg.collection) {
                "web_series" -> "Web Series"
                "live_tv" -> "Live TV"
                else -> "Movie"
            }
        }
        selectedTags = pkg.tags.filter { it.isNotBlank() }.distinct()
        releaseYearText = pkg.releaseYear.toString()
        seasonsText = pkg.seasonsCount.toString()
        episodesCountText = pkg.episodesCount.toString()
        episodes = pkg.episodes
        streamType = pkg.streamType.ifBlank { STREAM_TYPE_OPTIONS.first() }
        server1Url = pkg.server1Url
        server2Url = pkg.server2Url
        server3Url = pkg.server3Url
        server4Url = pkg.server4Url
        directStreamingMode = pkg.directStreamingMode
        languageLinks = pkg.languageLinks
        trailerYoutubeId = pkg.trailerYoutubeId
        download480p = pkg.download480p
        download720p = pkg.download720p
        download1080p = pkg.download1080p
        downloadHdr = pkg.downloadHdr
        isPremium = pkg.isPremium
        isMatureLive = pkg.isMatureLive
        isFeatured = pkg.isFeatured
        autoPushAlert = pkg.autoPushAlert
    }

    fun buildCurrentPackage(): AdminContentPackage {
        val sanitize = { raw: String ->
            com.example.player.StreamLinkResolver.sanitizeInputUrl(raw).ifBlank { raw.trim() }
        }
        val effectiveCollection = when {
            isEpisodicMediaFormat(collection, mediaFormat) -> "web_series"
            mediaFormat.equals("Live TV", ignoreCase = true) -> "live_tv"
            else -> collection
        }
        val cleanedEpisodes = episodes
            .map { ep ->
                ep.copy(
                    season = ep.season.coerceAtLeast(1),
                    number = ep.number.coerceAtLeast(1),
                    title = ep.title.trim(),
                    durationLabel = ep.durationLabel.trim().ifBlank { "42m" },
                    synopsis = ep.synopsis.trim(),
                    streamUrl = sanitize(ep.streamUrl),
                    backupStreamUrl = sanitize(ep.backupStreamUrl),
                    downloadUrl = sanitize(ep.downloadUrl)
                )
            }
            .sortedWith(compareBy<EpisodeItem> { it.season }.thenBy { it.number })
        val effectiveSeasons = maxOf(
            seasonsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            cleanedEpisodes.maxOfOrNull { it.season } ?: 1
        )
        return AdminContentPackage(
            editDocId = editDocId,
            collection = effectiveCollection,
            title = title.trim(),
            tmdbId = tmdbId.trim(),
            synopsis = synopsis.trim(),
            castCrew = castCrew.trim(),
            rating = ratingText.toDoubleOrNull()?.coerceIn(1.0, 10.0) ?: 8.5,
            posterUrl = posterUrl.trim(),
            bannerUrl = backdropUrl.trim(),
            matureRestricted = matureRestricted,
            mediaFormat = mediaFormat,
            tags = selectedTags,
            language = language.trim().ifBlank { "Hindi" },
            releaseYear = releaseYearText.toIntOrNull() ?: 2026,
            seasonsCount = effectiveSeasons,
            episodesCount = maxOf(episodesCountText.toIntOrNull() ?: 0, cleanedEpisodes.size),
            streamType = streamType,
            server1Url = sanitize(server1Url),
            server2Url = sanitize(server2Url),
            server3Url = sanitize(server3Url),
            server4Url = sanitize(server4Url),
            directStreamingMode = directStreamingMode,
            trailerYoutubeId = trailerYoutubeId.trim(),
            download480p = sanitize(download480p),
            download720p = sanitize(download720p),
            download1080p = sanitize(download1080p),
            downloadHdr = sanitize(downloadHdr),
            isPremium = isPremium,
            isMatureLive = isMatureLive,
            isFeatured = isFeatured,
            isLive = effectiveCollection == "live_tv" || isMatureLive,
            autoPushAlert = autoPushAlert,
            episodes = cleanedEpisodes,
            languageLinks = languageLinks
                .mapKeys { it.key.trim() }
                .mapValues { sanitize(it.value) }
                .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }
        )
    }

    fun triggerTestAndPreview(label: String, url: String) {
        val raw = url.trim()
        if (raw.isEmpty()) {
            onToast("Enter a stream, CDN, or embed URL for $label first")
            return
        }
        val clean = com.example.player.StreamLinkResolver.sanitizeInputUrl(raw)
        if (clean.isEmpty()) {
            onToast("Invalid URL — paste an https:// stream, R2/S3 CDN, or watch/embed link")
            return
        }
        previewLabel = label
        previewUrl = clean
        validationResult = null
        isValidating = true
        scope.launch {
            val res = onValidateStreamUrl(clean)
            validationResult = res
            isValidating = false
        }
    }

    LaunchedEffect(incomingDraft) {
        if (incomingDraft != null) {
            loadPackageIntoForm(incomingDraft)
            onConsumeIncomingDraft()
        }
    }

    val filteredLibrary = remember(publishedItems, libraryQuery) {
        val q = libraryQuery.trim().lowercase()
        if (q.isEmpty()) {
            publishedItems
        } else {
            publishedItems.filter { item ->
                item.title.lowercase().contains(q) ||
                    item.category.lowercase().contains(q) ||
                    item.collection.lowercase().contains(q) ||
                    item.streamUrl.lowercase().contains(q)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // =================================================================
        // 1. CONTENT PUBLISHER + TMDB/IMDB AUTO-FILL SCRAPER
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CONTENT PUBLISHER",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White
                        )
                        if (editDocId.isNotBlank()) {
                            Text(
                                text = "Editing Doc: $editDocId",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 10.sp,
                                color = AdminPalette.Amber
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (editDocId.isNotBlank()) {
                            Surface(
                                onClick = {
                                    editDocId = ""
                                    onToast("Switched back to New Package mode")
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = AdminPalette.Amber.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AdminPalette.Amber.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "New",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color(0xFFFCD34D),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                savedDraft = buildCurrentPackage()
                                onToast("Draft saved locally")
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.07f),
                            border = BorderStroke(1.dp, AdminPalette.Border),
                            modifier = Modifier.testTag("admin_save_draft_btn")
                        ) {
                            Text(
                                text = "Save Draft",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFFE5E5E5),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }

                        Surface(
                            onClick = {
                                val draft = savedDraft
                                val src = publishedItems.firstOrNull()
                                if (draft != null) {
                                    loadPackageIntoForm(draft.copy(editDocId = ""))
                                    onToast("Restored saved draft")
                                } else if (src != null) {
                                    loadPackageIntoForm(src.toContentPackage(editMode = false))
                                    onToast("Cloned metadata from \"${src.title}\"")
                                } else {
                                    onToast("No draft or published item to clone")
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.07f),
                            border = BorderStroke(1.dp, AdminPalette.Border),
                            modifier = Modifier.testTag("admin_clone_last_btn")
                        ) {
                            Text(
                                text = "Clone Last",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFFE5E5E5),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Media Type Pill Toggle: Movies | Web Series | Live TV
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, AdminPalette.Border, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val mediaTypes = listOf(
                        Triple("movies", "Movies", "Movie"),
                        Triple("web_series", "Series / TV", "Web Series"),
                        Triple("live_tv", "Live TV", "Live TV")
                    )
                    mediaTypes.forEach { (colKey, label, fmt) ->
                        val active = collection == colKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) AdminPalette.Crimson else Color.Transparent)
                                .clickable {
                                    collection = colKey
                                    mediaFormat = if (colKey == "web_series" && isEpisodicMediaFormat("", mediaFormat)) {
                                        mediaFormat
                                    } else {
                                        fmt
                                    }
                                }
                                .padding(vertical = 9.dp)
                                .testTag("admin_media_type_$colKey"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                color = if (active) Color.White else AdminPalette.TextSecondary
                            )
                        }
                    }
                }

                // TMDB / IMDb Auto-Fill Bar
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TMDB / IMDb Auto-Fill",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color(0xFF93C5FD)
                        )
                        val hasCustomKey = savedTmdbApiKey.isNotBlank()
                        Surface(
                            onClick = { showTmdbKeyEditor = !showTmdbKeyEditor },
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasCustomKey) AdminPalette.Emerald.copy(alpha = 0.16f)
                            else AdminPalette.Amber.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (hasCustomKey) AdminPalette.Emerald.copy(alpha = 0.45f)
                                else AdminPalette.Amber.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.testTag("admin_tmdb_key_toggle_btn")
                        ) {
                            Text(
                                text = if (hasCustomKey) "TMDB Key ✓" else "Set TMDB Key",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = if (hasCustomKey) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (showTmdbKeyEditor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AdminInputField(
                                value = tmdbKeyDraft,
                                onValueChange = { tmdbKeyDraft = it },
                                placeholder = "Paste TMDB v3 API Key or v4 Bearer Token",
                                modifier = Modifier.weight(1f),
                                testTag = "admin_tmdb_key_input"
                            )
                            Surface(
                                onClick = {
                                    onSaveTmdbApiKey(tmdbKeyDraft.trim())
                                    showTmdbKeyEditor = false
                                    onToast(
                                        if (tmdbKeyDraft.trim().isEmpty()) "Cleared custom TMDB key (using Live Fallback)"
                                        else "TMDB API Key saved — ready to Auto-Fill!"
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = AdminPalette.Emerald,
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("admin_tmdb_key_save_btn")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Save",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AdminInputField(
                            value = scrapeQuery,
                            onValueChange = { scrapeQuery = it },
                            placeholder = "Scrape by Title, ID, or Link (TMDB/IMDb)",
                            modifier = Modifier.weight(1f),
                            testTag = "admin_tmdb_scrape_input"
                        )
                        Surface(
                            onClick = {
                                if (scrapeQuery.isBlank() || isScraping) {
                                    onToast("Enter a Title, TMDB/IMDb ID, or link")
                                    return@Surface
                                }
                                isScraping = true
                                scope.launch {
                                    val result = onScrapeTmdb(scrapeQuery, collection == "web_series")
                                    isScraping = false
                                    if (result == null) {
                                        onToast("No match found — check title/link or internet connection")
                                    } else {
                                        title = result.title
                                        tmdbId = result.tmdbId
                                        synopsis = result.synopsis
                                        castCrew = result.castCrew
                                        ratingText = String.format(java.util.Locale.US, "%.1f", result.rating)
                                        releaseYearText = result.releaseYear.toString()
                                        seasonsText = result.seasonsCount.toString()
                                        episodesCountText = result.episodesCount.toString()
                                        posterUrl = result.posterUrl
                                        backdropUrl = result.backdropUrl
                                        trailerYoutubeId = result.trailerYoutubeId
                                        language = result.language
                                        selectedTags = (selectedTags + result.tags).distinct().take(8)
                                        if (result.isSeries) {
                                            collection = "web_series"
                                            mediaFormat = "Web Series"
                                        }
                                        onToast("Auto-filled \"${result.title}\" via ${result.sourceLabel}")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(11.dp),
                            color = AdminPalette.BlueAccent,
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("admin_tmdb_autofill_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Auto-Fill",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isScraping) "..." else "Auto-Fill",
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

        // =================================================================
        // 2. CORE METADATA & LIVE THUMBNAIL PREVIEWS
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(
                    text = "CORE METADATA & LIVE PREVIEWS",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                AdminLabeledInput(
                    label = "Title",
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Enter movie, series, or channel title",
                    testTag = "admin_c_title"
                )
                AdminLabeledInput(
                    label = "TMDB / IMDb ID or Link",
                    value = tmdbId,
                    onValueChange = { tmdbId = it },
                    placeholder = "e.g. 550, tt0137523, or themoviedb.org/...",
                    testTag = "admin_c_tmdb_id"
                )
                AdminLabeledInput(
                    label = "Synopsis",
                    value = synopsis,
                    onValueChange = { synopsis = it },
                    placeholder = "Full plot storyline or live broadcast description...",
                    singleLine = false,
                    minLines = 3,
                    testTag = "admin_c_synopsis"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminLabeledInput(
                        label = "Cast & Crew",
                        value = castCrew,
                        onValueChange = { castCrew = it },
                        placeholder = "Actor 1, Actor 2, Dir. Name",
                        modifier = Modifier.weight(1.5f),
                        testTag = "admin_c_cast"
                    )
                    AdminLabeledInput(
                        label = "Rating",
                        value = ratingText,
                        onValueChange = { ratingText = it },
                        placeholder = "8.5",
                        modifier = Modifier.weight(0.6f),
                        testTag = "admin_c_rating"
                    )
                }

                AdminLabeledInput(
                    label = "Primary Language",
                    value = language,
                    onValueChange = { language = it },
                    placeholder = "Hindi, English, Bhojpuri, Tamil...",
                    testTag = "admin_c_language"
                )

                // Poster URL + Live Thumbnail Preview Box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AdminLabeledInput(
                        label = "Poster URL",
                        value = posterUrl,
                        onValueChange = { posterUrl = it },
                        placeholder = "https://image.tmdb.org/t/p/w500/...",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_c_poster"
                    )
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(66.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AdminPalette.InputBg)
                            .border(1.dp, AdminPalette.Border, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (posterUrl.isNotBlank()) {
                            HomeAsyncImage(
                                url = posterUrl,
                                contentDescription = "Poster live preview",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "2:3",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 9.sp,
                                color = AdminPalette.TextMuted
                            )
                        }
                    }
                }

                // Backdrop URL + Live Thumbnail Preview Box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AdminLabeledInput(
                        label = "Backdrop URL",
                        value = backdropUrl,
                        onValueChange = { backdropUrl = it },
                        placeholder = "https://image.tmdb.org/t/p/w780/...",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_c_banner"
                    )
                    Box(
                        modifier = Modifier
                            .width(74.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AdminPalette.InputBg)
                            .border(1.dp, AdminPalette.Border, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (backdropUrl.isNotBlank()) {
                            HomeAsyncImage(
                                url = backdropUrl,
                                contentDescription = "Backdrop live preview",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "16:9",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 9.sp,
                                color = AdminPalette.TextMuted
                            )
                        }
                    }
                }
            }
        }

        // =================================================================
        // 3. RESTRICTION VAULT & CATEGORIZATION
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "RESTRICTION VAULT & CATEGORIZATION",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                // Red-bordered Restriction Vault Lock Card
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = AdminPalette.Crimson.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(AdminPalette.Crimson.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = AdminPalette.Crimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Route and Classify as 18+ Hub (Restricted Vault)",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Hidden in Safe Kids Mode & guarded by Parental Lock",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 10.sp,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                        StudioSpringToggle(
                            checked = matureRestricted,
                            onCheckedChange = { matureRestricted = it },
                            isEmerald = false,
                            testTag = "admin_restricted_vault_toggle"
                        )
                    }
                }

                AdminDropdownField(
                    label = "Media Format",
                    selectedValue = mediaFormat,
                    options = MEDIA_FORMAT_OPTIONS,
                    onSelect = { chosenFormat ->
                        mediaFormat = chosenFormat
                        collection = when {
                            isEpisodicMediaFormat("", chosenFormat) -> "web_series"
                            chosenFormat.equals("Live TV", ignoreCase = true) -> "live_tv"
                            else -> "movies"
                        }
                    },
                    testTag = "admin_media_format_dropdown"
                )

                // Interactive Removable Tags
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Tags (Tap chip to remove)",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = AdminPalette.TextSecondary
                    )
                    if (selectedTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedTags.forEach { tag ->
                                Surface(
                                    onClick = { selectedTags = selectedTags.filterNot { it == tag } },
                                    shape = RoundedCornerShape(50),
                                    color = AdminPalette.Crimson.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, AdminPalette.Crimson.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = Color.White
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $tag",
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AdminInputField(
                            value = customTagInput,
                            onValueChange = { customTagInput = it },
                            placeholder = "Add custom tag...",
                            modifier = Modifier.weight(1f),
                            testTag = "admin_custom_tag_input"
                        )
                        Surface(
                            onClick = {
                                val clean = customTagInput.trim()
                                if (clean.isNotEmpty() && selectedTags.none { it.equals(clean, ignoreCase = true) }) {
                                    selectedTags = selectedTags + clean
                                    customTagInput = ""
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = AdminPalette.InputBg,
                            border = BorderStroke(1.dp, AdminPalette.Border)
                        ) {
                            Text(
                                text = "+ Add",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Text(
                        text = "Quick Add Suggestions",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = AdminPalette.TextMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QUICK_ADD_TAGS.forEach { tag ->
                            val alreadySelected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                            Surface(
                                onClick = {
                                    selectedTags = if (alreadySelected) {
                                        selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                    } else {
                                        selectedTags + tag
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (alreadySelected) AdminPalette.Crimson.copy(alpha = 0.2f) else AdminPalette.InputBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (alreadySelected) AdminPalette.Crimson else AdminPalette.Border
                                )
                            ) {
                                Text(
                                    text = if (alreadySelected) "✓ $tag" else "+ $tag",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = if (alreadySelected) Color.White else AdminPalette.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Compact Numeric Inputs: Release Date | Seasons | Episodes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminLabeledInput(
                        label = "Release Date",
                        value = releaseYearText,
                        onValueChange = { releaseYearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        placeholder = "2026",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_c_year"
                    )
                    AdminLabeledInput(
                        label = "Seasons",
                        value = seasonsText,
                        onValueChange = { seasonsText = it.filter { ch -> ch.isDigit() }.take(2) },
                        placeholder = "1",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_c_seasons"
                    )
                    AdminLabeledInput(
                        label = "Episodes",
                        value = episodesCountText,
                        onValueChange = { episodesCountText = it.filter { ch -> ch.isDigit() }.take(3) },
                        placeholder = "0",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_c_episodes_count"
                    )
                }
            }
        }

        // =================================================================
        // 4. STREAMING LINKS, EPISODE BUILDER & LIVE MINI-PLAYER PREVIEW
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STREAMING LINKS & SERVER VALIDATOR",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFE5E5E5)
                    )
                }

                // Dedicated Seasons, Episodes & Episode Links Manager for Web Series, TV Shows, TV Serials & Anime
                if (isEpisodicMediaFormat(collection, mediaFormat)) {
                    AdminEpisodesManagerSection(
                        mediaFormatLabel = mediaFormat.ifBlank { "Web Series" },
                        seasonsCount = seasonsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        episodes = episodes,
                        onEpisodesChange = { updated ->
                            episodes = updated
                            episodesCountText = updated.size.toString()
                        },
                        onSeasonsCountChange = { nextSeasons ->
                            seasonsText = nextSeasons.coerceAtLeast(1).toString()
                        },
                        onTestEpisodeUrl = { epLabel, epUrl ->
                            triggerTestAndPreview(epLabel, epUrl)
                        }
                    )
                }

                // Multi-Server Info Banner
                Text(
                    text = "Supports Cloudflare R2 / S3 signed CDN (.mkv/.mp4), Google Drive (drive.google.com/file/d/...), HLS (.m3u8), DASH (.mpd), Watch/Embed pages (hdplay4u.tv/watch/...), and <iframe> links with auto-failover.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 10.5.sp,
                    color = AdminPalette.TextSecondary
                )

                // Multi-Server Inputs with 'Test / Preview' Buttons + Live Type Detection Badge
                ServerUrlWithTestRow(
                    label = "Server 1: Primary Stream / CDN / Drive / Embed URL",
                    value = server1Url,
                    onValueChange = { server1Url = it },
                    placeholder = "https://...r2.cloudflarestorage.com/...mkv or drive.google.com/file/d/...",
                    testTag = "admin_c_stream",
                    onTest = { triggerTestAndPreview("Server 1", server1Url) }
                )
                ServerUrlWithTestRow(
                    label = "Server 2: Backup CDN / Google Drive / Embed URL",
                    value = server2Url,
                    onValueChange = { server2Url = it },
                    placeholder = "https://drive.google.com/file/d/.../view or https://hdplay4u.tv/watch/...",
                    testTag = "admin_c_server2",
                    onTest = { triggerTestAndPreview("Server 2", server2Url) }
                )
                ServerUrlWithTestRow(
                    label = "Server 3: Backup CDN / Drive / Embed URL",
                    value = server3Url,
                    onValueChange = { server3Url = it },
                    placeholder = "Alternate Server 3 URL or <iframe src=...>",
                    testTag = "admin_c_server3",
                    onTest = { triggerTestAndPreview("Server 3", server3Url) }
                )
                ServerUrlWithTestRow(
                    label = "Server 4: Backup CDN / Drive / Embed URL",
                    value = server4Url,
                    onValueChange = { server4Url = it },
                    placeholder = "Alternate Server 4 URL (auto-failover)",
                    testTag = "admin_c_server4",
                    onTest = { triggerTestAndPreview("Server 4", server4Url) }
                )

                // Inline Media3 ExoPlayer Mini-Player Preview when Admin clicks 'Test / Preview'
                if (previewUrl != null && previewLabel != null) {
                    val statusLabel = when {
                        isValidating -> "Validating HTTP reachability..."
                        validationResult != null -> {
                            val r = validationResult!!
                            val mime = r.contentType.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                            "${r.message}$mime"
                        }
                        else -> null
                    }
                    AdminMiniPlayerPreview(
                        label = previewLabel!!,
                        streamUrl = previewUrl!!,
                        validationStatus = statusLabel,
                        isReachable = validationResult?.isReachable,
                        onClose = {
                            previewUrl = null
                            previewLabel = null
                            validationResult = null
                        }
                    )
                }

                AdminDropdownField(
                    label = "Stream Type",
                    selectedValue = streamType,
                    options = STREAM_TYPE_OPTIONS,
                    onSelect = { streamType = it },
                    testTag = "admin_stream_type_dropdown"
                )

                HorizontalDivider(color = AdminPalette.Border)

                // Multi-Language Video Links (optional per-language stream URLs)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Multi-Language Video Links (Optional)",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp,
                        color = Color(0xFFE5E5E5)
                    )
                    Text(
                        text = "Add separate stream URLs per language (Hindi, English, Tamil, Telugu, Dual Audio, etc.) so viewers can switch audio versions inside the player.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 10.sp,
                        color = AdminPalette.TextMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Hindi", "English", "Tamil", "Telugu", "Dual Audio", "Bhojpuri", "Bengali", "Marathi", "Japanese")
                            .forEach { presetLang ->
                                val active = langInputName.equals(presetLang, ignoreCase = true)
                                Surface(
                                    onClick = { langInputName = presetLang },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) AdminPalette.Crimson.copy(alpha = 0.22f) else AdminPalette.InputBg,
                                    border = BorderStroke(1.dp, if (active) AdminPalette.Crimson else AdminPalette.Border),
                                    modifier = Modifier.testTag("admin_lang_chip_${presetLang.lowercase().replace(" ", "_")}")
                                ) {
                                    Text(
                                        text = presetLang,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = if (active) Color.White else AdminPalette.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        AdminLabeledInput(
                            label = "Language",
                            value = langInputName,
                            onValueChange = { langInputName = it },
                            placeholder = "Hindi",
                            modifier = Modifier.weight(0.9f),
                            testTag = "admin_lang_link_name"
                        )
                        AdminLabeledInput(
                            label = "Language Stream URL",
                            value = langInputUrl,
                            onValueChange = { langInputUrl = it },
                            placeholder = "https://.../hindi.mp4 or .m3u8",
                            modifier = Modifier.weight(1.5f),
                            testTag = "admin_lang_link_url"
                        )
                    }

                    Surface(
                        onClick = {
                            val cleanLang = langInputName.trim()
                            val cleanUrl = com.example.player.StreamLinkResolver.sanitizeInputUrl(langInputUrl)
                                .ifBlank { langInputUrl.trim() }
                            if (cleanLang.isEmpty() || cleanUrl.isEmpty()) {
                                onToast("Enter both language name and stream URL")
                                return@Surface
                            }
                            languageLinks = languageLinks + (cleanLang to cleanUrl)
                            langInputUrl = ""
                            onToast("Added $cleanLang video link")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = AdminPalette.BlueAccent.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, AdminPalette.BlueAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_add_lang_link_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add language stream",
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "+ Add / Update Language Stream",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFFDBEAFE)
                            )
                        }
                    }

                    if (languageLinks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            languageLinks.forEach { (langKey, urlVal) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AdminPalette.InputBg,
                                    border = BorderStroke(1.dp, AdminPalette.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AdminPalette.Crimson.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = langKey,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = Color(0xFFFCA5A5),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = urlVal,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 10.sp,
                                            color = AdminPalette.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TestPreviewPillButton(
                                            onClick = { triggerTestAndPreview(langKey, urlVal) }
                                        )
                                        Surface(
                                            onClick = { languageLinks = languageLinks - langKey },
                                            shape = RoundedCornerShape(7.dp),
                                            color = Color(0xFFEF4444).copy(alpha = 0.18f),
                                            modifier = Modifier.testTag("admin_remove_lang_${langKey.lowercase()}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Remove $langKey stream",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier
                                                    .padding(6.dp)
                                                    .size(14.dp)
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

        // =================================================================
        // 5. PLAYER CONFIG, 4-QUALITY DOWNLOAD LINKS & PUBLISHING FLAGS
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(
                    text = "PLAYER CONFIG, QUALITY DOWNLOADS & PUBLISH",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFFE5E5E5)
                )

                AdminCheckboxRow(
                    label = "Direct Streaming Mode (Multi-Language Native Player)",
                    subtitle = "Uses hardware-accelerated Media3 player with multi-audio track switcher",
                    checked = directStreamingMode,
                    onCheckedChange = { directStreamingMode = it },
                    testTag = "admin_direct_streaming_checkbox"
                )

                AdminLabeledInput(
                    label = "YouTube Trailer ID",
                    value = trailerYoutubeId,
                    onValueChange = { trailerYoutubeId = it },
                    placeholder = "e.g. dQw4w9WgXcQ or full YouTube URL",
                    testTag = "admin_c_trailer_yt"
                )

                Text(
                    text = "4-Quality Direct Stream / Download URLs",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = AdminPalette.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminLabeledInput(
                        label = "480p (SD)",
                        value = download480p,
                        onValueChange = { download480p = it },
                        placeholder = "https://.../480p.mp4",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_dl_480p"
                    )
                    AdminLabeledInput(
                        label = "720p (HD)",
                        value = download720p,
                        onValueChange = { download720p = it },
                        placeholder = "https://.../720p.mp4",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_dl_720p"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminLabeledInput(
                        label = "1080p (FHD)",
                        value = download1080p,
                        onValueChange = { download1080p = it },
                        placeholder = "https://.../1080p.mp4",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_dl_1080p"
                    )
                    AdminLabeledInput(
                        label = "HDR (4K)",
                        value = downloadHdr,
                        onValueChange = { downloadHdr = it },
                        placeholder = "https://.../4k-hdr.mp4",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_dl_hdr"
                    )
                }

                HorizontalDivider(color = AdminPalette.Border)

                AdminCheckboxRow(
                    label = "Add to Premium Content",
                    subtitle = "Tags release with 4K HDR Premium badge",
                    checked = isPremium,
                    onCheckedChange = { isPremium = it },
                    testTag = "admin_flag_premium"
                )
                AdminCheckboxRow(
                    label = "Mark as Mature Live Channel (Requires 18+ Category)",
                    subtitle = "Routes live channel under 18+ Restricted Vault",
                    checked = isMatureLive,
                    onCheckedChange = { next ->
                        isMatureLive = next
                        if (next) matureRestricted = true
                    },
                    testTag = "admin_flag_mature_live"
                )
                AdminCheckboxRow(
                    label = "Set as Spotlight Banner",
                    subtitle = "Pins item to Home Hero Carousel",
                    checked = isFeatured,
                    onCheckedChange = { isFeatured = it },
                    testTag = "admin_flag_spotlight"
                )
                AdminCheckboxRow(
                    label = "Auto-Push Alert on Publish",
                    subtitle = "Automatically sends native Android notification on movie, series, episode & Live TV upload",
                    checked = autoPushAlert,
                    onCheckedChange = { autoPushAlert = it },
                    testTag = "admin_flag_autopush"
                )
                if (autoPushAlert && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AdminPalette.Amber.copy(alpha = 0.12f))
                            .border(1.dp, AdminPalette.Amber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Allow notifications so uploads pop up instantly on this device",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.5.sp,
                            color = Color(0xFFFDE68A),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                adminNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = AdminPalette.Amber,
                            modifier = Modifier.testTag("admin_enable_notif_perm_btn")
                        ) {
                            Text(
                                text = "Allow",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                AdminCrimsonButton(
                    text = when {
                        isSaving -> "INJECTING PACKAGE..."
                        editDocId.isNotBlank() -> "UPDATE PACKAGE"
                        else -> "+ INJECT PACKAGE"
                    },
                    enabled = !isSaving,
                    testTag = "admin_inject_package_btn",
                    onClick = {
                        if (title.trim().isEmpty()) {
                            onToast("Title is required before injecting")
                            return@AdminCrimsonButton
                        }
                        val pkg = buildCurrentPackage()
                        isSaving = true
                        onPublishPackage(pkg) { ok, msg ->
                            isSaving = false
                            if (ok) {
                                savedDraft = pkg.copy(editDocId = "")
                                editDocId = ""
                                title = ""
                                tmdbId = ""
                                synopsis = ""
                                server1Url = ""
                                server2Url = ""
                                server3Url = ""
                                server4Url = ""
                                episodes = emptyList()
                                languageLinks = emptyMap()
                                langInputUrl = ""
                                autoPushAlert = true
                                previewUrl = null
                                previewLabel = null
                            }
                            onToast(msg)
                        }
                    }
                )
            }
        }

        // =================================================================
        // 6. SEARCHABLE CONTENT LIBRARY (Edit / Feature / Delete)
        // =================================================================
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONTENT LIBRARY",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFE5E5E5)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AdminPalette.Crimson.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${filteredLibrary.size} items",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(AdminPalette.InputBg)
                        .border(1.dp, AdminPalette.Border, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search library",
                        tint = AdminPalette.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    AdminInputField(
                        value = libraryQuery,
                        onValueChange = { libraryQuery = it },
                        placeholder = "Search published titles, categories, or URLs...",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_library_search_input"
                    )
                }

                if (filteredLibrary.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AdminPalette.InputBg)
                            .border(1.dp, AdminPalette.Border, RoundedCornerShape(12.dp))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (publishedItems.isEmpty()) {
                                "No Firestore content published yet. Use TMDB Auto-Fill above to inject your first title."
                            } else {
                                "No catalog items match \"$libraryQuery\"."
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.5.sp,
                            color = AdminPalette.TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredLibrary.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AdminPalette.InputBg,
                                border = BorderStroke(1.dp, AdminPalette.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color.Black)
                                            .border(1.dp, AdminPalette.Border, RoundedCornerShape(7.dp))
                                    ) {
                                        if (item.posterUrl.isNotBlank() || item.bannerUrl.isNotBlank()) {
                                            HomeAsyncImage(
                                                url = item.posterUrl.ifBlank { item.bannerUrl },
                                                contentDescription = item.title,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = item.title,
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
                                                    text = item.collection,
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 8.5.sp,
                                                    color = Color(0xFFD4D4D8),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (item.matureRestricted) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = AdminPalette.Crimson
                                                ) {
                                                    Text(
                                                        text = "18+",
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 8.5.sp,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = listOfNotNull(
                                                item.quality.ifBlank { null },
                                                item.category.ifBlank { null }
                                            ).joinToString(" • ").ifBlank { item.language },
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 10.sp,
                                            color = AdminPalette.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.streamUrl.isNotBlank()) {
                                            Text(
                                                text = item.streamUrl,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 9.5.sp,
                                                color = AdminPalette.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Edit | Feature | Delete Actions
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Surface(
                                            onClick = {
                                                loadPackageIntoForm(item.toContentPackage(editMode = true))
                                                onToast("Loaded \"${item.title}\" into Content Injector")
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = AdminPalette.BlueAccent.copy(alpha = 0.2f),
                                            modifier = Modifier.testTag("admin_edit_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit ${item.title}",
                                                tint = Color(0xFF93C5FD),
                                                modifier = Modifier
                                                    .padding(7.dp)
                                                    .size(15.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                onToggleFeatured(item.collection, item.id, !item.isFeatured) { _, msg ->
                                                    onToast(msg)
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (item.isFeatured) AdminPalette.Amber.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.06f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Toggle featured",
                                                tint = if (item.isFeatured) Color(0xFFFCD34D) else AdminPalette.TextMuted,
                                                modifier = Modifier
                                                    .padding(7.dp)
                                                    .size(15.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                onDeleteItem(item.collection, item.id) { _, msg -> onToast(msg) }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFEF4444).copy(alpha = 0.18f),
                                            modifier = Modifier.testTag("admin_delete_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete ${item.title}",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier
                                                    .padding(7.dp)
                                                    .size(15.dp)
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
}

@Composable
private fun ServerUrlWithTestRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    onTest: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val detected = remember(value) {
        if (value.isBlank()) null else com.example.player.StreamLinkResolver.classify(value)
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = AdminPalette.TextSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            val sanitized = com.example.player.StreamLinkResolver.sanitizeInputUrl(pasted)
                            onValueChange(sanitized.ifBlank { pasted })
                        }
                    },
                    shape = RoundedCornerShape(7.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, AdminPalette.Border),
                    modifier = Modifier.testTag("${testTag}_paste")
                ) {
                    Text(
                        text = "Paste",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = Color(0xFFE4E4E7),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                TestPreviewPillButton(onClick = onTest)
            }
        }
        AdminInputField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            testTag = testTag
        )
        if (detected != null) {
            val badgeTint = when {
                detected.kind == com.example.player.StreamLinkKind.INVALID -> Color(0xFFF87171)
                detected.isLikelyExpired -> AdminPalette.Amber
                detected.kind == com.example.player.StreamLinkKind.WEB_EMBED -> Color(0xFF60A5FA)
                else -> AdminPalette.Emerald
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeTint.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.35f))
            ) {
                Text(
                    text = when {
                        detected.kind == com.example.player.StreamLinkKind.INVALID ->
                            "Invalid link — paste an https:// stream, Google Drive, CDN, or embed URL"
                        detected.isLikelyExpired ->
                            "Warning: Signed CDN link expired (X-Amz-Expires elapsed) — paste a fresh link"
                        detected.kind == com.example.player.StreamLinkKind.GOOGLE_DRIVE_DIRECT ->
                            "Detected: ${detected.badgeLabel} • Native Direct + Drive Web Fallback"
                        detected.kind == com.example.player.StreamLinkKind.WEB_EMBED ->
                            "Detected: ${detected.badgeLabel} • Plays in In-App Web Player"
                        else ->
                            "Detected: ${detected.badgeLabel} • Native Media3 Player"
                    },
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.5.sp,
                    color = badgeTint,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun TestPreviewPillButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = AdminPalette.BlueAccent.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, AdminPalette.BlueAccent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = "Test and preview stream",
                tint = Color(0xFF93C5FD),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Test / Preview",
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = Color(0xFFBFDBFE)
            )
        }
    }
}

internal fun AdminPublishedItem.toContentPackage(editMode: Boolean): AdminContentPackage {
    val parsedTags = category.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    return AdminContentPackage(
        editDocId = if (editMode) id else "",
        collection = collection,
        title = title,
        tmdbId = tmdbId,
        synopsis = synopsis,
        castCrew = castCrew,
        rating = if (rating > 0.0) rating else 8.5,
        posterUrl = posterUrl,
        bannerUrl = bannerUrl,
        matureRestricted = matureRestricted,
        mediaFormat = mediaFormat,
        tags = parsedTags,
        language = language.ifBlank { "Hindi" },
        releaseYear = releaseYear,
        seasonsCount = seasonsCount,
        episodesCount = episodesCount,
        streamType = streamType,
        server1Url = streamUrl,
        server2Url = backupStreamUrls.getOrNull(0).orEmpty(),
        server3Url = backupStreamUrls.getOrNull(1).orEmpty(),
        server4Url = backupStreamUrls.getOrNull(2).orEmpty(),
        directStreamingMode = directStreamingMode,
        trailerYoutubeId = trailerYoutubeId,
        download480p = download480p,
        download720p = download720p,
        download1080p = download1080p,
        downloadHdr = downloadHdr,
        isPremium = parsedTags.any { it.equals("Premium", ignoreCase = true) },
        isMatureLive = collection == "live_tv" && matureRestricted,
        isFeatured = isFeatured,
        isLive = isLive,
        autoPushAlert = !editMode,
        episodes = episodes,
        languageLinks = languageLinks
    )
}
