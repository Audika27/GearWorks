-- Migration: Leaderboard & Global Chat for GearWorks (Tahap 2)
begin;

create table if not exists public.leaderboard (
    player_id uuid primary key references auth.users(id) on delete cascade,
    player_name text not null check (char_length(player_name) <= 24),
    level int not null check (level >= 1),
    total_atk int not null default 5,
    total_def int not null default 2,
    hp int not null default 100,
    coins bigint not null default 0,
    equipped_weapon text not null default 'wooden_sword',
    equipped_armor text not null default 'armor_kayu',
    updated_at timestamptz not null default now()
);

alter table public.leaderboard enable row level security;
grant select on public.leaderboard to public, anon, authenticated;
grant insert, update on public.leaderboard to authenticated;

create policy "anyone can view leaderboard"
    on public.leaderboard for select to public, anon, authenticated
    using (true);

create policy "players update own leaderboard entry"
    on public.leaderboard for all to authenticated
    using ((select auth.uid()) = player_id)
    with check ((select auth.uid()) = player_id);

create table if not exists public.chat_messages (
    id bigint generated always as identity primary key,
    sender_id uuid references auth.users(id) on delete set null,
    sender_name text not null check (char_length(sender_name) <= 24),
    sender_level int not null default 1,
    message text not null check (char_length(message) <= 160),
    created_at timestamptz not null default now()
);

alter table public.chat_messages enable row level security;
grant select on public.chat_messages to public, anon, authenticated;
grant insert on public.chat_messages to authenticated;

create policy "anyone can read chat messages"
    on public.chat_messages for select to public, anon, authenticated
    using (true);

create policy "authenticated players can post chat"
    on public.chat_messages for insert to authenticated
    with check ((select auth.uid()) = sender_id or sender_id is null);

commit;
