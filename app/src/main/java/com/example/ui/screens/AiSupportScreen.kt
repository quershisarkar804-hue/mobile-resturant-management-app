package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.RfStrings
import com.example.data.OrderRecord
import com.example.data.Restaurant
import com.example.data.SupportChatMessage
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.state.AiAssistantViewModel

@Composable
fun AiSupportScreen(
    strings: RfStrings,
    aiViewModel: AiAssistantViewModel,
    activeRestaurants: List<Restaurant>,
    recentOrders: List<OrderRecord>,
    modifier: Modifier = Modifier
) {
    val chatHistoryState by aiViewModel.chatHistoryState.collectAsStateWithLifecycle()
    val streamingReply by aiViewModel.streamingReply.collectAsStateWithLifecycle()
    val aiCallState by aiViewModel.aiCallState.collectAsStateWithLifecycle()
    val lastInsight by aiViewModel.lastFeedbackInsight.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val contextSummary = remember(activeRestaurants, recentOrders, strings.languageCode) {
        val restNames = activeRestaurants.take(4).joinToString("; ") {
            "${it.name} (${it.cuisine}, Fee Rs.${it.deliveryFee.toInt()}, Open:${it.openNow})"
        }
        val orderSummary = recentOrders.take(3).joinToString("; ") {
            "${it.orderNumber} at ${it.restaurantName}: status=${it.status}, total=Rs.${it.totalAmount.toInt()}, payment=${it.paymentMethod}/${it.paymentStatus}"
        }
        "Preferred Language: ${if (strings.languageCode == "ur") "Urdu" else "English"}. Restaurants: [$restNames]. Recent Orders: [$orderSummary]."
    }

    val messages = (chatHistoryState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header banner
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FlowCare AI Assistant",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "24/7 Order Help, Bilingual Support & Feedback Triage",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Structured AI Feedback Insight banner
        lastInsight?.let { insight ->
            Card(
                shape = MaterialTheme.shapes.small,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "AI Feedback Classification",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        StatusBadge(
                            text = "${insight.category} • ${insight.sentiment}",
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = insight.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Next Action: ${insight.suggestedAction}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Quick Prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickPrompts = listOf(
                "Track my latest order status",
                "Recommend top signature dishes",
                "How do coupons & refunds work?",
                "My food arrived cold — feedback",
                "اردو میں مدد کریں"
            )
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = {
                        if (aiCallState !is UiState.Loading) {
                            aiViewModel.sendSupportPrompt(prompt, contextSummary, messages)
                        }
                    },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Chat Feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = chatHistoryState) {
                is UiState.Loading -> LoadingStateBox("Loading FlowCare conversation...")
                is UiState.Error -> ErrorStateCard(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty() && streamingReply == null) {
                        EmptyStateCard(
                            icon = Icons.Default.AutoAwesome,
                            title = "Ask FlowCare AI Anything",
                            description = "Get instant help with active orders, menu pairing, coupons (FLOW10), or share dining feedback in English or Urdu."
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.data, key = { it.id }) { msg ->
                                ChatBubble(msg)
                            }
                            streamingReply?.let { partial ->
                                item(key = "streaming_bubble") {
                                    ChatBubble(
                                        SupportChatMessage(
                                            id = "streaming",
                                            sender = "ASSISTANT",
                                            text = partial,
                                            category = "SUPPORT",
                                            sentiment = "NEUTRAL"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (aiCallState is UiState.Error) {
            ErrorStateCard((aiCallState as UiState.Error).message)
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(strings.askAiSupport) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_support_input")
            )
            FilledIconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    aiViewModel.sendSupportPrompt(toSend, contextSummary, messages)
                },
                enabled = inputText.isNotBlank() && aiCallState !is UiState.Loading,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("ai_support_send_button")
            ) {
                if (aiCallState is UiState.Loading && streamingReply == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.send
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: SupportChatMessage) {
    val isUser = message.sender == "USER"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            tonalElevation = if (isUser) 0.dp else 2.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .then(
                    if (!isUser) Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
                    ) else Modifier
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (!isUser && message.sentiment != "NEUTRAL") {
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusBadge(
                        text = "${message.category} • ${message.sentiment}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
