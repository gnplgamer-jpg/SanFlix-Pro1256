package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.ActressProfile
import com.example.data.model.CatalogTitle
import com.example.data.model.LiveChannel
import com.example.data.model.CatalogTaxonomy
import com.example.data.model.MyListEntry
import com.example.data.model.NetworkBrand
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.isAdminPremiumContent
import com.example.data.model.isAdult18Plus
import com.example.ui.components.AdultHubPinDialog
import com.example.util.ContentSuggestionEngine
import java.util.Locale

@Composable
fun HomeScreen(
    titles: List<CatalogTitle>,
    liveChannels: List<LiveChannel>,
    actresses: List<ActressProfile>,
    popularNetworks: List<NetworkBrand> = CatalogTaxonomy.networks,
    continueWatching: List<WatchHistoryEntry>,
    myList: List<MyListEntry>,
    recentSearches: List<String> = emptyList(),
    recentInterestTags: List<String> = emptyList(),
    isLoading: Boolean,
    isLiteMode: Boolean,
    isKidsMode: Boolean = false,
    savedAdultPin: String = "",
    hasUnreadAlerts: Boolean,
    onSaveAdultPin: (String) -> Unit = {},
    onRecordSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onTitleClicked: (CatalogTitle) -> Unit,
    onToggleMyList: (CatalogTitle) -> Unit,
    onLiveChannelClicked: (LiveChannel) -> Unit,
    onNotificationsClicked: () -> Unit,
    onResumeLatestClicked: () -> Unit,
    onAiMagicClicked: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedLanguage by rememberSaveable { mutableStateOf("All Languages") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var isAdultHubUnlocked by rememberSaveable { mutableStateOf(false) }
    var showAdultPinDialog by remember { mutableStateOf(false) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                isSearchActive = true
                searchQuery = spoken
            }
        }
    }

    val launchVoiceSearch = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Search SanFlix-Pro movies & shows")
            }
            voiceSearchLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Voice search is unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    // Intercept back press for inline search or filtered category/actress view
    BackHandler(enabled = isSearchActive || selectedCategory != null) {
        when {
            isSearchActive -> {
                isSearchActive = false
                searchQuery = ""
            }
            selectedCategory != null -> {
                selectedCategory = null
            }
        }
    }

    val watchProgressMap = remember(continueWatching) {
        buildWatchProgressMap(continueWatching)
    }

    val myListIds = remember(myList) {
        myList.map { it.titleId.ifBlank { it.id } }.toSet()
    }

    // Strictly 100% Admin-published Firestore items (ZERO fake or auto-fetched TMDB copies)
    val homeMovies = remember(titles, watchProgressMap) {
        titles.map { it.toHomeMovieItem(watchProgressMap) }
    }

    val homeLiveChannels = remember(liveChannels) {
        if (liveChannels.isNotEmpty()) {
            liveChannels.map { it.toHomeLiveChannelItem() }
        } else {
            HomeFallbackData.liveChannels
        }
    }

    val homeActresses = remember(actresses) {
        actresses.map { it.toHomeActressItem() }
    }

    val languages = remember {
        listOf("All Languages", "Hindi", "English", "Bhojpuri", "Tamil", "Telugu")
    }
    val categoryChips = remember {
        listOf(
            "All", "Premium", "Recent", "Bhojpuri", "Romantic", "Horror",
            "Action", "Thriller", "Sci-Fi", "Crime", "Comedy", "Anime",
            "Old is gold", "🔥 18+ Hub"
        )
    }

    val languageFiltered = remember(homeMovies, selectedLanguage) {
        if (selectedLanguage == "All Languages") {
            homeMovies
        } else {
            homeMovies.filter {
                it.language.contains(selectedLanguage, ignoreCase = true) ||
                    it.categoryRail.contains(selectedLanguage, ignoreCase = true) ||
                    it.title.contains(selectedLanguage, ignoreCase = true)
            }
        }
    }

    val gridResults = remember(languageFiltered, searchQuery, selectedCategory) {
        val cat = selectedCategory
        val basePool = when (cat) {
            "Premium" -> languageFiltered.filter { it.isSanFlixPro }
            "🔥 18+ Hub" -> languageFiltered.filter { it.isAdult18Plus }
            else -> languageFiltered.filter { !it.isSanFlixPro && !it.isAdult18Plus }
        }
        var list = basePool
        if (searchQuery.isNotBlank()) {
            list = list.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.categoryRail.contains(searchQuery, ignoreCase = true) ||
                    it.castCrew.contains(searchQuery, ignoreCase = true)
            }
        }
        if (cat != null && cat != "All" && cat != "Premium" && cat != "🔥 18+ Hub") {
            list = when {
                cat == "Recent" -> list.reversed()
                cat.startsWith("Actress: ") -> {
                    val name = cat.removePrefix("Actress: ").trim()
                    list.filter {
                        it.castCrew.contains(name, ignoreCase = true) ||
                            it.title.contains(name, ignoreCase = true)
                    }.ifEmpty { list.take(6) }
                }
                else -> {
                    val key = cat.replace("🔥 ", "").trim()
                    val aliases = when (key.lowercase()) {
                        "prime video" -> listOf("Prime Video", "Prime", "Amazon Prime")
                        "jiohotstar" -> listOf("JioHotstar", "Hotstar", "JioCinema")
                        "disney+" -> listOf("Disney+", "Disney")
                        "max (hbo)" -> listOf("Max (HBO)", "HBO Max", "HBO", "Max")
                        "apple tv+" -> listOf("Apple TV+", "Apple TV")
                        "mx player" -> listOf("MX Player", "MXPlayer")
                        else -> listOf(key)
                    }
                    list.filter { item ->
                        aliases.any { alias ->
                            item.categoryRail.contains(alias, ignoreCase = true) ||
                                item.title.contains(alias, ignoreCase = true)
                        }
                    }
                }
            }
        }
        list
    }

    val sanFlixProMovies = remember(languageFiltered) {
        // Strictly ONLY titles explicitly marked as Premium Content by Admin
        languageFiltered.filter { it.isSanFlixPro }
    }
    val standardMovies = remember(languageFiltered) {
        // Regular movies & series ONLY — never mix Admin Premium or 18+ Hub titles here
        languageFiltered.filter { !it.isSanFlixPro && !it.isAdult18Plus }
    }
    val spotlightMovies = remember(standardMovies) {
        standardMovies.filter { it.isHighlighted }.ifEmpty { standardMovies.take(5) }
    }
    val continueWatchingItems = remember(standardMovies) {
        standardMovies.filter { it.watchProgress > 0f }
    }

    fun railBy(vararg keys: String): List<HomeMovieItem> = standardMovies.filter { item ->
        keys.any { k ->
            item.categoryRail.contains(k, ignoreCase = true) ||
                item.mediaFormat.contains(k, ignoreCase = true)
        }
    }

    val standardMoviesOnly = remember(standardMovies) {
        standardMovies.filter { !it.mediaFormat.equals("Show", ignoreCase = true) && it.episodeCount == 0 }
            .ifEmpty { standardMovies }
    }
    val standardSeriesOnly = remember(standardMovies) {
        standardMovies.filter {
            it.mediaFormat.equals("Show", ignoreCase = true) ||
                it.episodeCount > 0 ||
                it.categoryRail.contains("Series", ignoreCase = true) ||
                it.categoryRail.contains("Serial", ignoreCase = true)
        }
    }

    fun movieRailBy(vararg keys: String): List<HomeMovieItem> = standardMoviesOnly.filter { item ->
        keys.any { k -> item.categoryRail.contains(k, ignoreCase = true) }
    }

    val oldIsGold = remember(standardMovies) {
        standardMovies.filter {
            it.categoryRail.contains("Old is gold", ignoreCase = true) || it.releaseYear in 1950..2012
        }
    }
    val latestReleases2025Plus = remember(standardMovies) {
        standardMovies.filter { it.releaseYear >= 2025 }
            .sortedByDescending { it.releaseYear }
            .take(15)
    }
    val recentlyAdded = remember(standardMovies) { standardMovies.take(15) }
    val personalizedFeed = remember(
        titles,
        continueWatching,
        myList,
        recentSearches,
        recentInterestTags,
        watchProgressMap,
        selectedLanguage
    ) {
        val regularTitles = titles.filter { !it.isAdminPremiumContent() && !it.isAdult18Plus() }
        val baseTitles = if (selectedLanguage == "All Languages") {
            regularTitles
        } else {
            regularTitles.filter {
                it.language.contains(selectedLanguage, ignoreCase = true) ||
                    it.genres.any { g -> g.contains(selectedLanguage, ignoreCase = true) }
            }
        }
        ContentSuggestionEngine.buildPersonalizedRecommendations(
            allTitles = baseTitles,
            watchHistory = continueWatching,
            myList = myList,
            recentSearches = recentSearches,
            recentInterestTags = recentInterestTags,
            limit = 15
        )
    }
    val recommendedForYou = remember(personalizedFeed, watchProgressMap) {
        personalizedFeed.titles.map { it.toHomeMovieItem(watchProgressMap) }
    }
    val recommendationReason = personalizedFeed.reasonLabel
    val searchSuggestions = remember(
        titles,
        searchQuery,
        recentSearches,
        continueWatching,
        myList,
        recentInterestTags
    ) {
        val safeSearchPool = titles.filter { !it.isAdult18Plus() && !it.isAdminPremiumContent() }
        ContentSuggestionEngine.buildSearchSuggestions(
            query = searchQuery,
            allTitles = safeSearchPool,
            recentSearches = recentSearches,
            watchHistory = continueWatching,
            myList = myList,
            recentInterestTags = recentInterestTags
        )
    }
    val popularMovies = remember(standardMovies) { standardMovies.sortedByDescending { it.rating }.take(20) }
    val latestTrailers = remember(standardMovies) {
        standardMovies.filter { it.hasTrailer }.ifEmpty { standardMovies.take(10) }
    }
    val comingSoon = remember(standardMovies) { standardMovies.filter { it.isComingSoon } }
    // Netflix-style Top 10 ranking: honors explicit #1-#10 ranks first, then elite highest-rated & featured blockbusters
    fun rankNetflixTop10(source: List<HomeMovieItem>): List<HomeMovieItem> {
        val comparator = compareBy<HomeMovieItem>(
            { if (it.topTenRank in 1..10) it.topTenRank else Int.MAX_VALUE },
            { -it.rating },
            { if (it.isHighlighted) 0 else 1 },
            { -it.releaseYear }
        )
        val elite = source.filter {
            it.topTenRank in 1..10 || it.isHighlighted || it.rating >= 7.5
        }.sortedWith(comparator)
        val remainder = source.filterNot { item -> elite.any { it.id == item.id } }
            .sortedWith(comparator)
        return (elite + remainder).distinctBy { it.id }.take(10)
    }

    val topGlobal = remember(standardMoviesOnly) { rankNetflixTop10(standardMoviesOnly) }

    val actionList = remember(standardMoviesOnly) { movieRailBy("Action") }
    val horrorList = remember(standardMoviesOnly) { movieRailBy("Horror") }
    val crimeList = remember(standardMoviesOnly) { movieRailBy("Crime") }
    val romanticList = remember(standardMoviesOnly) { movieRailBy("Romantic", "Romance") }
    val comedyList = remember(standardMoviesOnly) { movieRailBy("Comedy") }
    val dramaList = remember(standardMoviesOnly) { movieRailBy("Drama") }
    val bhojpuriList = remember(standardMovies) { railBy("Bhojpuri") }
    val serialsList = remember(standardSeriesOnly) {
        standardSeriesOnly.filter {
            it.categoryRail.contains("Serial", ignoreCase = true) ||
                it.categoryRail.contains("Indian TV", ignoreCase = true)
        }
    }
    val animeList = remember(standardMovies) { railBy("Anime", "Animation") }
    val sciFiList = remember(standardMoviesOnly) { movieRailBy("Sci-Fi", "SciFi", "Adventure") }
    val tvShowsList = remember(standardSeriesOnly) { standardSeriesOnly }
    val netflixList = remember(standardMovies) { railBy("Netflix") }
    val primeList = remember(standardMovies) { railBy("Prime Video", "Prime") }
    val jioHotstarList = remember(standardMovies) { railBy("JioHotstar", "Hotstar", "JioCinema") }
    val sonyLivList = remember(standardMovies) { railBy("SonyLIV") }
    val zee5List = remember(standardMovies) { railBy("ZEE5") }
    val disneyPlusList = remember(standardMovies) { railBy("Disney+", "Disney") }
    val maxHboList = remember(standardMovies) { railBy("Max (HBO)", "HBO Max", "HBO", "Max") }
    val mxPlayerList = remember(standardMovies) { railBy("MX Player", "MXPlayer") }
    val appleTvList = remember(standardMovies) { railBy("Apple TV+", "Apple TV") }
    val crunchyrollList = remember(standardMovies) { railBy("Crunchyroll") }
    val youtubeList = remember(standardMovies) { railBy("YouTube") }
    val ulluList = remember(standardMovies) { railBy("ULLU") }

    val bgColor = HomeDesignColors.BgZinc950
    val textPrimary = HomeDesignColors.TextWhite

    val handleMovieClick: (HomeMovieItem) -> Unit = { item ->
        onTitleClicked(item.toCatalogTitle())
    }
    val handleToggleMyList: (HomeMovieItem) -> Unit = { item ->
        onToggleMyList(item.toCatalogTitle())
    }
    val handleChannelClick: (HomeLiveChannelItem) -> Unit = { ch ->
        onLiveChannelClicked(ch.toLiveChannel())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("home_screen")
    ) {
        SanFlixHomeTopHeader(
            isSearchActive = isSearchActive,
            searchQuery = searchQuery,
            hasUnreadAlerts = hasUnreadAlerts,
            onSearchToggle = {
                isSearchActive = !isSearchActive
                if (!isSearchActive) searchQuery = ""
            },
            onSearchQueryChange = { searchQuery = it },
            onNotificationsClick = onNotificationsClicked,
            onVoiceSearchClick = launchVoiceSearch,
            onResumeLatestClick = onResumeLatestClicked,
            onAiMagicClick = { onAiMagicClicked(searchQuery.takeIf { it.isNotBlank() }) },
            onSearchSubmit = { onRecordSearch(searchQuery) }
        )

        if (isLoading) {
            HomeSkeletonLoader(Modifier.fillMaxSize())
        } else if (isSearchActive) {
            HomeLiveSearchPanel(
                query = searchQuery,
                recentSearches = recentSearches,
                keywordSuggestions = searchSuggestions.keywordSuggestions,
                directResults = searchSuggestions.directMatches.map { it.toHomeMovieItem(watchProgressMap) },
                similarSuggestions = searchSuggestions.similarSuggestions.map { it.toHomeMovieItem(watchProgressMap) },
                personalQuickPicks = searchSuggestions.personalQuickPicks.map { it.toHomeMovieItem(watchProgressMap) },
                myListIds = myListIds,
                textPrimary = textPrimary,
                onSelectKeyword = { keyword ->
                    searchQuery = keyword
                    onRecordSearch(keyword)
                },
                onClearRecentSearches = onClearRecentSearches,
                onMovieClick = { item ->
                    if (searchQuery.isNotBlank()) onRecordSearch(searchQuery)
                    handleMovieClick(item)
                },
                onToggleMyList = handleToggleMyList,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val displayNetworks = remember(popularNetworks) {
                popularNetworks.map { it.toHomeNetworkChannelItem() }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (homeMovies.isNotEmpty()) {
                    item(key = "language_filters") {
                        LanguageFilterRow(languages, selectedLanguage) { selectedLanguage = it }
                    }
                    item(key = "category_chips") {
                        CategoryChipsRow(categoryChips, selectedCategory) { cat ->
                            if (cat == "🔥 18+ Hub") {
                                if (selectedCategory == cat) {
                                    selectedCategory = null
                                } else if (isKidsMode) {
                                    Toast.makeText(
                                        context,
                                        "Turn OFF Safe Kids Mode in Profile to access 18+ Hub",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else if (isAdultHubUnlocked) {
                                    selectedCategory = cat
                                } else {
                                    showAdultPinDialog = true
                                }
                            } else {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            }
                        }
                    }
                }
                if (selectedCategory != null && homeMovies.isNotEmpty()) {
                    item(key = "filtered_category_view") {
                        FilteredCategorySection(
                            selectedCategory = selectedCategory!!,
                            movies = gridResults,
                            actresses = homeActresses,
                            myListIds = myListIds,
                            textPrimary = textPrimary,
                            onBack = { selectedCategory = null },
                            onMovieClick = handleMovieClick,
                            onToggleMyList = handleToggleMyList
                        )
                    }
                } else {
                    if (spotlightMovies.isNotEmpty()) {
                        item(key = "spotlight_hero") {
                            SpotlightHeroCarousel(
                                movies = spotlightMovies,
                                isLiteMode = isLiteMode,
                                onMovieClick = handleMovieClick
                            )
                        }
                    }
                    if (continueWatchingItems.isNotEmpty()) {
                        item(key = "rail_continue") {
                            MovieRailSection(
                                title = "Continue Watching",
                                emoji = "▶️",
                                accentColor = HomeDesignColors.Red600,
                                movies = continueWatchingItems,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                showProgressBar = true,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (homeLiveChannels.isNotEmpty()) {
                        item(key = "rail_livetv") {
                            LiveTvRailSection(
                                channels = homeLiveChannels,
                                textPrimary = textPrimary,
                                isLiteMode = isLiteMode,
                                onSelectChannel = handleChannelClick
                            )
                        }
                    }
                    if (homeMovies.isEmpty()) {
                        item(key = "home_empty_catalog") {
                            HomeEmptyCatalogCard()
                        }
                    }
                    if (sanFlixProMovies.isNotEmpty()) {
                        item(key = "rail_sanflix_pro") {
                            SanFlixProRailSection(
                                movies = sanFlixProMovies,
                                myListIds = myListIds,
                                isLiteMode = isLiteMode,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (homeMovies.isNotEmpty() && displayNetworks.isNotEmpty()) {
                        item(key = "rail_networks") {
                            PopularNetworkChannelsSection(
                                networks = displayNetworks,
                                textPrimary = textPrimary
                            ) { selectedCategory = it }
                        }
                    }
                    if (homeActresses.isNotEmpty()) {
                        item(key = "rail_actresses") {
                            ActressRailSection(
                                actresses = homeActresses,
                                textPrimary = textPrimary
                            ) { name -> selectedCategory = "Actress: $name" }
                        }
                    }
                    if (topGlobal.isNotEmpty()) {
                        item(key = "rail_top10_global") {
                            MovieRailSection(
                                title = "Top 10 Global Movies",
                                emoji = "🌍",
                                accentColor = HomeDesignColors.Yellow400,
                                movies = topGlobal,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                isTop10 = true,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (latestReleases2025Plus.isNotEmpty()) {
                        item(key = "rail_latest_2025_2026") {
                            MovieRailSection(
                                title = "New & Latest Releases (2025–2026)",
                                emoji = "🆕",
                                accentColor = HomeDesignColors.Blue500,
                                movies = latestReleases2025Plus,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onSeeAll = { selectedCategory = "Recent" },
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    } else if (recentlyAdded.isNotEmpty()) {
                        item(key = "rail_recently_added") {
                            MovieRailSection(
                                title = "Recently Added",
                                emoji = "🆕",
                                accentColor = HomeDesignColors.Blue500,
                                movies = recentlyAdded,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onSeeAll = { selectedCategory = "Recent" },
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (recommendedForYou.isNotEmpty()) {
                        item(key = "rail_recommended") {
                            MovieRailSection(
                                title = "Recommended For You",
                                emoji = "✨",
                                accentColor = HomeDesignColors.Purple500,
                                subtitleBadge = recommendationReason,
                                movies = recommendedForYou,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (tvShowsList.isNotEmpty()) {
                        item(key = "rail_web_series_hub") {
                            MovieRailSection(
                                title = "Web Series & TV Shows",
                                emoji = "📺",
                                accentColor = HomeDesignColors.Indigo500,
                                subtitleBadge = "Binge-worthy seasons & episodes",
                                movies = tvShowsList,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onSeeAll = { selectedCategory = "Show" },
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (popularMovies.isNotEmpty()) {
                        item(key = "rail_popular") {
                            MovieRailSection(
                                title = "Popular Movies",
                                emoji = "🔥",
                                accentColor = HomeDesignColors.Red500,
                                movies = popularMovies,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                    if (comingSoon.isNotEmpty()) {
                        item(key = "rail_coming_soon") {
                            MovieRailSection(
                                title = "Coming Soon",
                                emoji = "🗓️",
                                accentColor = HomeDesignColors.Yellow400,
                                movies = comingSoon,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                isComingSoon = true,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }

                    // Cleanly Organized Movie Genres (Movies separated from Series)
                    val movieGenreRails = listOf(
                        Triple("Action Movies", "⚔️", HomeDesignColors.Orange500 to actionList),
                        Triple("Drama Movies", "🎭", HomeDesignColors.Fuchsia500 to dramaList),
                        Triple("Crime & Thrillers", "🔪", HomeDesignColors.Red800 to crimeList),
                        Triple("Comedy Movies", "😂", HomeDesignColors.Yellow500 to comedyList),
                        Triple("Horror Zone", "🧟", HomeDesignColors.TextZinc500 to horrorList),
                        Triple("Romantic Nights", "🌹", HomeDesignColors.Pink500 to romanticList),
                        Triple("Sci-Fi & Adventure", "👽", HomeDesignColors.Cyan500 to sciFiList),
                        Triple("Bhojpuri Cinema", "💃", HomeDesignColors.Orange600 to bhojpuriList),
                        Triple("Indian TV Serials", "📻", HomeDesignColors.Rose400 to serialsList),
                        Triple("Anime Universe", "🎌", HomeDesignColors.Emerald500 to animeList),
                        Triple("Old is Gold Classics", "🥇", HomeDesignColors.Yellow600 to oldIsGold)
                    )
                    movieGenreRails.forEach { (title, emoji, pair) ->
                        if (pair.second.isNotEmpty()) {
                            item(key = "genre_$title") {
                                MovieRailSection(
                                    title = title,
                                    emoji = emoji,
                                    accentColor = pair.first,
                                    movies = pair.second,
                                    myListIds = myListIds,
                                    textPrimary = textPrimary,
                                    onSeeAll = {
                                        selectedCategory = when {
                                            title.startsWith("Old is Gold") -> "Old is gold"
                                            title.startsWith("Sci-Fi") -> "Sci-Fi"
                                            else -> title.split(" ").first()
                                        }
                                    },
                                    onMovieClick = handleMovieClick,
                                    onToggleMyList = handleToggleMyList
                                )
                            }
                        }
                    }

                    val top10GenreRails = listOf(
                        Triple("Top 10 Action Movies", "💥", HomeDesignColors.Orange500 to rankNetflixTop10(actionList)),
                        Triple("Top 10 Horror Movies", "👻", HomeDesignColors.TextZinc500 to rankNetflixTop10(horrorList)),
                        Triple("Top 10 Crime Movies", "🕵️", HomeDesignColors.Red800 to rankNetflixTop10(crimeList))
                    )
                    top10GenreRails.forEach { (title, emoji, pair) ->
                        if (pair.second.isNotEmpty()) {
                            item(key = "top10_$title") {
                                MovieRailSection(
                                    title = title,
                                    emoji = emoji,
                                    accentColor = pair.first,
                                    movies = pair.second,
                                    myListIds = myListIds,
                                    textPrimary = textPrimary,
                                    isTop10 = true,
                                    onSeeAll = { selectedCategory = title.split(" ")[2] },
                                    onMovieClick = handleMovieClick,
                                    onToggleMyList = handleToggleMyList
                                )
                            }
                        }
                    }

                    // Streaming Platform Originals
                    val networkRails = listOf(
                        Triple("Netflix Exclusives", "N", HomeDesignColors.Red600 to netflixList),
                        Triple("Prime Video", "P", HomeDesignColors.Sky500 to primeList),
                        Triple("JioHotstar Originals", "JH", HomeDesignColors.Blue500 to jioHotstarList),
                        Triple("SonyLIV Exclusives", "S", HomeDesignColors.Yellow500 to sonyLivList),
                        Triple("ZEE5 Specials", "Z5", HomeDesignColors.Purple500 to zee5List),
                        Triple("Disney+ Magic", "D+", HomeDesignColors.Blue600 to disneyPlusList),
                        Triple("Max (HBO) Originals", "M", HomeDesignColors.Indigo700 to maxHboList),
                        Triple("MX Player Exclusives", "MX", HomeDesignColors.Blue600 to mxPlayerList),
                        Triple("Apple TV+ Originals", "tv+", HomeDesignColors.TextZinc400 to appleTvList),
                        Triple("Crunchyroll Anime", "C", HomeDesignColors.Orange500 to crunchyrollList),
                        Triple("YouTube Originals", "▶", HomeDesignColors.Red600 to youtubeList),
                        Triple("ULLU Web Series", "U", HomeDesignColors.Pink500 to ulluList)
                    )
                    networkRails.forEach { (title, emoji, pair) ->
                        if (pair.second.isNotEmpty()) {
                            item(key = "network_$title") {
                                MovieRailSection(
                                    title = title,
                                    emoji = emoji,
                                    accentColor = pair.first,
                                    movies = pair.second,
                                    myListIds = myListIds,
                                    textPrimary = textPrimary,
                                    onSeeAll = {
                                        selectedCategory = when {
                                            title.startsWith("Prime Video") -> "Prime Video"
                                            title.startsWith("Max (HBO)") -> "Max (HBO)"
                                            title.startsWith("MX Player") -> "MX Player"
                                            title.startsWith("Apple TV+") -> "Apple TV+"
                                            else -> title.split(" ").first()
                                        }
                                    },
                                    onMovieClick = handleMovieClick,
                                    onToggleMyList = handleToggleMyList
                                )
                            }
                        }
                    }

                    if (latestTrailers.isNotEmpty()) {
                        item(key = "rail_trailers") {
                            MovieRailSection(
                                title = "Latest Trailers",
                                emoji = "🎬",
                                accentColor = HomeDesignColors.Sky500,
                                movies = latestTrailers,
                                myListIds = myListIds,
                                textPrimary = textPrimary,
                                onMovieClick = handleMovieClick,
                                onToggleMyList = handleToggleMyList
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdultPinDialog) {
        AdultHubPinDialog(
            savedPin = savedAdultPin,
            onSaveNewPinAndUnlock = { newPin ->
                onSaveAdultPin(newPin)
                isAdultHubUnlocked = true
                showAdultPinDialog = false
                selectedCategory = "🔥 18+ Hub"
                Toast.makeText(context, "18+ PIN saved • Unlocked for this session", Toast.LENGTH_SHORT).show()
            },
            onPinVerified = {
                isAdultHubUnlocked = true
                showAdultPinDialog = false
                selectedCategory = "🔥 18+ Hub"
            },
            onDismiss = { showAdultPinDialog = false }
        )
    }
}

@Composable
private fun MovieRailSection(
    title: String,
    emoji: String,
    accentColor: Color,
    movies: List<HomeMovieItem>,
    myListIds: Set<String>,
    textPrimary: Color,
    subtitleBadge: String? = null,
    isTop10: Boolean = false,
    isComingSoon: Boolean = false,
    showProgressBar: Boolean = false,
    onSeeAll: (() -> Unit)? = null,
    onMovieClick: (HomeMovieItem) -> Unit,
    onToggleMyList: (HomeMovieItem) -> Unit
) {
    if (movies.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    Modifier
                        .width(4.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
                Spacer(Modifier.width(10.dp))
                Text(emoji, fontSize = 16.sp, color = textPrimary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        title,
                        color = textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp
                    )
                    if (!subtitleBadge.isNullOrBlank()) {
                        Text(
                            text = subtitleBadge,
                            color = HomeDesignColors.TextZinc400,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onSeeAll != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSeeAll() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "See all",
                        color = HomeDesignColors.TextZinc400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "See all $title",
                        tint = HomeDesignColors.TextZinc400,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(movies, key = { idx, item -> "${title}_${item.id}_$idx" }) { index, movie ->
                MoviePosterCard(
                    movie = movie,
                    rankNumber = if (isTop10) index + 1 else null,
                    isFavorite = movie.id in myListIds,
                    isComingSoon = isComingSoon,
                    showProgressBar = showProgressBar,
                    textPrimary = textPrimary,
                    onClick = { onMovieClick(movie) },
                    onToggleMyList = { onToggleMyList(movie) }
                )
            }
            if (onSeeAll != null) {
                item(key = "view_all_$title") {
                    Box(
                        modifier = Modifier
                            .padding(start = if (isTop10) 20.dp else 0.dp)
                            .width(if (isTop10) 136.dp else 128.dp)
                            .height(if (isTop10) 208.dp else 192.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HomeDesignColors.BgZinc900.copy(alpha = 0.6f))
                            .border(1.dp, HomeDesignColors.BorderZinc800, RoundedCornerShape(12.dp))
                            .bounceClick(0.95f) { onSeeAll() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(HomeDesignColors.BgZinc800),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "View All",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                "View All",
                                color = HomeDesignColors.TextZinc400,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoviePosterCard(
    movie: HomeMovieItem,
    rankNumber: Int?,
    isFavorite: Boolean,
    isComingSoon: Boolean,
    showProgressBar: Boolean,
    textPrimary: Color,
    onClick: () -> Unit,
    onToggleMyList: () -> Unit
) {
    val isTop10 = rankNumber != null
    val cardWidth = if (isTop10) 160.dp else 128.dp
    val posterHeight = if (isTop10) 208.dp else 192.dp
    val posterStartOffset = if (isTop10) 24.dp else 0.dp

    Column(
        Modifier
            .width(cardWidth)
            .bounceClick(0.95f, onClick = onClick)
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .padding(start = posterStartOffset)
                    .fillMaxWidth()
                    .height(posterHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(HomeDesignColors.BgZinc800)
                    .border(1.dp, HomeDesignColors.BorderZinc800, RoundedCornerShape(12.dp))
            ) {
                HomeAsyncImage(movie.posterUrl, movie.title, Modifier.fillMaxSize())

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .bounceClick(0.85f, onClick = onToggleMyList),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Toggle My List",
                        tint = if (isFavorite) HomeDesignColors.Red500 else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (movie.rating >= 8.5) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(HomeDesignColors.Orange500, HomeDesignColors.Amber500)
                                    )
                                )
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                "POPULAR",
                                color = Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (movie.isVip) "🔒 VIP" else "⚡ HD",
                            color = if (movie.isVip) HomeDesignColors.Red500 else HomeDesignColors.Green400,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (movie.episodeCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "${movie.episodeCount} ${if (movie.episodeCount > 1) "EPs" else "EP"}",
                                color = HomeDesignColors.Sky400,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isComingSoon) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))
                            )
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(HomeDesignColors.Red600.copy(alpha = 0.92f))
                                .border(1.dp, HomeDesignColors.Red500.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                movie.releaseCountdown.ifBlank { "Coming Soon" },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = HomeDesignColors.Yellow400,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            if (movie.rating > 0) String.format(Locale.US, "%.1f", movie.rating) else "N/A",
                            color = HomeDesignColors.Yellow400,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (showProgressBar && movie.watchProgress > 0f) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(HomeDesignColors.BgZinc800)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(movie.watchProgress.coerceIn(0f, 1f))
                                .height(3.5.dp)
                                .background(HomeDesignColors.Red600)
                        )
                    }
                }
            }

            if (isTop10) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-8).dp, y = 14.dp)
                        .zIndex(5f)
                ) {
                    Text(
                        text = rankNumber.toString(),
                        fontSize = 78.sp,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(
                            color = Color.White.copy(alpha = 0.85f),
                            drawStyle = Stroke(width = 7f, join = StrokeJoin.Round),
                            shadow = Shadow(Color.White.copy(alpha = 0.75f), blurRadius = 10f)
                        )
                    )
                    Text(
                        rankNumber.toString(),
                        fontSize = 78.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF09090B)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            movie.title,
            color = textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = posterStartOffset)
        )
    }
}

@Composable
private fun FilteredCategorySection(
    selectedCategory: String,
    movies: List<HomeMovieItem>,
    actresses: List<HomeActressItem>,
    myListIds: Set<String>,
    textPrimary: Color,
    onBack: () -> Unit,
    onMovieClick: (HomeMovieItem) -> Unit,
    onToggleMyList: (HomeMovieItem) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        if (selectedCategory.startsWith("Actress: ")) {
            val actressName = selectedCategory.removePrefix("Actress: ")
            val actress = actresses.find { it.name.equals(actressName, ignoreCase = true) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x66831843), Color(0x667F1D1D), Color(0x66713F12))
                        )
                    )
                    .border(1.dp, HomeDesignColors.Red800.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .testTag("home_category_back_button")
                        .bounceClick(0.88f, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HomeAsyncImage(
                        actress?.imageUrl ?: "",
                        actressName,
                        Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(3.dp, HomeDesignColors.Red500, CircleShape)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "SPOTLIGHT",
                        color = HomeDesignColors.Rose400,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        actressName,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Explore exclusive movies and web series featuring $actressName.",
                        color = HomeDesignColors.TextZinc400,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = HomeDesignColors.Pink400,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "${movies.size} Titles Available",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HomeDesignColors.BgZinc900)
                        .border(1.dp, HomeDesignColors.BorderZinc800, CircleShape)
                        .testTag("home_category_back_button")
                        .bounceClick(0.88f, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = HomeDesignColors.TextZinc300,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(HomeDesignColors.Red600)
                )
                Text(
                    "${if (selectedCategory == "All") "All Content" else selectedCategory} (${movies.size})",
                    color = textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        if (movies.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No titles found in this category.",
                    color = HomeDesignColors.TextZinc500,
                    fontSize = 14.sp
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                movies.chunked(2).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        rowItems.forEach { movie ->
                            GridMovieCard(
                                movie = movie,
                                isFavorite = movie.id in myListIds,
                                textPrimary = textPrimary,
                                onClick = { onMovieClick(movie) },
                                onToggleMyList = { onToggleMyList(movie) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLiveSearchPanel(
    query: String,
    recentSearches: List<String>,
    keywordSuggestions: List<String>,
    directResults: List<HomeMovieItem>,
    similarSuggestions: List<HomeMovieItem>,
    personalQuickPicks: List<HomeMovieItem>,
    myListIds: Set<String>,
    textPrimary: Color,
    onSelectKeyword: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onMovieClick: (HomeMovieItem) -> Unit,
    onToggleMyList: (HomeMovieItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.testTag("home_live_search_panel"),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (query.isBlank()) {
            if (recentSearches.isNotEmpty()) {
                item(key = "home_recent_searches") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = HomeDesignColors.Red500,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Recent Searches",
                                    color = textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Clear",
                                color = HomeDesignColors.TextZinc400,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onClearRecentSearches() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(recentSearches, key = { idx, term -> "rec_${idx}_$term" }) { _, term ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(HomeDesignColors.BgZinc900)
                                        .border(1.dp, HomeDesignColors.BorderZinc800, CircleShape)
                                        .clickable { onSelectKeyword(term) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = HomeDesignColors.TextZinc400,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = term,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (keywordSuggestions.isNotEmpty()) {
                item(key = "home_suggested_topics") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = HomeDesignColors.Red500,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Auto-Suggested Topics For You",
                                color = textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(keywordSuggestions, key = { idx, kw -> "kw_${idx}_$kw" }) { _, kw ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(HomeDesignColors.Red600.copy(alpha = 0.14f))
                                        .border(1.dp, HomeDesignColors.Red500.copy(alpha = 0.40f), CircleShape)
                                        .clickable { onSelectKeyword(kw) }
                                        .padding(horizontal = 13.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = HomeDesignColors.Red500,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = kw,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (personalQuickPicks.isNotEmpty()) {
                item(key = "home_personal_quick_picks") {
                    MovieRailSection(
                        title = "Suggested Based On Your Taste",
                        emoji = "🎯",
                        accentColor = HomeDesignColors.Red600,
                        movies = personalQuickPicks,
                        myListIds = myListIds,
                        textPrimary = textPrimary,
                        onMovieClick = onMovieClick,
                        onToggleMyList = onToggleMyList
                    )
                }
            } else {
                item(key = "home_search_prompt_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Type a movie title, genre, language, or actor name to see instant automatic suggestions.",
                            color = HomeDesignColors.TextZinc400,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            if (keywordSuggestions.isNotEmpty()) {
                item(key = "home_live_autocomplete") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(keywordSuggestions, key = { idx, kw -> "ac_${idx}_$kw" }) { _, kw ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(HomeDesignColors.BgZinc900)
                                    .border(1.dp, HomeDesignColors.Red500.copy(alpha = 0.45f), CircleShape)
                                    .clickable { onSelectKeyword(kw) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = HomeDesignColors.Red500,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = kw,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "home_search_results_header") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(HomeDesignColors.Red600)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Search Results (${directResults.size})",
                        color = textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (directResults.isEmpty()) {
                item(key = "home_search_empty") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No exact matches for \"$query\"",
                            color = HomeDesignColors.TextZinc500,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                val rows = directResults.chunked(2)
                itemsIndexed(rows, key = { idx, _ -> "sr_row_$idx" }) { _, rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowItems.forEach { movie ->
                            GridMovieCard(
                                movie = movie,
                                isFavorite = movie.id in myListIds,
                                textPrimary = textPrimary,
                                onClick = { onMovieClick(movie) },
                                onToggleMyList = { onToggleMyList(movie) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (similarSuggestions.isNotEmpty()) {
                item(key = "home_search_similar") {
                    MovieRailSection(
                        title = "Similar Content You May Like",
                        emoji = "✨",
                        accentColor = HomeDesignColors.Purple500,
                        subtitleBadge = "Inspired by \"$query\"",
                        movies = similarSuggestions,
                        myListIds = myListIds,
                        textPrimary = textPrimary,
                        onMovieClick = onMovieClick,
                        onToggleMyList = onToggleMyList
                    )
                }
            }
        }
    }
}

@Composable
private fun GridMovieCard(
    movie: HomeMovieItem,
    isFavorite: Boolean,
    textPrimary: Color,
    onClick: () -> Unit,
    onToggleMyList: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.bounceClick(0.95f, onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(HomeDesignColors.BgZinc800)
                .border(1.dp, HomeDesignColors.BorderZinc800, RoundedCornerShape(12.dp))
        ) {
            HomeAsyncImage(movie.posterUrl, movie.title, Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .bounceClick(0.85f, onClick = onToggleMyList),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Toggle My List",
                    tint = if (isFavorite) HomeDesignColors.Red500 else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = HomeDesignColors.Yellow400,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    String.format(Locale.US, "%.1f", movie.rating),
                    color = HomeDesignColors.Yellow400,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            movie.title,
            color = textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            movie.categoryRail,
            color = HomeDesignColors.TextZinc400,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeSkeletonLoader(modifier: Modifier = Modifier) {
    val shimmer = rememberHomeShimmerBrush()
    LazyColumn(
        modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(shimmer)
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(4) {
                    Box(
                        Modifier
                            .width(78.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(shimmer)
                    )
                }
            }
        }
        items(3) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .width(140.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                Modifier
                                    .width(120.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(shimmer)
                            )
                            Box(
                                Modifier
                                    .width(88.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(shimmer)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEmptyCatalogCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF14151D), Color(0xFF0A0B10))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0xFFE50914).copy(alpha = 0.50f), Color.White.copy(alpha = 0.08f))
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag("home_empty_catalog_card"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE50914).copy(alpha = 0.14f))
                    .border(1.dp, Color(0xFFE50914).copy(alpha = 0.40f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFF4D58),
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "No Movies or Series Published Yet",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "All auto-fetched TMDB & sample copies have been removed. Titles appear here only after Admin manually fetches and publishes them in Studio.",
                color = HomeDesignColors.TextZinc400,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
