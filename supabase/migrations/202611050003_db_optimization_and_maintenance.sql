-- =========================================================================
-- Migration: Database Optimization, Auto-Maintenance & Sync for GearWorks
-- Versi: 202611050003
-- Deskripsi:
--   1. Indeks performa tinggi untuk query Leaderboard & Chat
--   2. Rate-limiting trigger pada chat (anti-spam 2 detik)
--   3. Auto-pruning chat (anti-bloat batas 500 pesan teranyar)
--   4. Trigger sinkronisasi otomatis Cloud Save -> Leaderboard (server-authoritative)
--   5. Tabel player_profiles untuk interaksi sosial (duel & gift)
--   6. Publikasi Supabase Realtime
-- =========================================================================

begin;

-- =========================================================================
-- 1. INDEXING UNTUK QUERY PERFORMA TINGGI
-- =========================================================================

-- Indeks komposit untuk pemeringkatan leaderboard (Level desc, ATK desc, DEF desc)
create index if not exists idx_leaderboard_ranking 
    on public.leaderboard (level desc, total_atk desc, total_def desc);

-- Indeks untuk pencarian cepat leaderboard berdasarkan player_id
create index if not exists idx_leaderboard_player_id 
    on public.leaderboard (player_id);

-- Indeks untuk fetching pesan chat terbaru (order by created_at desc)
create index if not exists idx_chat_messages_created_at_desc 
    on public.chat_messages (created_at desc);

-- Indeks untuk lookup pesan per pengirim
create index if not exists idx_chat_messages_sender_id 
    on public.chat_messages (sender_id);

-- Indeks waktu update save cloud
create index if not exists idx_player_cloud_saves_updated_at 
    on public.player_cloud_saves (updated_at desc);


-- =========================================================================
-- 2. CHAT ANTI-SPAM / RATE LIMITING TRIGGER
-- =========================================================================
-- Mencegah spam pesan beruntun (cooldown 2 detik per akun)
create or replace function public.check_chat_rate_limit()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    last_msg_time timestamptz;
begin
    if new.sender_id is not null then
        select created_at into last_msg_time
        from public.chat_messages
        where sender_id = new.sender_id
        order by created_at desc
        limit 1;

        if last_msg_time is not null and (now() - last_msg_time) < interval '2 seconds' then
            raise exception 'Chat rate limit: Mohon tunggu 2 detik sebelum mengirim pesan berikutnya'
                using errcode = 'P0002';
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_chat_rate_limit on public.chat_messages;
create trigger trg_chat_rate_limit
    before insert on public.chat_messages
    for each row
    execute function public.check_chat_rate_limit();


-- =========================================================================
-- 3. AUTO-PRUNING / CLEANUP CHAT ANTI-BLOAT
-- =========================================================================
-- Menjaga tabel chat tetap ramping dan hemat kuota Supabase (menyimpan ~500 pesan teranyar)
create or replace function public.prune_old_chat_messages()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    total_count bigint;
    cutoff_id bigint;
begin
    select count(*) into total_count from public.chat_messages;
    if total_count > 600 then
        -- Dapatkan batas ID pesan ke-500
        select id into cutoff_id 
        from public.chat_messages 
        order by created_at desc 
        offset 500 limit 1;

        if cutoff_id is not null then
            delete from public.chat_messages where id <= cutoff_id;
        end if;
    end if;
    return null;
end;
$$;

drop trigger if exists trg_prune_chat_messages on public.chat_messages;
create trigger trg_prune_chat_messages
    after insert on public.chat_messages
    for each statement
    execute function public.prune_old_chat_messages();


-- =========================================================================
-- 4. SERVER-AUTHORITATIVE LEADERBOARD SYNC DARI CLOUD SAVE
-- =========================================================================
-- Otomatis memperbarui tabel leaderboard setiap kali player menyimpan save ke cloud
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

    -- Nama pemain: prioritas dari snapshot, lalu auth metadata, lalu fallback Blacksmith_XXXX
    p_name := coalesce(
        nullif(trim(new.snapshot->>'playerName'), ''),
        (select raw_user_meta_data->>'full_name' from auth.users where id = new.player_id),
        'Blacksmith_' || substring(new.player_id::text from 1 for 4)
    );
    p_name := substring(p_name from 1 for 24);

    -- Senjata & Armor dari snapshot inventory yang equipped
    p_weapon := coalesce(new.snapshot->'equipment'->'WEAPON'->0->>'name', 'Wooden Sword');
    p_armor := coalesce(new.snapshot->'equipment'->'ARMOR'->0->>'name', 'Wooden Armor');

    insert into public.leaderboard (
        player_id, player_name, level, total_atk, total_def, hp, coins,
        equipped_weapon, equipped_armor, updated_at
    )
    values (
        new.player_id, p_name, p_level, p_atk, p_def, p_hp, p_coins,
        p_weapon, p_armor, now()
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
        updated_at = now();

    return new;
end;
$$;

drop trigger if exists trg_sync_leaderboard on public.player_cloud_saves;
create trigger trg_sync_leaderboard
    after insert or update on public.player_cloud_saves
    for each row
    execute function public.sync_leaderboard_from_save();


-- =========================================================================
-- 5. TABEL PROFIL SOSIAL PEMAIN (DUEL & GIFT STATS)
-- =========================================================================
create table if not exists public.player_profiles (
    player_id uuid primary key references auth.users(id) on delete cascade,
    player_name text not null check (char_length(player_name) <= 24),
    title text not null default 'Apprentice Blacksmith',
    duels_won int not null default 0 check (duels_won >= 0),
    duels_total int not null default 0 check (duels_total >= 0),
    gifts_sent int not null default 0 check (gifts_sent >= 0),
    gifts_received int not null default 0 check (gifts_received >= 0),
    created_at timestamptz not null default now(),
    last_active timestamptz not null default now()
);

alter table public.player_profiles enable row level security;
grant select on public.player_profiles to public, anon, authenticated;
grant insert, update on public.player_profiles to authenticated;

drop policy if exists "anyone can view player profiles" on public.player_profiles;
create policy "anyone can view player profiles"
    on public.player_profiles for select to public, anon, authenticated
    using (true);

drop policy if exists "players can update their own profile" on public.player_profiles;
create policy "players can update their own profile"
    on public.player_profiles for all to authenticated
    using ((select auth.uid()) = player_id)
    with check ((select auth.uid()) = player_id);

create index if not exists idx_player_profiles_name 
    on public.player_profiles (player_name);


-- =========================================================================
-- 6. REALTIME REPLICATION (AKTIFKAN BROADCAST SUPABASE REALTIME)
-- =========================================================================
do $$
begin
    if not exists (
        select 1 from pg_publication_tables 
        where pubname = 'supabase_realtime' and tablename = 'chat_messages'
    ) then
        alter publication supabase_realtime add table public.chat_messages;
    end if;
end;
$$;

commit;
