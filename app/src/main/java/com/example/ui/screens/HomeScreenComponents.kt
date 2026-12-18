package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.live.DefaultLiveTvCatalog
import com.example.data.model.ActressProfile
import com.example.data.model.CatalogTitle
import com.example.data.model.LiveChannel
import com.example.data.model.NetworkBrand
import com.example.data.model.isAdminPremiumContent
import com.example.data.model.isAdult18Plus
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.parseHexColor
import com.example.util.rememberLiveChannelPreviewFrames
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object HomeDesignColors {
    val BgBlack = Color(0xFF000000)
    val BgZinc950 = Color(0xFF0A0A0A)
    val BgZinc900 = Color(0xFF18181B)
    val BgZinc800 = Color(0xFF27272A)
    val BorderZinc800 = Color(0xFF27272A)
    val BorderZinc700 = Color(0xFF3F3F46)

    val TextWhite = Color(0xFFFFFFFF)
    val TextZinc100 = Color(0xFFF4F4F5)
    val TextZinc300 = Color(0xFFD4D4D8)
    val TextZinc400 = Color(0xFFA1A1AA)
    val TextZinc500 = Color(0xFF71717A)

    val Red600 = Color(0xFFDC2626)
    val Red500 = Color(0xFFEF4444)
    val Red800 = Color(0xFF991B1B)
    val Rose500 = Color(0xFFF43F5E)
    val Rose400 = Color(0xFFFB7185)
    val Pink500 = Color(0xFFEC4899)
    val Pink400 = Color(0xFFF472B6)
    val Orange600 = Color(0xFFEA580C)
    val Orange500 = Color(0xFFF97316)
    val Orange400 = Color(0xFFFB923C)
    val Amber500 = Color(0xFFF59E0B)
    val Yellow600 = Color(0xFFCA8A04)
    val Yellow500 = Color(0xFFEAB308)
    val Yellow400 = Color(0xFFFACC15)
    val Green600 = Color(0xFF16A34A)
    val Green400 = Color(0xFF4ADE80)
    val Emerald500 = Color(0xFF10B981)
    val Cyan500 = Color(0xFF06B6D4)
    val Sky500 = Color(0xFF0EA5E9)
    val Sky400 = Color(0xFF38BDF8)
    val Blue600 = Color(0xFF2563EB)
    val Blue500 = Color(0xFF3B82F6)
    val Blue400 = Color(0xFF60A5FA)
    val Indigo700 = Color(0xFF4338CA)
    val Indigo500 = Color(0xFF6366F1)
    val Purple500 = Color(0xFFA855F7)
    val Purple400 = Color(0xFFC084FC)
    val Fuchsia500 = Color(0xFFD946EF)
}

internal data class HomeMovieItem(
    val id: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String = posterUrl,
    val rating: Double = 8.0,
    val categoryRail: String = "Action",
    val language: String = "Hindi",
    val mediaFormat: String = "Movie",
    val castCrew: String = "",
    val episodeCount: Int = 0,
    val isHighlighted: Boolean = false,
    val isSanFlixPro: Boolean = false,
    val isAdult18Plus: Boolean = false,
    val isVip: Boolean = false,
    val hasTrailer: Boolean = false,
    val isComingSoon: Boolean = false,
    val releaseCountdown: String = "",
    val watchProgress: Float = 0f,
    val topTenRank: Int = 0,
    val releaseYear: Int = 2025,
    val sourceCatalogTitle: CatalogTitle? = null
)

internal data class HomeLiveChannelItem(
    val id: String,
    val name: String,
    val category: String,
    val logoUrl: String,
    val bannerUrl: String = "",
    val streamUrl: String,
    val nowPlaying: String,
    val region: String = "Global",
    val qualityBadge: String = "HD",
    val isFeatured: Boolean = false,
    val accentHex: String = "#E50914",
    val sourceLiveChannel: LiveChannel? = null
)

internal data class HomeActressItem(
    val name: String,
    val imageUrl: String,
    val sourceActress: ActressProfile? = null
)

internal data class HomeNetworkChannelItem(
    val id: String,
    val name: String,
    val label: String,
    val initial: String,
    val gradientColors: List<Color>,
    val borderColor: Color,
    val textColor: Color = Color.White,
    val slug: String = id,
    val category: String = "",
    val tmdbProviderId: Int? = null,
    val priority: Int = 0,
    val logoUrl: String = ""
)

