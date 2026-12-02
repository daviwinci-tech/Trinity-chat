package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiSettings
import com.example.viewmodel.TrinityViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(
    conversationId: String,
    viewModel: TrinityViewModel,
    onBack: () -> Unit
) {
    val aiSettingsMap by viewModel.aiSettingsMap.collectAsState()
    val currentSettings = aiSettingsMap[conversationId] ?: AiSettings(conversationId)

    var enabled by remember(currentSettings) { mutableStateOf(currentSettings.enabled) }
    var personality by remember(currentSettings) { mutableStateOf(currentSettings.personality) }
    var creativity by remember(currentSettings) { mutableStateOf(currentSettings.creativity) }
    var autoContext by remember(currentSettings) { mutableStateOf(currentSettings.autoContext) }
    var allowSummaries by remember(currentSettings) { mutableStateOf(currentSettings.allowSummaries) }

    val personalities = listOf("Friendly", "Technical", "Creative", "Funny", "Neutral")

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Nastavení AI pro konverzaci") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_settings_back_button")) {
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
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("AI účastník povolen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Reaguje na zmínku @Gemini nebo v přímém AI chatu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("ai_enabled_switch")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Osobnost Gemini AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        personalities.forEach { p ->
                            FilterChip(
                                selected = personality == p,
                                onClick = { personality = p },
                                label = { Text(p) },
                                enabled = enabled,
                                modifier = Modifier.testTag("personality_chip_$p")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Kreativita (Temperature)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${((creativity * 10).roundToInt() / 10f)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = creativity,
                        onValueChange = { creativity = it },
                        valueRange = 0f..1f,
                        enabled = enabled
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatický kontext", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("AI čte posledních 10 zpráv konverzace pro souvislosti", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = autoContext, onCheckedChange = { autoContext = it }, enabled = enabled)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Povolit AI shrnutí", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Umožnit rychlé shrnutí a analýzy zpráv", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = allowSummaries, onCheckedChange = { allowSummaries = it }, enabled = enabled)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        val newSettings = AiSettings(
                            conversationId = conversationId,
                            enabled = enabled,
                            personality = personality,
                            language = currentSettings.language,
                            creativity = creativity,
                            autoContext = autoContext,
                            allowSummaries = allowSummaries
                        )
                        viewModel.updateAiSettings(conversationId, newSettings)
                        onBack()
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_ai_settings_button")
                ) {
                    Text("Uložit AI nastavení", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
