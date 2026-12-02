package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.repository.TrinityRepository
import com.example.ui.navigation.TrinityNavGraph
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.TrinityViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp", sdk = [34])
class TrinityUiJourneyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `full auth journey logout login and register works in UI`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                TrinityNavGraph(viewModel = viewModel)
            }
        }

        // Splash transitions to Conversations in Demo mode
        composeRule.mainClock.advanceTimeBy(1200)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversations_list").assertIsDisplayed()

        // Navigate to Settings, switch theme, and Logout
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_mode_dark").performClick()
        composeRule.onNodeWithTag("logout_button").performClick()
        composeRule.waitForIdle()

        // On LoginScreen -> navigate to RegisterScreen
        composeRule.onNodeWithTag("login_button").assertIsDisplayed()
        composeRule.onNodeWithTag("navigate_register_button").performClick()
        composeRule.waitForIdle()

        // Empty registration shows error banner
        composeRule.onNodeWithTag("register_submit_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("register_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("register_error_banner").assertIsDisplayed()

        // Fill valid registration details and submit
        composeRule.onNodeWithTag("register_name_input").performTextInput("Klára Malá")
        composeRule.onNodeWithTag("register_email_input").performTextInput("klara@example.cz")
        composeRule.onNodeWithTag("register_password_input").performTextInput("tajne123")
        composeRule.onNodeWithTag("register_submit_button").performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("conversations_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("conversations_list").assertIsDisplayed()
        assertEquals("Klára Malá", viewModel.currentUser.value?.displayName)
    }

    @Test
    fun `chat screen displays messages supports reply-to and sends message`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                ChatScreen(
                    conversationId = "conv_project",
                    viewModel = viewModel,
                    onBack = {},
                    onGroupInfoClick = {},
                    onAiSettingsClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_messages_list").assertIsDisplayed()
        composeRule.onNodeWithTag("message_bubble_m5").assertIsDisplayed()

        // Long click message m4 to open bottom sheet and select Reply
        composeRule.onNodeWithTag("message_bubble_m4").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("action_reply_message").performClick()
        composeRule.waitForIdle()

        // Reply bar should appear
        composeRule.onNodeWithTag("reply_preview_bar").assertIsDisplayed()

        // Send a new reply message
        composeRule.onNodeWithTag("chat_message_input").performTextInput("Super nápad, souhlasím!")
        composeRule.onNodeWithTag("send_message_button").performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            viewModel.messagesMap.value["conv_project"].orEmpty()
                .any { it.content == "Super nápad, souhlasím!" && it.replyTo == "m4" }
        }
    }

    @Test
    fun `new conversation screen creates group chat`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        var createdConvId: String? = null

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                NewConversationScreen(
                    viewModel = viewModel,
                    onConversationCreated = { createdConvId = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("new_chat_title_input").performTextReplacement("Sprint Review")
        composeRule.onNodeWithTag("new_chat_group_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_conversation_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5000) { !createdConvId.isNullOrBlank() }
        assertTrue(viewModel.conversations.value.any { it.title == "Sprint Review" && it.type == "GROUP" })
    }

    @Test
    fun `profile screen updates name and bio on save`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                ProfileScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeRule.onNodeWithTag("profile_name_input").performTextReplacement("David Test")
        composeRule.onNodeWithTag("profile_bio_input").performTextReplacement("Android Engineer")
        composeRule.onNodeWithTag("save_profile_button").performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            viewModel.currentUser.value?.displayName == "David Test"
        }
        assertEquals("Android Engineer", viewModel.currentUser.value?.bio)
    }

    @Test
    fun `group info ai settings and docs screens render cleanly`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                GroupInfoScreen(conversationId = "conv_project", viewModel = viewModel, onBack = {})
            }
        }
        composeRule.onNodeWithText("Vývoj projektu").assertIsDisplayed()
        composeRule.onNodeWithText("Pavel Svoboda").assertIsDisplayed()
        composeRule.onNodeWithText("Gemini AI").assertIsDisplayed()
    }

    @Test
    fun `ai settings screen updates personality and saves`() {
        val viewModel = TrinityViewModel(TrinityRepository(kotlinx.coroutines.Dispatchers.Main.immediate))
        var navigatedBack = false
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                AiSettingsScreen(
                    conversationId = "conv_project",
                    viewModel = viewModel,
                    onBack = { navigatedBack = true }
                )
            }
        }

        composeRule.onNodeWithTag("personality_chip_Technical").performClick()
        composeRule.onNodeWithTag("save_ai_settings_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3000) { navigatedBack }
        assertEquals("Technical", viewModel.aiSettingsMap.value["conv_project"]?.personality)
    }

    @Test
    fun `docs screen renders sql and architecture sections`() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                DocsScreen(onBack = {})
            }
        }
        composeRule.onNodeWithText("1. Architektura aplikace").assertIsDisplayed()
        composeRule.onNodeWithText("2. Sjednocené Supabase SQL schéma").assertIsDisplayed()
    }
}