internal fun NetworkBrand.toHomeNetworkChannelItem(): HomeNetworkChannelItem {
    val preset = HomeFallbackData.networks.firstOrNull {
        it.slug.equals(slug, ignoreCase = true) ||
            it.name.equals(name, ignoreCase = true) ||
            (tmdbProviderId != null && it.tmdbProviderId == tmdbProviderId)
    }
    val accent = parseHexColor(accentHex, HomeDesignColors.Red600)
    val darkTint = Color(
        red = (accent.red * 0.36f).coerceIn(0.04f, 1f),
        green = (accent.green * 0.36f).coerceIn(0.04f, 1f),
        blue = (accent.blue * 0.36f).coerceIn(0.06f, 1f),
        alpha = 1f
    )
    val derivedInitial = preset?.initial ?: name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "TV" }
    return HomeNetworkChannelItem(
        id = id.ifBlank { slug.ifBlank { name } },
        name = name,
        label = name.uppercase(),
        initial = derivedInitial,
        gradientColors = if (preset != null && accentHex.equals(
                com.example.data.model.CatalogTaxonomy.networks.firstOrNull {
                    it.name.equals(name, ignoreCase = true)
                }?.accentHex,
                ignoreCase = true
            )
        ) {
            preset.gradientColors
        } else {
            listOf(accent, darkTint)
        },
        borderColor = accent.copy(alpha = 0.55f),
        textColor = Color.White,
        slug = slug.ifBlank { id },
        category = tagline,
        tmdbProviderId = tmdbProviderId,
        priority = priority,
        logoUrl = logoUrl.trim()
    )
}

internal fun CatalogTitle.toHomeMovieItem(watchProgressMap: Map<String, Float>): HomeMovieItem {
    val genreJoined = buildList {
        addAll(genres)
        if (network.isNotBlank() && network != "SanFlix Originals") add(network)
        if (topTenCategory.isNotBlank() && topTenCategory != "Global Movies") add(topTenCategory)
    }.distinct().joinToString(", ").ifBlank { "Action" }

    val qualityUpper = qualityBadge.uppercase()
    val proFlag = isAdminPremiumContent()
    val adultFlag = isAdult18Plus()
    val comingSoonFlag = genres.any {
        it.contains("coming soon", ignoreCase = true) || it.contains("upcoming", ignoreCase = true)
    }

    return HomeMovieItem(
        id = id,
        title = title,
        posterUrl = posterUrl,
        backdropUrl = bannerUrl.ifBlank { posterUrl },
        rating = if (rating > 0.0) rating else 8.4,
        categoryRail = genreJoined,
        language = language.ifBlank { "Hindi" },
        mediaFormat = if (series || collectionName == "web_series") "Show" else "Movie",
        castCrew = castNames.joinToString(", "),
        episodeCount = episodes.size,
        isHighlighted = featuredHero,
        isSanFlixPro = proFlag,
        isAdult18Plus = adultFlag,
        isVip = qualityUpper.contains("VIP"),
        hasTrailer = true,
        isComingSoon = comingSoonFlag,
        releaseCountdown = if (comingSoonFlag) "Coming Soon" else "",
        watchProgress = watchProgressMap[id] ?: 0f,
        topTenRank = topTenRank,
        releaseYear = releaseYear,
        sourceCatalogTitle = this
    )
}

internal fun HomeMovieItem.toCatalogTitle(): CatalogTitle {
    sourceCatalogTitle?.let { return it }
    return CatalogTitle(
        id = id,
        title = title,
        synopsis = "Stream $title in crisp cinema quality on SanFlix-Pro.",
        language = language,
        genres = categoryRail.split(",").map { it.trim() }.filter { it.isNotBlank() },
        network = if (isSanFlixPro) "SanFlix-Pro" else "SanFlix Originals",
        qualityBadge = if (isSanFlixPro) "4K ULTRA" else "HD",
        releaseYear = 2026,
        durationLabel = if (episodeCount > 0) "$episodeCount Episodes" else "2h 14m",
        rating = rating,
        posterUrl = posterUrl,
        bannerUrl = backdropUrl,
        castNames = castCrew.split(",").map { it.trim() }.filter { it.isNotBlank() },
        featuredHero = isHighlighted,
        series = episodeCount > 0 || mediaFormat.equals("Show", ignoreCase = true)
    )
}

