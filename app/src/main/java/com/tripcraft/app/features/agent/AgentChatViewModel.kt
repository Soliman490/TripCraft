package com.tripcraft.app.features.agent



import androidx.lifecycle.ViewModel
import androidx.compose.runtime.mutableStateListOf

class AgentChatViewModel : ViewModel() {

    val messages = mutableStateListOf(
        ChatMessage(
            sender = "Agent",
            text = "Hello! I am your **TripCraft Agentic LLM Assistant**.\n\nI can use Gemini to manage your trips, expenses, packing lists, itinerary, journal, contacts, settings, reports, and app navigation. Ask me in English or Arabic."
        )
    )
}