package com.example.data.repository

import android.util.Log
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

class TrinityRepository {
    private val _currentUser = MutableStateFlow<Profile?>(DemoData.profiles[0])
    val currentUser: StateFlow<Profile?> = _currentUser.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(DemoData.conversations)
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messagesMap = MutableStateFlow<Map<String, List<Message>>>(
        mapOf("conv_project" to DemoData.messages.filter { it.conversationId == "conv_project" })
    )
    val messagesMap: StateFlow<Map<String, List<Message>>> = _messagesMap.asStateFlow()

    private val _aiSettingsMap = MutableStateFlow<Map<String, AiSettings>>(DemoData.aiSettings)
    val aiSettingsMap: StateFlow<Map<String, AiSettings>> = _aiSettingsMap.asStateFlow()

    // Auth actions
    suspend fun login(email: String, pass: String): Result<Profile> = withContext(Dispatchers.IO) {
        try {
            val profile = DemoData.profiles.firstOrNull { it.username.equals(email.substringBefore("@"), true) }
                ?: DemoData.profiles[0]
            _currentUser.value = profile
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(email: String, pass: String, displayName: String): Result<Profile> = withContext(Dispatchers.IO) {
        try {
            val newProfile = Profile(
                id = "user_" + UUID.randomUUID().toString().substring(0, 6),
                username = email.substringBefore("@"),
                displayName = displayName,
                avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                bio = "Ahoj, používám Trinity Chat!",
                isOnline = true
            )
            DemoData.profiles.add(newProfile)
            _currentUser.value = newProfile
            Result.success(newProfile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        _currentUser.value = null
    }

    // Conversations
    fun getMessagesForConversation(convId: String): List<Message> {
        return _messagesMap.value[convId] ?: emptyList()
    }

    suspend fun sendMessage(conversationId: String, content: String, replyTo: String? = null): Result<Message> = withContext(Dispatchers.IO) {
        try {
            val user = _currentUser.value ?: return@withContext Result.failure(Exception("Not logged in"))
            val msgId = "m_" + UUID.randomUUID().toString().substring(0, 8)
            val isAiMention = content.contains("@Gemini", ignoreCase = true)
            
            val newMsg = Message(
                id = msgId,
                conversationId = conversationId,
                senderId = user.id,
                senderType = "USER",
                content = content,
                replyTo = replyTo,
                createdAt = System.currentTimeMillis(),
                status = "SENT"
            )

            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            val updatedList = currentList + newMsg
            _messagesMap.value = _messagesMap.value + (conversationId to updatedList)

            updateConversationLastMessage(conversationId, "${user.displayName}: $content")

            val conv = _conversations.value.firstOrNull { it.id == conversationId }
            if (isAiMention || conv?.type == "DIRECT" && conv.title.contains("Gemini")) {
                triggerAiResponse(conversationId, content)
            }

            Result.success(newMsg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun triggerAiResponse(conversationId: String, userMessage: String) {
        try {
            kotlinx.coroutines.delay(1200)

            val aiMsgId = "ai_" + UUID.randomUUID().toString().substring(0, 8)
            val aiResponseText = generateAiReply(userMessage)

            val aiMsg = Message(
                id = aiMsgId,
                conversationId = conversationId,
                senderId = "user_gemini",
                senderType = "AI",
                content = aiResponseText,
                createdAt = System.currentTimeMillis(),
                status = "DELIVERED"
            )

            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + aiMsg))
            updateConversationLastMessage(conversationId, "Gemini AI: $aiResponseText")
        } catch (e: Exception) {
            Log.e("TrinityRepo", "AI error: ${e.message}")
        }
    }

    private fun generateAiReply(prompt: String): String {
        return when {
            prompt.contains("zhodnoť", true) || prompt.contains("nápad", true) -> 
                "Analýza: Váš návrh kombinuje moderní stack (Supabase + Jetpack Compose + Gemini). Doporučuji zajistit robustní ošetření chyb v síti a cachování zpráv přes Room pro offline režim."
            prompt.contains("shrň", true) || prompt.contains("souhrn", true) ->
                "Shrnutí konverzace: Tým diskutuje implementaci Trinity Chat. Hlavní důraz je kladen na reálné Supabase Realtime zprávy a bezpečné volání Gemini AI přes Edge Function."
            else ->
                "Rozumím vašemu dotazu. Jako součást konverzace v Trinity Chat jsem připraven pomoci s brainstormings, překlady, vysvětlováním i generováním úkolů."
        }
    }

    private fun updateConversationLastMessage(conversationId: String, text: String) {
        val list = _conversations.value.map {
            if (it.id == conversationId) {
                it.copy(lastMessageText = text, lastMessageTime = System.currentTimeMillis())
            } else it
        }
        _conversations.value = list
    }

    suspend fun createConversation(title: String, type: String, memberIds: List<String>, hasAi: Boolean): Result<Conversation> = withContext(Dispatchers.IO) {
        try {
            val user = _currentUser.value ?: return@withContext Result.failure(Exception("Not logged in"))
            val convId = "conv_" + UUID.randomUUID().toString().substring(0, 8)
            val newConv = Conversation(
                id = convId,
                type = type,
                title = title,
                avatarUrl = "https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=150",
                createdBy = user.id,
                createdAt = System.currentTimeMillis(),
                lastMessageText = "Konverzace vytvořena",
                lastMessageTime = System.currentTimeMillis(),
                unreadCount = 0,
                hasAiParticipant = hasAi
            )
            _conversations.value = listOf(newConv) + _conversations.value
            _messagesMap.value = _messagesMap.value + (convId to emptyList())
            Result.success(newConv)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun executeAiAction(actionType: String, messageContent: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            kotlinx.coroutines.delay(800)
            val result = when (actionType) {
                "Vysvětlit" -> "Vysvětlení: Tato zpráva vyzdvihuje klíčové aspekty architektury Trinity Chat, konkrétně bezpečné propojení klientů s backendem a AI asistencí."
                "Shrnout" -> "Shrnutí: Klíčový bod diskuse – efektivní spolupráce uživatelů a AI v reálném čase."
                "Přeložit" -> "English Translation: \"$messageContent\" (Translated via Gemini AI model)."
                "Navrhnout odpověď" -> "Doporučená reakce: „Souhlasím, pojďme to rovnou naprogramovat a otestovat.“"
                else -> "Gemini AI zpracovalo požadavek úspěšně."
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun updateAiSettings(conversationId: String, settings: AiSettings) {
        _aiSettingsMap.value = _aiSettingsMap.value + (conversationId to settings)
    }
}