internal fun LiveChannel.toHomeLiveChannelItem(): HomeLiveChannelItem = HomeLiveChannelItem(
    id = id,
    name = name,
    category = category.ifBlank { "Live" },
    logoUrl = logoUrl,
    bannerUrl = bannerUrl,
    streamUrl = streamUrl,
    nowPlaying = currentProgram.ifBlank { "$name Live Broadcast" },
    region = region.ifBlank { "Global" },
    qualityBadge = qualityBadge.ifBlank { "HD" },
    isFeatured = isFeatured,
    accentHex = accentHex.ifBlank { "#E50914" },
    sourceLiveChannel = this
)

internal fun HomeLiveChannelItem.toLiveChannel(): LiveChannel {
    sourceLiveChannel?.let { return it }
    return LiveChannel(
        id = id,
        name = name,
        category = category,
        region = region,
        currentProgram = nowPlaying,
        streamUrl = streamUrl,
        logoUrl = logoUrl,
        qualityBadge = qualityBadge,
        isFeatured = isFeatured,
        accentHex = accentHex
    )
}

internal fun ActressProfile.toHomeActressItem(): HomeActressItem = HomeActressItem(
    name = name,
    imageUrl = avatarUrl,
    sourceActress = this
)

internal fun buildWatchProgressMap(history: List<WatchHistoryEntry>): Map<String, Float> {
    val map = LinkedHashMap<String, Float>()
    for (entry in history) {
        val key = entry.titleId.ifBlank { entry.id }
        val progress = entry.progressFraction.toFloat().coerceIn(0f, 1f)
        if (key.isNotBlank() && progress > 0f) {
            map[key] = progress
        }
    }
    return map
}

internal object HomeFallbackData {
    val networks = listOf(
        HomeNetworkChannelItem(
            id = "netflix",
            name = "Netflix",
            label = "NETFLIX",
            initial = "N",
            gradientColors = listOf(Color(0xFFE50914), Color(0xFF7F1D1D)),
            borderColor = Color(0x88EF4444),
            slug = "netflix",
            category = "Global",
            tmdbProviderId = 8,
            priority = 1
        ),
        HomeNetworkChannelItem(
            id = "prime-video",
            name = "Prime Video",
            label = "PRIME VIDEO",
            initial = "P",
            gradientColors = listOf(Color(0xFF00A8E1), Color(0xFF164E63)),
            borderColor = Color(0x8838BDF8),
            slug = "prime-video",
            category = "Global",
            tmdbProviderId = 119,
            priority = 2
        ),
        HomeNetworkChannelItem(
            id = "jiohotstar",
            name = "JioHotstar",
            label = "JIOHOTSTAR",
            initial = "JH",
            gradientColors = listOf(Color(0xFF0F52BA), Color(0xFF7E1974)),
            borderColor = Color(0x8860A5FA),
            slug = "jiohotstar",
            category = "South Asia",
            tmdbProviderId = 122,
            priority = 3
        ),
        HomeNetworkChannelItem(
            id = "sonyliv",
            name = "SonyLIV",
            label = "SONYLIV",
            initial = "S",
            gradientColors = listOf(Color(0xFFF59E0B), Color(0xFF78350F)),
            borderColor = Color(0x88FBBF24),
            textColor = Color.White,
            slug = "sonyliv",
            category = "South Asia",
            tmdbProviderId = 237,
            priority = 4
        ),
        HomeNetworkChannelItem(
            id = "zee5",
            name = "ZEE5",
            label = "ZEE5",
            initial = "Z5",
            gradientColors = listOf(Color(0xFF7C3AED), Color(0xFF2E1065)),
            borderColor = Color(0x88A855F7),
            slug = "zee5",
            category = "South Asia",
            tmdbProviderId = 232,
            priority = 5
        ),
        HomeNetworkChannelItem(
            id = "disney-plus",
            name = "Disney+",
            label = "DISNEY+",
            initial = "D+",
            gradientColors = listOf(Color(0xFF1D4ED8), Color(0xFF0F172A)),
            borderColor = Color(0x883B82F6),
            slug = "disney-plus",
            category = "Global",
            tmdbProviderId = 337,
            priority = 6
        ),
        HomeNetworkChannelItem(
            id = "max",
            name = "Max (HBO)",
            label = "MAX (HBO)",
            initial = "M",
            gradientColors = listOf(Color(0xFF002BE7), Color(0xFF0A0F3C)),
            borderColor = Color(0x886366F1),
            slug = "max",
            category = "Global",
            tmdbProviderId = 1899,
            priority = 7
        ),
        HomeNetworkChannelItem(
            id = "mx-player",
            name = "MX Player",
            label = "MX PLAYER",
            initial = "MX",
            gradientColors = listOf(Color(0xFF1E40AF), Color(0xFF172554)),
            borderColor = Color(0x883B82F6),
            slug = "mx-player",
            category = "South Asia",
            tmdbProviderId = 515,
            priority = 8
        ),
        HomeNetworkChannelItem(
            id = "apple-tv-plus",
            name = "Apple TV+",
            label = "APPLE TV+",
            initial = "tv+",
            gradientColors = listOf(Color(0xFF3F3F46), Color(0xFF09090B)),
            borderColor = Color(0x88A1A1AA),
            slug = "apple-tv-plus",
            category = "Global",
            tmdbProviderId = 350,
            priority = 9
        ),
        HomeNetworkChannelItem(
            id = "crunchyroll",
            name = "Crunchyroll",
            label = "CRUNCHYROLL",
            initial = "C",
            gradientColors = listOf(Color(0xFFF97316), Color(0xFF9A3412)),
            borderColor = Color(0x88FB923C),
            slug = "crunchyroll",
            category = "Anime",
            tmdbProviderId = 283,
            priority = 10
        ),
        HomeNetworkChannelItem(
            id = "youtube",
            name = "YouTube",
            label = "YOUTUBE",
            initial = "▶",
            gradientColors = listOf(Color(0xFFFF0000), Color(0xFF7F1D1D)),
            borderColor = Color(0x88F87171),
            slug = "youtube",
            category = "Regional & Free",
            tmdbProviderId = 192,
            priority = 11
        ),
        HomeNetworkChannelItem(
            id = "ullu",
            name = "ULLU",
            label = "ULLU",
            initial = "U",
            gradientColors = listOf(Color(0xFFDB2777), Color(0xFF500724)),
            borderColor = Color(0x88F472B6),
            slug = "ullu",
            category = "Indian Web Series",
            tmdbProviderId = null,
            priority = 12
        )
    )

