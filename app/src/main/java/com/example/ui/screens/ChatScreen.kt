package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiSettings
import com.example.data.model.Message
import com.example.data.model.Profile
import com.example.ui.components.TrinityAvatar
import com.example.viewmodel.TrinityViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversationId: String,
    viewModel: TrinityViewModel,
    onBack: () -> Unit,
    onGroupInfoClick: () -> Unit,
    onAiSettingsClick: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsState()
    val messagesMap by viewModel.messagesMap.collectAsState()
    val profilesMap by viewModel.profilesMap.collectAsState()
    val aiSettingsMap by viewModel.aiSettingsMap.collectAsState()
    val aiTypingConversations by viewModel.aiTypingConversations.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val replyingTo by viewModel.replyingToMessage.collectAsState()

    val conversation = conversations.firstOrNull { it.id == conversationId }
    val messages = messagesMap[conversationId].orEmpty()
    val aiSettings = aiSettingsMap[conversationId] ?: AiSettings(conversationId)
    val isAiTyping = conversationId in aiTypingConversations
    val isGroupChat = conversation?.type == "GROUP"

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var selectedMessageForSheet by remember { mutableStateOf<Message?>(null) }
    var aiActionName by remember { mutableStateOf<String?>(null) }
    var aiActionResult by remember { mutableStateOf<String?>(null) }
    var isAiActionLoading by remember { mutableStateOf(false) }
    var showAiResultDialog by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(conversationId) {
        viewModel.openConversation(conversationId)
    }

    DisposableEffect(conversationId) {
        onDispose {
            viewModel.stopChatSync()
        }
    }

    LaunchedEffect(messages.size, isAiTyping) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1400)
            highlightedMessageId = null
        }
    }

    val messageLookup = remember(messages) { messages.associateBy { it.id } }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrinityAvatar(
                            title = conversation?.title ?: "Chat",
                            avatarUrl = conversation?.avatarUrl,
                            size = 38.dp,
                            isAi = conversation?.type == "DIRECT" && conversation.hasAiParticipant,
                            isGroup = isGroupChat,
                            showAiBadge = conversation?.hasAiParticipant == true && aiSettings.enabled
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = conversation?.title ?: "Chat",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isAiTyping -> "Gemini AI přemýšlí…"
                                    conversation?.hasAiParticipant == true && aiSettings.enabled ->
                                        "Gemini AI aktivní (${aiSettings.personality})"
                                    conversation?.hasAiParticipant == true && !aiSettings.enabled ->
                                        "AI účastník pozastaven"
                                    else -> "Online"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAiTyping) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    IconButton(onClick = onAiSettingsClick, modifier = Modifier.testTag("chat_ai_settings_button")) {
                        Icon(Icons.Default.SmartToy, contentDescription = "AI Nastavení")
                    }
                    if (isGroupChat) {
                        IconButton(onClick = onGroupInfoClick, modifier = Modifier.testTag("chat_group_info_button")) {
                            Icon(Icons.Default.Info, contentDescription = "Informace o skupině")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                    ) {
                        AnimatedVisibility(
                            visible = isAiTyping,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "Gemini AI přemýšlí…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = replyingTo != null,
                            enter = fadeIn() + expandVertically(spring()),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            replyingTo?.let { target ->
                                val targetAuthor = resolveAuthorName(target, currentUser?.id, profilesMap)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("reply_preview_bar")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(34.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(2.dp)
                                                )
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Odpověď pro $targetAuthor",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = target.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.setReplyingTo(null) },
                                            modifier = Modifier.testTag("cancel_reply_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Zrušit odpověď")
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (!textInput.contains("@Gemini", ignoreCase = true)) {
                                        textInput = if (textInput.isBlank()) "@Gemini " else "$textInput @Gemini "
                                    }
                                },
                                enabled = aiSettings.enabled,
                                modifier = Modifier.testTag("mention_gemini_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Zmínit Gemini AI",
                                    tint = if (aiSettings.enabled) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    }
                                )
                            }

                            OutlinedTextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                placeholder = {
                                    Text(
                                        if (aiSettings.enabled) "Napište zprávu nebo @Gemini…" else "Napište zprávu…",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                                    .testTag("chat_message_input"),
                                maxLines = 4,
                                shape = RoundedCornerShape(24.dp)
                            )

                            Spacer(modifier = Modifier.width(4.dp))

                            FilledIconButton(
                                onClick = {
                                    if (textInput.isNotBlank()) {
                                        viewModel.sendMessage(conversationId, textInput)
                                        textInput = ""
                                    }
                                },
                                enabled = textInput.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("send_message_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Odeslat")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Zatím žádné zprávy", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Napište první zprávu nebo oslovte @Gemini",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("chat_messages_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                        val isMe = msg.senderId == currentUser?.id && msg.senderType == "USER"
                        val isAi = msg.senderType == "AI"
                        val previousMsg = messages.getOrNull(index - 1)
                        val showAuthorHeader = !isMe && !isAi && (
                            isGroupChat || previousMsg?.senderId != msg.senderId
                            ) && previousMsg?.senderId != msg.senderId

                        val quotedMessage = msg.replyTo?.let { messageLookup[it] }
                        val senderProfile = profilesMap[msg.senderId]
                        val senderName = resolveAuthorName(msg, currentUser?.id, profilesMap)

                        MessageBubble(
                            message = msg,
                            isMe = isMe,
                            isGroupChat = isGroupChat,
                            showAuthorHeader = showAuthorHeader,
                            senderName = senderName,
                            senderProfile = senderProfile,
                            quotedMessage = quotedMessage,
                            quotedAuthorName = quotedMessage?.let {
                                resolveAuthorName(it, currentUser?.id, profilesMap)
                            },
                            isHighlighted = highlightedMessageId == msg.id,
                            timeStr = dateFormat.format(Date(msg.createdAt)),
                            onQuoteClick = { targetId ->
                                val targetIndex = messages.indexOfFirst { it.id == targetId }
                                if (targetIndex >= 0) {
                                    highlightedMessageId = targetId
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(targetIndex)
                                    }
                                }
                            },
                            onLongClick = {
                                selectedMessageForSheet = msg
                            }
                        )
                    }
                }
            }
        }

        if (selectedMessageForSheet != null) {
            val targetMsg = selectedMessageForSheet!!
            val targetAuthor = resolveAuthorName(targetMsg, currentUser?.id, profilesMap)
            ModalBottomSheet(
                onDismissRequest = { selectedMessageForSheet = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = targetAuthor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "„${targetMsg.content}“",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider()

                    ListItem(
                        headlineContent = { Text("Odpovědět na zprávu", fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                viewModel.setReplyingTo(targetMsg)
                                selectedMessageForSheet = null
                            }
                            .testTag("action_reply_message")
                    )

                    Text(
                        text = "Gemini AI akce",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )

                    listOf("Vysvětlit", "Shrnout", "Přeložit", "Navrhnout odpověď").forEach { action ->
                        ListItem(
                            headlineContent = { Text(action) },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            },
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    val content = targetMsg.content
                                    selectedMessageForSheet = null
                                    aiActionName = action
                                    aiActionResult = null
                                    isAiActionLoading = true
                                    showAiResultDialog = true
                                    viewModel.executeAiAction(conversationId, action, content) { result ->
                                        aiActionResult = result
                                        isAiActionLoading = false
                                    }
                                }
                                .testTag("ai_action_$action")
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        if (showAiResultDialog) {
            AlertDialog(
                onDismissRequest = { showAiResultDialog = false },
                icon = {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                },
                title = { Text("Gemini AI • ${aiActionName ?: "Výsledek"}") },
                text = {
                    if (isAiActionLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                            Text("Analyzuji zprávu…")
                        }
                    } else {
                        Text(aiActionResult ?: "")
                    }
                },
                confirmButton = {
                    if (!isAiActionLoading && aiActionName == "Navrhnout odpověď" && !aiActionResult.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                textInput = aiActionResult ?: ""
                                showAiResultDialog = false
                            }
                        ) {
                            Text("Vložit do zprávy")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAiResultDialog = false }) {
                        Text("Zavřít")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: Message,
    isMe: Boolean,
    isGroupChat: Boolean,
    showAuthorHeader: Boolean,
    senderName: String,
    senderProfile: Profile?,
    quotedMessage: Message?,
    quotedAuthorName: String?,
    isHighlighted: Boolean,
    timeStr: String,
    onQuoteClick: (String) -> Unit,
    onLongClick: () -> Unit
) {
    val isAi = message.senderType == "AI"
    val baseContainerColor = when {
        isAi -> MaterialTheme.colorScheme.tertiaryContainer
        isMe -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            baseContainerColor
        },
        label = "highlight"
    )
    val contentColor = when {
        isAi -> MaterialTheme.colorScheme.onTertiaryContainer
        isMe -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val bubbleShape = when {
        isAi -> RoundedCornerShape(18.dp)
        isMe -> RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
        else -> RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    val authorAccent = remember(message.senderId) {
        senderAccentColor(message.senderId)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_bubble_${message.id}"),
        horizontalArrangement = when {
            isAi -> Arrangement.Center
            isMe -> Arrangement.End
            else -> Arrangement.Start
        },
        verticalAlignment = Alignment.Bottom
    ) {
        if (isGroupChat && !isMe && !isAi) {
            if (showAuthorHeader) {
                TrinityAvatar(
                    title = senderName,
                    avatarUrl = senderProfile?.avatarUrl,
                    size = 30.dp,
                    isOnline = senderProfile?.isOnline == true
                )
            } else {
                Spacer(modifier = Modifier.width(30.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = when {
                isAi -> Alignment.CenterHorizontally
                isMe -> Alignment.End
                else -> Alignment.Start
            }
        ) {
            if (isAi) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Gemini AI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            } else if (showAuthorHeader) {
                Text(
                    text = senderName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = authorAccent,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }

            Surface(
                shape = bubbleShape,
                color = containerColor,
                tonalElevation = if (isAi) 2.dp else 0.dp,
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLongClick
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                    if (message.replyTo != null) {
                        Surface(
                            color = contentColor.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = quotedMessage != null) {
                                    quotedMessage?.let { onQuoteClick(it.id) }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .background(
                                            if (isAi) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = quotedAuthorName ?: "Citovaná zpráva",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAi) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = quotedMessage?.content ?: "Zpráva není dostupná",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor.copy(alpha = 0.8f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.72f)
                        )
                        if (isMe) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "Odesláno",
                                modifier = Modifier.size(13.dp),
                                tint = contentColor.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveAuthorName(
    message: Message,
    currentUserId: String?,
    profilesMap: Map<String, Profile>
): String {
    if (message.senderType == "AI") return "Gemini AI"
    if (message.senderId == currentUserId) return "Vy"
    return profilesMap[message.senderId]?.displayName ?: "Člen týmu"
}

private fun senderAccentColor(senderId: String): Color {
    val palette = listOf(
        Color(0xFF00838F),
        Color(0xFFD97706),
        Color(0xFF059669),
        Color(0xFFDB2777),
        Color(0xFF2563EB)
    )
    val idx = (senderId.hashCode().absoluteValue) % palette.size
    return palette[idx]
}
