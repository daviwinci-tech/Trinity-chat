package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocsScreen(
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Trinity Chat – Dokumentace & SQL") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("docs_back_button")) {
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
                    .verticalScroll(scrollState)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DocSection(
                    title = "1. Architektura aplikace",
                    isCode = false,
                    content = """
                        • ui/screens/: Obrazovky Material 3 včetně citací zpráv (Reply-to) a skupinových autorů
                        • ui/components/: Sdílené komponenty (TrinityAvatar)
                        • viewmodel/: TrinityViewModel (StateFlow, DataStore motiv, synchronizace chatu)
                        • data/repository/: TrinityRepository (Supabase REST + Edge Function + chytrý Demo Engine)
                        • data/model/: Kotlin DTO modely mapované přes Moshi @Json na snake_case sloupce
                    """.trimIndent()
                )

                DocSection(
                    title = "2. Sjednocené Supabase SQL schéma",
                    isCode = true,
                    content = """
create table if not exists public.profiles (
  id uuid references auth.users on delete cascade primary key,
  username text unique not null,
  display_name text not null,
  avatar_url text,
  bio text,
  last_seen bigint default (extract(epoch from now()) * 1000)::bigint,
  is_online boolean default true,
  created_at bigint default (extract(epoch from now()) * 1000)::bigint not null
);

create table if not exists public.conversations (
  id text primary key,
  type text not null check (type in ('DIRECT', 'GROUP')),
  title text not null,
  avatar_url text,
  created_by uuid references public.profiles(id),
  created_at bigint default (extract(epoch from now()) * 1000)::bigint not null,
  last_message_text text,
  last_message_time bigint default (extract(epoch from now()) * 1000)::bigint,
  unread_count integer default 0,
  has_ai_assistant boolean default true
);

create table if not exists public.messages (
  id text primary key,
  conversation_id text references public.conversations(id) on delete cascade not null,
  sender_id text not null,
  sender_type text not null check (sender_type in ('USER', 'AI', 'SYSTEM')),
  content text not null,
  reply_to text references public.messages(id) on delete set null,
  edited_at bigint,
  created_at bigint default (extract(epoch from now()) * 1000)::bigint not null,
  status text default 'SENT'
);

create table if not exists public.ai_settings (
  conversation_id text references public.conversations(id) on delete cascade primary key,
  enabled boolean default true,
  personality text default 'Friendly',
  language text default 'Czech',
  creativity real default 0.7,
  auto_context boolean default true,
  allow_summaries boolean default true
);
                    """.trimIndent()
                )

                DocSection(
                    title = "3. Edge Function (/functions/v1/gemini-chat)",
                    isCode = false,
                    content = """
                        • Ověří uživatele přes JWT token a členství v tabulce conversation_members.
                        • Načte ai_settings (osobnost, jazyk, teplota, auto_context) a posledních 10 zpráv.
                        • Zavolá Gemini API (gemini-2.5-flash) s tajným klíčem uloženým pouze na serveru.
                        • Pro akce na zprávu (Vysvětlit, Shrnout, Přeložit, Navrhnout odpověď) vrátí výsledek jen uživateli; při konverzační odpovědi uloží zprávu AI přes service role klienta.
                    """.trimIndent()
                )
            }
        }
    }
}

@Composable
fun DocSection(
    title: String,
    isCode: Boolean,
    content: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = content,
                style = if (isCode) {
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = MonoFontFamily,
                        lineHeight = 18.sp
                    )
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
