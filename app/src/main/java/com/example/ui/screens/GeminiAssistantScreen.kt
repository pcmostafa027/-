package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AquaViolet
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import com.example.ui.underwater.underwaterInteractive
import com.example.viewmodel.ChatMessage
import com.example.viewmodel.GeminiUiState

@Composable
fun GeminiAssistantScreen(
    messages: List<ChatMessage>,
    uiState: GeminiUiState,
    contextSummary: String,
    onSendMessage: (String, String?) -> Unit,
    onClearConversation: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = uiState is GeminiUiState.Loading || uiState is GeminiUiState.Streaming

    val quickPrompts = listOf(
        "Build a 45-min push workout",
        "Suggest a 600 kcal high-protein dinner",
        "Summarize my fitness progress today",
        "Create an evening recovery checklist"
    )

    LaunchedEffect(messages.size, uiState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AquaViolet)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Gemini Assistant", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Secured via Firebase AI Logic",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onClearConversation,
                modifier = Modifier
                    .underwaterInteractive(testTag = "clear_gemini_chat_button")
                    .testTag("clear_gemini_chat_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset chat")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Prompt Chips
        LazyRow(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                UnderwaterActionPill(
                    label = prompt,
                    accentColor = AquaViolet,
                    onClick = {
                        if (!isBusy) onSendMessage(prompt, contextSummary)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    UnderwaterCard(
                        onClick = {},
                        containerColor = if (msg.isUser) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                        } else {
                            null
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        Text(
                            text = if (msg.isUser) "You" else "Gemini",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else AquaViolet
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (uiState is GeminiUiState.Streaming) {
                item(key = "streaming_bubble") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        UnderwaterCard(
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Text("Gemini", style = MaterialTheme.typography.labelSmall, color = AquaViolet)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(uiState.partialText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            if (uiState is GeminiUiState.Loading) {
                item(key = "loading_bubble") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AquaViolet)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Thinking beneath the surface...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (uiState is GeminiUiState.Error) {
                item(key = "error_bubble") {
                    UnderwaterCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Message Composer
        Row(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask Gemini about workouts, meals, or plans...") },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f).testTag("gemini_message_input")
            )
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .underwaterInteractive(
                        enabled = !isBusy && inputText.isNotBlank(),
                        testTag = "gemini_send_button",
                        onClick = {
                            val prompt = inputText
                            inputText = ""
                            onSendMessage(prompt, contextSummary)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send message",
                    tint = if (!isBusy && inputText.isNotBlank()) AquaViolet else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
