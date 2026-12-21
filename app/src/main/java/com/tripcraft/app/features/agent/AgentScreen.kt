package com.tripcraft.app.features.agent
import androidx.lifecycle.viewmodel.compose.viewModel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val Navy = Color(0xFF17243A)
private val Teal = Color(0xFF18A999)
private val PageBackground = Color(0xFFF5F7FA)
private val CardSand = Color(0xFFFFF3E4)
private val CardSage = Color(0xFFE5F4EA)

data class ChatMessage(
    val sender: String, // "User" or "Agent"
    val text: String,
    val actions: List<AgentAction> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onNavigateToTab: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentService = remember(context, onNavigateToTab) { AgenticLLMService(context, onNavigateToTab) }

    var inputPrompt by rememberSaveable { mutableStateOf("") }
    var isProcessing by rememberSaveable { mutableStateOf(false) }

    val chatViewModel: AgentChatViewModel = viewModel()
    val messages = chatViewModel.messages

    val suggestionPrompts = listOf(
        "Create a Paris trip next week",
        "Add an 80 EGP food expense",
        "Pack passport and camera",
        "Schedule an Eiffel Tower visit"
    )

    fun sendPrompt(userText: String) {
        if (userText.isBlank() || isProcessing) return
        val promptToSend = userText.trim()
        inputPrompt = ""
        messages.add(ChatMessage(sender = "User", text = promptToSend))
        isProcessing = true

        scope.launch {
            try {
                val response = agentService.processUserPrompt(promptToSend)
                messages.add(
                    ChatMessage(
                        sender = "Agent",
                        text = response.replyText,
                        actions = response.executedActions
                    )
                )
            } catch (e: Exception) {
                messages.add(
                    ChatMessage(
                        sender = "Agent",
                        text = "Error processing agentic prompt: ${e.localizedMessage}"
                    )
                )
            } finally {
                isProcessing = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground)
    ) {
        // Navy Header matching TripCraft UI theme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    OutlinedButton(
                        onClick = onBack,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text("Back")
                    }
                }
                Text(
                    text = "TripCraft",
                    color = Teal,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "🤖 Agentic LLM Assistant",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Gemini-powered assistant with access to TripCraft app tools.",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            suggestionPrompts.take(2).forEach { sugg ->
                FilterChip(
                    selected = false,
                    onClick = { sendPrompt(sugg) },
                    label = { Text(sugg, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Color.White)
                )
            }
        }

        // Chat Log
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages) { msg ->
                val isUser = msg.sender == "User"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) Teal else Color.White
                        ),
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isUser) "You" else "🤖 TripCraft Agent",
                                fontWeight = FontWeight.Bold,
                                color = if (isUser) Color.White else Navy,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                color = if (isUser) Color.White else Navy,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (msg.actions.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Executed Agentic Actions:",
                                    fontWeight = FontWeight.Bold,
                                    color = Teal,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                msg.actions.forEach { act ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CardSage,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    ) {
                                        Text(
                                            text = "⚡ [${act.toolName}] ${act.description}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Navy,
                                            modifier = Modifier.padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isProcessing) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Teal,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Agent thinking and executing tools...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }

        // Input Control Bar
        Surface(
            shadowElevation = 6.dp,
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputPrompt,
                    onValueChange = { inputPrompt = it },
                    placeholder = { Text("Command the Agentic LLM...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = { sendPrompt(inputPrompt) },
                    enabled = inputPrompt.isNotBlank() && !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = Teal),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Send", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
