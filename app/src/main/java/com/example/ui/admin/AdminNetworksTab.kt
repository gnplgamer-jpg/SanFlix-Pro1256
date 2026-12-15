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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.NetworkBrand
import com.example.ui.components.parseHexColor
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

private val NETWORK_ACCENT_SWATCHES = listOf(
    "#E50914",
    "#00A8E1",
    "#0F52BA",
    "#F59E0B",
    "#7C3AED",
    "#1D4ED8",
    "#002BE7",
    "#3F3F46",
    "#F97316",
    "#DB2777",
    "#10B981"
)

@Composable
internal fun AdminNetworksTab(
    networks: List<NetworkBrand>,
    savedTmdbApiKey: String,
    onSaveNetwork: (NetworkBrand, (Boolean, String) -> Unit) -> Unit,
    onDeleteNetwork: (String, (Boolean, String) -> Unit) -> Unit,
    onMoveNetwork: (String, Boolean, (Boolean, String) -> Unit) -> Unit,
    onSyncTmdbLogos: (String, (Boolean, String) -> Unit) -> Unit,
    onResetDefaults: ((Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    var tmdbApiKeyInput by remember { mutableStateOf(savedTmdbApiKey) }
    var isSyncingLogos by remember { mutableStateOf(false) }
    var isSavingChannel by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }

    LaunchedEffect(savedTmdbApiKey) {
        if (tmdbApiKeyInput.isBlank() && savedTmdbApiKey.isNotBlank()) {
            tmdbApiKeyInput = savedTmdbApiKey
        }
    }

    // Add / Edit form state
    var editingId by remember { mutableStateOf<String?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var logoUrlInput by remember { mutableStateOf("") }
    var taglineInput by remember { mutableStateOf("Global") }
    var tmdbProviderIdInput by remember { mutableStateOf("") }
    var accentHexInput by remember { mutableStateOf("#E50914") }
    var priorityInput by remember { mutableStateOf((networks.size + 1).toString()) }

    fun resetForm() {
        editingId = null
        nameInput = ""
        logoUrlInput = ""
        taglineInput = "Global"
        tmdbProviderIdInput = ""
        accentHexInput = "#E50914"
        priorityInput = (networks.size + 1).toString()
    }

    fun startEditing(item: NetworkBrand) {
        editingId = item.id
        nameInput = item.name
        logoUrlInput = item.logoUrl
        taglineInput = item.tagline
        tmdbProviderIdInput = item.tmdbProviderId?.toString().orEmpty()
        accentHexInput = item.accentHex.ifBlank { "#E50914" }
        priorityInput = item.priority.takeIf { it > 0 }?.toString() ?: "1"
    }

    val previewAccent = parseHexColor(accentHexInput.trim(), AdminPalette.Crimson)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Official TMDB Logo Auto-Fetch Card
        AdminSectionCard(
            borderColor = AdminPalette.BlueAccent.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TMDB OFFICIAL LOGO SYNC",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.6.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Auto-fetches crisp official logos from TMDB Watch Providers (IN + Global) by Provider ID",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.5.sp,
                            color = AdminPalette.TextSecondary
                        )
                    }
                }

                AdminLabeledInput(
                    label = "TMDB API Key (v3) — saved securely on device",
                    value = tmdbApiKeyInput,
                    onValueChange = { tmdbApiKeyInput = it },
                    placeholder = "Paste your TMDB API key (optional if set in Secrets)",
                    testTag = "admin_networks_tmdb_key_input"
                )

                Surface(
                    onClick = {
                        if (!isSyncingLogos) {
                            isSyncingLogos = true
                            onSyncTmdbLogos(tmdbApiKeyInput.trim()) { _, msg ->
                                isSyncingLogos = false
                                onToast(msg)
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = AdminPalette.BlueAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_networks_sync_tmdb_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSyncingLogos) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "FETCHING OFFICIAL LOGOS...",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AUTO-FETCH TMDB LOGOS (IN + GLOBAL)",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                letterSpacing = 0.4.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 2. Add / Edit / Customize Channel Card
        AdminSectionCard(
            borderColor = if (editingId != null) AdminPalette.Amber.copy(alpha = 0.6f) else AdminPalette.Border
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (editingId != null) Icons.Filled.Edit else Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (editingId != null) AdminPalette.Amber else AdminPalette.Crimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (editingId != null) "EDIT & CUSTOMIZE CHANNEL" else "ADD NEW POPULAR CHANNEL",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.6.sp,
                            color = Color.White
                        )
                    }
                    if (editingId != null) {
                        Surface(
                            onClick = { resetForm() },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, AdminPalette.Border),
                            modifier = Modifier.testTag("admin_networks_cancel_edit_btn")
                        ) {
                            Text(
                                text = "Cancel",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = AdminPalette.TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Live Preview Tile
                val previewName = nameInput.trim().ifBlank { "Channel Preview" }
                val previewTagline = taglineInput.trim().ifBlank { "Global" }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    previewAccent.copy(alpha = 0.42f),
                                    Color(0xFF0A0A0D)
                                )
                            )
                        )
                        .border(1.dp, previewAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NetworkLogoThumbnail(
                            name = previewName,
                            logoUrl = logoUrlInput.trim(),
                            accent = previewAccent,
                            sizeDp = 42
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = previewName,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = previewTagline,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AdminLabeledInput(
                    label = "Channel Name *",
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = "e.g. Netflix, JioHotstar, ULLU, AltBalaji",
                    testTag = "admin_network_name_input"
                )

                AdminLabeledInput(
                    label = "Custom Logo / Icon URL (https://...)",
                    value = logoUrlInput,
                    onValueChange = { logoUrlInput = it },
                    placeholder = "https://image.tmdb.org/t/p/w300/... or any PNG/JPG URL",
                    testTag = "admin_network_logo_url_input"
                )

                AdminLabeledInput(
                    label = "Category / Tagline",
                    value = taglineInput,
                    onValueChange = { taglineInput = it },
                    placeholder = "Global, South Asia, Anime, Indian Web Series",
                    testTag = "admin_network_tagline_input"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminLabeledInput(
                        label = "TMDB Provider ID (optional)",
                        value = tmdbProviderIdInput,
                        onValueChange = { raw -> tmdbProviderIdInput = raw.filter { it.isDigit() } },
                        placeholder = "e.g. 8, 119, 122",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_network_tmdb_id_input"
                    )
                    AdminLabeledInput(
                        label = "Priority #",
                        value = priorityInput,
                        onValueChange = { raw -> priorityInput = raw.filter { it.isDigit() } },
                        placeholder = "1",
                        modifier = Modifier.width(94.dp),
                        testTag = "admin_network_priority_input"
                    )
                }

                // Accent Color Picker Swatches + Hex Input
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Card Accent Color",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = AdminPalette.TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NETWORK_ACCENT_SWATCHES.forEach { hex ->
                            val swatchColor = parseHexColor(hex, AdminPalette.Crimson)
                            val selected = accentHexInput.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable { accentHexInput = hex }
                                    .testTag("admin_network_color_${hex.removePrefix("#")}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    AdminInputField(
                        value = accentHexInput,
                        onValueChange = { accentHexInput = it },
                        placeholder = "#E50914",
                        testTag = "admin_network_hex_input"
                    )
                }

                AdminCrimsonButton(
                    text = when {
                        isSavingChannel -> "SAVING..."
                        editingId != null -> "UPDATE CHANNEL"
                        else -> "ADD CHANNEL"
                    },
                    enabled = !isSavingChannel,
                    testTag = "admin_network_save_btn",
                    onClick = {
                        val cleanName = nameInput.trim()
                        if (cleanName.isBlank()) {
                            onToast("Enter a channel name first")
                            return@AdminCrimsonButton
                        }
                        val normalizedHex = accentHexInput.trim().let {
                            if (it.startsWith("#") && (it.length == 7 || it.length == 9)) it else "#E50914"
                        }
                        val parsedPriority = priorityInput.toIntOrNull()?.coerceAtLeast(1) ?: (networks.size + 1)
                        val parsedTmdbId = tmdbProviderIdInput.toIntOrNull()
                        val item = NetworkBrand(
                            id = editingId.orEmpty(),
                            name = cleanName,
                            tagline = taglineInput.trim().ifBlank { "Global" },
                            accentHex = normalizedHex,
                            slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
                            tmdbProviderId = parsedTmdbId,
                            priority = parsedPriority,
                            logoUrl = logoUrlInput.trim()
                        )
                        isSavingChannel = true
                        onSaveNetwork(item) { ok, msg ->
                            isSavingChannel = false
                            onToast(msg)
                            if (ok) resetForm()
                        }
                    }
                )
            }
        }

        // 3. Active Popular Network Channels List
        AdminSectionCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ACTIVE CHANNELS (${networks.size})",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.6.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Shown in Popular Network Channels on Home & Explore",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.5.sp,
                            color = AdminPalette.TextSecondary
                        )
                    }
                    Surface(
                        onClick = {
                            if (!isResetting) {
                                isResetting = true
                                onResetDefaults { _, msg ->
                                    isResetting = false
                                    resetForm()
                                    onToast(msg)
                                }
                            }
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AdminPalette.Border),
                        modifier = Modifier.testTag("admin_networks_reset_defaults_btn")
                    ) {
                        Text(
                            text = if (isResetting) "Resetting..." else "Reset 12 Defaults",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = AdminPalette.Amber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = AdminPalette.Border)

                if (networks.isEmpty()) {
                    Text(
                        text = "No network channels yet. Add one above or tap Reset 12 Defaults.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = AdminPalette.TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    networks.forEachIndexed { idx, net ->
                        val accent = parseHexColor(net.accentHex, AdminPalette.Crimson)
                        val isBeingEdited = editingId == net.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isBeingEdited) AdminPalette.Amber.copy(alpha = 0.12f) else AdminPalette.InputBg,
                            border = BorderStroke(
                                1.dp,
                                if (isBeingEdited) AdminPalette.Amber.copy(alpha = 0.6f) else AdminPalette.Border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_network_row_${net.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NetworkLogoThumbnail(
                                    name = net.name,
                                    logoUrl = net.logoUrl,
                                    accent = accent,
                                    sizeDp = 40
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 10.sp,
                                            color = accent
                                        )
                                        Text(
                                            text = net.name,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = net.tagline,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 10.5.sp,
                                            color = AdminPalette.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (net.tmdbProviderId != null) {
                                            Text(
                                                text = "• TMDB #${net.tmdbProviderId}",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp,
                                                color = Color(0xFF93C5FD),
                                                maxLines = 1
                                            )
                                        }
                                        if (net.logoUrl.isNotBlank()) {
                                            Text(
                                                text = "• Logo OK",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp,
                                                color = AdminPalette.Emerald,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                // Reorder + Edit + Delete Controls (each 48dp accessible hit area via IconButton)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        IconButton(
                                            onClick = {
                                                onMoveNetwork(net.id, true) { _, msg -> onToast(msg) }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("admin_network_up_${net.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowUp,
                                                contentDescription = "Move ${net.name} up",
                                                tint = if (idx > 0) Color.White else AdminPalette.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onMoveNetwork(net.id, false) { _, msg -> onToast(msg) }
                                            },
                                            enabled = idx < networks.lastIndex,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("admin_network_down_${net.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = "Move ${net.name} down",
                                                tint = if (idx < networks.lastIndex) Color.White else AdminPalette.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { startEditing(net) },
                                        modifier = Modifier.testTag("admin_network_edit_${net.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit ${net.name}",
                                            tint = AdminPalette.Amber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onDeleteNetwork(net.id) { _, msg ->
                                                if (editingId == net.id) resetForm()
                                                onToast(msg)
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_network_delete_${net.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete ${net.name}",
                                            tint = AdminPalette.Crimson,
                                            modifier = Modifier.size(18.dp)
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
private fun NetworkLogoThumbnail(
    name: String,
    logoUrl: String,
    accent: Color,
    sizeDp: Int
) {
    val hasValidUrl = logoUrl.startsWith("http://", ignoreCase = true) ||
        logoUrl.startsWith("https://", ignoreCase = true)
    val monogram = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            name.length >= 2 -> name.take(2).uppercase()
            else -> name.ifBlank { "TV" }.uppercase()
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.24f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (hasValidUrl) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(logoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "$name logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Text(
                        text = monogram,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                },
                error = {
                    Text(
                        text = monogram,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            )
        } else {
            Text(
                text = monogram,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                color = Color.White
            )
        }
    }
}
