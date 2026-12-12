package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CatalogTitle
import com.example.data.tmdb.CastCrewMember
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import java.util.Locale

internal object DetailPalette {
    val Background = Color(0xFF0A0A0A)
    val SurfaceCard = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF1C1C22)
    val Border = Color(0xFF27272A)
    val Crimson = Color(0xFFE50914)
    val CrimsonDark = Color(0xFF991B1B)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val Gold = Color(0xFFFACC15)
    val Emerald = Color(0xFF22C55E)
}

internal data class DownloadQualityOption(
    val quality: String,
    val badge: String,
    val sizeLabel: String,
    val url: String = ""
)

internal data class AlternateServerOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val latencyLabel: String,
    val streamUrl: String = ""
)

internal val DefaultDownloadOptions = listOf(
    DownloadQualityOption("480p", "SD", "420 MB"),
    DownloadQualityOption("720p", "HD", "980 MB"),
    DownloadQualityOption("1080p", "FHD", "2.1 GB")
)

internal val DefaultAlternateServers = listOf(
    AlternateServerOption("srv_1", "Server 1", "Primary Edge CDN • Ultra Fast", "18 ms"),
    AlternateServerOption("srv_2", "Alternate Server 1", "Adaptive HLS Mirror • Stable", "34 ms"),
    AlternateServerOption("srv_3", "Alternate Server 2", "Low-Data Global Backup", "52 ms")
)

