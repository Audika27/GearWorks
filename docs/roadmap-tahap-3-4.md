# Rencana & Spesifikasi Desain: Tahap 3 (Story) & Tahap 4 (Merchant)
**Project:** GearWorks (Android Idle/Auto RPG Blacksmith)  
**Dokumen Acuan:** Slide 33 Presentasi Kelompok 6 (Rencana Pengembangan)  
**Status:** Dicatat & Siap Dieksekusi  
**Tanggal Pencatatan:** 2026-11-05  

---

## 1. Konteks Pengembangan

Berdasarkan slide rencana pengembangan kelompok:
- **Tahap 1:** Animasi, layout, database, logika, login, dan nama akun pemain — **SELESAI (100%)**
- **Tahap 2:** Leaderboard, global chat, profil pemain online, realtime active presence — **SELESAI (100%)**
- **Tahap 3:** **Story dan alur tujuan pemain** (Pemain memahami arah permainan) — **Target Berikutnya**
- **Tahap 4:** **Merchant** (Jual beli dalam ekonomi game) — **Target Berikutnya**
- *(Gacha costume dikerjakan oleh anggota tim lain)*

---

## 2. Tahap 3: Story & Alur Tujuan Pemain (Task ID: `STORY-01`)

### A. Latar Cerita & Premis (Lore)
Pemain berperan sebagai penerus **Bengkel Tempa Kuno (*The Ancient GearWorks Forge*)** milik Kakek sang *Grandmaster Smith* di pinggiran Hutan Mistis. Tugas pemain adalah membangun kembali mesin-mesin pabrik yang rusak, memulihkan produksi tempa, meningkatkan kekuatan hero, dan menembus sarang monster untuk mengungkap rahasia reruntuhan kuno.

### B. Struktur Bab & Quest Alur (Milestones)

#### **Chapter 1: "Warisan Sang Pandai Besi"**
* **Prolog:** Dialog pengantar dari Kakek Smith saat pertama kali game dibuka.
* **Tujuan (Objectives):**
  1. [ ] Tebang 25 Kayu di Forest.
  2. [ ] Nyalakan mesin Smelter (Level 1) di Pabrik.
  3. [ ] Tempa *Wooden Sword* pertama & pasang ke Hero.
* **Hadiah Selesai:** +75 Koin, +50 EXP Hero, Title *"Apprentice Smith"*.

#### **Chapter 2: "Menggali Reruntuhan Batu & Gua"**
* **Tujuan (Objectives):**
  1. [ ] Jelajahi Gua Tambang (Mining Zone) & tambang 30 Batu.
  2. [ ] Tempa *Stone Axe* & *Stone Armor*.
  3. [ ] Capai Hero Level 5.
* **Hadiah Selesai:** +200 Koin, 3 Iron Bar, Membuka Toko Merchant (*Barnaby*).

#### **Chapter 3: "Revolusi Besi & Otomasi Pabrik"**
* **Tujuan (Objectives):**
  1. [ ] Upgrade Conveyor & Smelter ke Level 3.
  2. [ ] Hasilkan total 15 Iron Bar di Pabrik.
  3. [ ] Masuk ke Monster Zone & kalahkan 5 Monster Hutan.
* **Hadiah Selesai:** +500 Koin, 5 Gold Bar, Title *"Ironclad Artisan"*.

#### **Chapter 4: "Kilauan Emas Sang Legenda"**
* **Tujuan (Objectives):**
  1. [ ] Upgrade Forge ke Level 6 (Membuka produksi batangan emas pasif).
  2. [ ] Tempa perlengkapan tempur tier tinggi.
  3. [ ] Kalahkan Boss Monster.
* **Hadiah Selesai:** +1000 Koin, Title *"Master of the Forge"*.

### C. Komponen UI & Kode yang Akan Dibuat
1. **`StoryQuestManager.kt`**: Engine penyimpan progress chapter, tracking objektif (kayu terkumpul, mesin di-upgrade, gear di-craft), dan pemberian hadiah.
2. **`StoryDialog.kt`**: Pop-up dialog box retro bergaya visual novel/RPG klasik dengan avatar Kakek Smith, balon teks beranimasi mesin ketik (*typewriter*), dan tombol *Lanjut / Skip*.
3. **HUD Quest Tracker**: Widget kecil ringkas di pojok atas layar menampilkan progress quest aktif saat ini (misal: `📜 Quest: Kumpulkan Kayu (18/25)`).

---

## 3. Tahap 4: Merchant / Pedagang Keliling (Task ID: `MERCHANT-01`)

### A. Konsep Karakter: **Barnaby the Wandering Trader** 🛒
Seorang pedagang keliling ramah dengan gerobak keledai retro yang singgah di dekat bengkel tempa pemain. Membuka opsi jual-beli material dan sirkulasi koin yang seimbang.

### B. Fitur & Tab Toko Merchant

#### **1. Tab Beli (Buy Material Mentah):**
Membantu pemain yang ingin cepat upgrade mesin atau kekurangan bahan tanpa harus grinding manual:
* 🌲 **Bundle Kayu Hutan:** 50 Wood = 150 Koin
* ⛏️ **Bongkahan Batu Tambang:** 30 Stone = 120 Koin
* 🪨 **Biji Besi Mentah (Iron Ore):** 20 Ore = 250 Koin

#### **2. Tab Jual (Sell Hasil Olahan & Surplus):**
Mencairkan hasil produksi pabrik dan gear cadangan menjadi pundi-pundi koin:
* 🏷️ **Jual 1 Iron Bar:** 25 Koin
* 🏷️ **Jual 1 Gold Bar:** 150 Koin
* 🏷️ **Jual Perlengkapan Cadangan (Bulk Sell Gear Lama):** Koin sesuai harga tier gear.

#### **3. Daily Special Deals (Penawaran Harian):**
* 1 item acak tiap hari dengan diskon 50% atau paket bundle hemat (meningkatkan retensi login harian pemain).

### C. Komponen UI & Kode yang Akan Dibuat
1. **`MerchantManager.kt`**: Logika transaksi, kalkulasi stok harian, dan validasi koin/material.
2. **`MerchantDialog.kt`**: Tampilan toko interaktif bernuansa pasar abad pertengahan dengan tab *Beli*, *Jual*, dan *Penawaran Khusus*.
3. **Tombol Akses Merchant**: Ikon gerobak koin 🛒 di layar Factory dan Hero Screen.

---

## 4. Rencana Jadwal Eksekusi

1. **Sesi 1 (Besok Pagi/Siang):**
   * Eksekusi **Tahap 3 (Story & Quest Guide)**: Buat `StoryQuestManager.kt`, UI dialog Kakek Smith, quest tracker HUD, dan integrasi penyimpanan save lokal/cloud.
2. **Sesi 2 (Besok Sore/Malam):**
   * Eksekusi **Tahap 4 (Merchant System)**: Buat `MerchantManager.kt`, UI `MerchantDialog.kt` (beli material & jual bar/gear), tombol gerobak merchant di Factory, dan pengujian ekonomi koin.
3. **Sesi 3:**
   * Unit test menyeluruh, build APK release/debug, dan sinkronisasi presentasi kelompok.
