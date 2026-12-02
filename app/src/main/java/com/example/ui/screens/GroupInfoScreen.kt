package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.TrinityAvatar
import com.example.viewmodel.TrinityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    conversationId: String,
    viewModel: TrinityViewModel,
    onBack: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsState()
    val membersMap by viewModel.membersMap.collectAsState()
    val profilesMap by viewModel.profilesMap.collectAsState()

    val conversation = conversations.firstOrNull { it.id == conversationId }
    val members = membersMap[conversationId].orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Informace o skupině") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("group_info_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TrinityAvatar(
                    title = conversation?.title ?: "Skupina",
                    avatarUrl = conversation?.avatarUrl,
                    size = 92.dp,
                    isGroup = true,
                    showAiBadge = conversation?.hasAiParticipant == true
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = conversation?.title ?: "Skupina",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (conversation?.hasAiParticipant == true) {
                        "Gemini AI je aktivním členem • ${members.size} účastníků"
                    } else {
                        "Standardní skupina • ${members.size} účastníků"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Členové konverzace",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(members, key = { "${it.conversationId}_${it.userId}" }) { member ->
                        val profile = profilesMap[member.userId]
                        val isAi = member.userId == "user_gemini"
                        val displayName = profile?.displayName ?: if (isAi) "Gemini AI" else member.userId
                        val subtitle = profile?.bio ?: if (isAi) "Multimodální AI účastník" else "@${profile?.username ?: member.userId}"

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            ListItem(
                                headlineContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(displayName, fontWeight = FontWeight.SemiBold)
                                        if (member.role.equals("ADMIN", ignoreCase = true)) {
                                            AssistChip(
                                                onClick = {},
                                                label = { Text("Správce", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                },
                                supportingContent = { Text(subtitle) },
                                leadingContent = {
                                    TrinityAvatar(
                                        title = displayName,
                                        avatarUrl = profile?.avatarUrl,
                                        size = 44.dp,
                                        isAi = isAi,
                                        isOnline = profile?.isOnline == true
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
