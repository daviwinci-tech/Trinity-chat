package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocsScreen(
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trinity Chat – Dokumentace & Backend") },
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
                .verticalScroll(scrollState)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DocSection(
                title = "1. Struktura projektu",
                content = """
                    - ui/screens/: Obrazovky (Splash, Login, Register, Conversations, Chat, GroupInfo, Profile, Settings, AiSettings, Docs)
                    - ui/navigation/: Navigační graf a rotování rout
                    - viewmodel/: TrinityViewModel pro správu stavů a reaktivní toky
                    - data/repository/: TrinityRepository pro komunikaci se Supabase a Gemini
                    - data/model/: DATOVÉ modely (Profile, Conversation, Message, AiSettings)
                """.trimIndent()
            )

            DocSection(
                title = "2. Supabase SQL schéma",
                content = """
create table profiles (
    id uuid primary key references auth.users(id),
    username text unique not null,
    display_name text not null,
    avatar_url text,
    bio text,
    last_seen bigint,
    created_at bigint default extract(epoch from now()) * 1000
);

create table conversations (
    id uuid primary key default gen_random_uuid(),
    type text not null check (type in ('DIRECT', 'GROUP')),
    title text not null,
    avatar_url text,
    created_by uuid references profiles(id),
    created_at bigint default extract(epoch from now()) * 1000
);

create table conversation_members (
    conversation_id uuid references conversations(id) on delete cascade,
    user_id uuid references profiles(id) on delete cascade,
    role text not null check (role in ('ADMIN', 'MEMBER')),
    joined_at bigint default extract(epoch from now()) * 1000,
    primary key (conversation_id, user_id)
);

create table messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid references conversations(id) on delete cascade,
    sender_id uuid references profiles(id),
    sender_type text not null check (sender_type in ('USER', 'AI', 'SYSTEM')),
    content text not null,
    reply_to uuid references messages(id),
    edited_at bigint,
    created_at bigint default extract(epoch from now()) * 1000
);

create table ai_settings (
    conversation_id uuid primary key references conversations(id) on delete cascade,
    enabled boolean default true,
    personality text default 'Friendly',
    language text default 'Czech',
    creativity float default 0.7,
    auto_context boolean default true,
    allow_summaries boolean default true
);
                """.trimIndent()
            )

            DocSection(
                title = "3. RLS Policies (Row Level Security)",
                content = """
alter table profiles enable row level security;
alter table conversations enable row level security;
alter table conversation_members enable row level security;
alter table messages enable row level security;
alter table ai_settings enable row level security;

-- Uživatel může číst konverzace, jejichž je členem
create policy "Member can view conversations" on conversations
    for select using (
        id in (select conversation_id from conversation_members where user_id = auth.uid())
    );

-- Uživatel může číst zprávy pouze z těchto konverzací
create policy "Member can view messages" on messages
    for select using (
        conversation_id in (select conversation_id from conversation_members where user_id = auth.uid())
    );

-- Uživatel nemůže posílat zprávy za jiného uživatele ani manuálně vytvořit AI zprávu
create policy "User can insert messages as self" on messages
    for insert with check (
        sender_id = auth.uid() and sender_type = 'USER'
    );
                """.trimIndent()
            )

            DocSection(
                title = "4. Supabase Edge Function pro Gemini (/functions/v1/gemini-chat)",
                content = """
import { serve } from "https://deno.land/std@0.168.0/http/server.ts"
import { createClient } from "https://esm.sh/@supabase/supabase-js@2"

serve(async (req) => {
  try {
    const { conversationId, userMessage } = await req.json()
    
    // 1. Ověření tokenu
    const authHeader = req.headers.get('Authorization')!
    const supabase = createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_ANON_KEY')!, { global: { headers: { Authorization: authHeader } } })
    
    const { data: { user }, error: authError } = await supabase.auth.getUser()
    if (authError || !user) return new Response('Unauthorized', { status: 401 })

    // 2. Ověření členství v konverzaci
    const { data: member } = await supabase
      .from('conversation_members')
      .select('*')
      .eq('conversation_id', conversationId)
      .eq('user_id', user.id)
      .single()
      
    if (!member) return new Response('Forbidden', { status: 403 })

    // 3. Volání Gemini API serverově (klíč nikdy neopustí server)
    const geminiKey = Deno.env.get('GEMINI_API_KEY')
    const response = await fetch('https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=' + geminiKey, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ contents: [{ parts: [{ text: userMessage }] }] })
    })
    
    const aiData = await response.json()
    const aiText = aiData.candidates[0].content.parts[0].text

    // 4. Uložení AI odpovědi do messages
    await supabase.from('messages').insert({
      conversation_id: conversationId,
      sender_id: user.id, // nebo systémový AI UUID
      sender_type: 'AI',
      content: aiText
    })

    return new Response(JSON.stringify({ success: true, aiResponse: aiText }), { headers: { 'Content-Type': 'application/json' } })
  } catch (err) {
    return new Response(JSON.stringify({ error: err.message }), { status: 500 })
  }
})
                """.trimIndent()
            )

            DocSection(
                title = "5. Postup konfigurace Supabase & Gemini API",
                content = """
1. Vytvořte projekt na supabase.com.
2. Spusťte SQL skripty uvedené v sekci 2 a 3 v SQL Editoru.
3. Nasdílejte Supabase Edge Function pomocí Supabase CLI (`supabase functions deploy gemini-chat`).
4. V panelu Secrets v AI Studio / .env nastavte `GEMINI_API_KEY` a Supabase klíče.
                """.trimIndent()
            )

            DocSection(
                title = "6. Secrets & APK sestavení",
                content = """
- Pro produkci i vývoj využívejte .env soubor a Secrets panel.
- Pro sestavení APK spusťte v terminálu `gradle assembleDebug`.
                """.trimIndent()
            )
        }
    }
}

@Composable
fun DocSection(title: String, content: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(content, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
