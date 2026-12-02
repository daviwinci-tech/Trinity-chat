package com.example.data.repository

import android.util.Log
import com.example.data.SupabaseClientProvider
import com.example.data.model.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

class TrinityRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val supabaseApi = SupabaseClientProvider.api
    val isSupabaseEnabled: Boolean = SupabaseClientProvider.isConfigured && supabaseApi != null
    private var currentAccessToken: String? = null

    private val _currentUser = MutableStateFlow<Profile?>(if (isSupabaseEnabled) null else DemoData.profiles[0])
    val currentUser: StateFlow<Profile?> = _currentUser.asStateFlow()

    private val _profilesMap = MutableStateFlow<Map<String, Profile>>(
        DemoData.profiles.associateBy { it.id }
    )
    val profilesMap: StateFlow<Map<String, Profile>> = _profilesMap.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(
        if (isSupabaseEnabled) emptyList() else DemoData.conversations.toList()
    )
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _membersMap = MutableStateFlow<Map<String, List<ConversationMember>>>(
        if (isSupabaseEnabled) emptyMap() else DemoData.conversationMembers
    )
    val membersMap: StateFlow<Map<String, List<ConversationMember>>> = _membersMap.asStateFlow()

    private val _messagesMap = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    val messagesMap: StateFlow<Map<String, List<Message>>> = _messagesMap.asStateFlow()

    private val _aiSettingsMap = MutableStateFlow<Map<String, AiSettings>>(emptyMap())
    val aiSettingsMap: StateFlow<Map<String, AiSettings>> = _aiSettingsMap.asStateFlow()

    private val _aiTypingConversations = MutableStateFlow<Set<String>>(emptySet())
    val aiTypingConversations: StateFlow<Set<String>> = _aiTypingConversations.asStateFlow()

    init {
        if (!isSupabaseEnabled) {
            _messagesMap.value = DemoData.messages.groupBy { it.conversationId }
            _aiSettingsMap.value = DemoData.aiSettings.toMap()
        }
    }

    suspend fun checkSession(): Boolean = withContext(ioDispatcher) {
        if (!isSupabaseEnabled) {
            return@withContext _currentUser.value != null
        }
        return@withContext currentAccessToken != null && _currentUser.value != null
    }

    suspend fun login(email: String, pass: String): Result<Profile> = withContext(ioDispatcher) {
        if (email.isBlank() || pass.isBlank()) {
            return@withContext Result.failure(Exception("Zadejte prosím e-mail i heslo."))
        }
        if (!isSupabaseEnabled) {
            val handle = email.substringBefore("@").trim()
            val profile = _profilesMap.value.values.firstOrNull {
                it.username.equals(handle, ignoreCase = true)
            } ?: DemoData.profiles[0]
            _currentUser.value = profile
            return@withContext Result.success(profile)
        }
        try {
            val response = supabaseApi?.signIn(
                apiKey = SupabaseClientProvider.key,
                body = mapOf("email" to email.trim(), "password" to pass)
            )
            if (response != null && response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val token = body.accessToken
                    ?: return@withContext Result.failure(Exception("Chybí přístupový token ze Supabase."))
                currentAccessToken = token
                val userId = body.user?.id ?: UUID.randomUUID().toString()
                val authHeader = "Bearer $token"

                val existingProfile = supabaseApi.getProfileById(
                    apiKey = SupabaseClientProvider.key,
                    authHeader = authHeader,
                    idFilter = "eq.$userId"
                ).body()?.firstOrNull()

                val profile = existingProfile ?: Profile(
                    id = userId,
                    username = email.substringBefore("@"),
                    displayName = email.substringBefore("@").replaceFirstChar { it.uppercase() },
                    avatarUrl = null,
                    bio = "Používám Trinity Chat",
                    isOnline = true
                ).also { created ->
                    supabaseApi.upsertProfile(
                        apiKey = SupabaseClientProvider.key,
                        authHeader = authHeader,
                        profile = created
                    )
                }

                _currentUser.value = profile
                _profilesMap.value = _profilesMap.value + (profile.id to profile)
                loadProfiles()
                loadConversations()
                Result.success(profile)
            } else {
                Result.failure(
                    Exception("Přihlášení selhalo: ${response?.errorBody()?.string() ?: "Neplatné údaje"}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    sealed class RegisterOutcome {
        data class Authenticated(val profile: Profile) : RegisterOutcome()
        data class ConfirmationRequired(val email: String) : RegisterOutcome()
    }

    suspend fun register(email: String, pass: String, displayName: String): Result<RegisterOutcome> = withContext(ioDispatcher) {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(Exception("Zadejte prosím své jméno nebo přezdívku."))
        }
        if (!cleanEmail.contains("@") || !cleanEmail.substringAfter("@").contains(".")) {
            return@withContext Result.failure(Exception("Zadejte platnou e-mailovou adresu."))
        }
        if (pass.length < 6) {
            return@withContext Result.failure(Exception("Heslo musí mít alespoň 6 znaků."))
        }

        val baseUsername = cleanEmail.substringBefore("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "")
            .ifBlank { "user" }

        if (!isSupabaseEnabled) {
            val uid = "user_" + UUID.randomUUID().toString().substring(0, 6)
            val newProfile = Profile(
                id = uid,
                username = "${baseUsername}_${uid.takeLast(4)}",
                displayName = cleanName,
                avatarUrl = null,
                bio = "Nový člen Trinity Chatu",
                isOnline = true
            )
            DemoData.profiles.add(newProfile)
            _profilesMap.value = _profilesMap.value + (newProfile.id to newProfile)
            val currentGroupMembers = _membersMap.value["conv_project"].orEmpty()
            if (currentGroupMembers.none { it.userId == newProfile.id }) {
                _membersMap.value = _membersMap.value + (
                    "conv_project" to (currentGroupMembers + ConversationMember("conv_project", newProfile.id, "MEMBER"))
                    )
            }
            _currentUser.value = newProfile
            return@withContext Result.success(RegisterOutcome.Authenticated(newProfile))
        }

        try {
            val response = supabaseApi?.signUp(
                apiKey = SupabaseClientProvider.key,
                body = mapOf(
                    "email" to cleanEmail,
                    "password" to pass,
                    "data" to mapOf(
                        "display_name" to cleanName,
                        "username" to baseUsername
                    )
                )
            )
            if (response != null && response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val token = body.accessToken
                val userId = body.user?.id ?: body.id

                // Pokud Supabase vyžaduje potvrzení e-mailu, accessToken je null
                if (token.isNullOrBlank()) {
                    if (userId != null) {
                        return@withContext Result.success(RegisterOutcome.ConfirmationRequired(cleanEmail))
                    }
                    return@withContext Result.failure(Exception("Registrace proběhla bez vytvoření relace. Zkuste se přihlásit."))
                }

                currentAccessToken = token
                val resolvedId = userId ?: UUID.randomUUID().toString()
                val uniqueUsername = "${baseUsername}_${resolvedId.take(4)}"
                val profile = Profile(
                    id = resolvedId,
                    username = uniqueUsername,
                    displayName = cleanName,
                    avatarUrl = null,
                    bio = "Ahoj, používám Trinity Chat!",
                    isOnline = true
                )
                val upsertRes = supabaseApi.upsertProfile(
                    apiKey = SupabaseClientProvider.key,
                    authHeader = "Bearer $token",
                    profile = profile
                )
                val savedProfile = if (upsertRes.isSuccessful) {
                    upsertRes.body()?.firstOrNull() ?: profile
                } else {
                    profile
                }
                _currentUser.value = savedProfile
                _profilesMap.value = _profilesMap.value + (savedProfile.id to savedProfile)
                loadProfiles()
                loadConversations()
                Result.success(RegisterOutcome.Authenticated(savedProfile))
            } else {
                val rawError = response?.errorBody()?.string().orEmpty()
                Result.failure(Exception(parseSupabaseAuthError(rawError, fallback = "Registrace selhala.")))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Chyba spojení se serverem: ${e.localizedMessage ?: "zkuste to prosím znovu."}"))
        }
    }

    private fun parseSupabaseAuthError(rawError: String, fallback: String): String {
        val lower = rawError.lowercase()
        return when {
            lower.contains("already registered") || lower.contains("user_already_exists") ->
                "Tento e-mail je již zaregistrován. Zkuste se přihlásit."
            lower.contains("invalid_email") || lower.contains("unable to validate email") ->
                "E-mailová adresa nemá platný formát."
            lower.contains("weak_password") || lower.contains("at least 6") ->
                "Heslo je příliš krátké (minimum je 6 znaků)."
            lower.contains("rate limit") || lower.contains("over_email_send_rate_limit") ->
                "Příliš mnoho pokusů o registraci. Počkejte prosím chvíli."
            lower.contains("signup_disabled") ->
                "Registrace nových účtů je na tomto Supabase projektu vypnutá."
            rawError.isNotBlank() -> "$fallback ($rawError)"
            else -> fallback
        }
    }

    suspend fun logout() {
        currentAccessToken = null
        _currentUser.value = null
    }

    suspend fun updateProfile(displayName: String, bio: String): Result<Profile> = withContext(ioDispatcher) {
        val current = _currentUser.value ?: return@withContext Result.failure(Exception("Uživatel není přihlášen."))
        val trimmedName = displayName.trim()
        if (trimmedName.isBlank()) {
            return@withContext Result.failure(Exception("Zobrazované jméno nesmí být prázdné."))
        }
        val updated = current.copy(displayName = trimmedName, bio = bio.trim().ifBlank { null })

        if (!isSupabaseEnabled) {
            _currentUser.value = updated
            _profilesMap.value = _profilesMap.value + (updated.id to updated)
            val idx = DemoData.profiles.indexOfFirst { it.id == updated.id }
            if (idx >= 0) DemoData.profiles[idx] = updated
            return@withContext Result.success(updated)
        }

        val token = currentAccessToken ?: return@withContext Result.failure(Exception("Chybí relace Supabase."))
        try {
            val res = supabaseApi?.updateProfile(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $token",
                idFilter = "eq.${current.id}",
                fields = mapOf("display_name" to updated.displayName, "bio" to updated.bio)
            )
            if (res != null && res.isSuccessful) {
                val persisted = res.body()?.firstOrNull() ?: updated
                _currentUser.value = persisted
                _profilesMap.value = _profilesMap.value + (persisted.id to persisted)
                Result.success(persisted)
            } else {
                Result.failure(Exception("Uložení profilu selhalo: ${res?.errorBody()?.string() ?: "Chyba serveru"}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadProfiles() = withContext(ioDispatcher) {
        val token = currentAccessToken
        if (!isSupabaseEnabled || token == null) return@withContext
        try {
            val res = supabaseApi?.getProfiles(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $token"
            )
            if (res != null && res.isSuccessful) {
                val list = res.body().orEmpty()
                if (list.isNotEmpty()) {
                    _profilesMap.value = _profilesMap.value + list.associateBy { it.id }
                }
            }
        } catch (e: Exception) {
            Log.e("TrinityRepo", "Load profiles error: ${e.message}")
        }
    }

    suspend fun loadConversations() = withContext(ioDispatcher) {
        val token = currentAccessToken
        if (!isSupabaseEnabled || token == null) return@withContext
        try {
            val res = supabaseApi?.getConversations(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $token"
            )
            if (res != null && res.isSuccessful) {
                _conversations.value = res.body().orEmpty()
            }
        } catch (e: Exception) {
            Log.e("TrinityRepo", "Load conversations error: ${e.message}")
        }
    }

    suspend fun loadConversationDetails(conversationId: String) = withContext(ioDispatcher) {
        val token = currentAccessToken
        if (!isSupabaseEnabled || token == null) return@withContext
        val authHeader = "Bearer $token"
        try {
            val messagesRes = supabaseApi?.getMessages(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                convIdFilter = "eq.$conversationId"
            )
            if (messagesRes != null && messagesRes.isSuccessful) {
                val msgs = messagesRes.body().orEmpty()
                _messagesMap.value = _messagesMap.value + (conversationId to msgs)
            }

            val membersRes = supabaseApi?.getConversationMembers(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                convIdFilter = "eq.$conversationId"
            )
            if (membersRes != null && membersRes.isSuccessful) {
                _membersMap.value = _membersMap.value + (conversationId to membersRes.body().orEmpty())
            }

            val settingsRes = supabaseApi?.getAiSettings(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                convIdFilter = "eq.$conversationId"
            )
            if (settingsRes != null && settingsRes.isSuccessful) {
                settingsRes.body()?.firstOrNull()?.let { loadedSettings ->
                    _aiSettingsMap.value = _aiSettingsMap.value + (conversationId to loadedSettings)
                }
            }
        } catch (e: Exception) {
            Log.e("TrinityRepo", "Load conversation details error: ${e.message}")
        }
    }

    fun markConversationAsRead(conversationId: String) {
        val updated = _conversations.value.map { conv ->
            if (conv.id == conversationId && conv.unreadCount > 0) {
                conv.copy(unreadCount = 0)
            } else {
                conv
            }
        }
        _conversations.value = updated
    }

    suspend fun sendMessage(
        conversationId: String,
        content: String,
        replyTo: String? = null
    ): Result<Message> = withContext(ioDispatcher) {
        val user = _currentUser.value ?: return@withContext Result.failure(Exception("Uživatel není přihlášen."))
        val trimmedContent = content.trim()
        if (trimmedContent.isEmpty()) {
            return@withContext Result.failure(Exception("Zpráva nesmí být prázdná."))
        }

        val msgId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val newMsg = Message(
            id = msgId,
            conversationId = conversationId,
            senderId = user.id,
            senderType = "USER",
            content = trimmedContent,
            replyTo = replyTo,
            createdAt = now,
            status = "SENT"
        )

        val conv = _conversations.value.firstOrNull { it.id == conversationId }
        val aiSettings = _aiSettingsMap.value[conversationId] ?: AiSettings(conversationId)
        val isAiMention = trimmedContent.contains("@Gemini", ignoreCase = true)
        val isSoloAiChat = conv?.type == "DIRECT" && conv.hasAiParticipant
        val shouldInvokeAi = aiSettings.enabled && (isAiMention || isSoloAiChat)

        if (!isSupabaseEnabled) {
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + newMsg))
            updateConversationLastMessage(conversationId, "${user.displayName}: $trimmedContent", now)

            if (shouldInvokeAi) {
                triggerAiResponseDemo(conversationId, newMsg, aiSettings)
            }
            return@withContext Result.success(newMsg)
        }

        val token = currentAccessToken ?: return@withContext Result.failure(Exception("Chybí relace Supabase."))
        val authHeader = "Bearer $token"
        try {
            val sendRes = supabaseApi?.sendMessage(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                message = newMsg
            )
            if (sendRes == null || !sendRes.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Odeslání zprávy selhalo: ${sendRes?.errorBody()?.string() ?: "Chyba"}")
                )
            }

            val persistedMsg = sendRes.body()?.firstOrNull() ?: newMsg
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + persistedMsg))
            updateConversationLastMessage(conversationId, "${user.displayName}: $trimmedContent", now)
            supabaseApi.updateConversation(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                idFilter = "eq.$conversationId",
                fields = mapOf(
                    "last_message_text" to "${user.displayName}: $trimmedContent",
                    "last_message_time" to now
                )
            )

            if (shouldInvokeAi) {
                _aiTypingConversations.value = _aiTypingConversations.value + conversationId
                try {
                    supabaseApi.invokeGeminiChat(
                        apiKey = SupabaseClientProvider.key,
                        authHeader = authHeader,
                        body = mapOf(
                            "conversationId" to conversationId,
                            "message" to trimmedContent,
                            "personality" to aiSettings.personality,
                            "language" to aiSettings.language,
                            "creativity" to aiSettings.creativity
                        )
                    )
                    loadConversationDetails(conversationId)
                } catch (e: Exception) {
                    Log.e("TrinityRepo", "Edge function invoke error: ${e.message}")
                } finally {
                    _aiTypingConversations.value = _aiTypingConversations.value - conversationId
                }
            }

            Result.success(persistedMsg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun triggerAiResponseDemo(
        conversationId: String,
        triggerMsg: Message,
        settings: AiSettings
    ) {
        _aiTypingConversations.value = _aiTypingConversations.value + conversationId
        try {
            delay(850)
            val history = _messagesMap.value[conversationId].orEmpty()
            val cleanedPrompt = triggerMsg.content.replace("@Gemini", "", ignoreCase = true).trim()
            val contextHint = if (settings.autoContext && history.size > 1) {
                val previous = history.dropLast(1).lastOrNull()
                if (previous != null) " (navazuji na předchozí kontext od ${resolveSenderName(previous.senderId)})" else ""
            } else ""

            val replyText = buildDemoAiReply(
                prompt = cleanedPrompt.ifEmpty { triggerMsg.content },
                personality = settings.personality,
                contextHint = contextHint
            )
            val now = System.currentTimeMillis()
            val aiMsg = Message(
                id = "ai_" + UUID.randomUUID().toString().substring(0, 8),
                conversationId = conversationId,
                senderId = "user_gemini",
                senderType = "AI",
                content = replyText,
                replyTo = triggerMsg.id,
                createdAt = now,
                status = "DELIVERED"
            )
            val currentList = _messagesMap.value[conversationId] ?: emptyList()
            _messagesMap.value = _messagesMap.value + (conversationId to (currentList + aiMsg))
            updateConversationLastMessage(conversationId, "Gemini AI: ${aiMsg.content}", now)
        } catch (e: Exception) {
            Log.e("TrinityRepo", "AI demo error: ${e.message}")
        } finally {
            _aiTypingConversations.value = _aiTypingConversations.value - conversationId
        }
    }

    private fun buildDemoAiReply(prompt: String, personality: String, contextHint: String): String {
        val lower = prompt.lowercase()
        val topicAnswer = when {
            lower.contains("shrn") || lower.contains("zmeškal") ->
                "Shrnutí diskuse$contextHint: Tým se zaměřil na čisté Material 3 rozhraní, zobrazení autorů zpráv s citacemi (Reply-to) a sladění SQL schématu se Supabase Edge Function."
            lower.contains("sql") || lower.contains("supabase") || lower.contains("databáz") ->
                "Doporučení pro Supabase$contextHint: Používej snake_case názvy sloupců s Moshi @Json anotacemi a při zápisu AI zpráv z Edge Function využij service role klienta po ověření členství uživatele."
            lower.contains("ahoj") || lower.contains("čau") ->
                "Ahoj! Jsem tady$contextHint. Napiš mi úkol nebo dotaz a můžeme na něm společně pracovat."
            else ->
                "Rozumím požadavku „$prompt“$contextHint. Doporučuji rozdělit řešení na datový kontrakt, reaktivní stav ve ViewModelu a čisté oddělení Compose komponent."
        }

        return when (personality) {
            "Technical" -> "[Technický režim] $topicAnswer"
            "Creative" -> "Skvělý impuls! $topicAnswer Můžeme to posunout ještě dál přidáním jemných přechodů a kontextových návrhů."
            "Funny" -> "Hlásím se do služby! $topicAnswer A slibuji, že žádné JSON pole tentokrát neuteče."
            "Neutral" -> topicAnswer
            else -> "$topicAnswer Rád s tím pomohu krok za krokem."
        }
    }

    private fun resolveSenderName(senderId: String): String {
        return _profilesMap.value[senderId]?.displayName ?: "kolegy"
    }

    private fun updateConversationLastMessage(conversationId: String, text: String, time: Long) {
        val list = _conversations.value.map {
            if (it.id == conversationId) {
                it.copy(lastMessageText = text, lastMessageTime = time)
            } else it
        }.sortedByDescending { it.lastMessageTime }
        _conversations.value = list
    }

    suspend fun createConversation(
        title: String,
        type: String,
        memberIds: List<String>,
        hasAi: Boolean
    ): Result<Conversation> = withContext(ioDispatcher) {
        val user = _currentUser.value ?: return@withContext Result.failure(Exception("Uživatel není přihlášen."))
        val trimmedTitle = title.trim()
        if (trimmedTitle.isBlank()) {
            return@withContext Result.failure(Exception("Zadejte název konverzace."))
        }
        val now = System.currentTimeMillis()
        val convId = "conv_" + UUID.randomUUID().toString().substring(0, 8)
        val initialText = if (hasAi) {
            "Konverzace založena • Gemini AI připraven (@Gemini)"
        } else {
            "Konverzace byla zahájena"
        }
        val newConv = Conversation(
            id = convId,
            type = type,
            title = trimmedTitle,
            avatarUrl = null,
            createdBy = user.id,
            createdAt = now,
            lastMessageText = initialText,
            lastMessageTime = now,
            unreadCount = 0,
            hasAiParticipant = hasAi
        )

        val defaultAiSettings = AiSettings(conversationId = convId, enabled = hasAi)

        if (!isSupabaseEnabled) {
            val members = buildList {
                add(ConversationMember(convId, user.id, "ADMIN", now))
                memberIds.filter { it != user.id }.forEach { memberId ->
                    add(ConversationMember(convId, memberId, "MEMBER", now))
                }
                if (type == "GROUP" && memberIds.none { it == "user_pavel" }) {
                    add(ConversationMember(convId, "user_pavel", "MEMBER", now))
                }
                if (hasAi) {
                    add(ConversationMember(convId, "user_gemini", "MEMBER", now))
                }
            }
            val welcomeMessages = if (hasAi) {
                listOf(
                    Message(
                        id = "sys_" + UUID.randomUUID().toString().substring(0, 6),
                        conversationId = convId,
                        senderId = "user_gemini",
                        senderType = "AI",
                        content = "Vítej v konverzaci „$trimmedTitle“! Kdykoli mě oslov pomocí @Gemini.",
                        createdAt = now,
                        status = "DELIVERED"
                    )
                )
            } else emptyList()

            _conversations.value = listOf(newConv) + _conversations.value
            _membersMap.value = _membersMap.value + (convId to members)
            _messagesMap.value = _messagesMap.value + (convId to welcomeMessages)
            _aiSettingsMap.value = _aiSettingsMap.value + (convId to defaultAiSettings)
            return@withContext Result.success(newConv)
        }

        val token = currentAccessToken ?: return@withContext Result.failure(Exception("Chybí relace Supabase."))
        val authHeader = "Bearer $token"
        try {
            val res = supabaseApi?.createConversation(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                conversation = newConv
            )
            val createdConv = res?.body()?.firstOrNull() ?: newConv
            supabaseApi?.addConversationMember(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                member = ConversationMember(createdConv.id, user.id, "ADMIN", now)
            )
            supabaseApi?.upsertAiSettings(
                apiKey = SupabaseClientProvider.key,
                authHeader = authHeader,
                settings = defaultAiSettings.copy(conversationId = createdConv.id)
            )
            _conversations.value = listOf(createdConv) + _conversations.value
            _aiSettingsMap.value = _aiSettingsMap.value + (createdConv.id to defaultAiSettings.copy(conversationId = createdConv.id))
            Result.success(createdConv)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun executeAiAction(
        conversationId: String,
        actionType: String,
        messageContent: String
    ): Result<String> = withContext(ioDispatcher) {
        val settings = _aiSettingsMap.value[conversationId] ?: AiSettings(conversationId)
        if (!isSupabaseEnabled) {
            delay(500)
            val output = when (actionType) {
                "Vysvětlit" -> "Vysvětlení (${settings.personality}):\nZpráva „$messageContent“ popisuje konkrétní krok v konverzaci. Klíčová myšlenka je zjednodušit předávání dat a zlepšit přehlednost pro všechny účastníky."
                "Shrnout" -> "Stručné shrnutí:\n• Hlavní téma: ${messageContent.take(72)}${if (messageContent.length > 72) "…" else ""}\n• Doporučení: Potvrdit další krok odpovědí nebo citací."
                "Přeložit" -> "Anglický překlad:\n\"${translateDemoMessage(messageContent)}\""
                "Navrhnout odpověď" -> "Díky za zprávu! Souhlasím s tímto postupem — pojďme to rovnou zapracovat a otestovat."
                else -> "AI analýza ($actionType): $messageContent"
            }
            return@withContext Result.success(output)
        }

        val token = currentAccessToken ?: return@withContext Result.failure(Exception("Chybí relace Supabase."))
        try {
            val res = supabaseApi?.invokeGeminiChat(
                apiKey = SupabaseClientProvider.key,
                authHeader = "Bearer $token",
                body = mapOf(
                    "conversationId" to conversationId,
                    "action" to actionType,
                    "message" to messageContent,
                    "personality" to settings.personality,
                    "language" to settings.language,
                    "creativity" to settings.creativity
                )
            )
            val reply = res?.body()?.reply
            if (res != null && res.isSuccessful && !reply.isNullOrBlank()) {
                Result.success(reply)
            } else {
                Result.failure(Exception(res?.body()?.error ?: "AI akce selhala"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun translateDemoMessage(text: String): String {
        return when {
            text.contains("architekt", ignoreCase = true) ->
                "The combination of Supabase Realtime and Gemini provides fast contextual responses."
            text.contains("ahoj", ignoreCase = true) ->
                "Hi! I can help you with architecture, SQL, and Kotlin code."
            else -> "Translated message: $text"
        }
    }

    suspend fun updateAiSettings(conversationId: String, settings: AiSettings) = withContext(ioDispatcher) {
        _aiSettingsMap.value = _aiSettingsMap.value + (conversationId to settings)
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id == conversationId) conv.copy(hasAiParticipant = settings.enabled) else conv
        }
        val token = currentAccessToken
        if (isSupabaseEnabled && token != null) {
            try {
                supabaseApi?.upsertAiSettings(
                    apiKey = SupabaseClientProvider.key,
                    authHeader = "Bearer $token",
                    settings = settings
                )
            } catch (e: Exception) {
                Log.e("TrinityRepo", "Update AI settings error: ${e.message}")
            }
        }
    }
}
