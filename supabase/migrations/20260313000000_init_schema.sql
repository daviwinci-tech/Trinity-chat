-- Trinity Chat Database Schema for Supabase

create table if not exists public.profiles (
  id uuid references auth.users on delete cascade primary key,
  username text unique not null,
  display_name text not null,
  avatar_url text,
  bio text,
  is_online boolean default true,
  created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

create table if not exists public.conversations (
  id text primary key,
  title text not null,
  type text not null check (type in ('DIRECT', 'GROUP')),
  avatar_url text,
  last_message_text text,
  last_message_time bigint,
  unread_count integer default 0,
  has_ai_assistant boolean default false,
  admin_id uuid references public.profiles(id),
  members_count integer default 2,
  created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

create table if not exists public.conversation_members (
  conversation_id text references public.conversations(id) on delete cascade,
  user_id uuid references public.profiles(id) on delete cascade,
  role text default 'member',
  joined_at timestamp with time zone default timezone('utc'::text, now()) not null,
  primary key (conversation_id, user_id)
);

create table if not exists public.messages (
  id text primary key,
  conversation_id text references public.conversations(id) on delete cascade not null,
  sender_id text not null,
  sender_type text not null check (sender_type in ('USER', 'AI', 'SYSTEM')),
  content text not null,
  reply_to text,
  created_at bigint not null,
  status text default 'SENT'
);

create table if not exists public.ai_settings (
  conversation_id text references public.conversations(id) on delete cascade primary key,
  mode text default 'BALANCED',
  system_prompt text,
  temperature real default 0.7,
  max_tokens integer default 1024
);

alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.ai_settings enable row level security;

create policy "Public profiles are viewable by everyone." on public.profiles for select using (true);
create policy "Users can update own profile." on public.profiles for update using (auth.uid() = id);
create policy "Users can insert own profile." on public.profiles for insert with check (auth.uid() = id);

create policy "Users can view conversations they are member of." on public.conversations for select using (
  id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  or has_ai_assistant = true
);
create policy "Users can create conversations." on public.conversations for insert with check (true);

create policy "Users can view conversation members." on public.conversation_members for select using (
  conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
);
create policy "Users can insert conversation members." on public.conversation_members for insert with check (true);

create policy "Users can view messages in their conversations." on public.messages for select using (
  conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
);
create policy "Users can insert messages in their conversations." on public.messages for insert with check (
  conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
);

create policy "Users can view ai settings." on public.ai_settings for select using (true);
create policy "Users can update ai settings." on public.ai_settings for update using (true);
create policy "Users can insert ai settings." on public.ai_settings for insert with check (true);
