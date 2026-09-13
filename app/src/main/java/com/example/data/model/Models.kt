package com.example.data.model

data class Profile(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val lastSeen: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val isOnline: Boolean = true
)

data class Conversation(
    val id: String,
    val type: String, // "DIRECT" or "GROUP"
    val title: String,
    val avatarUrl: String? = null,
    val createdBy: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastMessageText: String? = null,
    val lastMessageTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val hasAiParticipant: Boolean = true
)

data class ConversationMember(
    val conversationId: String,
    val userId: String,
    val role: String, // "ADMIN" or "MEMBER"
    val joinedAt: Long = System.currentTimeMillis()
)

data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderType: String, // "USER", "AI", "SYSTEM"
    val content: String,
    val replyTo: String? = null,
    val editedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "SENT" // "SENT", "DELIVERED", "READ"
)

data class MessageReaction(
    val id: String,
    val messageId: String,
    val userId: String,
    val emoji: String
)

data class AiSettings(
    val conversationId: String,
    val enabled: Boolean = true,
    val personality: String = "Friendly", // "Neutral", "Friendly", "Technical", "Creative", "Funny"
    val language: String = "Czech",
    val creativity: Float = 0.7f,
    val autoContext: Boolean = true,
    val allowSummaries: Boolean = true
)

// Demo Data Helper
object DemoData {
    val currentUserId = "user_david"
    val profiles = mutableListOf(
        Profile("user_david", "david", "David Novák", "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150", "Android Dev & AI enthusiast", System.currentTimeMillis(), System.currentTimeMillis(), true),
        Profile("user_pavel", "pavel", "Pavel Svoboda", "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150", "UX Designer & Product Lead", System.currentTimeMillis() - 300000, System.currentTimeMillis(), false),
        Profile("user_gemini", "gemini", "Gemini AI", "https://www.gstatic.com/lamda/images/gemini_favicon_f06995548e3e4494c399a.png", "Multimodal AI Assistant", System.currentTimeMillis(), System.currentTimeMillis(), true)
    )

    val conversations = mutableListOf(
        Conversation(
            id = "conv_project",
            type = "GROUP",
            title = "Vývoj projektu",
            avatarUrl = "https://images.unsplash.com/photo-1522071820081-009f0129c71c?w=150",
            createdBy = "user_david",
            createdAt = System.currentTimeMillis() - 86400000,
            lastMessageText = "Gemini AI: Návrh architektury vypadá skvěle...",
            lastMessageTime = System.currentTimeMillis() - 120000,
            unreadCount = 2,
            hasAiParticipant = true
        ),
        Conversation(
            id = "conv_ai_solo",
            type = "DIRECT",
            title = "Gemini AI Assistant",
            avatarUrl = "https://www.gstatic.com/lamda/images/gemini_favicon_f06995548e3e4494c399a.png",
            createdBy = "user_david",
            createdAt = System.currentTimeMillis() - 172800000,
            lastMessageText = "Ahoj Davide, jak ti mohu dnes pomoci?",
            lastMessageTime = System.currentTimeMillis() - 3600000,
            unreadCount = 0,
            hasAiParticipant = true
        ),
        Conversation(
            id = "conv_pavel",
            type = "DIRECT",
            title = "Pavel Svoboda",
            avatarUrl = "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150",
            createdBy = "user_david",
            createdAt = System.currentTimeMillis() - 259200000,
            lastMessageText = "Viděl jsi ty nové designové koncepty?",
            lastMessageTime = System.currentTimeMillis() - 7200000,
            unreadCount = 0,
            hasAiParticipant = false
        )
    )

    val messages = mutableListOf(
        Message("m1", "conv_project", "user_david", "USER", "Co myslíš o našem novém projektu?", null, null, System.currentTimeMillis() - 3600000, "READ"),
        Message("m2", "conv_project", "user_pavel", "USER", "Za mě by to mohlo fungovat. Líbí se mi integrace Supabase a Gemini.", null, null, System.currentTimeMillis() - 3500000, "READ"),
        Message("m3", "conv_project", "user_david", "USER", "@Gemini zhodnoť naše dosavadní nápady.", null, null, System.currentTimeMillis() - 1800000, "READ"),
        Message("m4", "conv_project", "user_gemini", "AI", "Davidův návrh má velkou výhodu v robustní Supabase architektuře a reálném čase, zatímco Pavel správně upozorňuje na důležitost čistého UX. Kombinace těchto přístupů v Trinity Chat vytvoří špičkový produkt.", null, null, System.currentTimeMillis() - 120000, "DELIVERED")
    )

    val aiSettings = mutableMapOf(
        "conv_project" to AiSettings("conv_project", true, "Friendly", "Czech", 0.7f, true, true),
        "conv_ai_solo" to AiSettings("conv_ai_solo", true, "Technical", "Czech", 0.5f, true, true)
    )
}
