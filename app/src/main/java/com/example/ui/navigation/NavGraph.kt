package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.*
import com.example.viewmodel.TrinityViewModel

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val CONVERSATIONS = "conversations"
    const val NEW_CONVERSATION = "new_conversation"
    const val CHAT = "chat/{conversationId}"
    const val GROUP_INFO = "group_info/{conversationId}"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "ai_settings/{conversationId}"
    const val DOCS = "docs"

    fun chat(convId: String) = "chat/$convId"
    fun groupInfo(convId: String) = "group_info/$convId"
    fun aiSettings(convId: String) = "ai_settings/$convId"
}

@Composable
fun TrinityNavGraph(viewModel: TrinityViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                viewModel = viewModel,
                onNavigateToLogin = { navController.navigate(Routes.LOGIN) { popUpTo(Routes.SPLASH) { inclusive = true } } },
                onNavigateToMain = { navController.navigate(Routes.CONVERSATIONS) { popUpTo(Routes.SPLASH) { inclusive = true } } }
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = { navController.navigate(Routes.CONVERSATIONS) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                onNavigateToRegister = {
                    viewModel.clearError()
                    navController.navigate(Routes.REGISTER)
                }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                viewModel = viewModel,
                onRegisterSuccess = { navController.navigate(Routes.CONVERSATIONS) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                onNavigateToLogin = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.CONVERSATIONS) {
            ConversationsScreen(
                viewModel = viewModel,
                onChatClick = { convId -> navController.navigate(Routes.chat(convId)) },
                onNewChat = { navController.navigate(Routes.NEW_CONVERSATION) },
                onProfileClick = { navController.navigate(Routes.PROFILE) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onDocsClick = { navController.navigate(Routes.DOCS) }
            )
        }
        composable(Routes.NEW_CONVERSATION) {
            NewConversationScreen(
                viewModel = viewModel,
                onConversationCreated = { convId ->
                    navController.navigate(Routes.chat(convId)) {
                        popUpTo(Routes.CONVERSATIONS)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.CHAT,
            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
        ) { backStackEntry ->
            val convId = backStackEntry.arguments?.getString("conversationId") ?: ""
            ChatScreen(
                conversationId = convId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onGroupInfoClick = { navController.navigate(Routes.groupInfo(convId)) },
                onAiSettingsClick = { navController.navigate(Routes.aiSettings(convId)) }
            )
        }
        composable(
            route = Routes.GROUP_INFO,
            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
        ) { backStackEntry ->
            val convId = backStackEntry.arguments?.getString("conversationId") ?: ""
            GroupInfoScreen(
                conversationId = convId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.PROFILE) {
            ProfileScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDocsClick = { navController.navigate(Routes.DOCS) },
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.CONVERSATIONS) { inclusive = true } }
                }
            )
        }
        composable(
            route = Routes.AI_SETTINGS,
            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
        ) { backStackEntry ->
            val convId = backStackEntry.arguments?.getString("conversationId") ?: ""
            AiSettingsScreen(
                conversationId = convId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.DOCS) {
            DocsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
