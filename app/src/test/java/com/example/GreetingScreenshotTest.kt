package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ui.screens.ConversationsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.TrinityViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun capture_conversations_screenshot() {
    val viewModel = TrinityViewModel()
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        ConversationsScreen(
          viewModel = viewModel,
          onChatClick = {},
          onNewChat = {},
          onProfileClick = {},
          onSettingsClick = {},
          onDocsClick = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "docs/images/screenshot.png")
  }
}

