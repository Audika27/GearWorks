-- =========================================================================
-- Migration: Realtime Presence, Admin Roles & Real Player Sync for GearWorks
-- Versi: 202611050004
-- =========================================================================

begin;

-- =========================================================================
-- 1. TABEL ADMIN USERS & ROLE SEPARATION
-- =========================================================================
create table if not exists public.admin_users (
    email text primary key,
    role text not null default 'admin',
    created_at timestamptz not null default now()
);

alter table public.admin_users enable row level security;
grant select on public.admin_users to public, anon, authenticated;

drop policy if exists "anyone can read admin list" on public.admin_users;
create policy "anyone can read admin list"
    on public.admin_users for select to public, anon, authenticated
    using (true);

-- Masukkan email audika.tr5@gmail.com sebagai ADMIN
insert into public.admin_users (email, role)
values ('audika.tr5@gmail.com', 'admin')
on conflict (email) do nothing;

-- Function untuk cek apakah player adalah admin
create or replace function public.is_admin(p_user_id uuid)
returns boolean
language sql
security definer
set search_path = ''
as $$
    select exists (
        select 1 
        from auth.users u
        join public.admin_users a on lower(u.email) = lower(a.email)
        where u.id = p_user_id
    );
$$;

-- Tambahkan kolom role ke tabel leaderboard, chat_messages, player_profiles
alter table public.leaderboard add column if not exists role text not null default 'player';
alter table public.chat_messages add column if not exists role text not null default 'player';
alter table public.player_profiles add column if not exists role text not null default 'player';


-- =========================================================================
-- 2. TABEL ACTIVE PLAYERS (REALTIME ONLINE PRESENCE)
-- =========================================================================
create table if not exists public.active_players (
    player_id uuid primary key references auth.users(id) on delete cascade,
    player_name text not null check (char_length(player_name) <= 24),
    role text not null default 'player',
    level int not null default 1,
    current_zone text not null default 'FOREST',
    last_heartbeat timestamptz not null default now()
);

alter table public.active_players enable row level security;
grant select on public.active_players to public, anon, authenticated;
grant insert, update, delete on public.active_players to authenticated;

drop policy if exists "anyone can view online players" on public.active_players;
create policy "anyone can view online players"
    on public.active_players for select to public, anon, authenticated
    using (true);

drop policy if exists "players update own presence" on public.active_players;
create policy "players update own presence"
    on public.active_players for all to authenticated
    using ((select auth.uid()) = player_id)
    with check ((select auth.uid()) = player_id);

create index if not exists idx_active_players_heartbeat 
    on public.active_players (last_heartbeat desc);

-- Realtime publication untuk active_players
do $$
begin
    if not exists (
        select 1 from pg_publication_tables 
        where pubname = 'supabase_realtime' and tablename = 'active_players'
    ) then
        alter publication supabase_realtime add table public.active_players;
    end if;
end;
$$;


-- =========================================================================
-- 3. CHAT ROLE RESOLVER TRIGGER (ADMIN BADGE OTOMATIS)
-- =========================================================================
create or replace function public.set_chat_sender_role()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if new.sender_id is not null and public.is_admin(new.sender_id) then
        new.role := 'admin';
    else
        new.role := 'player';
    end if;
    return new;
end;
$$;

drop trigger if exists trg_set_chat_sender_role on public.chat_messages;
create trigger trg_set_chat_sender_role
    before insert on public.chat_messages
    for each row
    execute function public.set_chat_sender_role();


-- =========================================================================
-- 4. UPDATE SYNC TRIGGER UNTUK ROLE ADMIN DI LEADERBOARD
-- =========================================================================
create or replace function public.sync_leaderboard_from_save()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    p_stats jsonb;
    p_name text;
    p_level int;
    p_atk int;
    p_def int;
    p_hp int;
    p_coins bigint;
    p_weapon text;
    p_armor text;
    p_role text;
