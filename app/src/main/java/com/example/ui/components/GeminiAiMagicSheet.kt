package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiMagicMessage
import com.example.ai.AiMagicUiState
import com.example.data.model.CatalogTitle
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import java.util.Locale

private object AiMagicPalette {
    val SheetBg = Color(0xFF0A0A0F)
    val CardBg = Color(0xFF13131C)
    val CardElevated = Color(0xFF1A1A26)
    val Border = Color(0xFF272736)
    val GeminiBlue = Color(0xFF4F8CFF)
    val GeminiViolet = Color(0xFF9B6BFF)
    val GeminiCrimson = Color(0xFFE50914)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4B4C2)
    val TextMuted = Color(0xFF717184)
    val Gold = Color(0xFFFACC15)

    val StarGradient = Brush.linearGradient(
        listOf(GeminiBlue, GeminiViolet, GeminiCrimson)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAiMagicSheet(
    focusedTitle: CatalogTitle?,
    messages: List<AiMagicMessage>,
    uiState: AiMagicUiState,
    catalogTitles: List<CatalogTitle>,
    onSendPrompt: (String) -> Unit,
    onRetry: () -> Unit,
    onClearChat: () -> Unit,
    onSelectCatalogTitle: (CatalogTitle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    var inputText by rememberSaveable(focusedTitle?.id) { mutableStateOf("") }

    val catalogById = remember(catalogTitles) { catalogTitles.associateBy { it.id } }

    val quickPrompts = remember(focusedTitle?.id) {
        if (focusedTitle != null) {
            listOf(
                "Spoiler-free summary of ${focusedTitle.title}",
                "Why watch ${focusedTitle.title}? Vibe & mood check",
                "Similar movies or shows on SanFlix",
                "Cast highlights & interesting trivia",
                "Is it good for family watching?"
            )
        } else {
            listOf(
                "Best Hindi thriller to watch tonight",
                "Top binge-worthy series on SanFlix",
                "Mind-bending Sci-Fi or Action picks",
                "Light comedy movie for family night",
                "Hidden gems with high ratings"
            )
        }
    }

    val isStreaming = uiState is AiMagicUiState.Streaming

    // Auto-scroll smoothly as Gemini streams tokens
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AiMagicPalette.SheetBg,
        contentColor = Color.White,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("gemini_ai_magic_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Accent Hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(AiMagicPalette.StarGradient)
            )

            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            .size(40.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = CircleShape,
                                ambientColor = AiMagicPalette.GeminiViolet,
                                spotColor = AiMagicPalette.GeminiBlue
                            )
                            .clip(CircleShape)
                            .background(AiMagicPalette.StarGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                            contentDescription = "Gemini AI Magic",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gemini AI Magic",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = AiMagicPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (focusedTitle != null) {
                                "Insights for ${focusedTitle.title}"
                            } else {
                                "Smart movie discovery & cinema chat"
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.5.sp,
                            color = AiMagicPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier
                                .defaultMinSize(48.dp, 48.dp)
                                .testTag("ai_magic_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear AI chat",
                                tint = AiMagicPalette.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(48.dp, 48.dp)
                            .testTag("ai_magic_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close AI Magic",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Focused Movie / Series Context Pill (when launched from Title Detail beside Share)
            if (focusedTitle != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AiMagicPalette.CardBg,
                    border = BorderStroke(1.dp, AiMagicPalette.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SanFlixPosterImage(
                            drawableKey = focusedTitle.posterDrawableKey,
                            posterUrl = focusedTitle.posterUrl,
                            contentDescription = focusedTitle.title,
                            modifier = Modifier
                                .width(42.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = focusedTitle.title,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                focusedTitle.releaseYear.takeIf { it > 0 }?.toString(),
                                focusedTitle.language.ifBlank { null },
                                focusedTitle.genres.firstOrNull()
                            ).joinToString(" • ")
                            Text(
                                text = meta,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.5.sp,
                                color = AiMagicPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (focusedTitle.rating > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AiMagicPalette.Gold.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, AiMagicPalette.Gold.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = AiMagicPalette.Gold,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f", focusedTitle.rating),
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = AiMagicPalette.Gold
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Main Chat / Welcome Area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item(key = "ai_magic_welcome") {
                        AiMagicWelcomeCard(
                            focusedTitle = focusedTitle,
                            quickPrompts = quickPrompts,
                            onPromptSelected = { prompt ->
                                if (!isStreaming) onSendPrompt(prompt)
                            }
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        AiMagicMessageBubble(
                            message = msg,
                            matchedTitles = msg.matchedTitleIds.mapNotNull { catalogById[it] },
                            onSelectTitle = { picked ->
                                onDismiss()
                                onSelectCatalogTitle(picked)
                            }
                        )
                    }
                }

                if (uiState is AiMagicUiState.Error) {
                    item(key = "ai_magic_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF2A0F14),
                            border = BorderStroke(1.dp, AiMagicPalette.GeminiCrimson.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = uiState.message,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFFFFD4D8),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    onClick = onRetry,
                                    shape = RoundedCornerShape(50),
                                    color = AiMagicPalette.GeminiCrimson,
                                    modifier = Modifier.testTag("ai_magic_retry_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Retry",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Retry",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Follow-Up Strip when conversation has started
            if (messages.isNotEmpty() && !isStreaming) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickPrompts.take(4), key = { "followup_$it" }) { chipPrompt ->
                        Surface(
                            onClick = { onSendPrompt(chipPrompt) },
                            shape = RoundedCornerShape(50),
                            color = AiMagicPalette.CardElevated,
                            border = BorderStroke(1.dp, AiMagicPalette.Border)
                        ) {
                            Text(
                                text = chipPrompt,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                color = AiMagicPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Input Composer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E0E15))
                    .border(1.dp, AiMagicPalette.Border)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(AiMagicPalette.CardBg)
                            .border(
                                1.dp,
                                if (inputText.isNotBlank()) AiMagicPalette.GeminiViolet.copy(alpha = 0.7f)
                                else AiMagicPalette.Border,
                                RoundedCornerShape(24.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = if (focusedTitle != null) {
                                    "Ask anything about ${focusedTitle.title}..."
                                } else {
                                    "Ask Gemini for mood picks, movies, series..."
                                },
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 13.sp,
                                color = AiMagicPalette.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            enabled = !isStreaming,
                            singleLine = false,
                            maxLines = 3,
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 13.5.sp,
                                color = Color.White
                            ),
                            cursorBrush = SolidColor(AiMagicPalette.GeminiViolet),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val prompt = inputText.trim()
                                    if (prompt.isNotEmpty() && !isStreaming) {
                                        inputText = ""
                                        focusManager.clearFocus()
                                        onSendPrompt(prompt)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_magic_prompt_input")
                        )
                    }

                    val canSend = inputText.isNotBlank() && !isStreaming
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) AiMagicPalette.StarGradient
                                else Brush.linearGradient(listOf(AiMagicPalette.CardElevated, AiMagicPalette.CardElevated))
                            )
                            .border(
                                1.dp,
                                if (canSend) Color.White.copy(alpha = 0.25f) else AiMagicPalette.Border,
                                CircleShape
                            )
                            .clickable(enabled = canSend) {
                                val prompt = inputText.trim()
                                if (prompt.isNotEmpty()) {
                                    inputText = ""
                                    focusManager.clearFocus()
                                    onSendPrompt(prompt)
                                }
                            }
                            .testTag("ai_magic_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send prompt to Gemini",
                            tint = if (canSend) Color.White else AiMagicPalette.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMagicWelcomeCard(
    focusedTitle: CatalogTitle?,
    quickPrompts: List<String>,
    onPromptSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = AiMagicPalette.CardBg,
            border = BorderStroke(1.dp, AiMagicPalette.GeminiViolet.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                        contentDescription = null,
                        tint = AiMagicPalette.GeminiBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (focusedTitle != null) {
                            "Ask AI Magic about this title"
                        } else {
                            "What are you in the mood to watch?"
                        },
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = Color.White
                    )
                }
                Text(
                    text = if (focusedTitle != null) {
                        "Get instant spoiler-free summaries, vibe checks, cast trivia, or similar picks from the SanFlix Pro library."
                    } else {
                        "Describe a mood, genre, actor, or language in English or Hinglish — Gemini will find your next watch right from SanFlix Pro."
                    },
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = AiMagicPalette.TextSecondary
                )
            }
        }

        Text(
            text = "TRY ONE-TAP MAGIC",
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            letterSpacing = 1.2.sp,
            color = AiMagicPalette.TextMuted
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            quickPrompts.forEachIndexed { idx, prompt ->
                Surface(
                    onClick = { onPromptSelected(prompt) },
                    shape = RoundedCornerShape(14.dp),
                    color = AiMagicPalette.CardElevated,
                    border = BorderStroke(1.dp, AiMagicPalette.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ai_magic_quick_chip_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                            contentDescription = null,
                            tint = AiMagicPalette.GeminiViolet,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = prompt,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMagicMessageBubble(
    message: AiMagicMessage,
    matchedTitles: List<CatalogTitle>,
    onSelectTitle: (CatalogTitle) -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = AiMagicPalette.GeminiCrimson,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Text(
                    text = message.text,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                color = AiMagicPalette.CardBg,
                border = BorderStroke(
                    1.dp,
                    if (message.isStreaming) AiMagicPalette.GeminiBlue.copy(alpha = 0.55f)
                    else AiMagicPalette.Border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val pulseTransition = rememberInfiniteTransition(label = "ai_star_pulse")
                        val starScale by pulseTransition.animateFloat(
                            initialValue = 0.85f,
                            targetValue = 1.18f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(650, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "ai_star_scale"
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_ai_magic),
                            contentDescription = "Gemini AI",
                            tint = AiMagicPalette.GeminiBlue,
                            modifier = Modifier
                                .size(15.dp)
                                .scale(if (message.isStreaming) starScale else 1f)
                        )
                        Text(
                            text = if (message.isStreaming) "Gemini is thinking..." else "Gemini AI Magic",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = AiMagicPalette.GeminiBlue
                        )
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 20.5.sp,
                            color = AiMagicPalette.TextPrimary
                        )
                    }
                }
            }

            // Tappable SanFlix Catalog Picks matched from Gemini's recommendation
            if (matchedTitles.isNotEmpty() && !message.isStreaming) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(matchedTitles, key = { "ai_pick_${it.id}" }) { pick ->
                        Surface(
                            onClick = { onSelectTitle(pick) },
                            shape = RoundedCornerShape(12.dp),
                            color = AiMagicPalette.CardElevated,
                            border = BorderStroke(1.dp, AiMagicPalette.GeminiViolet.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .width(190.dp)
                                .testTag("ai_magic_pick_${pick.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SanFlixPosterImage(
                                    drawableKey = pick.posterDrawableKey,
                                    posterUrl = pick.posterUrl,
                                    contentDescription = pick.title,
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = pick.title,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pick.releaseYear} • ${pick.language}",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 10.5.sp,
                                        color = AiMagicPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Tap to Watch",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = AiMagicPalette.GeminiBlue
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
