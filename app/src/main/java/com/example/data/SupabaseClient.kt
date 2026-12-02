package com.example.data

import com.example.BuildConfig
import com.example.data.model.AiSettings
import com.example.data.model.Conversation
import com.example.data.model.ConversationMember
import com.example.data.model.Message
import com.example.data.model.Profile
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*

interface SupabaseApi {
    @POST("auth/v1/token?grant_type=password")
    suspend fun signIn(
        @Header("apikey") apiKey: String,
        @Body body: Map<String, String>
    ): Response<AuthResponse>

    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<AuthResponse>

    @GET("rest/v1/profiles")
    suspend fun getProfiles(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String
    ): Response<List<Profile>>

    @GET("rest/v1/profiles")
    suspend fun getProfileById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("id") idFilter: String
    ): Response<List<Profile>>

    @POST("rest/v1/profiles")
    suspend fun upsertProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body profile: Profile
    ): Response<List<Profile>>

    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Body fields: Map<String, Any?>
    ): Response<List<Profile>>

    @GET("rest/v1/conversations")
    suspend fun getConversations(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("order") order: String = "last_message_time.desc"
    ): Response<List<Conversation>>

    @POST("rest/v1/conversations")
    suspend fun createConversation(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body conversation: Conversation
    ): Response<List<Conversation>>

    @PATCH("rest/v1/conversations")
    suspend fun updateConversation(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("id") idFilter: String,
        @Body fields: Map<String, Any?>
    ): Response<Void>

    @GET("rest/v1/conversation_members")
    suspend fun getConversationMembers(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("conversation_id") convIdFilter: String
    ): Response<List<ConversationMember>>

    @POST("rest/v1/conversation_members")
    suspend fun addConversationMember(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body member: ConversationMember
    ): Response<Void>

    @GET("rest/v1/messages")
    suspend fun getMessages(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("conversation_id") convIdFilter: String,
        @Query("order") order: String = "created_at.asc"
    ): Response<List<Message>>

    @POST("rest/v1/messages")
    suspend fun sendMessage(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body message: Message
    ): Response<List<Message>>

    @GET("rest/v1/ai_settings")
    suspend fun getAiSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Query("conversation_id") convIdFilter: String
    ): Response<List<AiSettings>>

    @POST("rest/v1/ai_settings")
    suspend fun upsertAiSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body settings: AiSettings
    ): Response<List<AiSettings>>

    @POST("functions/v1/gemini-chat")
    suspend fun invokeGeminiChat(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<GeminiResponse>
}

data class AuthResponse(
    @param:Json(name = "access_token") val accessToken: String? = null,
    @param:Json(name = "token_type") val tokenType: String? = null,
    val user: SupabaseUser? = null,
    val id: String? = null,
    val email: String? = null,
    @param:Json(name = "confirmation_sent_at") val confirmationSentAt: String? = null
)

data class SupabaseUser(
    val id: String? = null,
    val email: String? = null
)

data class GeminiResponse(
    val success: Boolean? = null,
    val reply: String? = null,
    val error: String? = null
)

object SupabaseClientProvider {
    val url: String = BuildConfig.SUPABASE_URL
    val key: String = BuildConfig.SUPABASE_ANON_KEY
    val isConfigured: Boolean =
        url.isNotBlank() &&
            key.isNotBlank() &&
            url != "https://your-project.supabase.co" &&
            !url.contains("your-project")

    val api: SupabaseApi? by lazy {
        if (!isConfigured) return@lazy null
        val baseUrl = if (url.endsWith("/")) url else "$url/"
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        val client = OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
            .build()

        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SupabaseApi::class.java)
    }
}
