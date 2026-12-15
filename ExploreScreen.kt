package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ActressProfile
import com.example.data.model.CatalogTaxonomy
import com.example.data.model.CatalogTitle
import com.example.data.model.MyListEntry
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.NetworkBrand
import com.example.data.model.isAdminPremiumContent
import com.example.data.model.isAdult18Plus
import com.example.ui.components.NetworkBrandTile
import com.example.ui.components.SanFlixPosterImage
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.util.ContentSuggestionEngine
import java.util.Locale

@Composable
fun ExploreScreen(
    titles: List<CatalogTitle>,
    popularNetworks: List<NetworkBrand> = CatalogTaxonomy.networks,
    searchQuery: String,
    selectedChip: String,
    selectedNetwork: String?,
    selectedActress: ActressProfile?,
    recentSearches: List<String> = emptyList(),
    recentInterestTags: List<String> = emptyList(),
    watchHistory: List<WatchHistoryEntry> = emptyList(),
    myList: List<MyListEntry> = emptyList(),
    onSearchQueryChange: (String) -> Unit,
    onRecordSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onChipSelected: (String) -> Unit,
    onNetworkSelected: (String?) -> Unit,
    onClearActressFilter: () -> Unit,
    onClearAllFilters: () -> Unit,
    onTitleClicked: (CatalogTitle) -> Unit,
    onAiMagicClicked: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onSearchQueryChange(spoken)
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
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Search SanFlix-Pro catalog")
            }
            voiceSearchLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Voice search unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    val hasActiveFilter = searchQuery.isNotBlank() ||
        selectedChip != "All Languages" ||
        selectedNetwork != null ||
        selectedActress != null

    val filtered = remember(titles, searchQuery, selectedChip, selectedNetwork, selectedActress) {
        val pool = if (selectedChip.equals("Premium", ignoreCase = true)) {
            titles.filter { it.isAdminPremiumContent() }
        } else {
            titles.filter { !it.isAdminPremiumContent() && !it.isAdult18Plus() }
        }
        pool.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.language.contains(searchQuery, ignoreCase = true) ||
                item.network.contains(searchQuery, ignoreCase = true) ||
                item.genres.any { it.contains(searchQuery, ignoreCase = true) } ||
                item.castNames.any { it.contains(searchQuery, ignoreCase = true) }

            val matchesChip = selectedChip == "All Languages" ||
                selectedChip.equals("Premium", ignoreCase = true) ||
                item.language.equals(selectedChip, ignoreCase = true) ||
                item.genres.any { it.equals(selectedChip, ignoreCase = true) }

            val matchesNetwork = selectedNetwork == null ||
                item.network.equals(selectedNetwork, ignoreCase = true)

            val matchesActress = selectedActress == null ||
                item.actressIds.contains(selectedActress.id) ||
                item.castNames.any { it.equals(selectedActress.name, ignoreCase = true) }

            matchesQuery && matchesChip && matchesNetwork && matchesActress
        }.distinctBy { it.id }
    }

    val searchSuggestions = remember(
        titles,
        searchQuery,
        recentSearches,
        watchHistory,
        myList,
        recentInterestTags
    ) {
        val safeExplorePool = titles.filter { !it.isAdminPremiumContent() && !it.isAdult18Plus() }
        ContentSuggestionEngine.buildSearchSuggestions(
            query = searchQuery,
            allTitles = safeExplorePool,
            recentSearches = recentSearches,
            watchHistory = watchHistory,
            myList = myList,
            recentInterestTags = recentInterestTags
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .testTag("explore_screen")
    ) {
        // Ambient Studio Crimson Top Glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFE50914).copy(alpha = 0.20f),
                            0.55f to Color(0xFF780008).copy(alpha = 0.05f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(520f, 0f),
                        radius = 880f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Studio Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedActress != null) {
                                "${selectedActress.name}'s Filmography"
                            } else {
                                "Explore Catalog"
                            },
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 23.sp,
                            letterSpacing = (-0.4).sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} HD titles ready to stream",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFA1A1AA)
                        )
                    }

                    AnimatedVisibility(
                        visible = hasActiveFilter,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            onClick = onClearAllFilters,
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFE50914).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("explore_reset_filters_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset filters",
                                    tint = Color(0xFFFF4D58),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Reset",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFD6D9)
                                )
                            }
                        }
                    }
                }

                // Cyberpunk Glass Search Bar + Gemini AI Magic Button right beside it
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF121217))
                            .border(
                                width = 1.dp,
                                color = if (searchQuery.isNotBlank()) {
                                    Color(0xFFE50914).copy(alpha = 0.65f)
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = Color(0xFFFF3B47),
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search movies, series, languages, cast...",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 13.sp,
                                    color = Color(0xFF71717A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 13.sp,
                                    color = Color.White
                                ),
                                cursorBrush = SolidColor(Color(0xFFE50914)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    focusManager.clearFocus()
                                    onRecordSearch(searchQuery)
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("explore_search_input")
                            )
                        }
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = Color(0xFFA1A1AA),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = launchVoiceSearch,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("explore_voice_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = "Voice search",
                                    tint = Color(0xFFA1A1AA),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Gemini AI Magic Button right beside Search bar
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF4F8CFF),
                                        Color(0xFF9B6BFF),
                                        Color(0xFFE50914)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.26f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                focusManager.clearFocus()
                                onAiMagicClicked(searchQuery.takeIf { it.isNotBlank() })
                            }
                            .testTag("explore_ai_magic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                            contentDescription = "Gemini AI Magic",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Live Automatic Search & Taste Suggestions Strip
                if (titles.isNotEmpty() && (searchSuggestions.keywordSuggestions.isNotEmpty() || recentSearches.isNotEmpty())) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFFFF4D58),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (searchQuery.isNotBlank()) "Auto-Suggestions" else "Suggested & Recent",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                            if (searchQuery.isBlank() && recentSearches.isNotEmpty()) {
                                Text(
                                    text = "Clear Recent",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF4D58),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onClearRecentSearches() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (searchQuery.isBlank()) {
                                items(recentSearches.take(5), key = { "exp_rec_$it" }) { term ->
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF141419))
                                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                            .clickable {
                                                onSearchQueryChange(term)
                                                onRecordSearch(term)
                                            }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            tint = Color(0xFFA1A1AA),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = term,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 11.5.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            val chips = searchSuggestions.keywordSuggestions.filterNot { kw ->
                                searchQuery.isBlank() && recentSearches.any { it.equals(kw, ignoreCase = true) }
                            }
                            items(chips, key = { "exp_sug_$it" }) { sug ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFE50914).copy(alpha = 0.14f))
                                        .border(1.dp, Color(0xFFE50914).copy(alpha = 0.38f), CircleShape)
                                        .clickable {
                                            onSearchQueryChange(sug)
                                            onRecordSearch(sug)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFFF4D58),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = sug,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Actress Filter Banner
                if (selectedActress != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE50914).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFE50914).copy(alpha = 0.48f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE50914).copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = Color(0xFFFF4D58),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = selectedActress.name,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${selectedActress.knownFor} • ${filtered.size} titles",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFFD4D4D8)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClearActressFilter,
                                modifier = Modifier.testTag("clear_actress_filter_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear actress filter",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Animated Language & Genre Filter Pills
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CatalogTaxonomy.filterChips, key = { it }) { chip ->
                    val selected = chip == selectedChip
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFE50914), Color(0xFFF43F5E))
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF141419), Color(0xFF141419))
                                    )
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) {
                                    Color(0xFFFF5A64)
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                },
                                shape = CircleShape
                            )
                            .bounceClick(0.94f) { onChipSelected(chip) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = chip,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (selected) Color.White else Color(0xFFD4D4D8)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Network Brand Strip (Preserves all networks)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(popularNetworks, key = { it.id }) { network ->
                    val isSelected = selectedNetwork.equals(network.name, ignoreCase = true)
                    NetworkBrandTile(
                        brand = network,
                        selected = isSelected,
                        onClick = {
                            onNetworkSelected(if (isSelected) null else network.name)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE50914).copy(alpha = 0.12f))
                                .border(1.dp, Color(0xFFE50914).copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MovieFilter,
                                contentDescription = null,
                                tint = Color(0xFFFF3B47),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (titles.isEmpty()) "No Content Published Yet" else "No Matching Titles Found",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (titles.isEmpty()) {
                                "Waiting for Admin Upload"
                            } else {
                                "Try clearing one of the active filters or searching a different keyword."
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 13.sp,
                            color = Color(0xFFA1A1AA),
                            textAlign = TextAlign.Center
                        )
                        if (titles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFE50914),
                                modifier = Modifier
                                    .bounceClick(0.95f, onClick = onClearAllFilters)
                                    .testTag("explore_empty_reset_button")
                            ) {
                                Text(
                                    text = "Reset All Filters",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 116.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("explore_results_grid")
                ) {
                    items(filtered, key = { it.id }) { title ->
                        ExplorePosterCard(
                            title = title,
                            onClick = {
                                if (searchQuery.isNotBlank()) onRecordSearch(searchQuery)
                                onTitleClicked(title)
                            }
                        )
                    }
                    if (searchQuery.isNotBlank() && searchSuggestions.similarSuggestions.isNotEmpty()) {
                        item(
                            key = "explore_similar_suggestions",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Similar Content You May Like",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        searchSuggestions.similarSuggestions,
                                        key = { "sim_${it.id}" }
                                    ) { similar ->
                                        Box(modifier = Modifier.width(120.dp)) {
                                            ExplorePosterCard(
                                                title = similar,
                                                onClick = {
                                                    onRecordSearch(searchQuery)
                                                    onTitleClicked(similar)
                                                }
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
private fun ExplorePosterCard(
    title: CatalogTitle,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(0.95f, onClick = onClick)
            .testTag("explore_title_${title.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF18181B))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
        ) {
            SanFlixPosterImage(
                posterUrl = title.posterUrl,
                drawableKey = title.posterDrawableKey,
                contentDescription = title.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.18f),
                            1.0f to Color.Black.copy(alpha = 0.90f)
                        )
                    )
            )
            // High-Contrast Quality Badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = title.qualityBadge.ifBlank { "HD" },
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.sp,
                    color = Color(0xFF4ADE80)
                )
            }

            // Bottom Rating & Language
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (title.rating > 0) String.format(Locale.US, "%.1f", title.rating) else "HD",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFFFACC15)
                    )
                }
                Text(
                    text = title.language.ifBlank { "Hindi" },
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = title.title,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
