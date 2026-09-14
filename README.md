<p align="center">
  <img src="docs/screenshot.png" alt="Trinity Chat Screenshot" width="280" style="border-radius: 28px; box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45);"/>
</p>

<p align="center">
  <b>Trinity Chat</b> &bull; Moderní Android messaging s Gemini AI jako aktivním účastníkem konverzace
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green.svg" alt="Platform"/>
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF.svg" alt="Kotlin"/>
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg" alt="Jetpack Compose"/>
  <img src="https://img.shields.io/badge/Design-Material%203-6750A4.svg" alt="Material 3"/>
  <img src="https://img.shields.io/badge/AI-Gemini%20API-EA4335.svg" alt="Gemini AI"/>
  <img src="https://img.shields.io/badge/Backend-Supabase-3ECF8E.svg" alt="Supabase"/>
</p>

<p align="center">
  <b>Autor:</b> <a href="https://david.windsedl.cz">David Windšedl</a> (<a href="https://david.windsedl.cz">david.windsedl.cz</a>)
</p>

---

# Trinity Chat 🚀🤖

Moderní Android chatovací aplikace postavená na **Kotlinu**, **Jetpack Compose** a **Material Design 3**, která propojuje klasickou peer-to-peer komunikaci s pokročilým multimodálním AI asistentem **Gemini** jako plnohodnotným účastníkem konverzace.

Trinity Chat není jen vizuální prototyp – jde o robustní základ produkční aplikace s architekturou připravenou pro reálné nasazení s backendem **Supabase** a zabezpečenými **Supabase Edge Functions** pro volání Gemini API.

---

## ✨ Hlavní funkce

### 1. Hybridní konverzace (Člověk ↔ Člověk + AI)
* **AI jako člen týmu**: Gemini není oddělený chatbot, ale může být součástí soukromých i skupinových konverzací (např. diskuze David + Pavel + Gemini).
* **Způsoby aktivace AI**:
  * Zmínka `@Gemini` v textu zprávy
  * Tlačítko „Zeptat se AI“ v chatu
  * Automatický kontextový režim sledující aktivní konverzaci
* **Kontextové okno a shrnutí**: AI dostává relevantní historii, aniž by se posílal neomezený objem dat.

### 2. Pokročilé AI funkce (Dlouhý stisk zprávy)
Po podržení prstu na libovolné zprávě se otevře nabídka akcí:
* 💡 **Vysvětlit** – detailní rozebrání textu
* 📋 **Shrnout** – rychlý souhrn diskuze
* 🌐 **Přeložit** – překlad do zvoleného jazyka
* ✍️ **Navrhnout odpověď** – generování ideální reakce

### 3. Komplexní messaging & Supabase Backend
* **Autentarizace**: Registrace a přihlášení přes e-mail a heslo (Supabase Auth).
* **Živá komunikace**: Supabase Realtime pro okamžité doručování zpráv.
* **Soukromé i skupinové chaty**: Zakládání skupin, správa členů, admin práva.
* **Storage**: Podpora pro profilové fotografie a přílohy v Supabase Storage.
* **Bezpečnost**: Row Level Security (RLS) policies zajišťující, že uživatel čte pouze své konverzace.

### 4. UI / UX & Design
* **Material Design 3**: Moderní, čisté rozhraní inspirované špičkovými messaging aplikacemi (Telegram, Discord, WhatsApp).
* **Dark Mode**: Plná podpora světelného, tmavého a systémového režimu.
* **Interaktivní demo data**: Aplikace obsahuje předpřipravené uživatele (David, Pavel, Gemini AI) a ukázkovou skupinu „Vývoj projektu“ pro okamžité vyzkoušení.

---

## 🛠️ Využité technologie

* **Jazyk**: Kotlin (100% nativní vývoj)
* **UI Framework**: Jetpack Compose, Material Design 3 (Dynamic Color)
* **Architektura & Stav**: MVVM, Kotlin Coroutines, StateFlow, State Hoisting
* **Navigace**: Navigation Compose (Type-safe routing)
* **Backend & Databáze**: Supabase (PostgreSQL, Supabase Auth, Row Level Security, Supabase Storage, Realtime)
* **Umělá inteligence**: Google Gemini API (volané přes zabezpečené Supabase Edge Functions / Deno)
* **Testování**: Robolectric, Roborazzi (lokální JVM a screenshot testování)
* **Zobrazení obrázků**: Coil Compose

---

## 🏗️ Architektura projektu

