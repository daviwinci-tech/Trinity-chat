package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiSettings
import com.example.viewmodel.TrinityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(
    conversationId: String,
    viewModel: TrinityViewModel,
    onBack: () -> Unit
) {
    val aiSettingsMap by viewModel.aiSettingsMap.collectAsState()
    val currentSettings = aiSettingsMap[conversationId] ?: AiSettings(conversationId)

    var enabled by remember { mutableStateOf(currentSettings.enabled) }
    var personality by remember { mutableStateOf(currentSettings.personality) }
    var autoContext by remember { mutableStateOf(currentSettings.autoContext) }
    var allowSummaries by remember { mutableStateOf(currentSettings.allowSummaries) }

    val personalities = listOf("Neutral", "Friendly", "Technical", "Creative", "Funny")
    var expanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nastavení AI pro konverzaci") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI účastník povolen", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            HorizontalDivider()

            Text("Osobnost AI", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Osobnost: $personality")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    personalities.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p) },
                            onClick = {
                                personality = p
                                expanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatický kontext", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("AI čte historii konverzace pro pochopení souvislostí", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = autoContext, onCheckedChange = { autoContext = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Povolit AI shrnutí", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Umožnit tlačítko Co jsem zmeškal?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = allowSummaries, onCheckedChange = { allowSummaries = it })
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val newSettings = AiSettings(
                        conversationId = conversationId,
                        enabled = enabled,
                        personality = personality,
                        autoContext = autoContext,
                        allowSummaries = allowSummaries
                    )
                    viewModel.updateAiSettings(conversationId, newSettings)
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Uložit AI nastavení")
            }
        }
    }
}
