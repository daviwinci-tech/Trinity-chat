-- Trinity Chat Database Schema for Supabase (aligned with Kotlin DTOs & Edge Function)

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

create table if not exists public.conversation_members (
  conversation_id text references public.conversations(id) on delete cascade,
  user_id uuid references public.profiles(id) on delete cascade,
  role text not null default 'MEMBER' check (role in ('ADMIN', 'MEMBER')),
  joined_at bigint default (extract(epoch from now()) * 1000)::bigint not null,
  primary key (conversation_id, user_id)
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

create index if not exists idx_messages_conversation_created_at
  on public.messages (conversation_id, created_at asc);

alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.ai_settings enable row level security;

create policy "Public profiles are viewable by everyone."
  on public.profiles for select using (true);
create policy "Users can update own profile."
  on public.profiles for update using (auth.uid() = id);
create policy "Users can insert own profile."
  on public.profiles for insert with check (auth.uid() = id);

create policy "Users can view conversations they are member of."
  on public.conversations for select using (
    id in (select conversation_id from public.conversation_members where user_id = auth.uid())
    or created_by = auth.uid()
  );
create policy "Users can create conversations."
  on public.conversations for insert with check (created_by = auth.uid());
create policy "Members can update conversation metadata."
  on public.conversations for update using (
    id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );

create policy "Users can view conversation members."
  on public.conversation_members for select using (
    conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );
create policy "Users can insert conversation members."
  on public.conversation_members for insert with check (
    user_id = auth.uid()
    or conversation_id in (select id from public.conversations where created_by = auth.uid())
  );

create policy "Users can view messages in their conversations."
  on public.messages for select using (
    conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );
create policy "Users can insert own messages in their conversations."
  on public.messages for insert with check (
    sender_id = auth.uid()::text
    and sender_type = 'USER'
    and conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );

create policy "Members can view ai settings."
  on public.ai_settings for select using (
    conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );
create policy "Members can upsert ai settings."
  on public.ai_settings for insert with check (
    conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );
create policy "Members can update ai settings."
  on public.ai_settings for update using (
    conversation_id in (select conversation_id from public.conversation_members where user_id = auth.uid())
  );

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer set search_path = public
as $$
declare
  base_username text;
begin
  base_username := coalesce(
    nullif(new.raw_user_meta_data->>'username', ''),
    regexp_replace(split_part(coalesce(new.email, 'user'), '@', 1), '[^a-zA-Z0-9_]', '', 'g')
  );
  if base_username = '' then
    base_username := 'user';
  end if;

  insert into public.profiles (id, username, display_name, bio, is_online)
  values (
    new.id,
    base_username || '_' || substr(new.id::text, 1, 4),
    coalesce(nullif(new.raw_user_meta_data->>'display_name', ''), split_part(coalesce(new.email, 'Uživatel'), '@', 1)),
    'Ahoj, používám Trinity Chat!',
    true
  )
  on conflict (id) do nothing;

  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute procedure public.handle_new_user();