@Composable
internal fun DetailSectionTitle(
    title: String,
    trailingBadge: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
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
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DetailPalette.Crimson)
            )
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = DetailPalette.TextPrimary
            )
        }
        if (trailingBadge != null) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = DetailPalette.Crimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, DetailPalette.Crimson.copy(alpha = 0.35f))
            ) {
                Text(
                    text = trailingBadge,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color(0xFFFCA5A5),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
internal fun DetailActionButtonsBlock(
    isReported: Boolean,
    onWatchNow: () -> Unit,
    onTrailerClick: () -> Unit,
    onReportBrokenLink: () -> Unit,
    onShareClick: () -> Unit,
    onAiMagicClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Prominent full-width primary crimson 'Watch Now' button
        Button(
            onClick = onWatchNow,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DetailPalette.Crimson,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = DetailPalette.Crimson,
                    spotColor = DetailPalette.Crimson
                )
                .testTag("detail_watch_now_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Watch Now",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                letterSpacing = 0.4.sp
            )
        }

        // Secondary buttons row: Trailer | Report | Share | AI Magic
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailSecondaryActionCard(
                icon = Icons.Outlined.Movie,
                label = "Trailer",
                accentTint = DetailPalette.TextPrimary,
                testTag = "detail_trailer_button",
                onClick = onTrailerClick,
                modifier = Modifier.weight(1f)
            )
            DetailSecondaryActionCard(
                icon = if (isReported) Icons.Filled.CheckCircle else Icons.Filled.Flag,
                label = if (isReported) "Reported" else "Report",
                accentTint = if (isReported) DetailPalette.Emerald else Color(0xFFFCA5A5),
                testTag = "detail_report_link_button",
                onClick = onReportBrokenLink,
                modifier = Modifier.weight(1f)
            )
            DetailSecondaryActionCard(
                icon = Icons.Filled.Share,
                label = "Share",
                accentTint = DetailPalette.TextPrimary,
                testTag = "detail_share_button",
                onClick = onShareClick,
                modifier = Modifier.weight(1f)
            )
            DetailAiMagicActionCard(
                onClick = onAiMagicClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DetailAiMagicActionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .testTag("detail_ai_magic_button")
            .bounceClick(0.95f, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF161326),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color(0xFF4F8CFF),
                    Color(0xFF9B6BFF),
                    Color(0xFFE50914)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                contentDescription = "Gemini AI Magic",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "AI Magic",
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailSecondaryActionCard(
    icon: ImageVector,
    label: String,
    accentTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .testTag(testTag)
            .bounceClick(0.95f, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = DetailPalette.SurfaceCard,
        border = BorderStroke(1.dp, DetailPalette.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = DetailPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DownloadOptionsSection(
    options: List<DownloadQualityOption> = DefaultDownloadOptions,
    selectedQuality: String?,
    onSelectQuality: (DownloadQualityOption) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DetailSectionTitle(
            title = "Download Options",
            trailingBadge = "FAST CDN"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { option ->
                val isSelected = selectedQuality == option.quality
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_download_${option.quality}")
                        .bounceClick(0.95f) { onSelectQuality(option) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) DetailPalette.Crimson.copy(alpha = 0.16f) else DetailPalette.SurfaceCard,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) DetailPalette.Crimson else DetailPalette.Border
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Outlined.DownloadForOffline else Icons.Filled.Download,
                                contentDescription = "Download ${option.quality}",
                                tint = if (isSelected) DetailPalette.Crimson else DetailPalette.TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = option.quality,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = DetailPalette.TextPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (option.quality == "1080p") {
                                DetailPalette.Crimson.copy(alpha = 0.22f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            }
                        ) {
                            Text(
                                text = "${option.badge} • ${option.sizeLabel}",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (option.quality == "1080p") Color(0xFFFCA5A5) else DetailPalette.TextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CastAndCrewSection(
    members: List<CastCrewMember>,
    onMemberClicked: (CastCrewMember) -> Unit
) {
    if (members.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DetailSectionTitle(
            title = "Cast & Crew",
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(members, key = { it.id }) { member ->
                Column(
                    modifier = Modifier
                        .width(84.dp)
                        .testTag("detail_cast_${member.id}")
                        .bounceClick(0.94f) { onMemberClicked(member) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        DetailPalette.Crimson.copy(alpha = 0.7f),
                                        DetailPalette.Border
                                    )
                                )
                            )
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (member.avatarUrl.isNotBlank()) {
                            HomeAsyncImage(
                                url = member.avatarUrl,
                                contentDescription = member.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(DetailPalette.SurfaceElevated)
                            )
                        } else {
                            val initials = remember(member.name) {
                                member.name.split(" ")
                                    .filter { it.isNotBlank() }
                                    .take(2)
                                    .joinToString("") { it.first().uppercaseChar().toString() }
                                    .ifBlank { "SF" }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(DetailPalette.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = DetailPalette.TextPrimary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = member.name,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DetailPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = member.role,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = DetailPalette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlternateServersSection(
    servers: List<AlternateServerOption> = DefaultAlternateServers,
    selectedServer: AlternateServerOption,
    onSelectServer: (AlternateServerOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DetailSectionTitle(title = "Alternate Servers")

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_server_selector")
                .clickable { expanded = !expanded },
            shape = RoundedCornerShape(14.dp),
            color = DetailPalette.SurfaceCard,
            border = BorderStroke(
                1.dp,
                if (expanded) DetailPalette.Crimson.copy(alpha = 0.65f) else DetailPalette.Border
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DetailPalette.Crimson.copy(alpha = 0.14f))
                                .border(1.dp, DetailPalette.Crimson.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Dns,
                                contentDescription = null,
                                tint = DetailPalette.Crimson,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = selectedServer.name,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DetailPalette.TextPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(DetailPalette.Emerald)
                                )
                            }
                            Text(
                                text = "${selectedServer.subtitle} • ${selectedServer.latencyLabel}",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = DetailPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Switch streaming server",
                        tint = DetailPalette.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        servers.forEach { server ->
                            val active = server.id == selectedServer.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (active) DetailPalette.Crimson.copy(alpha = 0.14f)
                                        else DetailPalette.SurfaceElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (active) DetailPalette.Crimson.copy(alpha = 0.55f)
                                        else DetailPalette.Border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .testTag("detail_server_option_${server.id}")
                                    .clickable {
                                        onSelectServer(server)
                                        expanded = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = server.name,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = DetailPalette.TextPrimary
                                    )
                                    Text(
                                        text = server.subtitle,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        color = DetailPalette.TextSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = server.latencyLabel,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = DetailPalette.Emerald
                                    )
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Active server",
                                            tint = DetailPalette.Crimson,
                                            modifier = Modifier.size(16.dp)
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

@Composable
internal fun NetMirrorMoreLikeThisSection(
    relatedTitles: List<CatalogTitle>,
    onRelatedTitleClicked: (CatalogTitle) -> Unit
) {
    if (relatedTitles.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DetailSectionTitle(
            title = "More Like This",
            trailingBadge = "NETMIRROR PICKS",
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(relatedTitles, key = { it.id }) { related ->
                val hdLabel = remember(related.qualityBadge) {
                    val q = related.qualityBadge.uppercase()
                    when {
                        q.contains("4K") -> "4K HD"
                        q.contains("ULTRA") -> "HD+"
                        else -> "HD"
                    }
                }
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .testTag("more_like_this_${related.id}")
                        .bounceClick(0.95f) { onRelatedTitleClicked(related) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DetailPalette.SurfaceElevated)
                            .border(1.dp, DetailPalette.Border, RoundedCornerShape(12.dp))
                    ) {
                        HomeAsyncImage(
                            url = related.posterUrl.ifBlank { related.bannerUrl },
                            contentDescription = related.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle bottom vignette for crisp badge readability
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.68f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                        )
                        // High-contrast NetMirror-style HD badge in top-right corner
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(7.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.Black.copy(alpha = 0.82f))
                                .border(1.dp, DetailPalette.Crimson.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = hdLabel,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                                color = Color.White
                            )
                        }
                        // Star rating pill in bottom-left
                        if (related.rating > 0.0) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(7.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = DetailPalette.Gold,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f", related.rating),
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = DetailPalette.Gold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = related.title,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = DetailPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${related.releaseYear} • ${related.language}",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 10.sp,
                        color = DetailPalette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun MovieDetailsSkeletonLoader() {
    val shimmer = rememberHomeShimmerBrush()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailPalette.Background)
            .navigationBarsPadding()
            .testTag("movie_details_skeleton"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Hero Backdrop Skeleton
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .background(shimmer)
            ) {
                Box(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(220.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                            )
                        }
                    }
                }
            }
        }

        // Watch Now + Secondary Action Buttons Skeleton
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmer)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(shimmer)
                        )
                    }
                }
            }
        }

        // Download Options Skeleton
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(66.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(shimmer)
                        )
                    }
                }
            }
        }

        // Synopsis Skeleton
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
            }
        }

        // Cast & Crew Circular Avatars Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .width(120.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    repeat(4) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(shimmer)
                            )
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(shimmer)
                            )
                        }
                    }
                }
            }
        }

        // Alternate Servers Skeleton
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(shimmer)
            )
        }

        // More Like This NetMirror Poster Cards Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .width(140.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .height(189.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(shimmer)
                        )
                    }
                }
            }
        }
    }
}
