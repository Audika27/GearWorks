-- =========================================================================
-- GearWorks — RESET TOTAL SEMUA PEMAIN (DESTRUKTIF)
-- =========================================================================
-- Jalankan HANYA di Supabase Dashboard -> SQL Editor.
-- Butuh role postgres/service_role; publishable/anon key TIDAK bisa.
--
-- Yang dihapus:
--   - semua akun auth.users (termasuk email audika.tr5@gmail.com & audika.tr6@gmail.com)
--   - semua cloud save, leaderboard, chat, presence, dan profil sosial
--
-- Yang DIPERTAHANKAN:
--   - tabel public.admin_users (allowlist email admin), supaya setelah signup
--     ulang dengan audika.tr5@gmail.com role admin langsung aktif lagi.
--   - semua migration/schema/function/trigger.
--
-- Setelah reset:
--   1. Signup ulang akun admin + 4 akun tester (email lama bisa dipakai lagi).
--   2. Pastikan Authentication -> Providers -> Email -> "Confirm email" = OFF.
--   3. Clear data aplikasi GearWorks di semua device (atau uninstall/reinstall).
--   4. Login, main sebentar, tunggu status "Tersimpan" di dialog AKUN.
-- =========================================================================

begin;

-- 1. Hapus semua akun. FK on delete cascade membersihkan:
--    player_cloud_saves, leaderboard, player_profiles, active_players.
--    chat_messages.sender_id memakai on delete set null, jadi chat lama
--    masih tersisa dan dibersihkan terpisah di bawah.
delete from auth.users;

-- 2. Bersihkan sisa data publik + reset id chat.
truncate table public.chat_messages restart identity cascade;
truncate table public.active_players cascade;
truncate table public.leaderboard cascade;
truncate table public.player_cloud_saves cascade;
truncate table public.player_profiles cascade;

-- 3. Pastikan allowlist admin tetap ada.
insert into public.admin_users (email, role)
values ('audika.tr5@gmail.com', 'admin')
on conflict (email) do update set role = 'admin';

commit;

-- =========================================================================
-- VERIFIKASI (jalankan terpisah setelah commit)
-- =========================================================================
-- select count(*) as auth_users from auth.users;
-- select count(*) as cloud_saves from public.player_cloud_saves;
-- select count(*) as leaderboard_rows from public.leaderboard;
-- select count(*) as chat_rows from public.chat_messages;
-- select count(*) as presence_rows from public.active_players;
-- select * from public.admin_users;