    val liveChannels = DefaultLiveTvCatalog.verifiedOfficialChannels.map { it.toHomeLiveChannelItem() }
}

internal fun Modifier.bounceClick(
    scaleDown: Float = 0.95f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "bounce_scale"
    )
    this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

@Composable
internal fun rememberHomePulseAlpha(
    minAlpha: Float = 0.35f,
    durationMs: Int = 1100,
    disabled: Boolean = false
): Float {
    if (disabled) return 1f
    val transition = rememberInfiniteTransition(label = "pulse_transition")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = minAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    return alpha
}

@Composable
internal fun rememberHomeShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    return Brush.linearGradient(
        colors = listOf(Color(0xFF1F1F23), Color(0xFF2E2E35), Color(0xFF1F1F23)),
        start = Offset(translateAnim, 0f),
        end = Offset(translateAnim + 300f, 300f)
    )
}

@Composable
internal fun HomeAsyncImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val shimmer = rememberHomeShimmerBrush()
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .addHeader(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .crossfade(true)
            .build()
    }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        loading = { Box(Modifier.fillMaxSize().background(shimmer)) },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF27272A), Color(0xFF18181B)))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = contentDescription.take(3).uppercase(),
                    color = HomeDesignColors.TextZinc400,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
            }
        }
    )
}

