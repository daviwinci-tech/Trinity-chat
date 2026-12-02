package com.example

import com.example.data.model.AiSettings
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.Profile
import com.example.data.preferences.ThemeMode
import com.example.data.repository.TrinityRepository
import com.example.viewmodel.TrinityViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrinityFeatureTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `demo conversations all contain initial messages`() {
        val repo = TrinityRepository()
        val messagesMap = repo.messagesMap.value
        assertTrue(messagesMap["conv_project"].orEmpty().isNotEmpty())
        assertTrue(messagesMap["conv_ai_solo"].orEmpty().isNotEmpty())
        assertTrue(messagesMap["conv_pavel"].orEmpty().isNotEmpty())
    }

    @Test
    fun `opening conversation clears unread count`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        val initialUnread = viewModel.conversations.value.first { it.id == "conv_project" }.unreadCount
        assertTrue(initialUnread > 0)

        viewModel.openConversation("conv_project")
        advanceUntilIdle()

        val afterUnread = viewModel.conversations.value.first { it.id == "conv_project" }.unreadCount
        assertEquals(0, afterUnread)
    }

    @Test
    fun `sending reply attaches replyTo and clears replyingTo state`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        val target = viewModel.messagesMap.value["conv_pavel"]!!.first()

        viewModel.setReplyingTo(target)
        assertEquals(target.id, viewModel.replyingToMessage.value?.id)

        viewModel.sendMessage("conv_pavel", "Odpověď přes citaci")
        advanceUntilIdle()

        assertNull(viewModel.replyingToMessage.value)
        val sent = viewModel.messagesMap.value["conv_pavel"]!!.last()
        assertEquals("Odpověď přes citaci", sent.content)
        assertEquals(target.id, sent.replyTo)
    }

    @Test
    fun `updating profile persists new displayName and bio`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        viewModel.updateProfile("David W.", "Kotlin & Compose")
        advanceUntilIdle()

        val user = viewModel.currentUser.value
        assertNotNull(user)
        assertEquals("David W.", user?.displayName)
        assertEquals("Kotlin & Compose", user?.bio)
    }

    @Test
    fun `theme mode updates reactively`() {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        viewModel.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)
    }

    @Test
    fun `disabled ai settings suppress demo gemini reply`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        viewModel.updateAiSettings("conv_project", AiSettings(conversationId = "conv_project", enabled = false))
        advanceUntilIdle()

        val beforeCount = viewModel.messagesMap.value["conv_project"]!!.size
        viewModel.sendMessage("conv_project", "@Gemini zkus odpovědět")
        advanceUntilIdle()

        val afterMsgs = viewModel.messagesMap.value["conv_project"]!!
        assertEquals(beforeCount + 1, afterMsgs.size)
        assertEquals("USER", afterMsgs.last().senderType)
    }

    @Test
    fun `moshi maps snake_case supabase fields accurately`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

        val convJson = """
            {"id":"c1","type":"GROUP","title":"Tým","created_by":"u1","last_message_text":"Ahoj","last_message_time":12345,"unread_count":3,"has_ai_assistant":true}
        """.trimIndent()
        val conv = moshi.adapter(Conversation::class.java).fromJson(convJson)!!
        assertEquals("u1", conv.createdBy)
        assertEquals("Ahoj", conv.lastMessageText)
        assertEquals(3, conv.unreadCount)
        assertTrue(conv.hasAiParticipant)

        val msgJson = """
            {"id":"m1","conversation_id":"c1","sender_id":"u1","sender_type":"USER","content":"Test","reply_to":"m0","created_at":999}
        """.trimIndent()
        val msg = moshi.adapter(Message::class.java).fromJson(msgJson)!!
        assertEquals("c1", msg.conversationId)
        assertEquals("u1", msg.senderId)
        assertEquals("m0", msg.replyTo)

        val profileJson = """
            {"id":"u1","username":"david","display_name":"David Novák","is_online":true}
        """.trimIndent()
        val profile = moshi.adapter(Profile::class.java).fromJson(profileJson)!!
        assertEquals("David Novák", profile.displayName)
        assertTrue(profile.isOnline)

        val confirmSignupJson = """
            {"id":"uuid-123","email":"petr@test.cz","confirmation_sent_at":"2026-12-01T10:00:00Z"}
        """.trimIndent()
        val auth = moshi.adapter(com.example.data.AuthResponse::class.java).fromJson(confirmSignupJson)!!
        assertNull(auth.accessToken)
        assertEquals("uuid-123", auth.id)
    }

    @Test
    fun `demo registration creates profile and authenticates user`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        var outcome: TrinityRepository.RegisterOutcome? = null

        viewModel.register("petr.novy@test.cz", "heslo123", "Petr Nový") {
            outcome = it
        }
        advanceUntilIdle()

        assertTrue(outcome is TrinityRepository.RegisterOutcome.Authenticated)
        assertEquals("Petr Nový", viewModel.currentUser.value?.displayName)
        assertNull(viewModel.errorMessage.value)
    }

    @Test
    fun `registration rejects short password with clear error`() = runTest {
        val viewModel = TrinityViewModel(TrinityRepository(testDispatcher))
        var outcome: TrinityRepository.RegisterOutcome? = null

        viewModel.register("petr@test.cz", "123", "Petr") {
            outcome = it
        }
        advanceUntilIdle()

        assertNull(outcome)
        assertNotNull(viewModel.errorMessage.value)
    }
}
