package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LiveChannel
import com.example.ui.components.parseHexColor
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

@Composable
fun LiveTvScreen(
    channels: List<LiveChannel>,
    onChannelClicked: (LiveChannel) -> Unit
) {
    val verifiedChannels = remember(channels) {
        channels.filter { ch ->
            ch.name.isNotBlank() &&
                !ch.category.equals("News", ignoreCase = true) &&
                ch.streamUrl.trim().startsWith("http", ignoreCase = true) &&
                !ch.streamUrl.contains("example.com", ignoreCase = true)
        }.distinctBy { it.id }
    }

    val categories = remember(verifiedChannels) {
        val preferredOrder = listOf("TV Shows", "Movies", "Music", "Kids", "Sports")
        val dynamicCats = verifiedChannels.map { it.category.trim() }
            .filter { it.isNotBlank() && !it.equals("News", ignoreCase = true) }
            .distinct()
        val ordered = preferredOrder.filter { it in dynamicCats } +
            dynamicCats.filterNot { it in preferredOrder }
        val hasFeatured = verifiedChannels.any { it.isFeatured }
        buildList {
            add("All")
            if (hasFeatured) add("Featured")
            addAll(ordered)
        }
    }
    val regions = listOf("All Regions", "India", "Nepal", "Global")

    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedRegion by rememberSaveable { mutableStateOf("All Regions") }

    val activeCategory = if (selectedCategory in categories) selectedCategory else "All"
    val filtered = remember(verifiedChannels, activeCategory, selectedRegion) {
        verifiedChannels.filter { ch ->
            val categoryMatch = when (activeCategory) {
                "All" -> true
                "Featured" -> ch.isFeatured
                else -> ch.category.equals(activeCategory, ignoreCase = true)
            }
            val regionMatch = when (selectedRegion) {
                "All Regions" -> true
                else -> ch.region.contains(selectedRegion, ignoreCase = true)
            }
            categoryMatch && regionMatch
        }.sortedByDescending { it.isFeatured }
    }
    val pulseAlpha = rememberHomePulseAlpha(minAlpha = 0.35f, durationMs = 950)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailPalette.Background)
            .testTag("live_tv_screen")
    ) {
        // 1. CONSISTENT SANFLIX-PRO TOP BRANDING (Clean, clutter-free top-left logo)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.94f))
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SanFlixBrandLogo()

                // Subtle Live Status Pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = DetailPalette.Crimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DetailPalette.Crimson.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(DetailPalette.Crimson)
                        )
                        Text(
                            text = "${filtered.size} LIVE",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White
                        )
                    }
                }
            }
            HorizontalDivider(color = DetailPalette.Border.copy(alpha = 0.65f), thickness = 1.dp)
        }

        // 2. LIVE TV SECTION HEADER + CATEGORY FILTER ROW
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DetailPalette.Crimson)
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Live TV Channels",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                color = DetailPalette.TextPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = DetailPalette.Crimson
                            ) {
                                Text(
                                    text = "LIVE",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.8.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Instant HLS broadcasts • Low-latency streaming",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = DetailPalette.TextSecondary
                        )
                    }
                }
            }

            // Horizontal Category Filter Pills (Starts with active crimson 'All' pill)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories, key = { it }) { category ->
                    val selected = category == activeCategory
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) DetailPalette.Crimson
                                else DetailPalette.SurfaceCard
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) DetailPalette.Crimson else DetailPalette.Border,
                                shape = CircleShape
                            )
                            .testTag("live_tv_filter_${category.lowercase().replace(" ", "_")}")
                            .bounceClick(0.94f) { selectedCategory = category }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = category,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (selected) Color.White else DetailPalette.TextSecondary
                        )
                    }
                }
            }

            // Secondary Region Filter Row (Nepal, India, Global)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(regions, key = { it }) { region ->
                    val selected = region == selectedRegion
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) Color.White.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) Color.White.copy(alpha = 0.35f) else DetailPalette.Border,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .testTag("live_tv_region_${region.lowercase().replace(" ", "_")}")
                            .clickable { selectedRegion = region }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = region,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (selected) Color.White else DetailPalette.TextMuted
                        )
                    }
                }
            }
        }

        // 3. POLISHED EMPTY STATE OR LIVE CHANNELS GRID
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_tv_empty_state")
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .shadow(
                                elevation = 24.dp,
                                shape = CircleShape,
                                ambientColor = DetailPalette.Crimson.copy(alpha = 0.45f),
                                spotColor = DetailPalette.Crimson.copy(alpha = 0.45f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        DetailPalette.Crimson.copy(alpha = 0.22f),
                                        DetailPalette.SurfaceCard
                                    )
                                )
                            )
                            .border(1.dp, DetailPalette.Crimson.copy(alpha = 0.40f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = "No live channels yet",
                            tint = DetailPalette.Crimson,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "No Live Channels Published Yet",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = DetailPalette.TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Waiting for Admin Upload",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = DetailPalette.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { channel ->
                    LiveTvGridCard(
                        channel = channel,
                        pulseAlpha = pulseAlpha,
                        onClick = { onChannelClicked(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTvGridCard(
    channel: LiveChannel,
    pulseAlpha: Float,
    onClick: () -> Unit
) {
    val accent = parseHexColor(channel.accentHex, DetailPalette.Crimson)
    val hdLabel = remember(channel.qualityBadge) {
        val q = channel.qualityBadge.uppercase()
        when {
            q.contains("4K") -> "4K"
            q.contains("1080") -> "1080P"
            else -> "HD"
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("live_grid_channel_${channel.id}"),
        shape = RoundedCornerShape(16.dp),
        color = DetailPalette.SurfaceCard,
        border = BorderStroke(1.dp, DetailPalette.Border)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Crisp 16:9 OTT Broadcast Thumbnail Stage with Official Broadcaster Logo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF14141A),
                                accent.copy(alpha = 0.22f),
                                Color(0xFF0A0A0E)
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
            ) {
                // High-contrast plate for official broadcaster logos (with branded monogram fallback)
                val hasValidLogo = channel.logoUrl.trim().startsWith("https://") &&
                    !channel.logoUrl.substringBefore('?').endsWith(".svg", ignoreCase = true)
                if (hasValidLogo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.70f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.96f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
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
                            .fillMaxWidth(0.74f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accent.copy(alpha = 0.92f),
                                        Color(0xFF14141C)
                                    )
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.badgeText.ifBlank { channel.name.take(8).uppercase() },
                            fontFamily = BebasNeueFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = 1.4.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Pulsing LIVE badge top-left
                val hasStream = channel.streamUrl.trim().startsWith("http")
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (hasStream) DetailPalette.Crimson else Color(0xFF27272A))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .alpha(if (hasStream) pulseAlpha else 0.7f)
                            .clip(CircleShape)
                            .background(if (hasStream) Color.White else DetailPalette.Gold)
                    )
                    Text(
                        text = if (hasStream) "LIVE" else "TV",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                }

                // High-contrast HD + Featured badges top-right
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.82f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = hdLabel,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.sp,
                            letterSpacing = 0.5.sp,
                            color = Color.White
                        )
                    }
                    if (channel.isFeatured) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.82f))
                                .border(1.dp, DetailPalette.Gold.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Featured official channel",
                                tint = DetailPalette.Gold,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }

                // Play trigger bottom-right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(DetailPalette.Crimson),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play ${channel.name}",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(9.dp))

            Text(
                text = channel.name,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = DetailPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = channel.language.ifBlank { "Live Broadcast" },
                fontFamily = PlusJakartaFontFamily,
                fontSize = 11.sp,
                color = DetailPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = channel.category,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = DetailPalette.Crimson,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val regionLabel = channel.region.ifBlank { "Global" }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White.copy(alpha = 0.09f)
                ) {
                    Text(
                        text = regionLabel,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        color = DetailPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