@Composable
internal fun SanFlixHomeTopHeader(
    isSearchActive: Boolean,
    searchQuery: String,
    hasUnreadAlerts: Boolean,
    onSearchToggle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    onResumeLatestClick: () -> Unit,
    onAiMagicClick: () -> Unit = {},
    onSearchSubmit: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    Surface(
        color = HomeDesignColors.BgBlack.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnimatedContent(
                targetState = isSearchActive,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally { if (targetState) it / 4 else -it / 4 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally { if (targetState) -it / 4 else it / 4 })
                },
                label = "header_search"
            ) { searching ->
                if (!searching) {
                    SanFlixBrandLogo(
                        emblemModifier = Modifier
                            .testTag("home_resume_latest_button")
                            .bounceClick(0.90f, onClick = onResumeLatestClick)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 10.dp)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(HomeDesignColors.BgZinc900)
                            .border(1.dp, HomeDesignColors.BorderZinc800, CircleShape)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = null,
                            tint = HomeDesignColors.TextZinc400,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    "Movies, shows and more...",
                                    color = HomeDesignColors.TextZinc500,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                cursorBrush = SolidColor(HomeDesignColors.Red500),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    focusManager.clearFocus()
                                    onSearchSubmit()
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_search_input")
                            )
                        }
                        Icon(
                            Icons.Outlined.Mic,
                            contentDescription = "Voice Search",
                            tint = HomeDesignColors.TextZinc400,
                            modifier = Modifier
                                .size(18.dp)
                                .testTag("home_voice_search_button")
                                .bounceClick(0.9f, onClick = onVoiceSearchClick)
                        )
                        if (searchQuery.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = HomeDesignColors.TextZinc400,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onSearchQueryChange("") }
                            )
                        }
                    }
                }
            }

            // Right Icons (NO Coin Button)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSearchActive) HomeDesignColors.BgZinc800 else HomeDesignColors.BgZinc900
                        )
                        .border(1.dp, HomeDesignColors.BorderZinc800, CircleShape)
                        .testTag("home_search_button")
                        .bounceClick(0.90f, onClick = onSearchToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isSearchActive) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = if (isSearchActive) Color.White else HomeDesignColors.TextZinc300,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Gemini AI Magic button right beside Search
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF8B5CF6),
                            spotColor = Color(0xFF4F8CFF)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF4F8CFF),
                                    Color(0xFF9B6BFF),
                                    Color(0xFFE50914)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .testTag("home_ai_magic_button")
                        .bounceClick(0.90f, onClick = onAiMagicClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                        contentDescription = "Gemini AI Magic",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = !isSearchActive,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val bellPulseTransition = rememberInfiniteTransition(label = "bell_unread_pulse")
                        val unreadBadgeScale by bellPulseTransition.animateFloat(
                            initialValue = 0.85f,
                            targetValue = 1.25f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "unread_dot_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .then(
                                    if (hasUnreadAlerts) {
                                        Modifier.shadow(
                                            10.dp,
                                            CircleShape,
                                            ambientColor = HomeDesignColors.Red600,
                                            spotColor = HomeDesignColors.Red600
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(CircleShape)
                                .background(
                                    if (hasUnreadAlerts) {
                                        Brush.linearGradient(
                                            listOf(HomeDesignColors.Red600, HomeDesignColors.Rose500)
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(HomeDesignColors.BgZinc900, HomeDesignColors.BgZinc900)
                                        )
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (hasUnreadAlerts) {
                                        HomeDesignColors.Red500.copy(alpha = 0.65f)
                                    } else {
                                        HomeDesignColors.BorderZinc800
                                    },
                                    shape = CircleShape
                                )
                                .testTag("home_notifications_button")
                                .bounceClick(0.90f, onClick = onNotificationsClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasUnreadAlerts) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Outlined.Notifications
                                },
                                contentDescription = "Notifications & Alerts",
                                tint = if (hasUnreadAlerts) Color.White else HomeDesignColors.TextZinc100,
                                modifier = Modifier.size(19.dp)
                            )
                            if (hasUnreadAlerts) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(8.dp)
                                        .scale(unreadBadgeScale)
                                        .clip(CircleShape)
                                        .background(HomeDesignColors.Yellow400)
                                        .border(1.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LanguageFilterRow(
    languages: List<String>,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Text(
                text = "LANGUAGE:",
                color = HomeDesignColors.TextZinc500,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        items(languages, key = { it }) { lang ->
            val isSelected = selectedLanguage == lang
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) HomeDesignColors.Red600 else HomeDesignColors.BgZinc900)
                    .border(
                        1.dp,
                        if (isSelected) HomeDesignColors.Red500 else HomeDesignColors.BorderZinc800,
                        RoundedCornerShape(8.dp)
                    )
                    .testTag("home_lang_${lang.lowercase().replace(" ", "_")}")
                    .bounceClick(0.94f) { onSelectLanguage(lang) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    lang,
                    color = if (isSelected) Color.White else HomeDesignColors.TextZinc400,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun CategoryChipsRow(
    categories: List<String>,
    selectedCategory: String?,
    onSelectCategory: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(categories, key = { it }) { cat ->
            val isActive = selectedCategory == cat
            val isPro = cat == "Premium"
            val is18 = cat == "🔥 18+ Hub"
            val bgModifier = when {
                isActive && isPro -> Modifier.background(
                    Brush.horizontalGradient(listOf(HomeDesignColors.Red600, HomeDesignColors.Rose500))
                )
                isActive -> Modifier.background(HomeDesignColors.Red600)
                isPro -> Modifier.background(HomeDesignColors.Red500.copy(alpha = 0.12f))
                is18 -> Modifier.background(HomeDesignColors.Pink500.copy(alpha = 0.08f))
                else -> Modifier.background(HomeDesignColors.BgZinc900.copy(alpha = 0.7f))
            }
            val borderColor = when {
                isActive && isPro -> HomeDesignColors.Rose400
                isActive -> HomeDesignColors.Red500
                isPro -> HomeDesignColors.Red500.copy(alpha = 0.5f)
                is18 -> HomeDesignColors.Pink500.copy(alpha = 0.35f)
                else -> HomeDesignColors.BorderZinc800
            }
            val textColor = when {
                isActive -> Color.White
                isPro -> HomeDesignColors.Rose400
                is18 -> HomeDesignColors.Pink400
                else -> HomeDesignColors.TextZinc300
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(bgModifier)
                    .border(1.dp, borderColor, CircleShape)
                    .testTag("home_chip_${cat.lowercase().replace(" ", "_")}")
                    .bounceClick(0.94f) { onSelectCategory(cat) }
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(cat, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SpotlightHeroCarousel(
    movies: List<HomeMovieItem>,
    isLiteMode: Boolean,
    onMovieClick: (HomeMovieItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { movies.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(movies.size, isLiteMode) {
        if (movies.size > 1 && !isLiteMode) {
            while (true) {
                delay(4500)
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % movies.size)
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, HomeDesignColors.BorderZinc800, RoundedCornerShape(24.dp))
                    .testTag("home_hero_pager")
            ) { page ->
                val movie = movies[page]
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(HomeDesignColors.BgZinc800)
                        .clickable { onMovieClick(movie) }
                        .testTag("hero_slide_${movie.id}")
                ) {
                    HomeAsyncImage(movie.backdropUrl, movie.title, Modifier.fillMaxSize())
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.45f to Color.Black.copy(alpha = 0.42f),
                                    1.0f to Color.Black
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "🔥 SPOTLIGHT HOT RELEASE",
                            color = HomeDesignColors.Yellow500,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = movie.title,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 28.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = Shadow(Color.Black, Offset(0f, 3f), 8f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .testTag("hero_details_${movie.id}")
                                .bounceClick(0.96f) { onMovieClick(movie) }
                                .padding(vertical = 10.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Extract More Details",
                                color = Color.Black,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (movies.size > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .bounceClick(0.88f) {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1 + movies.size) % movies.size)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous slide",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .bounceClick(0.88f) {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1) % movies.size)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next slide",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        if (movies.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(movies.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth: Dp by animateDpAsState(
                        if (isSelected) 18.dp else 6.dp,
                        tween(300),
                        label = "dot"
                    )
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (isSelected) HomeDesignColors.Red600 else HomeDesignColors.BorderZinc700)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveTvRailSection(
    channels: List<HomeLiveChannelItem>,
    textPrimary: Color,
    isLiteMode: Boolean,
    onSelectChannel: (HomeLiveChannelItem) -> Unit
) {
    val verifiedChannels = remember(channels) {
        channels.filter { ch ->
            ch.name.isNotBlank() &&
                !ch.category.equals("News", ignoreCase = true) &&
                ch.logoUrl.trim().startsWith("https://") &&
                !ch.logoUrl.substringBefore('?').endsWith(".svg", ignoreCase = true) &&
                ch.streamUrl.trim().startsWith("https://") &&
                !ch.streamUrl.contains("example.com", ignoreCase = true)
        }.distinctBy { it.id }.sortedByDescending { it.isFeatured }
    }
    if (verifiedChannels.isEmpty()) return

    val pulseAlpha = rememberHomePulseAlpha(disabled = isLiteMode)
    var previewChannelId by remember { mutableStateOf<String?>(null) }
    val channelStreamPairs = remember(verifiedChannels) {
        verifiedChannels.map { it.id to it.streamUrl }
    }
    val liveFrames = rememberLiveChannelPreviewFrames(
        channels = channelStreamPairs,
        enabled = !isLiteMode
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.SignalCellularAlt,
                    contentDescription = null,
                    tint = HomeDesignColors.Red500,
                    modifier = Modifier
                        .size(22.dp)
                        .alpha(pulseAlpha)
                )
                Text("Trending Live TV", color = textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isLiteMode && liveFrames.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFF10B981).copy(alpha = 0.42f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "LIVE PREVIEW",
                            color = Color(0xFF6EE7B7),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(HomeDesignColors.Red600.copy(alpha = 0.2f))
                        .border(1.dp, HomeDesignColors.Red500.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${verifiedChannels.size} LIVE",
                        color = HomeDesignColors.Red500,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(verifiedChannels, key = { it.id }) { channel ->
                val showNowPlaying = previewChannelId == channel.id
                val accent = parseHexColor(channel.accentHex, HomeDesignColors.Red600)
                val liveFrame = liveFrames[channel.id]
                val hasBackdropVisual = liveFrame != null || channel.bannerUrl.isNotBlank()
                val hdLabel = remember(channel.qualityBadge) {
                    val q = channel.qualityBadge.uppercase()
                    when {
                        q.contains("4K") -> "4K"
                        q.contains("1080") -> "1080P"
                        else -> "HD"
                    }
                }

                Box(
                    modifier = Modifier
                        .width(176.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(HomeDesignColors.BgZinc900.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (showNowPlaying) HomeDesignColors.Red500.copy(alpha = 0.7f) else HomeDesignColors.BorderZinc800,
                            RoundedCornerShape(16.dp)
                        )
                        .testTag("home_live_channel_${channel.id}")
                        .combinedClickable(
                            onClick = {
                                previewChannelId = null
                                onSelectChannel(channel)
                            },
                            onLongClick = {
                                previewChannelId = if (showNowPlaying) null else channel.id
                            }
                        )
                        .padding(10.dp)
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        // Crisp 16:9 OTT Broadcast Stage with Live Video Frame Preview + Corner Channel Logo
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9.5f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF14141A),
                                            accent.copy(alpha = 0.24f),
                                            Color(0xFF0A0A0E)
                                        )
                                    )
                                )
                                .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(11.dp))
                        ) {
                            if (liveFrame != null) {
                                Crossfade(
                                    targetState = liveFrame,
                                    animationSpec = tween(420),
                                    label = "live_tv_frame_${channel.id}"
                                ) { bmp ->
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "${channel.name} live preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Black.copy(alpha = 0.28f),
                                                0.55f to Color.Transparent,
                                                1f to Color.Black.copy(alpha = 0.72f)
                                            )
                                        )
                                )
                            } else if (channel.bannerUrl.isNotBlank()) {
                                HomeAsyncImage(
                                    url = channel.bannerUrl,
                                    contentDescription = "${channel.name} broadcast backdrop",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Black.copy(alpha = 0.25f),
                                                1f to Color.Black.copy(alpha = 0.68f)
                                            )
                                        )
                                )
                            }

                            if (hasBackdropVisual) {
                                // Compact corner official channel logo badge when live video frame is active
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .width(56.dp)
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.94f))
                                        .padding(horizontal = 5.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    HomeAsyncImage(
                                        url = channel.logoUrl,
                                        contentDescription = "${channel.name} official logo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .fillMaxWidth(0.72f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.96f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    HomeAsyncImage(
                                        url = channel.logoUrl,
                                        contentDescription = "${channel.name} official logo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                            // Pulsing LIVE badge top-left
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(HomeDesignColors.Red600)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Text(
                                    "LIVE",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp
                                )
                            }

                            // High-contrast HD badge top-right
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.82f))
                                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = hdLabel,
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            // Crimson Play CTA bottom-right
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(HomeDesignColors.Red600),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play ${channel.name}",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            channel.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                channel.category,
                                color = HomeDesignColors.Red500,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = channel.region.ifBlank { "Global" },
                                    color = HomeDesignColors.TextZinc300,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showNowPlaying,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.matchParentSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.90f))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .alpha(pulseAlpha)
                                            .clip(CircleShape)
                                            .background(HomeDesignColors.Red500)
                                    )
                                    Text(
                                        "NOW PLAYING",
                                        color = HomeDesignColors.Red500,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    channel.nowPlaying,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActressRailSection(
    actresses: List<HomeActressItem>,
    textPrimary: Color,
    onSelectActress: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = HomeDesignColors.Pink500,
                modifier = Modifier.size(22.dp)
            )
            Text("Trending Actresses", color = textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(actresses, key = { it.name }) { actress ->
                Column(
                    modifier = Modifier
                        .width(90.dp)
                        .testTag("home_actress_${actress.name.lowercase().replace(" ", "_")}")
                        .bounceClick(0.93f) { onSelectActress(actress.name) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        HomeDesignColors.Pink500,
                                        HomeDesignColors.Red500,
                                        HomeDesignColors.Yellow500
                                    )
                                )
                            )
                            .padding(2.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HomeAsyncImage(
                            actress.imageUrl,
                            actress.name,
                            Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(2.dp, Color.Black, CircleShape)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        actress.name.replace(" ", "\n"),
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
internal fun SanFlixProRailSection(
    movies: List<HomeMovieItem>,
    myListIds: Set<String>,
    isLiteMode: Boolean,
    onMovieClick: (HomeMovieItem) -> Unit,
    onToggleMyList: (HomeMovieItem) -> Unit
) {
    val pulseAlpha = rememberHomePulseAlpha(disabled = isLiteMode)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HomeDesignColors.Red500)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = HomeDesignColors.Red500,
                modifier = Modifier
                    .size(16.dp)
                    .alpha(pulseAlpha)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "SanFlix-Pro",
                style = TextStyle(
                    brush = Brush.horizontalGradient(
                        listOf(HomeDesignColors.Red500, HomeDesignColors.Rose400)
                    ),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            )
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(HomeDesignColors.Red600)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    "PREMIUM",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(movies, key = { it.id }) { movie ->
                val isFavorite = movie.id in myListIds
                Column(
                    Modifier
                        .width(146.dp)
                        .testTag("home_pro_movie_${movie.id}")
                        .bounceClick(0.95f) { onMovieClick(movie) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(2.dp, HomeDesignColors.Red500.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                            .background(HomeDesignColors.BgZinc800)
                    ) {
                        HomeAsyncImage(movie.posterUrl, movie.title, Modifier.fillMaxSize())
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.6f to Color.Black.copy(alpha = 0.15f),
                                        1.0f to Color.Black.copy(alpha = 0.65f)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .border(1.dp, HomeDesignColors.Red500.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "4K ULTRA",
                                color = HomeDesignColors.Red500,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                .bounceClick(0.85f) { onToggleMyList(movie) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle My List",
                                tint = if (isFavorite) HomeDesignColors.Red500 else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        movie.title,
                        color = HomeDesignColors.TextZinc100,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun PopularNetworkChannelsSection(
    networks: List<HomeNetworkChannelItem>,
    textPrimary: Color,
    onSelectNetwork: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HomeDesignColors.Red600)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Outlined.Tv,
                contentDescription = null,
                tint = HomeDesignColors.TextZinc400,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Popular Network Channels",
                color = textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(networks, key = { it.id }) { net ->
                val hasLogo = net.logoUrl.startsWith("http://", ignoreCase = true) ||
                    net.logoUrl.startsWith("https://", ignoreCase = true)
                Box(
                    modifier = Modifier
                        .width(168.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(net.gradientColors))
                        .border(1.dp, net.borderColor, RoundedCornerShape(16.dp))
                        .testTag("home_network_${net.id}")
                        .bounceClick(0.94f) { onSelectNetwork(net.name) },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = net.initial,
                        color = Color.White.copy(alpha = 0.14f),
                        fontSize = 50.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-2).dp, y = 12.dp)
                            .rotate(-12f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color.Black.copy(alpha = 0.32f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasLogo) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(net.logoUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "${net.name} logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    loading = {
                                        Text(
                                            text = net.initial,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1
                                        )
                                    },
                                    error = {
                                        Text(
                                            text = net.initial,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1
                                        )
                                    }
                                )
                            } else {
                                Text(
                                    text = net.initial,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = net.label,
                                color = net.textColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.35.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 4f))
                            )
                            if (net.category.isNotBlank()) {
                                Text(
                                    text = net.category,
                                    color = net.textColor.copy(alpha = 0.80f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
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
