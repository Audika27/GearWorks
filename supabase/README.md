# Database Architecture & Migrations — GearWorks Supabase

Dokumentasi resmi arsitektur database Supabase untuk game **GearWorks**.

---

## 1. Ikhtisar & Kredensial

- **Backend:** Supabase (PostgreSQL 15+, Row Level Security, Auth, Realtime)
- **Base URL:** `https://wctjsupwclmtnetpvlxe.supabase.co`
- **Client Auth:** Email / Password & Anonymous Guest
- **Autentikasi Mode:** RLS (Row Level Security) + JWT Bearer Token

---

## 2. Urutan Migrasi Database

Seluruh skrip migrasi berada di folder `supabase/migrations/`:

| No | File Migrasi | Deskripsi & Fungsi Utama |
|---|---|---|
| 1 | `202611020001_cloud_save.sql` | **Cloud Save Backup:** Tabel `player_cloud_saves` + RPC `write_player_cloud_save` dengan revision locking (mencegah overwriting antar-device). |
| 2 | `202611050002_leaderboard_chat.sql` | **Online Features:** Tabel `leaderboard` & `chat_messages` dengan RLS terbuka untuk pembacaan publik & penulisan terotentikasi. |
| 3 | `202611050003_db_optimization_and_maintenance.sql` | **Optimasi & Pemeliharaan:** Indeks performa (B-Tree), anti-spam trigger (cooldown 2s), auto-pruning (max 500 chat), auto-sync save ke leaderboard, dan tabel `player_profiles`. |

---

## 3. Cara Menerapkan Migrasi ke Supabase Dashboard

Jika menggunakan Supabase Web Console / Dashboard:

1. Buka [Supabase Dashboard](https://supabase.com/dashboard).
2. Pilih project **GearWorks** (`wctjsupwclmtnetpvlxe`).
3. Masuk ke menu **SQL Editor** di bilah navigasi kiri.
4. Klik **New Query**.
5. Salin dan tempel isi file `supabase/migrations/202611050003_db_optimization_and_maintenance.sql`.
6. Klik tombol **Run** (atau tekan `Ctrl + Enter`).
7. Pastikan muncul notifikasi **`Success. No rows returned`**.

---

## 4. Skema Tabel & Keamanan (RLS)

### A. `public.player_cloud_saves`
Menyimpan snapshot data save JSON game pemain.
- `player_id (uuid, PK)`: Terhubung ke `auth.users(id)` (cascade delete).
- `revision (bigint)`: Nomor revisi save bertambah secara sekuensial.
- `snapshot (jsonb)`: Isi JSON save state (stats, inventory, AFK, factory).
- `updated_at (timestamptz)`: Waktu terakhir disimpan.
* **RLS:** Hanya pemilik akun (`auth.uid() = player_id`) yang dapat membaca dan memperbarui save-nya melalui function `write_player_cloud_save`.

### B. `public.leaderboard`
Menampilkan papan peringkat publik antar-pemain.
- `player_id (uuid, PK)`: ID akun pemain.
- `player_name (text)`: Nama karakter/blacksmith (max 24 karakter).
- `level (int)`: Level karakter.
- `total_atk (int)`: Total Attack stat.
- `total_def (int)`: Total Defense stat.
- `hp (int)`: Hit Points stat.
- `coins (bigint)`: Jumlah koin.
- `equipped_weapon (text)`: Senjata yang sedang dipakai.
- `equipped_armor (text)`: Armor yang sedang dipakai.
- `updated_at (timestamptz)`: Waktu pembaruan.
* **Indeks:** `idx_leaderboard_ranking` (`level desc, total_atk desc, total_def desc`) untuk sorting instan tanpa table scan.
* **Auto-Sync:** Otomatis diperbarui via trigger `trg_sync_leaderboard` ketika pemain melakukan cloud save.

### C. `public.chat_messages`
Global realm chat antar sesama pemain.
- `id (bigint, PK)`: Auto-increment message ID.
- `sender_id (uuid)`: ID akun pengirim.
- `sender_name (text)`: Nama pengirim.
- `sender_level (int)`: Level pengirim saat mengirim pesan.
- `message (text)`: Isi teks pesan (max 160 karakter).
- `created_at (timestamptz)`: Waktu pesan dikirim.
* **Anti-Spam:** Trigger `trg_chat_rate_limit` menolak pengiriman jika interval pengirim < 2 detik.
* **Anti-Bloat:** Trigger `trg_prune_chat_messages` otomatis menghapus pesan lama jika total melebihi 600 pesan (menjaga batas kuota database gratis).
* **Realtime:** Terdaftar di `supabase_realtime` publication untuk live websocket stream.

### D. `public.player_profiles`
Kartu profil sosial pemain (interaksi duel & gift).
- `player_id (uuid, PK)`: ID akun pemain.
- `player_name (text)`: Nama blacksmith.
- `title (text)`: Gelar pemain (default: 'Apprentice Blacksmith').
- `duels_won (int)`: Jumlah duel yang dimenangkan.
- `duels_total (int)`: Total duel yang diikuti.
- `gifts_sent (int)`: Jumlah hadiah material yang dikirimkan.
- `gifts_received (int)`: Jumlah hadiah material yang diterima.
- `last_active (timestamptz)`: Waktu terakhir aktif.

---

## 5. Pemeliharaan & Pencegahan Masalah Produksi

1. **Kuota Database Supabase Free Tier:**
   * Batas storage gratis Supabase adalah 500 MB.
   * Auto-pruning chat mencegah tabel membesar tak terkendali.
   * Save game JSON dibatasi maksimal 256 KB per payload pada fungsi `write_player_cloud_save`.
2. **Konektivitas Offline:**
   * Game GearWorks tetap berjalan 100% offline.
   * Client Android memiliki mekanisme fallback lokal di `OnlineService.kt` dan `LocalGameStore.kt` jika server Supabase tidak terjangkau.
