-- =========================================================================
-- GearWorks — Sinkronisasi nama pengirim chat saat pemain ganti nama
-- =========================================================================
-- Masalah: chat_messages.sender_name disimpan saat pesan dikirim. Setelah
-- pemain mengganti nama, pesan lama tetap memakai nama lama.
--
-- Solusi: saat leaderboard.player_name berubah (dipicu otomatis oleh
-- sync_leaderboard_from_save ketika cloud save tersimpan), update semua
-- chat_messages milik pemain tersebut. Presence juga ikut diperbarui.
-- =========================================================================

begin;

create or replace function public.sync_chat_sender_name()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if new.player_name is distinct from old.player_name then
        update public.chat_messages
           set sender_name = new.player_name
         where sender_id = new.player_id;

        update public.active_players
           set player_name = new.player_name
         where player_id = new.player_id;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_sync_chat_sender_name on public.leaderboard;
create trigger trg_sync_chat_sender_name
    after update of player_name on public.leaderboard
    for each row
    execute function public.sync_chat_sender_name();

-- Backfill: samakan nama pada pesan lama dengan nama terbaru di leaderboard.
update public.chat_messages c
   set sender_name = l.player_name
  from public.leaderboard l
 where c.sender_id = l.player_id
   and c.sender_name is distinct from l.player_name;

commit;

-- Verifikasi:
-- select c.id, c.sender_name, l.player_name
--   from public.chat_messages c
--   left join public.leaderboard l on l.player_id = c.sender_id
--  order by c.created_at desc
--  limit 20;
