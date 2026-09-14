package com.example.data.repository

import android.util.Log
import com.example.data.SupabaseClientProvider
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

class TrinityRepository {
    private val supabaseApi = SupabaseClientProvider.api
    val isSupabaseEnabled: Boolean = SupabaseClientProvider.isConfigured && supabaseApi != null
    private var currentAccessToken: String? = null

    private val _currentUser = MutableStateFlow<Profile?>(if (isSupabaseEnabled) null else DemoData.profiles[0])
    val currentUser: StateFlow<Profile?> = _currentUser.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(if (isSupabaseEnabled) emptyList() else DemoData.conversations)
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messagesMap = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    val messagesMap: StateFlow<Map<String, List<Message>>> = _messagesMap.asStateFlow()

    private val _aiSettingsMap = MutableStateFlow<Map<String, AiSettings>>(emptyMap())
    val aiSettingsMap: StateFlow<Map<String, AiSettings>> = _aiSettingsMap.asStateFlow()

    init {
        if (!isSupabaseEnabled) {
            _messagesMap.value = mapOf("conv_project" to DemoData.messages.filter { it.conversationId == "conv_project" })
            _aiSettingsMap.value = DemoData.aiSettings
        }
    }

    suspend fun checkSession(): Boolean = withContext(Dispatchers.IO) {
        if (!isSupabaseEnabled) {
            return@withContext _currentUser.value != null
        }
        return@withContext currentAccessToken != null && _currentUser.value != null
    }

    suspend fun login(email: String, pass: String): Result<Profile> = withContext(Dispatchers.IO) {
        if (!isSupabaseEnabled) {
            val profile = DemoData.profiles.firstOrNull { it.username.equals(email.substringBefore("@"), true) } ?: DemoData.profiles[0]
            _currentUser.value = profile
            return@withContext Result.success(profile)
        }
        try {
            val response = supabaseApi?.signIn(
                apiKey = SupabaseClientProvider.key,
                body = mapOf("email" to email, "password" to pass)
            )
            if (response != null && response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                currentAccessToken = body.access_token
                val userId = body.user?.id ?: UUID.randomUUID().toString()
                val profile = Profile(
                    id = userId,
                    username = email.substringBefore("@"),
                    displayName = email.substringBefore("@"),
                    avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                    bio = "Ahoj, používám Trinity Chat!",
                    isOnline = true
                )
                _currentUser.value = profile
                loadConversations()
                Result.success(profile)
            } else {
                Result.failure(Exception("Přihlášení selhalo: ${response?.errorBody()?.string() ?: "Neznámá chyba"}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(email: String, pass: String, displayName: String): Result<Profile> = withContext(Dispatchers.IO) {
        if (!isSupabaseEnabled) {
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
            return@withContext Result.success(newProfile)
        }
        try {
            val response = supabaseApi?.signUp(
                apiKey = SupabaseClientProvider.key,
                body = mapOf("email" to email, "password" to pass)
            )
            if (response != null && response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                currentAccessToken = body.access_token
                val userId = body.user?.id ?: UUID.randomUUID().toString()
                val profile = Profile(
                    id = userId,
                    username = email.substringBefore("@"),
                    displayName = displayName,
                    avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                    bio = "Ahoj, používám Trinity Chat!",
                    isOnline = true
                )
                _currentUser.value = profile
                Result.success(profile)
            } else {
                Result.failure(Exception("Registrace selhala: ${response?.errorBody()?.string() ?: ""}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logout() {
        currentAccessToken = null
        _currentUser.value = null
    }

    suspend fun loadConversations() = withContext(Dispatchers.IO) {
        if (!isSupabaseEnabled || currentAccessToken == null) return@withContext
        try {
            val convs = supabaseApi?.getConversations(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $currentAccessToken"
            ) ?: emptyList()
            _conversations.value = convs
        } catch (e: Exception) {
            Log.e("TrinityRepo", "Load conversations error: ${e.message}")
        }
    }

    fun getMessagesForConversation(convId: String): List<Message> {
        return _messagesMap.value[convId] ?: if (!isSupabaseEnabled) {
            DemoData.messages.filter { it.conversationId == convId }
        } else {
            emptyList()
        }
    }

    suspend fun sendMessage(conversationId: String, content: String, replyTo: String? = null): Result<Message> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(Exception("Not logged in"))
        val msgId = UUID.randomUUID().toString()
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

        if (!isSupabaseEnabled) {
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + newMsg))
            updateConversationLastMessage(conversationId, "${user.displayName}: $content")

            val conv = _conversations.value.firstOrNull { it.id == conversationId }
            if (isAiMention || conv?.type == "DIRECT" && conv.title.contains("Gemini")) {
                triggerAiResponseDemo(conversationId, content)
            }
            return@withContext Result.success(newMsg)
        }

        try {
            val response = supabaseApi?.sendMessage(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $currentAccessToken",
                message = newMsg
            )
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + newMsg))

            if (isAiMention) {
                try {
                    supabaseApi?.invokeGeminiChat(
                        apiKey = SupabaseClientProvider.key,
                        authHeader = "Bearer $currentAccessToken",
                        body = mapOf("conversationId" to conversationId, "message" to content)
                    )
                } catch (e: Exception) {
                    Log.e("TrinityRepo", "Edge function invoke error: ${e.message}")
                }
            }

            Result.success(newMsg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun triggerAiResponseDemo(conversationId: String, userMessage: String) {
        try {
            kotlinx.coroutines.delay(1000)
            val aiMsg = Message(
                id = "ai_" + UUID.randomUUID().toString().substring(0, 8),
                conversationId = conversationId,
                senderId = "user_gemini",
                senderType = "AI",
                content = "Odpověď od Gemini AI na: '$userMessage'",
                createdAt = System.currentTimeMillis(),
                status = "DELIVERED"
            )
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + aiMsg))
            updateConversationLastMessage(conversationId, "Gemini AI: ${aiMsg.content}")
        } catch (e: Exception) {
            Log.e("TrinityRepo", "AI demo error: ${e.message}")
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
        val user = _currentUser.value ?: return@withContext Result.failure(Exception("Not logged in"))
        val convId = "conv_" + UUID.randomUUID().toString().substring(0, 8)
        val newConv = Conversation(
            id = convId,
            type = type,
            title = title,
            avatarUrl = "https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=150",
            createdBy = user.id,
            createdAt = System.currentTimeMillis(),
            lastMessageText = "Konverzace byla zahájena",
            lastMessageTime = System.currentTimeMillis(),
            unreadCount = 0,
            hasAiParticipant = hasAi
        )

        _conversations.value = listOf(newConv) + _conversations.value
        Result.success(newConv)
    }

    suspend fun executeAiAction(actionType: String, messageContent: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!isSupabaseEnabled) {
                return@withContext Result.success("AI výsledek [$actionType]: Analyzováno zpráva '$messageContent'.")
            }
            val res = supabaseApi?.invokeGeminiChat(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $currentAccessToken",
                body = mapOf("action" to actionType, "message" to messageContent)
            )?.body()?.reply ?: "AI analýza dokončena"
            Result.success(res)
        } catch (e: Exception) {
            Result.success("AI analýza ($actionType): $messageContent")
        }
    }

    fun updateAiSettings(conversationId: String, settings: AiSettings) {
        _aiSettingsMap.value = _aiSettingsMap.value + (conversationId to settings)
    }
}
