package com.example.data.model

import com.squareup.moshi.Json

data class Profile(
    val id: String = "",
    val username: String = "",
    @param:Json(name = "display_name") val displayName: String = "",
    @param:Json(name = "avatar_url") val avatarUrl: String? = null,
    val bio: String? = null,
    @param:Json(name = "last_seen") val lastSeen: Long = System.currentTimeMillis(),
    @param:Json(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @param:Json(name = "is_online") val isOnline: Boolean = true
)

data class Conversation(
    val id: String = "",
    val type: String = "DIRECT", // "DIRECT" or "GROUP"
    val title: String = "",
    @param:Json(name = "avatar_url") val avatarUrl: String? = null,
    @param:Json(name = "created_by") val createdBy: String = "",
    @param:Json(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @param:Json(name = "last_message_text") val lastMessageText: String? = null,
    @param:Json(name = "last_message_time") val lastMessageTime: Long = System.currentTimeMillis(),
    @param:Json(name = "unread_count") val unreadCount: Int = 0,
    @param:Json(name = "has_ai_assistant") val hasAiParticipant: Boolean = true
)

data class ConversationMember(
    @param:Json(name = "conversation_id") val conversationId: String = "",
    @param:Json(name = "user_id") val userId: String = "",
    val role: String = "MEMBER", // "ADMIN" or "MEMBER"
    @param:Json(name = "joined_at") val joinedAt: Long = System.currentTimeMillis()
)

data class Message(
    val id: String = "",
    @param:Json(name = "conversation_id") val conversationId: String = "",
    @param:Json(name = "sender_id") val senderId: String = "",
    @param:Json(name = "sender_type") val senderType: String = "USER", // "USER", "AI", "SYSTEM"
    val content: String = "",
    @param:Json(name = "reply_to") val replyTo: String? = null,
    @param:Json(name = "edited_at") val editedAt: Long? = null,
    @param:Json(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    val status: String = "SENT" // "SENT", "DELIVERED", "READ"
)

data class AiSettings(
    @param:Json(name = "conversation_id") val conversationId: String = "",
    val enabled: Boolean = true,
    val personality: String = "Friendly", // "Neutral", "Friendly", "Technical", "Creative", "Funny"
    val language: String = "Czech",
    val creativity: Float = 0.7f,
    @param:Json(name = "auto_context") val autoContext: Boolean = true,
    @param:Json(name = "allow_summaries") val allowSummaries: Boolean = true
)

object DemoData {
    private val now = System.currentTimeMillis()

    val currentUserId = "user_david"

    val profiles = mutableListOf(
        Profile(
            id = "user_david",
            username = "david",
            displayName = "David Novák",
            avatarUrl = "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150",
            bio = "Android Dev & AI nadšenec",
            lastSeen = now,
            createdAt = now - 604800000L,
            isOnline = true
        ),
        Profile(
            id = "user_pavel",
            username = "pavel",
            displayName = "Pavel Svoboda",
            avatarUrl = "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150",
            bio = "UX Designer & Product Lead",
            lastSeen = now - 300_000L,
            createdAt = now - 604800000L,
            isOnline = true
        ),
        Profile(
            id = "user_jana",
            username = "jana",
            displayName = "Jana Dvořáková",
            avatarUrl = null,
            bio = "Backend & Supabase Architect",
            lastSeen = now - 1_800_000L,
            createdAt = now - 400000000L,
            isOnline = false
        ),
        Profile(
            id = "user_gemini",
            username = "gemini",
            displayName = "Gemini AI",
            avatarUrl = "https://www.gstatic.com/lamda/images/gemini_favicon_f06995548e3e4494c399a.png",
            bio = "Multimodální AI účastník konverzace",
            lastSeen = now,
            createdAt = now - 604800000L,
            isOnline = true
        )
    )

    val conversations = mutableListOf(
        Conversation(
            id = "conv_project",
            type = "GROUP",
            title = "Vývoj projektu",
            avatarUrl = "https://images.unsplash.com/photo-1522071820081-009f0129c71c?w=150",
            createdBy = "user_david",
            createdAt = now - 86_400_000L,
            lastMessageText = "Gemini AI: Kombinace Supabase Realtime a Gemini přináší rychlé kontextové odpovědi.",
            lastMessageTime = now - 120_000L,
            unreadCount = 2,
            hasAiParticipant = true
        ),
        Conversation(
            id = "conv_ai_solo",
            type = "DIRECT",
            title = "Gemini AI Assistant",
            avatarUrl = "https://www.gstatic.com/lamda/images/gemini_favicon_f06995548e3e4494c399a.png",
            createdBy = "user_david",
            createdAt = now - 172_800_000L,
            lastMessageText = "Ahoj Davide! Pomohu ti s architekturou, SQL i kódem.",
            lastMessageTime = now - 3_600_000L,
            unreadCount = 0,
            hasAiParticipant = true
        ),
        Conversation(
            id = "conv_pavel",
            type = "DIRECT",
            title = "Pavel Svoboda",
            avatarUrl = "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150",
            createdBy = "user_david",
            createdAt = now - 259_200_000L,
            lastMessageText = "Viděl jsi nové Material 3 barevné tokeny a citace zpráv?",
            lastMessageTime = now - 7_200_000L,
            unreadCount = 1,
            hasAiParticipant = false
        )
    )

    val conversationMembers = mapOf(
        "conv_project" to listOf(
            ConversationMember("conv_project", "user_david", "ADMIN", now - 86_400_000L),
            ConversationMember("conv_project", "user_pavel", "MEMBER", now - 86_000_000L),
            ConversationMember("conv_project", "user_jana", "MEMBER", now - 85_000_000L),
            ConversationMember("conv_project", "user_gemini", "MEMBER", now - 84_000_000L)
        ),
        "conv_ai_solo" to listOf(
            ConversationMember("conv_ai_solo", "user_david", "ADMIN", now - 172_800_000L),
            ConversationMember("conv_ai_solo", "user_gemini", "MEMBER", now - 172_800_000L)
        ),
        "conv_pavel" to listOf(
            ConversationMember("conv_pavel", "user_david", "ADMIN", now - 259_200_000L),
            ConversationMember("conv_pavel", "user_pavel", "MEMBER", now - 259_200_000L)
        )
    )

    val messages = mutableListOf(
        // Skupina Vývoj projektu (včetně ukázkové citace reply_to)
        Message(
            id = "m1",
            conversationId = "conv_project",
            senderId = "user_david",
            senderType = "USER",
            content = "Ahoj týme, pojďme doladit architekturu Trinity Chatu a synchronizaci se Supabase.",
            createdAt = now - 3_600_000L,
            status = "READ"
        ),
        Message(
            id = "m2",
            conversationId = "conv_project",
            senderId = "user_pavel",
            senderType = "USER",
            content = "Za mě super. Důležité je, aby ve skupině šlo na první pohled poznat, kdo zprávu poslal a na co reaguje.",
            replyTo = "m1",
            createdAt = now - 3_500_000L,
            status = "READ"
        ),
        Message(
            id = "m3",
            conversationId = "conv_project",
            senderId = "user_jana",
            senderType = "USER",
            content = "Sjednotila jsem snake_case sloupce v PostgreSQL a RLS politiky pro Edge Function.",
            createdAt = now - 2_400_000L,
            status = "READ"
        ),
        Message(
            id = "m4",
            conversationId = "conv_project",
            senderId = "user_david",
            senderType = "USER",
            content = "@Gemini zhodnoť prosím naše dosavadní rozhodnutí.",
            replyTo = "m3",
            createdAt = now - 1_800_000L,
            status = "READ"
        ),
        Message(
            id = "m5",
            conversationId = "conv_project",
            senderId = "user_gemini",
            senderType = "AI",
            content = "Kombinace Supabase Realtime a Gemini přináší rychlé kontextové odpovědi. Pavlův důraz na jasné rozlišení autorů i citací (Reply-to) výrazně zlepší orientaci ve skupinách a Janino sjednocení RLS zajistí bezpečné ukládání AI zpráv.",
            replyTo = "m4",
            createdAt = now - 120_000L,
            status = "DELIVERED"
        ),

        // Sólo chat s Gemini AI Assistant
        Message(
            id = "m_ai_1",
            conversationId = "conv_ai_solo",
            senderId = "user_david",
            senderType = "USER",
            content = "Ahoj Gemini, potřebuji poradit s mapováním JSON klíčů v Moshi.",
            createdAt = now - 3_900_000L,
            status = "READ"
        ),
        Message(
            id = "m_ai_2",
            conversationId = "conv_ai_solo",
            senderId = "user_gemini",
            senderType = "AI",
            content = "Ahoj Davide! Pomohu ti s architekturou, SQL i kódem. Pro Kotlin data classy a PostgreSQL snake_case sloupce přidej anotaci @Json(name = \"snake_case\") a do Moshi.Builder() zaregistruj KotlinJsonAdapterFactory().",
            replyTo = "m_ai_1",
            createdAt = now - 3_600_000L,
            status = "DELIVERED"
        ),

        // Přímý chat s Pavlem Svobodou
        Message(
            id = "m_pavel_1",
            conversationId = "conv_pavel",
            senderId = "user_david",
            senderType = "USER",
            content = "Čau Pavle, posílám ti aktualizovaný návrh barevného schématu pro tmavý i světlý režim.",
            createdAt = now - 7_500_000L,
            status = "READ"
        ),
        Message(
            id = "m_pavel_2",
            conversationId = "conv_pavel",
            senderId = "user_pavel",
            senderType = "USER",
            content = "Viděl jsi nové Material 3 barevné tokeny a citace zpráv? V tmavém režimu vypadá azurový akcent skvěle.",
            replyTo = "m_pavel_1",
            createdAt = now - 7_200_000L,
            status = "DELIVERED"
        )
    )

    val aiSettings = mutableMapOf(
        "conv_project" to AiSettings("conv_project", true, "Friendly", "Czech", 0.7f, true, true),
        "conv_ai_solo" to AiSettings("conv_ai_solo", true, "Technical", "Czech", 0.5f, true, true),
        "conv_pavel" to AiSettings("conv_pavel", false, "Neutral", "Czech", 0.6f, false, true)
    )
}
