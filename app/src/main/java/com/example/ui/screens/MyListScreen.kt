package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CatalogTitle
import com.example.data.model.MyListEntry
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.SanFlixPosterImage
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

@Composable
fun MyListScreen(
    myList: List<MyListEntry>,
    watchHistory: List<WatchHistoryEntry>,
    allTitles: List<CatalogTitle>,
    isSignedIn: Boolean = false,
    onOpenTitle: (CatalogTitle) -> Unit,
    onPlayTitle: (CatalogTitle, Long) -> Unit,
    onRemoveFromMyList: (CatalogTitle) -> Unit,
    onExploreCatalog: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val uniqueMyList = remember(myList) { myList.distinctBy { it.titleId.ifBlank { it.id } } }
    val uniqueHistory = remember(watchHistory) { watchHistory.distinctBy { it.titleId.ifBlank { it.id } } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .testTag("my_list_screen")
    ) {
        // Ambient Top Crimson Studio Glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFE50914).copy(alpha = 0.22f),
                            0.55f to Color(0xFF780008).copy(alpha = 0.05f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(520f, 0f),
                        radius = 860f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Studio Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Library",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 23.sp,
                        letterSpacing = (-0.4).sp,
                        color = Color.White
                    )
                    Text(
                        text = if (isSignedIn) {
                            "Cloud synced with your Google account"
                        } else {
                            "Saved locally • Sign in from Profile to cloud sync"
                        },
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFA1A1AA)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSignedIn) Color(0xFF10B981).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(
                        1.dp,
                        if (isSignedIn) Color(0xFF34D399).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                    )
                ) {
                    Text(
                        text = if (isSignedIn) "✓ Synced" else "Local",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isSignedIn) Color(0xFF6EE7B7) else Color(0xFFD4D4D8),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Sleek Studio Segmented Pill Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF111116))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LibrarySegmentPill(
                    label = "Saved List (${uniqueMyList.size})",
                    selected = selectedTab == 0,
                    testTag = "library_tab_my_list",
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 }
                )
                LibrarySegmentPill(
                    label = "Watch History (${uniqueHistory.size})",
                    selected = selectedTab == 1,
                    testTag = "library_tab_history",
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 }
                )
            }

            Spacer(Modifier.height(10.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "library_tab_content",
                modifier = Modifier.weight(1f)
            ) { tab ->
                if (tab == 0) {
                    if (uniqueMyList.isEmpty()) {
                        EmptyLibraryPlaceholder(
                            icon = Icons.Filled.Bookmark,
                            title = "Your My List is Empty",
                            subtitle = "Tap the heart or \"+ My List\" on any movie or series to bookmark it for instant playback.",
                            onExploreCatalog = onExploreCatalog
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uniqueMyList, key = { it.titleId.ifBlank { it.id } }) { entry ->
                                val resolved = allTitles.firstOrNull { it.id == entry.titleId }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFF111116),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick(0.98f) {
                                            if (resolved != null) onOpenTitle(resolved)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(108.dp)
                                                .height(70.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF1E1E24))
                                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                        ) {
                                            SanFlixPosterImage(
                                                posterUrl = entry.posterUrl,
                                                drawableKey = entry.posterDrawableKey,
                                                contentDescription = entry.title,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (entry.qualityBadge.isNotBlank()) {
                                                    LibraryMetaPill(
                                                        text = entry.qualityBadge,
                                                        accent = Color(0xFF4ADE80)
                                                    )
                                                }
                                                if (entry.language.isNotBlank()) {
                                                    LibraryMetaPill(
                                                        text = entry.language,
                                                        accent = Color(0xFFD4D4D8)
                                                    )
                                                }
                                            }
                                        }
                                        if (resolved != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFE50914))
                                                    .bounceClick(0.90f) { onPlayTitle(resolved, 0L) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Play ${entry.title}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            IconButton(
                                                onClick = { onRemoveFromMyList(resolved) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remove ${entry.title} from My List",
                                                    tint = Color(0xFFA1A1AA),
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (uniqueHistory.isEmpty()) {
                        EmptyLibraryPlaceholder(
                            icon = Icons.Filled.History,
                            title = "No Watch History Yet",
                            subtitle = "Play any movie or series and your exact resume progress will appear here automatically.",
                            onExploreCatalog = onExploreCatalog
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uniqueHistory, key = { it.titleId.ifBlank { it.id } }) { entry ->
                                val resolved = allTitles.firstOrNull { it.id == entry.titleId }
                                val progress = entry.progressFraction.toFloat().coerceIn(0.05f, 1f)
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFF111116),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick(0.98f) {
                                            if (resolved != null) onPlayTitle(resolved, entry.positionMs)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(108.dp)
                                                .height(70.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF1E1E24))
                                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                        ) {
                                            SanFlixPosterImage(
                                                posterUrl = entry.posterUrl,
                                                drawableKey = entry.posterDrawableKey,
                                                contentDescription = entry.title,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(progress)
                                                        .height(4.dp)
                                                        .background(Color(0xFFE50914))
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = entry.episodeLabel.ifBlank {
                                                    "${(entry.progressFraction * 100).toInt().coerceIn(1, 100)}% watched • Tap to resume"
                                                },
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 11.sp,
                                                color = Color(0xFFA1A1AA),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (resolved != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFE50914))
                                                    .bounceClick(0.90f) { onPlayTitle(resolved, entry.positionMs) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Resume ${entry.title}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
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
}

@Composable
private fun LibrarySegmentPill(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(Color(0xFFE50914), Color(0xFFF43F5E)))
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .bounceClick(0.96f, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            color = if (selected) Color.White else Color(0xFFA1A1AA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryMetaPill(
    text: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = accent
        )
    }
}

@Composable
private fun EmptyLibraryPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onExploreCatalog: () -> Unit
) {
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
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE50914).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFFE50914).copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFFFF3B47),
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Color(0xFFA1A1AA),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFE50914),
                modifier = Modifier
                    .bounceClick(0.95f, onClick = onExploreCatalog)
                    .testTag("library_empty_explore_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Explore Movies & Shows",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}