begin
    p_stats := new.snapshot->'stats';
    if p_stats is null then
        return new;
    end if;

    p_level := coalesce((p_stats->>'level')::int, 1);
    p_atk := coalesce((p_stats->>'atk')::int, 5);
    p_def := coalesce((p_stats->>'def')::int, 2);
    p_hp := coalesce((p_stats->>'hp')::int, 100);
    p_coins := coalesce((p_stats->>'coins')::bigint, 0);

    -- Tentukan role: cek apakah admin
    if public.is_admin(new.player_id) then
        p_role := 'admin';
    else
        p_role := 'player';
    end if;

    p_name := coalesce(
        nullif(trim(new.snapshot->>'playerName'), ''),
        (select raw_user_meta_data->>'full_name' from auth.users where id = new.player_id),
        (select split_part(email, '@', 1) from auth.users where id = new.player_id),
        'Blacksmith_' || substring(new.player_id::text from 1 for 4)
    );
    p_name := substring(p_name from 1 for 24);

    p_weapon := coalesce(new.snapshot->'equipment'->'WEAPON'->0->>'name', 'Wooden Sword');
    p_armor := coalesce(new.snapshot->'equipment'->'ARMOR'->0->>'name', 'Wooden Armor');

    insert into public.leaderboard (
        player_id, player_name, level, total_atk, total_def, hp, coins,
        equipped_weapon, equipped_armor, role, updated_at
    )
    values (
        new.player_id, p_name, p_level, p_atk, p_def, p_hp, p_coins,
        p_weapon, p_armor, p_role, now()
    )
    on conflict (player_id) do update set
        player_name = excluded.player_name,
        level = excluded.level,
        total_atk = excluded.total_atk,
        total_def = excluded.total_def,
        hp = excluded.hp,
        coins = excluded.coins,
        equipped_weapon = excluded.equipped_weapon,
        equipped_armor = excluded.equipped_armor,
        role = excluded.role,
        updated_at = now();

    return new;
end;
$$;


-- =========================================================================
-- 5. SINKRONISASI AWAL PEMAIN ASLI DARI AUTH.USERS & SAVE
-- =========================================================================
-- Sinkronkan save audika.tr5@gmail.com ke leaderboard
insert into public.leaderboard (
    player_id, player_name, level, total_atk, total_def, hp, coins,
    equipped_weapon, equipped_armor, role, updated_at
)
select 
    s.player_id,
    'Audika',
    (s.snapshot->'stats'->>'level')::int,
    (s.snapshot->'stats'->>'atk')::int,
    (s.snapshot->'stats'->>'def')::int,
    (s.snapshot->'stats'->>'hp')::int,
    (s.snapshot->'stats'->>'coins')::bigint,
    'Stone Sword',
    'Stone Armor',
    'admin',
    now()
from public.player_cloud_saves s
where s.player_id = '07119859-2923-4629-a837-3959b4369623'
on conflict (player_id) do update set
    player_name = 'Audika',
    role = 'admin',
    level = excluded.level,
    total_atk = excluded.total_atk,
    total_def = excluded.total_def,
    hp = excluded.hp,
    coins = excluded.coins,
    updated_at = now();

-- Buat profil sosial admin
insert into public.player_profiles (
    player_id, player_name, title, role, duels_won, duels_total, gifts_sent, gifts_received, last_active
)
values (
    '07119859-2923-4629-a837-3959b4369623',
    'Audika',
    '👑 Game Creator & Admin',
    'admin',
    10,
    10,
    5,
    2,
    now()
)
on conflict (player_id) do update set
    player_name = 'Audika',
    title = '👑 Game Creator & Admin',
    role = 'admin',
    last_active = now();

-- Tambahkan pemain asli lainnya yang terdaftar di auth.users ke leaderboard
insert into public.leaderboard (player_id, player_name, level, total_atk, total_def, hp, coins, equipped_weapon, equipped_armor, role)
select 
    u.id,
    split_part(u.email, '@', 1),
    1,
    5,
    2,
    100,
    0,
    'Wooden Sword',
    'Wooden Armor',
    'player'
from auth.users u
where u.id <> '07119859-2923-4629-a837-3959b4369623'
on conflict (player_id) do nothing;

commit;
