package com.example.data

import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*

interface SupabaseApi {
    @POST("auth/v1/token?grant_type=password")
    suspend fun signIn(
        @Header("apikey") apiKey: String,
        @Body body: Map<String, String>
    ): retrofit2.Response<AuthResponse>

    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body body: Map<String, String>
    ): retrofit2.Response<AuthResponse>

    @GET("rest/v1/conversations")
    suspend fun getConversations(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String
    ): List<com.example.data.model.Conversation>

    @POST("rest/v1/messages")
    suspend fun sendMessage(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body message: com.example.data.model.Message
    ): retrofit2.Response<Void>

    @POST("functions/v1/gemini-chat")
    suspend fun invokeGeminiChat(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authHeader: String,
        @Body body: Map<String, Any>
    ): retrofit2.Response<GeminiResponse>
}

data class AuthResponse(
    val access_token: String?,
    val token_type: String?,
    val user: SupabaseUser?
)

data class SupabaseUser(
    val id: String?,
    val email: String?
)

data class GeminiResponse(
    val success: Boolean?,
    val reply: String?
)

object SupabaseClientProvider {
    val url: String = BuildConfig.SUPABASE_URL
    val key: String = BuildConfig.SUPABASE_ANON_KEY
    val isConfigured: Boolean = url.isNotBlank() && key.isNotBlank() && url != "https://your-project.supabase.co" && !url.contains("your-project")

    val api: SupabaseApi? by lazy {
        if (!isConfigured) return@lazy null
        val baseUrl = if (url.endsWith("/")) url else "$url/"
        val client = OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
            .build()

        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(SupabaseApi::class.java)
    }
}