```text
com.example/
├── data/
│   ├── model/Models.kt            # Datové modely (Profile, Conversation, Message, AiSettings)
│   └── repository/TrinityRepository.kt # Repozitář pro Supabase auth, DB a Gemini Edge Function
├── viewmodel/
│   └── TrinityViewModel.kt        # Reaktivní správce stavu (StateFlow)
└── ui/
    ├── navigation/NavGraph.kt     # Typová navigace Jetpack Compose
    └── screens/                   # Obrazovky (Splash, Login, Register, Conversations, Chat, GroupInfo, Profile, Settings, AiSettings, Docs)
```

---

## 🗄️ Supabase databázové schéma

Pro zprovoznění backendu spusťte v SQL Editoru vašeho Supabase projektu následující skript:

```sql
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
```

---

## 🔒 Row Level Security (RLS Policies)

Zajistěte bezpečnost dat pomocí RLS politik:

```sql
alter table profiles enable row level security;
alter table conversations enable row level security;
alter table conversation_members enable row level security;
alter table messages enable row level security;
alter table ai_settings enable row level security;

-- Uživatel může číst pouze konverzace, jejichž je členem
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
```

---

## ⚡ Supabase Edge Function pro Gemini

Gemini API klíč **nikdy není uložen v klientské aplikaci**. Veškerá komunikace s AI probíhá přes zabezpečenou Supabase Edge Function (`/functions/v1/gemini-chat`):

```typescript
import { serve } from "https://deno.land/std@0.168.0/http/server.ts"
import { createClient } from "https://esm.sh/@supabase/supabase-js@2"

serve(async (req) => {
  try {
    const { conversationId, userMessage } = await req.json()
    
    const authHeader = req.headers.get('Authorization')!
    const supabase = createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_ANON_KEY')!, { global: { headers: { Authorization: authHeader } } })
    
    const { data: { user }, error: authError } = await supabase.auth.getUser()
    if (authError || !user) return new Response('Unauthorized', { status: 401 })

    const { data: member } = await supabase
      .from('conversation_members')
      .select('*')
      .eq('conversation_id', conversationId)
      .eq('user_id', user.id)
      .single()
      
    if (!member) return new Response('Forbidden', { status: 403 })

    const geminiKey = Deno.env.get('GEMINI_API_KEY')
    const response = await fetch('https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=' + geminiKey, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ contents: [{ parts: [{ text: userMessage }] }] })
    })
    
    const aiData = await response.json()
    const aiText = aiData.candidates[0].content.parts[0].text

    await supabase.from('messages').insert({
      conversation_id: conversationId,
      sender_id: user.id,
      sender_type: 'AI',
      content: aiText
    })

    return new Response(JSON.stringify({ success: true, aiResponse: aiText }), { headers: { 'Content-Type': 'application/json' } })
  } catch (err) {
    return new Response(JSON.stringify({ error: err.message }), { status: 500 })
  }
})
```

---

## 🛠️ Postup konfigurace & nasazení

1. **Supabase Projekt**:
   * Založte projekt na [supabase.com](https://supabase.com).
   * V SQL Editoru spusťte tabulkové schéma a RLS politiky.
2. **Edge Function**:
   * Nainstalujte Supabase CLI a nasdílejte funkci `gemini-chat` (`supabase functions deploy gemini-chat`).
3. **Secrets**:
   * V Supabase Dashboardu nastavte tajemství:
     * `GEMINI_API_KEY` (váš klíč z Google AI Studio)
     * `SUPABASE_URL` a `SUPABASE_ANON_KEY`

---

## 📦 Sestavení APK

Pro sestavení ladicí (debug) verze aplikace spusťte v kořenovém adresáři projektu:

```bash
gradle assembleDebug
```

Výsledný soubor APK naleznete v cestě:
`app/build/outputs/apk/debug/app-debug.apk`

---

## ✅ Otestování aplikace (Checklist)
- [ ] Spuštění aplikace a zobrazení SplashScreenu.
- [ ] Přihlášení / registrace uživatele.
- [ ] Otevření skupinového chatu „Vývoj projektu“ (David + Pavel + Gemini).
- [ ] Zadání zprávy obsahující `@Gemini` a ověření AI odpovědi.
- [ ] Vyzkoušení dlouhého stisku zprávy a volání akcí (*Vysvětlit*, *Shrnout*, *Přeložit*).
- [ ] Úprava AI osobnosti v sekci AI Settings.
- [ ] Prohlédnutí kompletní dokumentace a SQL přímo v aplikaci přes záložku Docs.
