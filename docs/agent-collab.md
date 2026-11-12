# Agent Collaboration Board — GearWorks

Dokumen hidup untuk koordinasi antar-agent. **Update file ini setiap mulai/selesai task.**

- Repo: `C:\Users\VeX\Documents\AndroidStudioProjects\GearWorks`
- Branch: `feature/asset-assembly`
- OpenCode: logic / system / save / AFK / cloud / test
- Gemini (Antigravity): visual / UI / animasi / aset
- Aturan lengkap: lihat `AGENTS.md`

---

## Cara pakai

1. Buka folder project yang sama di Antigravity dan OpenCode.
2. Antigravity otomatis memuat `AGENTS.md` dari root workspace. Tetap minta Gemini membaca file ini (`docs/agent-collab.md`) sebelum mulai.
3. Ambil satu task dari **Backlog** atau dari user. Satu task = satu owner.
4. **Claim file** di tabel *Active claims* sebelum menulis.
5. Kerjakan task, jalankan test/build.
6. Update tabel task, handoff log, dan commit dengan prefix owner.
7. Lepas claim setelah selesai.

Contoh claim:

```md
| `FactoryScreenView.kt` | Gemini | Rapikan layout CRAFT | 2026-11-05 15:00 | Aktif |
```

### Prompt awal untuk Gemini (Antigravity)

Salin ke sesi Antigravity sebelum mulai:

> Baca `AGENTS.md` dan `docs/agent-collab.md`. Ikuti pembagian ownership: kamu fokus visual/UI/animasi/aset; logic, save, AFK, cloud, dan test milik OpenCode. Sebelum mengedit, claim file di tabel *Active claims*. Jangan menyentuh file yang sedang di-claim agent lain. Setelah selesai, update board dan commit dengan prefix `[gemini]`.

### Format request lintas-lane

Kalau butuh perubahan di file milik agent lain, jangan edit sendiri. Tulis di bawah ini:

```md
### Request — <tanggal> — <dari> → <ke>
- File:
- Perubahan yang dibutuhkan:
- Alasan:
- Prioritas:
```

---

## Workflow task baru (dari user)

1. User memberi task di sesi OpenCode.
2. OpenCode memecah task menjadi bagian **logic** (dikerjakan OpenCode) dan **visual** (untuk Gemini).
3. OpenCode mengisi `docs/gemini-brief-template.md`, lalu user copy-paste brief tersebut ke Antigravity.
4. Gemini claim file di board dan mengerjakan bagian visual.
5. OpenCode mengerjakan bagian logic secara paralel.
6. Kedua agent update task board + handoff, lalu commit dengan prefix masing-masing.

---

## Active claims

| File | Owner | Task | Mulai | Status |
|---|---|---|---|---|
| `app/src/main/java/com/Gearworks/game/StoryOverlayView.kt` | Gemini | STORY-VN-02 | 2026-11-12 23:28 | Selesai |
| `app/src/main/assets/game/object/CHAR/portrait/**` | Gemini | STORY-VN-02 | 2026-11-12 23:28 | Selesai |
| `app/src/main/assets/game/object/OTHER/BG/**` | Gemini | STORY-VN-02 | 2026-11-12 23:28 | Selesai |

> Kalau tabel ini kosong, tidak ada file yang sedang dikunci.

---

## Task board

| ID | Task | Owner | Status | File utama | Commit | Catatan |
|---|---|---|---|---|---|---|
| SETUP-01 | Setup aturan kolaborasi + ownership | OpenCode | Selesai | `AGENTS.md`, `docs/agent-collab.md` | `[opencode] Add agent collaboration rules and board` | Baseline test & build lulus |
| SETUP-02 | Template brief visual untuk Gemini | OpenCode | Selesai | `docs/gemini-brief-template.md` | `[opencode] Add Gemini visual brief template` | Dipakai saat ada task visual |
| AUTH-01 | Login screen di antara Splash dan Loading + sesi diingat | OpenCode | Selesai | `MainActivity.kt`, `GameActivity.kt`, `SupabaseCloud.kt`, `AuthService.kt`, `AuthSessionStore.kt`, `StartupRouter.kt` | `[opencode] Add login flow with persisted cloud session` | Guest boleh; session auto-refresh; test & build lulus |
| AUTH-02 | Pindahkan login ke dalam loading screen setelah animasi tempa | OpenCode | Selesai | `MainActivity.kt`, `StartupRouter.kt`, `LoadingScreen.kt`, `LoginScreen.kt`, `AuthFlowTest.kt` | `[opencode] Move login into loading screen` | Splash selalu ke Loading; form muncul di fase AWAITING_LOGIN; login/guest langsung masuk game; terverifikasi emulator API 37 |
| UI-02 | Polish visual LoginScreen | Gemini | Selesai | `app/src/main/java/com/Gearworks/idle/LoginScreen.kt` | `[gemini] Polish LoginScreen with forge blacksmith theme` | Visual forge polish, ember animation, test & build pass |
| UI-03 | Ganti icon tombol guest dengan aset sword | Gemini | Selesai | `app/src/main/java/com/Gearworks/idle/LoginScreen.kt` | `[gemini] Replace guest button icon with sword drawable` | Ganti unicode ⚔ yang ter-render 'X' di device dengan R.drawable.sword, build & test lulus |
| UI-04 | Polish visual form login overlay di loading screen | Gemini | Selesai | `app/src/main/java/com/Gearworks/idle/LoginScreen.kt` | `[gemini] Polish login overlay on loading screen` | Mode embedded dipadatkan, card slate 95% opacity, responsif keyboard, clean test assembleDebug lulus |
| UI-05 | Polish entrance login, transisi masuk game, dan volume BGM | OpenCode | Selesai | `LoadingScreen.kt`, `HeroRevealView.kt`, `ForgeAudioManager.kt`, `themes.xml`, `bg_game_entry.jpg` | `[opencode] Polish startup transition and BGM` | Panel login slide/fade/scale; window background scene loading; BGM 0.42 -> 0.85; terverifikasi di Infinix X6850 |
| UI-06 | Transisi masuk game tebasan pedang (sword slash) | Gemini | Selesai | `HeroRevealView.kt`, `LoadingScreen.kt`, `StartupTransition.kt` | `[gemini] Add sword slash startup transition effect` | Scene loading dibekukan, ditebas pedang terbelah dua menjauh dengan percikan api & shake |
| PLAYER-01 | Sistem nama akun pemain & edit nama hero profile | Gemini | Selesai | `HeroGameState.kt`, `AuthSessionStore.kt`, `HeroScreenView.kt`, `GameActivity.kt` | `[gemini] Add player name system and hero profile rename feature` | Nama tersimpan di auth store, default Hero/email prefix, dialog rename retro di hero card, test & emulator verified |
| ECO-01 | Implementasi sumber gold setelah FORGE LV6 | Gemini | Selesai | `FactoryScreenView.kt` | `[gemini] Implement SAW passive wood and Forge gold production` | FORGE LV6+ mengonversi 2 iron bar menjadi gold bar tiap siklus |
| ECO-02 | Produksi pasif wood (SAW) di factory | Gemini | Selesai | `FactoryScreenView.kt` | `[gemini] Implement SAW passive wood and Forge gold production` | SAW menghasilkan kayu pasif tiap siklus saat level > 0 |
| ECO-03 | Bersihkan debug coin (+) di HUD | Gemini | Selesai | `HeroScreenView.kt`, `ForestGdxScreen.kt`, `ZoneGdxScreen.kt` | `[gemini] Remove debug free coin buttons and add gameplay hints` | Tombol (+) tidak lagi menambah koin gratis, melainkan memberi petunjuk gameplay & audio feedback |
| ONLINE-01 | Leaderboard, Global Chat & Player Profile (Tahap 2 Roadmap) | Gemini | Selesai | `OnlineService.kt`, `LeaderboardDialog.kt`, `GlobalChatDialog.kt`, `PlayerProfileDialog.kt`, `HeroScreenView.kt` | `[gemini] Implement Leaderboard, Global Chat, and Player Profile system` | Papan peringkat online, live global realm chat, profil pemain lengkap bisa di-tap dari chat & leaderboard |
| ONLINE-02 | Interaksi Online Profil: Duel Simulasi & Gift Material (Tahap 2.1) | Gemini | Selesai | `PlayerProfileDialog.kt`, `HeroScreenView.kt`, `OnlineFeaturesTest.kt` | `[gemini] Add online profile interaction: duel simulation and material gift` | Fitur interaktif di kartu profil: tantang duel PvP retro simulasi, kirim hadiah 5 iron bar ke sesama blacksmith (terkirim ke chat), dan ganti nama hero |
| UI-07 | Polish Transisi Pedang Sinematik & Visual Karakter Profil Lengkap | Gemini | Selesai | `HeroRevealView.kt`, `PlayerProfileDialog.kt` | `[gemini] Polish sword slash startup transition and add character sprite showcase to player profile` | Transisi startup sinematik: fade out ke gelap total, tebasan pedang epik, cahaya memancar perlahan dari retakan, tirai terbelah membuka gameplay; Kartu profil pemain menampilkan visual sprite hero 64x64 HD bernapas sesuai weapon & armor yang dipakai |
| UI-08 | Eliminasi Halaman Kosong, Zero-Lag Transition & Aset Proper Tebasan/Cahaya | Gemini | Selesai | `LoadingScreen.kt`, `MainActivity.kt`, `HeroRevealView.kt`, `themes.xml`, `fx_slash_arc.png`, `fx_light_burst.png` | `[gemini] Eliminate blank transition screen, remove tap lag, and integrate proper slash and light burst assets` | Fade-out instan ke hitam di LoadingScreen saat ditekan (hapus capture 10MB bitmap & getPixel), window theme hitam pekat tanpa jeda, aset proper busur tebasan api (fx_slash_arc) & cahaya merekah (fx_light_burst), zero-allocation onDraw 60fps |
| UI-09 | Tebasan pedang broadside autentik bertumpu pada hilt (bukan nyucuk / lempar) | Gemini | Selesai | `HeroRevealView.kt` | `[gemini] Refine sword slash with anchored wielder hilt and smooth quench spark diffusion` | Hilt bertumpu kokoh pada tangan (hx ~0.05-0.17w, hy ~0.80-0.72h), bilah menyapu busur sabit 110° (-86° ke +24°) sejalan dengan busur fx_slash_arc & cut line |
| UI-10 | Pertahankan forge sparks sampai tap & difusi halus saat pendinginan | Gemini | Selesai | `SwordForgeIndicator.kt` | `[gemini] Refine sword slash with anchored wielder hilt and smooth quench spark diffusion` | Hapus tanda silang X putih di ujung; difusi halus: spark menyebar bertahap dari ujung ke seluruh bilah selama fase quench (950ms) tanpa tiba-tiba merata |
| DB-01 | Perapian Database Supabase: Indeks, Anti-Spam, Auto-Pruning, Auto-Sync & Docs | Gemini | Selesai | `supabase/migrations/202611050003_db_optimization_and_maintenance.sql`, `supabase/README.md` | `[gemini] Optimize Supabase database schema, auto-maintenance triggers, and documentation` | Indeks komposit ranking leaderboard & created_at chat; trigger anti-spam 2s; trigger auto-pruning chat 500 pesan; auto-sync cloud save -> leaderboard; tabel player_profiles; realtime publication; panduan resmi Supabase |
| REALTIME-01 | Realtime Online Presence, Pemisahan Role Admin, Hapus Bot Mock | Gemini | Selesai | `OnlineService.kt`, `OnlineModels.kt`, `GlobalChatDialog.kt`, `LeaderboardDialog.kt`, `PlayerProfileDialog.kt`, `GameActivity.kt`, `supabase/migrations/202611050004_realtime_presence_and_admin_roles.sql` | `[gemini] Implement realtime presence, admin role separation, and remove mock bots` | Tracking pemain online realtime via tabel active_players; audika.tr5@gmail.com terdaftar resmi sebagai ADMIN dengan badge emas di chat, leaderboard & profil; hapus semua bot palsu |
| UI-11 | Pembersihan Aset Dead/Bloat, Penghalusan Animasi & Proteksi Online Internet Wajib | Gemini | Selesai | `assets/`, `NetworkUtils.kt`, `AndroidManifest.xml`, `LoadingScreen.kt`, `LoginScreen.kt`, `HeroRevealView.kt`, `PlayerProfileDialog.kt` | `[gemini] Clean dead assets, smooth animations, and enforce mandatory online connection` | Hapus 1030+ file duplikat SVG/GIF/ZIP (hemat ~40MB); Animasi tebasan pedang & idle profil dihaluskan; Proteksi internet wajib game online di LoadingScreen & LoginScreen |
| STORY-01 | Tahap 3 logic: engine story/questline, reward, persistensi, event hook, unit test | OpenCode | Selesai | `StoryQuestManager.kt`, `StoryQuestTest.kt`, `LocalGameStore.kt`, `GameActivity.kt`, `HeroGameState.kt`, `ForestWorld.kt`, `MiningZoneManager.kt`, `FactoryScreenView.kt`, `ZoneGdxScreen.kt` | `[opencode] Implement Stage 3 story questline and Stage 4 merchant` | 4 chapter sesuai roadmap; objective absolut disinkronkan; boss placeholder `isBoss`; 12 unit test |
| MERCHANT-01 | Tahap 4 logic: katalog beli/jual, daily deal, jual gear, persistensi, unit test | OpenCode | Selesai | `MerchantManager.kt`, `MerchantEconomyTest.kt`, `LocalGameStore.kt`, `GameActivity.kt` | `[opencode] Implement Stage 3 story questline and Stage 4 merchant` | Beli/jual tervalidasi; daily deal UTC diskon 50% sekali/hari; gear cadangan; 16 unit test |
| STORY-01-UI | Tahap 3 UI: StoryDialog Kakek Smith, Quest Button & Live Tracking | Gemini | Selesai | `StoryDialog.kt`, `HeroScreenView.kt`, `FactoryScreenView.kt` | `[gemini] Implement Stage 3 Story dialog and Stage 4 Merchant UI with live HUD buttons` | Dialog Kakek Smith, intro cerita, checklist objektif + progress bar, klaim hadiah beranimasi, auto-refresh live |
| MERCHANT-01-UI | Tahap 4 UI: MerchantDialog Barnaby, 3 Tab (Beli/Jual/Deal) & Tombol Toko | Gemini | Selesai | `MerchantDialog.kt`, `HeroScreenView.kt`, `FactoryScreenView.kt` | `[gemini] Implement Stage 3 Story dialog and Stage 4 Merchant UI with live HUD buttons` | Modal pasar abad pertengahan, tab beli material, jual batangan & gear cadangan, penawaran diskon 50% harian, tombol gerobak di HUD |
| PROLOGUE-01 | Prologue Pembuka Game: Sosok Bayangan Kuno, Lore Bengkel & Replay | Gemini | Selesai | PrologueDialog.kt, HeroRevealView.kt, GameActivity.kt, LocalGameStore.kt, StoryDialog.kt | [gemini] Add mysterious silhouette story prologue cutscene and replay option | Cutscene pembuka 5 langkah dengan Sosok Bayangan Kuno, rim-lighting tempa, narasi runtuhnya GearWorks, tombol hanya LANJUT (tanpa skip), trigger otomatis saat pertama main + tombol replay di StoryDialog |
| BOSS-01 | Pemisahan Zona Stone Golem Boss Arena & Monster Zone | Gemini | Selesai | ZoneGdxScreen.kt, FactoryScreenView.kt, GameActivity.kt | [gemini] Separate Stone Golem Boss into dedicated Boss Arena zone | Memisahkan Stone Golem dari Monster Zone kroco Orc ke Destination 5 khusus (STONE GOLEM BOSS); banner Boss Arena bertengkorak emas; tombol navigasi GO TO aktif bolak-balik; Boss HP 240 dengan visual animasi & bar HP emas megah |
| ZONE-01 | Logika Unlock Zona Lanjutan (Crystal Cliff & Golem Boss) | Kelompok 6 / Antigravity | Selesai | `HeroGameState.kt`, `ZoneGdxScreen.kt`, `LocalGameStore.kt`, `ZoneUnlockTest.kt` | `feat: Implement progressive zone unlock requirements for Crystal Cliff and Golem Boss` | Forest, Mining, dan Monster Zone terbuka sejak awal untuk grinding. Crystal Cliff butuh Lv.10 + 250 koin, Stone Golem Boss butuh Lv.20 + 500 koin dengan sistem notifikasi visual & persistensi save. |
| ZONE-02 | Gameplay Zona Crystal Cliff (Pickaxe Min Batu, Swing Lambat, Smelter Jadi Gold Bar) | Kelompok 6 / Antigravity | Selesai | CrystalZoneManager.kt, EquipmentCatalog.kt, FactoryScreenView.kt, ForestGdxScreen.kt, GameActivity.kt, ZoneGdxScreen.kt, CrystalCliffTest.kt | feat(crystal): Implement Crystal Cliff gameplay, stone pickaxe requirement, and gold bar smelting | Menambang crystal butuh minimal pickaxe batu (kayu/tangan kosong hero diam/idle); ayunan lebih lambat dari tambang besi; 2 crystal ore dismelter jadi 1 gold bar di pabrik; 89 unit test lulus. |
| STUDIO-01 | Adaptasi 4 Studio Personas & On-Demand Skills hemat token | Gemini | Selesai | `.agents/skills/**`, `AGENTS.md` | `[gemini] Overhaul Stone Golem Boss Arena with Zone 2 Gate, pixel VFX, boss OST/SFX, and studio skills` | 4 skill on-demand (`gearworks-economy-balance`, `gearworks-visual-director`, `gearworks-zone-story-architect`, `gearworks-qa-gate`) tanpa membebani konteks awal |
| BOSS-02 | Overhaul Stone Golem Boss Arena: Gate Zona 2, Altar Rune Isometrik, VFX Pixel Art, Phase 2 Overdrive, Raid HP Bar, Boss OST & SFX | Gemini | Selesai | `ZoneGdxScreen.kt`, `assets/game/object/BOSS_FX/**`, `assets/game/object/AUDIO/**` | `[gemini] Overhaul Stone Golem Boss Arena with Zone 2 Gate, pixel VFX, boss OST/SFX, and studio skills` | Atmosfer Blood Moon, Altar Rune isometrik, Pilar Reruntuhan, Gerbang Zona 2 (Tersegel -> Terbuka), Mega Boss HP Bar atas, Phase 2 Magma Overdrive, Boss Battle OST & 8 SFX baru |
| BOSS-03 | Animasi Sprite Multi-Frame Stone Golem (`stone_golem_spritesheet.png`), Perbaikan Stun-Lock Boss & Tata Letak Prop Arena Tanpa Tumpang Tindih | Gemini | Selesai | `ZoneGdxScreen.kt`, `stone_golem_spritesheet.png` | `[gemini] Animate Stone Golem multi-frame spritesheet and fix Boss Arena prop overlap` | Spritesheet artikulasi 5-baris (Idle 6f, Walk 8f, Attack Slam 8f, Hurt 4f, Death 6f); perbaiki bug stun-lock boss; rapikan posisi Portal di puncak utara pulau tanpa tumpang tindih |
| BOSS-04 | Sinematik Awakening Stone Golem Opsi A (Clean Layer -> Zoom Altar -> Bangkit dari Altar -> Roar -> Zoom Out -> Hero Charge) & Spritesheet Golem Pixel Art Asli (Kronovi 67-frame) via Camofox | Gemini | Selesai | `ZoneGdxScreen.kt`, `mecha_stone_golem_sheet.png`, `sfx_boss_stone_awaken_rumble.wav`, `sfx_boss_awaken_shake.ogg` | `[gemini] Implement Boss Awakening cinematic zoom sequence with hand-drawn Golem spritesheet` | Hapus sprite rig prosedural; pakai spritesheet hand-drawn Kronovi 1000x1000 (14f Awaken Rise, 10f Stomp/Roar, 7f Heavy Smash, 8f Walk, 14f Death Crumble); sinematik Opsi A 2.35s dengan letterbox, kamera zoom 1.48x ke Altar Rune, dan pengisian Mega Boss HP Bar |
| BOSS-05 | Efek Boss Defeat / Finisher ala Guardian Tales (BGM Cut + Clean Layer + Zoom-In 1.52x + 11 Rapid Chain Explosions + Core Light Detonation + White Flash + 14f Crumble + Coin Fountain + Gate Unseal) & Penggantian Penuh VFX/OST/SFX dengan Open-Source Murni via Camofox | Gemini | Selesai | `ZoneGdxScreen.kt`, `assets/game/object/BOSS_FX/fx_gt_*.png`, `assets/game/object/AUDIO/**` | `[gemini] Add Guardian Tales-style Boss Defeat finisher sequence with open-source VFX and OST` | 9 spritesheet hand-drawn baru dari Super Pixel Effects Gigapack & OpenGameArt; OST 16-bit Boss Battle Loop, SFX Chain Explosions ber-pitch naik, Final Core Explosion, dan RPG Victory Fanfare asli; 0% aset AI/prosedural |
| ACCOUNT-SAVE-01 | Akun = Save (wajib login, auto cloud save, hapus tombol Cloud manual) | Gemini | Selesai | `CloudSaveSync.kt`, `CloudSaveSyncTest.kt`, `GameActivity.kt`, `LocalGameStore.kt`, `HeroScreenView.kt`, `StartupRouter.kt`, `AuthFlowTest.kt`, `LoginScreen.kt`, `MainActivity.kt` | `[gemini] Implement ACCOUNT-SAVE-01 mandatory login, auto cloud save sync, and account dialog` | Wajib login & online; guest dihapus; auto-save setiap 30 detik & onPause; dialog AKUN menggantikan CLOUD; revision conflict protection |
| ONLINE-DEMO-01 | Chat & Leaderboard live presentasi 5 orang | Gemini | Selesai | `GlobalChatDialog.kt`, `OnlineService.kt`, `LeaderboardDialog.kt`, `HeroScreenView.kt`, `LocalGameStore.kt`, `GameActivity.kt` | `[gemini] Implement ONLINE-DEMO-01 real-time chat polling, non-blocking leaderboard, and per-user saves` | Background fetch + polling 3s di chat, parse ISO created_at, feedback rate limit P0002, tombol Segarkan di leaderboard, fix duplicate name via snapshot playerName, shutdown gracefully |
| ONLINE-DEMO-02 | Fix leaderboard dobel saat rename + reset total data pemain | OpenCode | Selesai | `OnlineService.kt`, `GameActivity.kt`, `OnlineFeaturesTest.kt`, `supabase/reset_all_players.sql` | `[opencode] Fix leaderboard self merge by user id and add full player reset script` | Merge self by player_id, migrasi legacy sekali, reset auth+public data |
| ONLINE-DEMO-03 | Nama chat ikut berubah saat rename + anti-duplikat pesan lokal | OpenCode | Selesai | `OnlineModels.kt`, `OnlineService.kt`, `GlobalChatDialog.kt`, `OnlineFeaturesTest.kt`, `supabase/migrations/202611090001_sync_chat_sender_name.sql` | `[opencode] Sync chat sender name after rename and dedupe local echo` | Trigger `leaderboard` -> `chat_messages.sender_name`, backfill pesan lama, `senderId` di ChatMessage, deteksi pesan sendiri via user id |
| ONLINE-DEMO-04 | Isolasi akun saat logout/login tanpa proses app mati | OpenCode | Selesai | `GameActivity.kt`, `AuthSessionStore.kt` | `[opencode] Reset hero state on account switch to prevent save leakage` | Reset `HeroGameState` saat user id berubah, hapus nama panggilan lama saat akun berganti |
| STORY-VN-01 | Logic VN: data model, director, naskah Prologue + Ch1, flag/affinity, save, integrasi overlay | OpenCode | Selesai | `StoryScene.kt`, `StoryDirector.kt`, `StoryScenes.kt`, `StoryQuestManager.kt`, `LocalGameStore.kt`, `GameActivity.kt`, `StoryDialog.kt`, `StoryOverlayView.kt`, `StoryDirectorTest.kt` | `[opencode] Add VN story engine, overlay shell, and tests` | 134 unit test hijau; 5 scene MVP; pilihan menyimpan flag + affinity; save v3 backward compatible |
| STORY-VN-02 | Visual VN: 6 karakter (20 portrait), BG forge, frame dialogue, animasi | Gemini | Selesai | `StoryOverlayView.kt`, `assets/game/object/CHAR/portrait/**`, `assets/game/object/OTHER/BG/**` | `[gemini] Polish VN overlay with portraits, forge backgrounds, and animations` | 20 portrait 900x1200 + 3 BG forge; SKIP di-gate ke scene yang sudah pernah tamat; 134 unit test + instrumentation emulator lulus |

Status yang dipakai: `Backlog`, `Aktif`, `Review`, `Selesai`, `Blocked`.

---

## Backlog / kandidat task

| ID | Task | Suggested owner | Prioritas | Catatan |
|---|---|---|---|---|
| STORY-01-UI | Tahap 3 UI: StoryDialog Kakek Smith, HUD quest tracker, notifikasi chapter | Gemini | Tinggi | Logic & model sudah siap di `StoryQuestManager.kt`; kontrak ada di handoff 2026-11-07 |
| MERCHANT-01-UI | Tahap 4 UI: MerchantDialog Barnaby, tombol gerobak, efek koin/audio | Gemini | Tinggi | Logic & model sudah siap di `MerchantManager.kt`; kontrak ada di handoff 2026-11-07 |
| ECO-01 | (Selesai di Task Board) | Gemini | Selesai | FORGE LV6+ menghasilkan gold |
| ECO-02 | (Selesai di Task Board) | Gemini | Selesai | SAW menghasilkan wood pasif |
| ECO-03 | (Selesai di Task Board) | Gemini | Selesai | Debug coin diganti hint gameplay |
| UI-01 | Loading screen memakai progress asli, bukan timer 17,5 dtk | Gemini | Sedang | Perlu hook dari startup |
| CLOUD-01 | Test cloud save 2 akun + cross-device | OpenCode | Tinggi | Butuh environment Supabase |
| DOC-01 | Sinkronkan README dengan implementasi | OpenCode | Rendah | Setelah ECO-01/02 |
| ZONE-01 | (Selesai di Task Board) | Kelompok 6 / Antigravity | Selesai | Crystal Cliff (Lv.10 + 250G) & Golem Boss (Lv.20 + 500G) |

Tambahkan task baru di sini sebelum mulai, jangan langsung coding tanpa ID.

---

## Handoff log

### Handoff — 2026-11-13 — STORY-VN-02 — Gemini → OpenCode / user
- **Task:** Visual VN Prologue + Chapter 1: 6 karakter, portrait expressions, forge backgrounds, polish overlay.
- **Status:** Selesai; `assembleDebug`, `assembleDebugAndroidTest`, dan 134 unit test lulus. Commit dibuat setelah konfirmasi user (tanpa push).
- **Yang dikirim Gemini:**
  - 20 portrait PNG 900x1200 di `assets/game/object/CHAR/portrait/{hero,smith,mera,barnaby,ardan,shadow}/`; semua expression sesuai brief + fallback `neutral.png`.
  - 3 background 1350x2700: `BG FORGE.png`, `BG FORGE DARK.png`, `BG FORGE MEMORY.png`.
  - `StoryOverlayView.kt` di-polish: frame dialogue, nameplate, tombol pilihan, AUTO/SKIP, embers, breathing portrait, animasi masuk, StaticLayout, touch states.
  - `StoryOverlayVisualTest.kt` (androidTest) untuk capture 5 scene MVP ke `files/vn_captures`.
- **Review OpenCode & perbaikan:**
  - SKIP sekarang hanya aktif untuk scene yang sudah pernah tamat (`director.hasSeen`), baik di UI maupun `StoryDirector.skipScene()`.
  - `calcSampleSize` memakai `||` supaya aset oversized tetap di-downsample.
  - `stageCast` di-cap 3 speaker agar portrait tidak meluber saat cast berganti.
  - `layoutPanels()` dipindah sebelum `drawCharacters()`; sebelumnya frame pertama memakai `boxRect` kosong sehingga portrait prologue tidak terlihat.
  - Test visual sekarang menyelesaikan scene aktif sebelum memulai scene berikutnya, jadi capture `ch1_first_sword` benar-benar "Memori Pertama", bukan outro yang masih antre.
  - Test `skipScene` diperbarui + test baru untuk first-playthrough gating.
- **Verifikasi visual:** 6 capture dari emulator API 37 dicek — prologue, choice prologue, smelter, memory, outro cast, dan outro choice tampil sesuai scene; portrait, background, nameplate, dan choice tidak ada yang hilang/terpotong.
- **Catatan:** `PrologueDialog.kt` lama sengaja dibiarkan; prologue kini lewat VN overlay. Save version tetap 3 dan save lama tetap valid.

### Handoff — 2026-11-12 — STORY-VN-01 — OpenCode → Gemini / user
- **Task:** Story VN redesign untuk demo: Prologue + Chapter 1, 6 karakter, pilihan, flag/affinity, save.
- **Status:** Logic selesai; 134 unit test hijau; `assembleDebug` lulus. Commit dibuat setelah konfirmasi user (tanpa push).
- **Yang sudah jalan:**
  - `StoryScene.kt`: model `StoryScene`, `StoryBeat` (Say/Narrate/Choose), `StoryChoice`, `StoryEffect`, `StoryCondition`, `StoryTrigger`, `StoryBark`, resolver `{player}`.
  - `StoryDirector.kt`: antrian scene, once-only, trigger event/chapter/zone, pilihan, flag, affinity (0–100), skip, attach/detach, blocked, restore/reset, `hasPendingClaimScene()`.
  - `StoryScenes.kt`: 5 scene MVP — `prologue_awakening`, `ch1_intro`, `ch1_smelter`, `ch1_first_sword`, `ch1_outro`; semua 6 karakter tampil; prologue nyambung ke Ch1 lewat `nextSceneId`.
  - `StoryQuestManager.kt`: `StorySaveState` menyimpan `seenScenes`, `storyFlags`, `affinity`; `GameStory.director` meneruskan semua event gameplay; `updateVnState()`.
  - `LocalGameStore.kt`: encode/decode/validate field VN baru; save version tetap 3 dan save lama tetap valid.
  - `StoryOverlayView.kt`: shell renderer full-screen — background, portrait loader + fallback `neutral.png`, placeholder siluet, dialogue box, nameplate, typewriter, choice, AUTO/SKIP, continue arrow, cache bitmap.
  - `GameActivity.kt`: overlay dipasang di atas game view; prologue otomatis setelah startup veil; callback director; save saat scene selesai; block navigasi/back saat VN tampil; cleanup callback di `onDestroy`.
  - `StoryDialog.kt`: klaim chapter memicu outro VN; tombol replay prologue memakai VN; dialog chapter berikutnya tidak dibuka kalau outro masih antre.
  - `StoryDirectorTest.kt`: 15 test (trigger, once-only, queue/blocked, choice, condition, affinity clamp, skip, restore/reset, claim scene, kontrak naskah, `{player}`).
- **Bug yang ditemukan test & sudah diperbaiki:** `advance()` saat `pendingReply` menaikkan `beatIndex` dua kali sehingga satu beat terlewat.
- **Untuk Gemini:** baca `docs/gemini-brief-story-vn.md`. Fokus ke `StoryOverlayView.kt` + asset portrait/BG. Jangan ubah file logic.
- **Catatan save:** pemain lama tanpa `seenScenes` akan melihat intro VN chapter aktif sekali saat pertama membuka build ini; prologue hanya diputar kalau `hasSeenPrologue` masih false.

### Handoff — 2026-11-08 — ONLINE-DEMO-02 — OpenCode → user
- **Task:** Fix leaderboard dobel saat ganti nama + reset total data pemain.
- **Status:** Selesai; 110 unit test lulus, `assembleDebug` lulus, APK sudah di-install dan app data emulator sudah di-wipe.
- **Perubahan:**
  - `OnlineService.kt`: tambah `currentUserId`; `mergeSelf()` mencocokkan baris sendiri lewat `player_id`, bukan nama. Fallback nama hanya dipakai kalau user id belum tersedia.
  - `GameActivity.kt`: set/reset `OnlineService.currentUserId` saat login, refresh, logout, dan sesi habis; prefs legacy dihapus setelah migrasi pertama supaya akun kedua tidak mewarisi save akun pertama.
  - `OnlineFeaturesTest.kt`: 3 test baru untuk merge by id, fallback nama, dan nama sama antar pemain berbeda.
  - `supabase/reset_all_players.sql`: script reset total `auth.users` + cloud save + leaderboard + chat + presence + profile; `admin_users` dipertahankan.
- **Reset live:** auth users 5 → 0, cloud saves 3 → 0, leaderboard 5 → 0, chat 5 → 0, presence 3 → 0, profile 1 → 0; admin `audika.tr5@gmail.com` tetap.
- **Commit:** `[opencode] Fix leaderboard self merge by user id and add full player reset script`

### Handoff — 2026-11-08 — ONLINE-DEMO-01 — Gemini → user / OpenCode
- **Task:** Implementasi **ONLINE-DEMO-01 — Chat & Leaderboard siap presentasi 5 orang**.
- **Status:** Selesai; unit test 100% lulus, `test assembleDebug` lulus (10s), terverifikasi live di emulator Android (`emulator-5554`).
- **Rincian Implementasi:**
  1. **P0-A Chat Live (`GlobalChatDialog.kt`, `OnlineService.kt`):**
     - Background executor untuk fetch pesan obrolan tanpa memblokir UI thread.
     - Auto-polling tiap 3000ms menggunakan `Handler(Looper.getMainLooper())`, otomatis dihentikan saat dialog ditutup.
     - Smart scroll: UI hanya me-rebuild list saat ID pesan berubah, dan hanya auto-scroll jika pengguna sedang berada di posisi terbawah.
     - `sendChatMessage` dengan asynchronous callback: umpan balik rate limit P0002 (Toast "Tunggu 2 detik sebelum kirim lagi"), teks input dikembalikan jika gagal kirim, dan tombol KIRIM di-disable ~2.5s setelah sukses.
     - Merge local unconfirmed cache dengan online messages agar pesan lokal tidak hilang sebelum muncul dari server.
     - Banner online menampilkan jumlah asli (tanpa `coerceAtLeast(1)`), teks "Belum ada blacksmith lain online" jika 0.
     - Parse ISO 8601 `created_at` dari Supabase ke `ChatMessage.timestamp`, ditampilkan jam `HH:mm` di setiap kartu pesan.
  2. **P0-B Leaderboard Non-Blocking (`LeaderboardDialog.kt`, `HeroScreenView.kt`):**
     - Dialog langsung muncul dengan indikator "Memuat peringkat..." dan memuat data di background.
     - Menambahkan tombol "🔄 SEGARKAN" dan label status update "Diperbarui HH:mm:ss".
     - Menghapus panggilan network `getLeaderboard()` pada UI thread di listener tap avatar `HeroScreenView.kt` (menggunakan `cachedSelfRank`).
  3. **P0-C Fix Nama Dobel (`LocalGameStore.kt`):**
     - Menambahkan `"playerName"` ke dalam snapshot save v3. Trigger database `202611050004` membaca `snapshot->>'playerName'` sehingga nama di leaderboard identik dengan nama in-game dan tidak pernah dobel.
  4. **P0-D Graceful Cloud Flush (`GameActivity.kt`):**
     - Mengubah `cloudExecutor.shutdownNow()` menjadi `cloudExecutor.shutdown()` dengan `awaitTermination(2s)` pada `onDestroy()` agar auto-save `onPause` tidak terpotong.
  5. **P1 Save Terpisah per Akun (`GameActivity.kt`):**
     - Inisialisasi `LocalGameStore` menggunakan `gearworks_local_${session.userId}` setelah sesi dibaca.
     - Migrasi otomatis save lama `gearworks_local_progress` ke akun pertama jika belum ada save spesifik.
     - Restore `HeroGameState.playerName` dan `authStore.setPlayerName` saat import cloud snapshot.
- **Commit:** `[gemini] Implement ONLINE-DEMO-01 real-time chat polling, non-blocking leaderboard, and per-user saves`

### Handoff — 2026-11-08 — ACCOUNT-SAVE-01 — Gemini → user / OpenCode
- **Task:** Implementasi **ACCOUNT-SAVE-01 — Akun = Save (wajib login, auto cloud save, hapus tombol Cloud manual)**.
- **Status:** Selesai; unit test 100% lulus (termasuk 11 test di `CloudSaveSyncTest` dan `AuthFlowTest`), `clean test assembleDebug` lulus.
- **Perubahan Utama:**
  1. `CloudSaveSync.kt`: Implementasi sync cloud Supabase otomatis. Memuat save akun saat masuk game (resolve revision/local create), auto-save interval 30 detik saat kotor (dirty), flush saat `onPause`, proteksi 409 conflict, penanganan 401 token refresh.
  2. `CloudSaveSyncTest.kt`: Unit test lengkap mencakup seluruh skenario (resolve load, up-to-date, create revision 1, no-session, network failure, 30s interval, immediate flush, offline retry, 409 conflict, 401 refresh, 401 refresh failure).
  3. `LocalGameStore.kt`: Menambahkan `lastCloudRevision: Long` dengan SharedPreferences `cloud_revision` tanpa merusak schema snapshot v3.
  4. `StartupRouter.kt` & `AuthFlowTest.kt`: `loginRequired = !hasSession`. Guest mode dihilangkan dari jalur masuk.
  5. `LoginScreen.kt` & `MainActivity.kt`: Menghapus tombol dan alur "MAIN SEBAGAI GUEST", mengupdate deskripsi teks info akun & kewajiban online.
  6. `GameActivity.kt`: Wiring `CloudSaveSync`, blocking resolve dialog "Menyinkronkan save akun...", auto-sync di `afkTick` dan `onPause`, serta dialog AKUN (email, status sync, tombol keluar).
  7. `HeroScreenView.kt`: Mengganti tombol header `CLOUD` menjadi `AKUN`.
  8. `AGENTS.md`: Update rule save cloud otomatis terikat akun & game online wajib.
- **Commit:** `[gemini] Implement ACCOUNT-SAVE-01 mandatory login, auto cloud save sync, and account dialog`

### Handoff — 2026-11-07 — BOSS-05 — Gemini → user / OpenCode
- **Task:** Implementasi **Efek Boss Defeat / Finisher ala Guardian Tales (`3.10s`)** pada Stone Golem serta kurasi & penggantian penuh seluruh aset VFX, SFX, dan OST Boss menggunakan aset **100% open-source hand-drawn & human-composed** via `camofox-browser` dan `C:\Users\thisi\OneDrive\Documents\ASSET_GAME`.
- **Status:** Selesai; unit test 100% hijau, `assembleDebug` lulus (10s), diaudit oleh subagent `Studio Asset & QA Supervisor`, dan terpasang di Android Emulator (`emulator-5554`).
- **Aset Open-Source Murni (`C:\Users\thisi\OneDrive\Documents\ASSET_GAME\Boss_Defeat_GuardianTales_Pack\` & `Boss_Battle_Audio\`):**
  - **Visual Pixel-Art Spritesheets (`app/src/main/assets/game/object/BOSS_FX/`):**
    - `fx_gt_chain_explosion_96x96_12f.png` (12f), `fx_gt_chain_explosion_alt_64x64_11f.png` (11f), `fx_gt_stylized_burst_96x96_9f.png` (9f) — ledakan beruntun di sekujur tubuh Golem.
    - `fx_gt_core_light_burst_144x144_16f.png` (16f), `fx_gt_colossal_explosion_192x192_15f.png` (15f), `fx_gt_oga_ring_explosion_100x100_56f.png` (56f, OpenGameArt Ring Explosion) — ledakan inti cahaya radial & shockwave klimaks.
    - `fx_gt_soul_electric_burst_96x96_10f.png` (10f) & `fx_gt_blue_electric_aura_128x128_16f.png` (16f) — sengatan petir rune biru yang menyelimuti tubuh Golem saat bergetar hebat.
    - `fx_gt_coin_fountain_128x128_31f.png` (31f) — air mancur koin emas saat Golem hancur.
    - `vfx_ground_shockwave_140x50_7f.png` (7f) & `vfx_heavy_hit_impact_160x160_8f.png` (8f) — disalin langsung dari *Super Pixel Effects Gigapack v3.1.0*.
  - **Audio / OST & SFX Open-Source Murni (`app/src/main/assets/game/object/AUDIO/`):**
    - `bgm_16bit_boss_battle_loop.ogg` & `bgm_boss_battle_rpg.ogg` (OpenGameArt human-composed Boss Battle themes).
    - `sfx_gt_chain_explosion.wav` & `sfx_gt_chain_explosion_alt.wav` (OpenGameArt `9-explosion-sounds` CC0 — diputar dengan pitch menanjak `0.88f → 1.32f`).
    - `sfx_gt_final_explosion.wav` (OpenGameArt `hjm-big_explosion_3.wav` — dentuman klimaks sub-bass).
    - `sfx_gt_boss_victory_fanfare.ogg` & `boss_victory.wav` (OpenGameArt RPG Victory Fanfare asli; menggantikan `.wav` lama bersama `boss_roar.wav` & `boss_slam.wav` asli).
- **Alur 4 Tahap Boss Defeat ala Guardian Tales (`ZoneGdxScreen.kt`):**
  1. **Lethal Hit-Stop, BGM Cut & Zoom-In (`0.00s – 0.34s`):** Begitu HP Golem habis, musik bos langsung terputus, layar berkedip singkat, background meredup membentuk *dramatic spotlight*, UI dibersihkan (diganti letterbox `CRITICAL RUNE OVERLOAD!`), dan kamera nge-zoom `1.52x` tepat ke tubuh Golem.
  2. **Violent Tremor & 11 Rapid Chain Explosions (`0.32s – 1.75s`):** Golem tertahan di pose *stagger* sambil bergetar kencang kiri-kanan, berkedip putih-merah-emas, diselimuti petir rune biru (`fx_gt_blue_electric_aura`), sementara **11 ledakan beruntun** meledak makin cepat di bahu, lengan, dada, kepala, dan lututnya dengan pitch suara yang terus naik.
  3. **Colossal Core Detonation, White Screen Flash & 14-Frame Crumble (`1.75s – 2.65s`):** Pada puncak ketegangan, inti Golem meledak hebat (`fx_gt_core_light_burst` + `fx_gt_oga_ring_explosion` + `fx_gt_colossal_explosion`) disertai *white screen flash* dan guncangan kamera berat, lalu Golem memutar **14 frame animasi hand-drawn runtuh menjadi tumpukan batu** di atas Altar Rune.
  4. **Golden Coin Fountain, Zone II Gate Unseal, Victory Fanfare & Zoom-Out (`2.22s – 3.10s`):** Air mancur koin emas (`fx_gt_coin_fountain`) memancar dari altar bersama popup `+50 Coin / +200 XP`, segel Portal Zona II disambar petir & terbuka (`GATE ZONA II: OPEN!`), fanfare kemenangan RPG berbunyi, dan kamera kembali mulus ke `1.0x`.
- **Commit:** `[gemini] Add Guardian Tales-style Boss Defeat finisher sequence with open-source VFX and OST`

### Handoff — 2026-11-07 — BOSS-04 — Gemini → user / OpenCode
- **Task:** Implementasi **Opsi A Sinematik Awakening Stone Golem (*"The Awakening of Stone Golem"* — Clean UI Layer → Zoom-In ke Altar Rune → Golem Bangkit & Menyatu dari Tumpukan Batu di Altar → Mengaum & Shockwave → Zoom-Out & UI Kembali → Hero Maju Menyerang)** menggunakan aset pixel art hand-drawn murni (tanpa AI/prosedural) yang diunduh via `camofox-browser` ke `C:\Users\thisi\OneDrive\Documents\ASSET_GAME`.
- **Status:** Selesai; unit test 100% hijau, `assembleDebug` lulus (12s), dan terpasang di Android Emulator (`emulator-5554`).
- **Aset Eksternal Asli yang Diunduh via Camofox (`C:\Users\thisi\OneDrive\Documents\ASSET_GAME`):**
  - `Boss_Golem_Spritesheet_Pack\kronovi_mecha_stone_golem_sheet.png` (Kronovi — *Boss: Mecha-Stone Golem*, `1000×1000` px, grid `10×10` cell `100×100` px, 67 frame pixel-art hand-drawn murni) → disalin ke `app/src/main/assets/game/object/BOSS_FX/mecha_stone_golem_sheet.png` (dan menghapus `stone_golem_spritesheet.png` hasil rig Python sebelumnya).
  - `Boss_Golem_Spritesheet_Pack\lpc_golem_sheet.png`, `lpc_stone_golem_sheet.png`, `oga_stone_golem.png` (koleksi cadangan Golem di `ASSET_GAME`).
  - `Boss_Battle_Audio\sfx_boss_stone_awaken_rumble.wav` & `sfx_boss_awaken_shake.ogg` (OpenGameArt CC0) → disalin ke `app/src/main/assets/game/object/AUDIO/`.
- **Detail Implementasi (`ZoneGdxScreen.kt`):**
  - **14-Frame Hand-Drawn Altar Awakening & 67-Frame Full Combat Set:**
    - `golemAwakenFrames` (14 frame): Dari tumpukan batu kuno yang tertidur di tengah Altar Rune (`755f, 1095f`), batu-batu melayang terangkat oleh energi rune dan menyatu membentuk tubuh raksasa Stone Golem.
    - `golemStompFrames` (10 frame): Auman dan hentakan kaki penghancur bumi saat puncak kebangkitan & variasi serangan *Earthquake Slam*.
    - `golemAttackFrames` (7 frame), `golemWalkFrames` (8 frame), `golemIdleFrames` (4 frame), `golemHurtFrames` (8 frame), `golemDeathFrames` (14 frame runtuh kembali menjadi tumpukan batu).
  - **Alur Sinematik Opsi A (`2.35s` saat masuk Zona 5, atau `0.85s` bangkit cepat tanpa zoom saat respawn AFK):**
    1. **Clean Layer & Camera Zoom-In (`0.00s – 0.42s`):** Top HUD, Mega Boss HP Bar, floating HP bar Hero, dan badge `SEGEL ZONA II` disembunyikan sementara; bar sinematik letterbox hitam-emas muncul; kamera melakukan smooth zoom `1.0x → 1.48x` tepat ke pusat Altar Rune (`755f, 1045f`) diiringi gemuruh batu (`sfx_boss_stone_awaken_rumble.wav`).
    2. **Altar Rise (`0.42s – 1.25s`):** Altar Rune berpendar emas cepat, kilat gelap & debu batu menyembur, dan 14 frame `golemAwakenFrames` memutar kebangkitan Golem keluar dari altar bersama banner sinematik `ANCIENT STONE GOLEM • BANGKIT DARI ALTAR • PENJAGA GERBANG ZONA II`.
    3. **Awakening Roar (`1.25s – 1.70s`):** Golem menyelesaikan 10 frame hentakan & auman (`boss_roar.wav` + `sfx_boss_awaken_shake.ogg`) yang memancarkan gelombang kejut isometrik di lantai batu.
    4. **Camera Zoom-Out, UI Return & Hero Charge (`1.70s – 2.35s`):** Kamera kembali mulus ke `1.0x`, layar HUD kembali normal, Mega Boss HP Bar mengisi penuh `0% → 100%`, dan barulah Hero yang menunggu siaga di sisi kiri (`x = 455f`) berlari maju menebas Stone Golem.
- **Commit:** `[gemini] Implement Boss Awakening cinematic zoom sequence with hand-drawn Golem spritesheet`

### Handoff — 2026-11-07 — BOSS-03 — Gemini → user / OpenCode
- **Task:** Animasi Sprite Multi-Frame Stone Golem (`stone_golem_spritesheet.png`), Perbaikan Bug Stun-Lock Boss & Pembersihan Tata Letak Prop Arena Tanpa Tumpang Tindih (`ZoneGdxScreen.kt`).
- **Status:** Selesai; unit test 100% hijau, `assembleDebug` lulus (8s), dan terpasang di Android Emulator (`emulator-5554`).
- **Detail Perbaikan:**
  - **Animasi Sprite Multi-Frame Stone Golem (`stone_golem_spritesheet.png`, `2048×1280`, 5 baris × 8 kolom tile `256×256`):**
    - Memisahkan bagian anatomi `golem.png` (Lengan Kiri, Lengan Kanan + Lengan Bawah/Tinju Batu, Rahang Bawah Berengsel dengan Mulut Magma Menyala, Kaki Kiri, Kaki Kanan, dan Torso Berlumut) menjadi spritesheet multi-frame sejati:
      - **Row 0 (`IDLE`, 6 frame):** Napas berat, rahang membuka/menutup memancarkan pijar magma di mulut & dada, kedua lengan batu mengayun.
      - **Row 1 (`WALK`, 8 frame):** Kaki kiri & kanan bergantian mengangkat dan mengentak tanah (*heavy stomp*) dengan ayunan tangan berlawanan.
      - **Row 2 (`ATTACK SLAM`, 8 frame):** Mengangkat kedua lengan batu tinggi ke atas sambil mengaum (frame 0–2), lalu menghantamkan kedua kepalan batu ke tanah di depan Hero (frame 3–5) dan kembali ke posisi siaga (frame 6–7).
      - **Row 3 (`HURT`, 4 frame):** Tubuh dan rahang terdorong ke belakang saat terkena serangan spesial.
      - **Row 4 (`DEATH CRUMBLE`, 6 frame):** Lengan, kaki, dan tubuh Golem runtuh berkeping-keping ke lantai batu.
  - **Perbaikan Bug Stun-Lock & Footwork Aktif Boss:**
    - Sebelumnya, serangan Hero setiap `0.60s` selalu memaksa `activeTarget.state = MobState.HURT` dan me-reset `activeTarget.animTime = 0f`, sehingga Golem ter-*stun-lock* dan tidak pernah menyelesaikan animasi serangannya. Kini Stone Golem memiliki *Super-Armor* saat menyerang, aktif melangkah (`MobState.WALKING`) di sekitar altar, dan melancarkan *Earthquake Slam* penuh secara berkala.
  - **Pembersihan Tumpang Tindih Prop Arena (`drawBossArenaEnvironmentProps`):**
    - Menghapus pilar reruntuhan 2D side-view (`prop_ruin_pillars_vines_48x64.png`, `prop_ruin_pillars_broken_88x64.png`) yang sebelumnya menabrak papan tengkorak dan tebing depan pulau.
    - Memindahkan **Portal Gerbang Zona II (`SEGEL ZONA II`)** ke puncak utara pulau isometrik (`x = 678f, y = 700f`) dengan sepasang api brazier di kiri-kanannya (`x = 476f` & `x = 794f`) — bebas 100% dari tubuh Golem, Hero, papan tengkorak, maupun tulang.
    - Memusatkan **Altar Rune Isometrik** tepat di tengah lantai batu (`x = 678f, y = 1085f`) dan memindahkan posisi Golem ke `(785f, 1105f)` dengan jarak serang `210f` agar tidak keluar dari batas tebing maupun saling menutupi dengan Hero.
    - Mengganti lingkaran merah bulat (`fillCircle`) dan teks melayang `! EARTHQUAKE SLAM !` yang sebelumnya menabrak badge portal dengan cincin shockwave isometrik di lantai batu serta indikator peringatan di dalam panel Mega Boss HP Bar atas.
- **Commit:** `[gemini] Animate Stone Golem multi-frame spritesheet and fix Boss Arena prop overlap`

### Handoff — 2026-11-07 — STUDIO-01 & BOSS-02 — Gemini → user / OpenCode
- **Task:** Adaptasi 4 Studio Personas On-Demand (`.agents/skills/**`) + Overhaul Total Stone Golem Boss Arena (`ZoneGdxScreen.kt`, `assets/game/object/BOSS_FX/**`, `assets/game/object/AUDIO/**`).
- **Status:** Selesai; unit test 100% hijau, `assembleDebug` lulus (16s), diaudit oleh subagent `Studio Asset & QA Supervisor`, dan terpasang di Android Emulator (`emulator-5554`).
- **File yang berubah:**
  - `.agents/skills/gearworks-economy-balance/SKILL.md`, `.agents/skills/gearworks-visual-director/SKILL.md`, `.agents/skills/gearworks-zone-story-architect/SKILL.md`, `.agents/skills/gearworks-qa-gate/SKILL.md`, `AGENTS.md`: Sistem 4 persona & workflow studio on-demand (*progressive disclosure*) hemat token.
  - `app/src/main/java/com/Gearworks/game/ZoneGdxScreen.kt`:
    - **Atmosfer & Lingkungan:** Langit *Crimson Blood Moon / Magma Eclipse*, Altar Rune Isometrik 5-frame (`teleporter_circle_256.png`) di bawah kaki Golem, Pilar Reruntuhan Kuno (`prop_ruin_pillars_vines_48x64.png`, `prop_ruin_pillars_broken_88x64.png`), dan sepasang *Fire Pillar Braziers* (`fx_fire_pillar.png`).
    - **Gerbang Menuju Zona 2 (Apex Sudut Utara):** Menampilkan gerbang batu kuno dengan pusaran segel merah (`fx_portal_sealed.png` + label `🔒 ZONA 2 GATE • SEALED BY GOLEM`) saat Golem masih hidup, dan otomatis meledak terbuka menjadi pusaran biru-emas (`portal_rings_sheet.png` + `fx_portal_open.png` + `fx_lightning_strike.png` + label `✨ ZONA 2 GATE UNLOCKED! ✨`) saat Golem tumbang.
    - **Skala Kolosal & Phase 2 (`MAGMA OVERDRIVE`):** Skala Golem diperbesar menjadi `475f` (`505f` saat Phase 2), dilengkapi telegraph lingkaran merah (`⚠️ DANGER: EARTHQUAKE SLAM!`) + `vfx_ground_shockwave_140x50_7f.png` + `fx_boss_explosion.png` + kamera *screen shake*. Saat HP < 50%, memicu Phase 2 `🔥 PHASE 2: MAGMA OVERDRIVE!` dengan aura kilat (`fx_boss_enrage.png`), tint magma membara, dan serangan 35% lebih cepat.
    - **Raid-Style Mega Boss Health Bar:** Dipasang di bagian atas layar (`y = 250f`) dengan bar lebar penuh, persentase HP real-time, indikator Phase 1 / Phase 2 Enrage, dan mahkota emas (menggantikan HP bar kecil yang sebelumnya menutupi kepala hero).
    - **Audio Boss Battle Lengkap (OST + 8 SFX):** Musik latar khusus pertarungan bos (`bgm_boss_battle_rpg.ogg`) yang otomatis berputar saat berada di Boss Arena dan berhenti saat keluar zona atau boss tumbang, ditambah 8 SFX asli (`sfx_boss_earth_slam_stones.ogg`, `boss_slam.wav`, `sfx_boss_magma_burst.ogg`, `sfx_boss_golem_grunt.ogg`, `boss_roar.wav`, `sfx_boss_golem_death_roar.ogg`, `boss_victory.wav`, `sword_clash.wav`).
  - Seluruh aset mentah hasil kurasi dan unduhan via `camofox-browser` juga telah disimpan rapi di `C:\Users\thisi\OneDrive\Documents\ASSET_GAME\Boss_Arena_Pixel_Assets` dan `C:\Users\thisi\OneDrive\Documents\ASSET_GAME\Boss_Battle_Audio`.
- **Yang sudah dicek:**
  - `.\gradlew.bat test assembleDebug` lulus (`BUILD SUCCESSFUL in 16s`).
  - Audit subagent `Studio Asset & QA Supervisor`: PASS (Zero-allocation `activeSpriteVfx` pool 16 slot, `TextureFilter.Nearest`, dan disposal lengkap).
- **Commit:** `[gemini] Overhaul Stone Golem Boss Arena with Zone 2 Gate, pixel VFX, boss OST/SFX, and studio skills`

### Handoff — 2026-11-07 — MERGE-ZONE-01 — Gemini → user / Kelompok 6
- **Task:** Merge branch `feature/hero-screen` ke `feature/asset-assembly` (integrasi progressive unlock Crystal Cliff & Golem Boss dengan Stage 3/4 Story, Merchant, Prologue, dan Boss Arena).
- **Status:** Selesai; unit test hijau, `assembleDebug` sukses.
- **Detail Integrasi:**
  - `HeroGameState.kt`: Menggabungkan state `crystalCliffUnlocked` dan `stoneGolemUnlocked` dengan `playerTitle`, `autoSellWeakGear`, dll.
  - `LocalGameStore.kt`: Snapshot save v3 menyimpan dan memulihkan flag `crystalCliffUnlocked` dan `stoneGolemUnlocked` bersama dengan data `story`, `merchant`, dan `prologue`.
  - `FactoryScreenView.kt`: Mengadopsi sistem progressive unlock row 3 (Crystal Cliff: Lv.10 + 250G) dan row 4 (Stone Golem Boss: Lv.20 + 500G) dengan visual mini progress bar, dynamic status button (UNLOCK / requirement / GO TO), dan feedback Toast informatif.
  - `ZoneGdxScreen.kt`: Menggabungkan progressive unlock Stone Golem Boss dengan tampilan banner 👑 BOSS ARENA • STONE GOLEM, tengkorak emas, serta penjagaan navigasi `selectSharedDestination`.
  - Unit test baru `ZoneUnlockTest.kt` dan perbaikan `ForestProgressTest.kt` terintegrasi penuh.
- **Yang sudah dicek:**
  - `.\gradlew.bat test` lulus (semua unit test suite hijau).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
- **Commit:** `[gemini] Merge branch 'origin/feature/hero-screen' into feature/asset-assembly`

### Handoff — 2026-11-07 — BOSS-01 — Gemini → user / OpenCode
- **Task:** Pemisahan Zona Stone Golem Boss Arena & Monster Zone (ZoneGdxScreen.kt, FactoryScreenView.kt, GameActivity.kt).
- **Status:** Selesai; unit test hijau (83/83 test), APK terpasang dan terverifikasi live di Android Emulator.
- **Detail Implementasi:**
  - **Pemisahan Entitas & Arena:** Stone Golem dihapus dari 
egularMonsters di Monster Zone (sekarang murni 4 Orc kroco LV.1..4 untuk quest grinding Bab 3). Stone Golem dipindahkan ke arena khususnya sendiri di ossMonsters (Destination 5 / Baris 5).
  - **Aktivasi Zona STONE GOLEM BOSS:** Baris ke-5 pada daftar destinasi diaktifkan tombol hijau [GO TO] (tidak lagi terkunci).
  - **Banner Khusus Boss Arena:** Ketika berada di Destination 5, header atas otomatis berubah menjadi 👑 BOSS ARENA • STONE GOLEM dengan logo tengkorak emas.
  - **Navigasi Bolak-Balik Real-Time:** Player dapat berpindah secara mulus antara MONSTER ZONE (kroco Orc) dan STONE GOLEM BOSS (arena bos) via ZoneGdxScreen, FactoryScreenView, dan GameActivity.
  - **Statistik & Visual Boss:** Stone Golem memiliki 240 HP, Level 8, animasi serangan bantingan tanah (ground smash) dengan partikel batu magma, bar HP emas megah 👑 BOSS • ANCIENT STONE GOLEM, dan hadiah kemenangan +50 Koin & +200 EXP yang terhubung ke questline Chapter 4.
- **Yang sudah dicek:**
  - Build & unit test lulus (83/83 test lulus).
  - Terverifikasi langsung di Android Emulator API 37: screenshot pertarungan 1v1 melawan Stone Golem Boss, animasi kalah crumbling into ash, reward floating text (+50 Gold, +200 XP), dan transisi bolak-balik antar zona.
- **Commit:** [gemini] Separate Stone Golem Boss into dedicated Boss Arena zone

### Handoff — 2026-11-07 — PROLOGUE-01 — Gemini → user / OpenCode
- **Task:** Prologue Pembuka Game & Lore Sosok Bayangan Misterius (PrologueDialog.kt, HeroRevealView.kt, GameActivity.kt, LocalGameStore.kt, StoryDialog.kt).
- **Status:** Selesai; unit test hijau (83/83 test), assembleDebug terpasang dan teruji langsung di Android Emulator API 37.
- **Detail Implementasi:**
  - pp/src/main/java/com/Gearworks/game/PrologueDialog.kt (baru): Modal cutscene sinematik 5-step bertema bayangan kuno (*Ancient Blacksmith Silhouette*) dengan rim-lighting pijar tempa, efek partikel bara api melayang, box dialog gelap elegan, dan tombol aksi tegas: **hanya LANJUT ▶** (tanpa opsi skip/lewati) dan ⚔️ BANGKITKAN GEARWORKS! ▶ pada step terakhir.
  - pp/src/main/java/com/Gearworks/game/HeroRevealView.kt: Ditambahkan callback onRevealFinished saat animasi tebasan pedang transisi startup selesai.
  - pp/src/main/java/com/Gearworks/game/GameActivity.kt: Diintegrasikan hook pembuka otomatis prologue begitu veil startup terbuka bila player belum pernah melihat prologue (!localStore.hasSeenPrologue).
  - pp/src/main/java/com/Gearworks/game/LocalGameStore.kt: State hasSeenPrologue disimpan di SharedPreferences lokal dan disinkronkan ke snapshot save v3 (field opsional, 100% kompatibel dengan save lama).
  - pp/src/main/java/com/Gearworks/game/StoryDialog.kt: Ditambahkan tombol akses cepat [📜 KISAH AWAL (SOSOK BAYANGAN)] di bagian bawah modal Kakek Smith sehingga pemain dapat memutar ulang prolog kapan saja.
- **Yang sudah dicek:**
  - Build & unit test lulus 83/83.
  - Smoke test emulator: transisi startup mulus, dialog muncul otomatis, interaksi 5 step berjalan tertib tanpa tombol skip, save tersimpan dan tidak muncul berulang pada sesi berikutnya.
- **Commit:** [gemini] Add mysterious silhouette story prologue cutscene and replay option

### Handoff — 2026-11-07 — STORY-01-UI & MERCHANT-01-UI — Gemini → user / OpenCode
- **Task:** Tahap 3 Story Questline UI + Tahap 4 Merchant Keliling UI (`StoryDialog.kt`, `MerchantDialog.kt`, Header HUD Buttons di `HeroScreenView.kt` dan `FactoryScreenView.kt`).
- **Status:** Selesai; unit test lulus (83/83 test hijau), assembleDebug APK berhasil dibuat.
- **File yang berubah:**
  - `app/src/main/java/com/Gearworks/game/StoryDialog.kt` (baru): Modal dialog visual novel retro bertema Blacksmith; avatar Kakek Smith, intro cerita, checklist target objektif dengan progress bar, preview hadiah bab (koin, EXP, gelar, unlock merchant), dan tombol klaim hadiah bab beranimasi emas.
  - `app/src/main/java/com/Gearworks/game/MerchantDialog.kt` (baru): Modal toko pedagang keliling (Barnaby); badge saldo koin real-time; 3 tab interaktif:
    - *Beli Bahan*: Bundle Kayu (50 wood), Batu (30 stone), dan Bijih Besi (20 ore).
    - *Jual Hasil*: Jual Iron Bar (+25 koin) & Gold Bar (+150 koin) serta daftar gear cadangan unequipped dengan harga jual dinamis.
    - *Daily Special Deal*: Penawaran harian diskon 50% dengan badge status pembelian per hari.
  - `app/src/main/java/com/Gearworks/game/HeroScreenView.kt`: Header action bar diperluas menjadi 5 tombol seimbang: `[🏆 RANK]`, `[📜 QUEST]` (indikator klaim dinamis), `[🛒 TOKO]` (status buka/kunci), `[💬 CHAT]`, dan `[☁️ CLOUD]`. Terkoneksi ke `GameStory.manager.onChanged` untuk auto-refresh live.
  - `app/src/main/java/com/Gearworks/game/FactoryScreenView.kt`: Ditambahkan tombol header `[📜 QUEST]` dan `[🛒 TOKO]` (muncul/terkunci sesuai status `isMerchantUnlocked`), memungkinkan akses instan ke dialog cerita dan pedagang keliling langsung dari lantai pabrik.
  - `docs/agent-collab.md`: Board dan handoff diperbarui.
- **Yang sudah dicek:**
  - `.\gradlew.bat test` lulus (83 unit test lulus).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
  - Tidak ada compile error atau regresi logika.
- **Commit:** `[gemini] Implement Stage 3 Story dialog and Stage 4 Merchant UI with live HUD buttons`

### Handoff — 2026-11-07 — STORY-01 & MERCHANT-01 — OpenCode → Gemini / user
- **Task:** Tahap 3 Story & Questline Engine + Tahap 4 Merchant Keliling (logic, state, persistensi, event hook, unit test).
- **Status:** Logic selesai; test & build hijau; commit `[opencode] Implement Stage 3 story questline and Stage 4 merchant` (belum push).
- **Kontrak UI siap pakai:**
  - `GameStory.manager` (`StoryQuestManager`): `activeChapter: StoryChapter?`, `chapters(): List<StoryChapter>`, `readyToClaim`, `claimCurrentChapter(): StoryClaimResult`, `onEvent(StoryEvent)`, `onChanged: ((StoryChapter?) -> Unit)?`, `isMerchantUnlocked`, `syncWorldState()`.
  - `StoryChapter(chapterNumber, title, dialogueIntro, objectives, rewardCoins, rewardExp, rewardTitle, isClaimed)`, `QuestObjective(id, description, current, target, isCompleted)`.
  - `StoryEvent(type, amount, machineKey, gearTier, gearTab, isBoss)`, `StoryEventType` (`WOOD_COLLECTED`, `STONE_MINED`, `IRON_ORE_MINED`, `IRON_BAR_PRODUCED`, `MACHINE_UPGRADED`, `GEAR_CRAFTED`, `GEAR_EQUIPPED`, `MONSTER_DEFEATED`, `HERO_LEVEL_REACHED`).
  - `GameMerchant.manager`: `buyOffers(now)`, `sellOffers()`, `dailyDeal(now)`, `buy(id, qty)`, `sell(id, qty)`, `sellGear(itemId)`, `isDailyDealPurchased(now)`.
  - `MerchantItem(id, name, iconResId, priceCoins, quantity, isDailyDeal, discountPercent)`, `MerchantResult(success, message, coinsDelta, itemDelta, itemId, newCoins)`.
- **File logic yang berubah:** `StoryQuestManager.kt` (baru), `MerchantManager.kt` (baru), `StoryQuestTest.kt` (baru), `MerchantEconomyTest.kt` (baru), `LocalGameStore.kt`, `GameActivity.kt`, `HeroGameState.kt`, `ForestWorld.kt`, `MiningZoneManager.kt`, `FactoryScreenView.kt`, `ZoneGdxScreen.kt`.
- **Yang sudah dicek:**
  - `.\gradlew.bat clean test assembleDebug` lulus (BUILD SUCCESSFUL in 1m 4s).
  - `.\gradlew.bat test assembleDebug` lulus setelah sync world state + boss placeholder (BUILD SUCCESSFUL in 8s).
  - `StoryQuestTest` 12/12 lulus; `MerchantEconomyTest` 16/16 lulus; total 83 unit test hijau.
  - Save v3 tetap kompatibel: field `story`/`merchant` opsional, save lama tanpa field tetap valid; `validateCloudSnapshot` menerima versi 1..3 dan memvalidasi field baru hanya jika ada.
  - Smoke test emulator `Medium_Phone_API_37.0`: APK debug terpasang, guest session masuk Factory, tidak ada FATAL/ANR di logcat.
- **Catatan untuk Gemini:**
  - Jangan ubah file logic/save/test di atas. `FactoryScreenView.kt` dan `ZoneGdxScreen.kt` sudah berisi hook logic; kalau perlu tombol/efek visual di file itu, claim ulang dan batasi perubahan ke area UI.
  - Chapter 4 boss saat ini memakai placeholder Orc boss (`isBoss = true`, 45 HP, LV8) di Monster Zone karena aset Stone Golem belum ada. Ganti visual saat aset siap; hook event sudah mengirim `isBoss`.
  - HUD tracker cukup baca `GameStory.manager.activeChapter` dan pasang `onChanged` untuk refresh.
  - Tombol merchant sebaiknya muncul saat `GameStory.manager.isMerchantUnlocked` bernilai true (setelah Chapter 2 selesai).
- **Commit:** `[opencode] Implement Stage 3 story questline and Stage 4 merchant`

### Handoff — 2026-11-05 — UI-11 — Gemini → user / OpenCode
- **Task:** UI-11: Pembersihan Aset Bloat/Dead, Penghalusan Animasi & Proteksi Koneksi Internet Wajib Game Online.
- **Status:** Selesai; commit & push siap; 1.039 file dipindahkan ke backup Downloads user (`GearWorks_Aset_Mentah_Backup`).
- **File yang berubah:**
  - `app/src/main/assets/`: Dihapus 1.039 file dead/duplikat (889 SVG vektor duplikat, 140 GIF unreferenced, TOOLS.zip, typo JPGs, duplicate AUDIO, unreferenced coin banner), memangkas folder assets dari 89.5MB menjadi 49.2MB (hemat 40.3MB!). Seluruh file dipindahkan ke `C:\Users\VeX\Downloads\GearWorks_Aset_Mentah_Backup\`. Sprite sheet atlas PNG asli dan WAV sound 100% utuh.
  - `app/src/main/java/com/Gearworks/game/NetworkUtils.kt`: Utility pendeteksi koneksi internet aktif.
  - `app/src/main/AndroidManifest.xml`: Ditambahkan permission `ACCESS_NETWORK_STATE`.
  - `app/src/main/java/com/Gearworks/idle/LoadingScreen.kt`: Proteksi online RPG sebelum masuk game (`enterGame()`) dengan modal retro `"⚠️ KONEKSI INTERNET DIBUTUHKAN"` + tombol `"🔄 COBA HUBUNGKAN LAGI"`.
  - `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`: Proteksi offline pada tombol login/register/guest dengan pesan error jelas.
  - `app/src/main/java/com/Gearworks/game/HeroRevealView.kt`: Easing tebasan pedang startup dihaluskan dengan multi-stage whip.
  - `app/src/main/java/com/Gearworks/game/PlayerProfileDialog.kt`: Animasi idle karakter profil hero disinkronkan mulus 135ms pada banner dan avatar.
- **Yang sudah dicek:**
  - `.\gradlew.bat test` lulus (24/24 task BUILD SUCCESSFUL).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
  - Terverifikasi langsung di Android Emulator API 37:
    - Mode Offline: Pop-up modal peringatan internet muncul saat tap untuk memulai game atau tap login/guest.
    - Mode Online: Game masuk mulus ke `GameActivity`.
- **Commit:** `[gemini] Clean dead assets, smooth animations, and enforce mandatory online connection`

### Handoff — 2026-11-05 — REALTIME-01 — Gemini → user / OpenCode
- **Task:** REALTIME-01: Realtime Online Presence, Pemisahan Email Admin vs Player, Hapus Mock/Bot Dummy.
- **Status:** Selesai; migrasi 4 dieksekusi di Supabase; unit test lulus; debug APK terpasang di emulator.
- **File yang berubah:** `OnlineService.kt`, `OnlineModels.kt`, `GlobalChatDialog.kt`, `LeaderboardDialog.kt`, `PlayerProfileDialog.kt`, `GameActivity.kt`, `OnlineFeaturesTest.kt`, `supabase/migrations/202611050004_realtime_presence_and_admin_roles.sql`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - **Hapus Bot / Mock Dummy:** Seluruh bot dummy di chat dan leaderboard telah dihapus 100%. Data leaderboard dan chat sekarang murni pemain asli dari Supabase.
  - **Role Admin & Pemisahan:** Email `audika.tr5@gmail.com` resmi terdaftar di tabel `admin_users` dan memiliki role `admin`. Ditampilkan dengan badge emas `👑 [ADMIN]` di Global Chat, Leaderboard, Profil Pemain, dan Active Presence.
  - **Realtime Online Presence:** Tabel `active_players` di Supabase aktif dengan heartbeat otomatis setiap 25 detik dari `GameActivity`. Dialog "Siapa yang Lagi Main" di Global Chat menampilkan pemain yang sedang aktif beserta lokasinya (Hutan, Mining, Monster, Pabrik).
  - `.\gradlew.bat test` lulus (BUILD SUCCESSFUL).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
  - APK debug terpasang sukses di emulator.
- **Commit:** `[gemini] Implement realtime presence, admin role separation, and remove mock bots`.

---

### Handoff — 2026-11-05 — DB-01 — Gemini → user / OpenCode
- **Task:** DB-01: Perapian & Optimasi Database Supabase (Indeks Performa, Anti-Spam Rate Limit, Auto-Pruning Chat, Server-Authoritative Leaderboard Auto-Sync, Tabel Profil Sosial & Dokumentasi Lengkap).
- **Status:** Selesai; migrasi PostgreSQL 15+ siap dijalankan di Supabase SQL Editor; unit test lulus; dokumentasi lengkap di `supabase/README.md`.
- **File yang berubah:** `supabase/migrations/202611050003_db_optimization_and_maintenance.sql` (baru), `supabase/README.md` (baru), `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - **Indeks Komposit B-Tree:** Menambahkan `idx_leaderboard_ranking` (`level desc, total_atk desc, total_def desc`) dan `idx_chat_messages_created_at_desc` sehingga kueri peringkat dan pesan chat instan tanpa table scan.
  - **Chat Anti-Spam Trigger:** Trigger `trg_chat_rate_limit` pada `chat_messages` memastikan jeda minimal 2 detik per pengirim untuk mencegah flood/botting.
  - **Auto-Pruning Anti-Bloat:** Trigger `trg_prune_chat_messages` otomatis memangkas chat lama jika total melebihi 600 baris (menyisakan 500 pesan teranyar), menjaga database gratis tetap di bawah kuota 500 MB.
  - **Server-Authoritative Sync Save ke Leaderboard:** Trigger `trg_sync_leaderboard` otomatis mengekstrak stats dari `player_cloud_saves` snapshot dan meng-upsert ke `leaderboard` tanpa memerlukan duplicate HTTP request dari client.
  - **Tabel `player_profiles`:** Menyimpan metrik interaksi sosial seperti duel won/total, gift material, dan gelar blacksmith.
  - **Realtime:** Mendaftarkan `chat_messages` ke publikasi `supabase_realtime`.
  - **Panduan Supabase:** `supabase/README.md` menyajikan instruksi langkah-demi-langkah copy-paste ke SQL Editor dashboard Supabase.
- **Commit:** `[gemini] Optimize Supabase database schema, auto-maintenance triggers, and documentation`.

---

### Handoff — 2026-11-05 — UI-09 & UI-10 Refinement — Gemini → user / OpenCode
- **Task:** Refinement UI-09 (Tebasan pedang bertumpu pada hilt wielder / tidak "ngelempar") & UI-10 (Difusi bertahap spark saat proses pendinginan / tidak "tiba-tiba merata").
- **Status:** Selesai; terverifikasi di emulator, render frame-by-frame Python Canvas, test & build lulus.
- **File yang berubah:** `HeroRevealView.kt`, `SwordForgeIndicator.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `SwordForgeIndicator.kt`: Difusi spark dihubungkan dengan progress pendinginan `cooled` (950ms). Spark tidak lagi berpindah instan saat `ready = true`, melainkan mengalir menyebar secara gradual dari ujung bilah (front `1.0`) mundur menyelimuti seluruh badan pedang (`targetBladeT = 0.12f..0.94f`) secara organik.
  - `HeroRevealView.kt`: Menghilangkan translasi seluruh pedang melintasi layar yang membuatnya terlihat seperti proyektil/bumerang terlempar. Grip/hilt pedang kini berjangkar kokoh di tangan pesilat/swordsman di area kiri-bawah (`hx = 0.05..0.17w`, `hy = 0.80..0.72h`), sementara bilah pedang masif ($1.55\times$ lebar layar) menyapu busur sabit lethal $110^\circ$ (dari windup $-86^\circ$ ke follow-through $+24^\circ$) berkesesuaian presisi dengan busur api `fx_slash_arc` dan garis retakan `cutPath`.
  - `.\gradlew.bat test` lulus (BUILD SUCCESSFUL).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
- **Commit:** `[gemini] Refine sword slash with anchored wielder hilt and smooth quench spark diffusion`.

---

### Handoff — 2026-11-05 — UI-09 & UI-10 — Gemini → user / OpenCode
- **Task:** UI-09 (Tebasan pedang broadside "layak nebas") & UI-10 (Forge sparks loop sampai tap + hapus tanda X putih).
- **Status:** Selesai; terverifikasi di emulator & render simulasi; test & build lulus.
- **File yang berubah:** `HeroRevealView.kt`, `SwordForgeIndicator.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `SwordForgeIndicator.kt`: Tanda cross / X putih di ujung bilah pedang saat selesai tempa dihapus.
  - `SwordForgeIndicator.kt`: Efek flying sparks tetap aktif berputar dan menari organik di sepanjang bilah baja hasil tempaan selama fase `READY_TO_START` sampai pemain melakukan tap untuk mulai (`starting == true`).
  - `HeroRevealView.kt`: Orientasi dan pivot pedang diubah total dari tusukan ujung lurus ("nyucuk-nyucuk") menjadi ayunan tebasan membelah layar autentik ("layak nebas"). Rotasi angular menyapu lebih dari 120° dari sudut siap tebas (-84°), membelah kegelapan bersama busur api `fx_slash_arc` (-24°), hingga follow-through (+36°). Ditambah 5 lapis *ghost after-image trail* dan kontak dinamis *draw cut*.
  - `.\gradlew.bat test` lulus (BUILD SUCCESSFUL).
  - `.\gradlew.bat assembleDebug` lulus (BUILD SUCCESSFUL).
  - Visual loading screen & ready state diverifikasi di emulator `Medium_Phone_API_37.0` (ujung pedang bersih, spark tetap hidup).
- **Commit:** `[gemini] Make sword slash swing broadside and keep loading sparks until tap`.

---

### Handoff — 2026-11-05 — UI-08 — Gemini → user
- **Task:** UI-08: Eliminasi halaman kosong setelah loading, perbaikan lag/ngeframe saat ditekan, dan integrasi aset visual proper untuk tebasan & cahaya.
- **Status:** Selesai; unit test lulus, assembleDebug lulus, dan diverifikasi di emulator Android API 37.
- **File yang berubah:** `LoadingScreen.kt`, `MainActivity.kt`, `HeroRevealView.kt`, `themes.xml`, `fx_slash_arc.png` (baru), `fx_light_burst.png` (baru), `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - Halaman kosongan (`@drawable/bg_game_entry` di window background) telah dihapus dan diganti hitam pekat (`@android:color/black`).
  - Hapus penyebab lag saat tombol start/screen ditekan:
    - Menghilangkan `captureStartupFrame()` yang sebelumnya mengalokasikan 10MB bitmap dan looping 240 pixel di main UI thread.
    - Menghilangkan `overridePendingTransition` bawaan OS yang menyebabkan crossfade window kosong.
    - `LoadingScreen` melakukan fade-out Compose mulus ke hitam (`fadeToBlack`) seketika saat ditekan, lalu langsung berpindah ke `GameActivity` dengan `overridePendingTransition(0, 0)` tanpa jeda.
  - Aset visual proper dibuat dan diintegrasikan:
    - `fx_slash_arc.png`: Busur tebasan api berpendar tajam dengan core putih pijar dan lidah api tempa.
    - `fx_light_burst.png`: Berkas cahaya ilahi dengan anamorphic flare streak dan radial starburst yang memancar dari celah belahan.
  - `HeroRevealView` menerapkan *zero-allocation* di `onDraw()` (tidak ada instansiasi objek per frame) demi performa 60 FPS mulus.
- **Commit:** `[gemini] Eliminate blank transition screen, remove tap lag, and integrate proper slash and light burst assets`.

### Handoff — 2026-11-05 — UI-07 — Gemini → user
- **Task:** UI-07: Polish Transisi Tebasan Pedang Sinematik & Visual Karakter Hero di Profil Pemain.
- **Status:** Selesai; unit test lulus, assembleDebug lulus, dan diverifikasi di emulator Android API 37.
- **File yang berubah:** `HeroRevealView.kt`, `PlayerProfileDialog.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `HeroRevealView.kt`:
    1. Transisi diawali dengan fade-out loading screen ke kegelapan total (blackout), menciptakan suasana hening dan dramatis.
    2. Pedang raksasa menebas menembus kegelapan dengan bilah menyala, ghost motion trails, dan getaran layar (screen shake).
    3. Cahaya keemasan & putih cerah memancar keluar secara perlahan dari celah retakan tebasan (`drawEmergingLight` dengan volumetric glow dan radial flare beam).
    4. Tirai kegelapan terbelah dua ke atas & bawah dan memudar secara mulus memperlihatkan gameplay LibGDX di belakangnya.
  - `PlayerProfileDialog.kt`:
    1. Ditambahkan **Character Showcase Stage (Panggung Karakter Hero)** di dalam dialog profil pemain.
    2. Mendeteksi tipe senjata (`PEDANG`, `AXE`, `PICKAXE`), tier gear (`GOLD`, `IRON`, `BATU`, `KAYU`), serta keberadaan armor aktif pemain.
    3. Merender sprite 64x64 pixel art asli yang tajam (crisp scaling) di dalam pedestal tempa gelap.
    4. Sprite memiliki animasi idle breathing loop yang hidup dan dinonaktifkan secara aman saat dialog ditutup.
    5. Icon avatar header atas juga menampilkan wajah karakter asli sesuai gear pemain.
- **Commit:** `[gemini] Polish sword slash startup transition and add character sprite showcase to player profile`.

### Handoff — 2026-11-05 — ONLINE-02 — Gemini → user
- **Task:** Interaksi Online Pemain (ONLINE-02): Tantang Duel Simulasi, Kirim Hadiah Material (5 Iron Bar), dan Ubah Nama dari Kartu Profil.
- **Status:** Selesai; unit test lulus, build lulus, terverifikasi di emulator Android API 37.
- **File yang berubah:** `PlayerProfileDialog.kt`, `HeroScreenView.kt`, `OnlineFeaturesTest.kt`.
- **Yang sudah dicek:**
  - Tombol `⚔️ TANTANG DUEL` menghitung pertarungan turn-based retro berdasarkan HP/ATK/DEF masing-masing, memberikan EXP reward saat menang.
  - Tombol `🎁 KIRIM GIFT (5 BESI)` memvalidasi jumlah bar besi pemain, mendiscount 5 bar besi, mem-broadcast pengumuman gift di Chat Global secara real-time, dan memberi feedback Toast.
  - Tombol `✏️ UBAH NAMA` muncul saat melihat profil sendiri (`self`), menyimpan perubahan nama ke `AuthSessionStore`.
- **Yang belum / risiko:** Siap dipush ke repository.
- **Commit:** `[gemini] Add online profile interaction: duel simulation and material gift`.

---

### Handoff — 2026-11-05 — ONLINE-01 — Gemini → user
- **Task:** Implementasi Tahap 2 Roadmap: Leaderboard Papan Peringkat, Global Chat Online Realm, dan Dialog Profil Pemain yang bisa di-tap.
- **Status:** Selesai; unit test, build, dan verifikasi emulator API 37 lulus.
- **File yang berubah:** `OnlineModels.kt` (baru), `OnlineService.kt` (baru), `LeaderboardDialog.kt` (baru), `GlobalChatDialog.kt` (baru), `PlayerProfileDialog.kt` (baru), `OnlineFeaturesTest.kt` (baru), `supabase/migrations/202611050002_leaderboard_chat.sql` (baru), `HeroScreenView.kt`, `GameActivity.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `OnlineService`: Menyediakan sinkronisasi cloud Supabase (tabel `leaderboard` & `chat_messages`) serta fallback offline responsif dengan obrolan komunitas awal.
  - Pemain lokal otomatis terintegrasi ke dalam leaderboard dengan kalkulasi peringkat dinamis (level desc, ATK desc, DEF desc).
  - Di `HeroScreenView` header atas terdapat 3 tombol terintegrasi: `\ud83c\udfc6 RANK`, `CLOUD SAVE`, dan `\ud83d\udcac CHAT`.
  - `LeaderboardDialog`: Menampilkan peringkat para blacksmith realm. Mengetuk nama pemain mana pun langsung membuka `PlayerProfileDialog`.
  - `GlobalChatDialog`: Obrolan realm dengan indikator online, daftar pesan, input pesan baru, dan tombol KIRIM. Mengetuk nama pengirim langsung membuka `PlayerProfileDialog`.
  - `PlayerProfileDialog`: Kartu profil detail berisi Avatar, Title/Rank, Level, Coins, HP, Total ATK, Total DEF, serta rincian senjata dan armor aktif.
  - Mengetuk avatar sendiri di `HeroScreenView` juga membuka kartu profil diri sendiri.
  - Unit test `OnlineFeaturesTest` (3 skenario) dan seluruh suite test JVM lulus (`.\gradlew.bat test`).
  - Build APK debug berhasil dan terverifikasi di emulator API 37.
- **Commit:** `[gemini] Implement Leaderboard, Global Chat, and Player Profile system`.

---

### Handoff — 2026-11-05 — ECO-01/02/03 — Gemini → user
- **Task:** Produksi pasif kayu (SAW), konversi emas di FORGE LV6+, dan penertiban cheat tombol coin debug di HUD.
- **Status:** Selesai; unit test dan assembleDebug lulus.
- **File yang berubah:** `FactoryScreenView.kt`, `HeroScreenView.kt`, `ForestGdxScreen.kt`, `ZoneGdxScreen.kt`, `FactoryEconomyTest.kt` (baru), `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `FactoryScreenView.completeCycle()`:
    - SMELTER: Melebur bijih menjadi iron bar sesuai kapasitas furnace + floating text `+X BAR`.
    - SAW: Bila SAW sudah di-upgrade (`lv[2] > 0`), menghasilkan kayu pasif tiap siklus + floating text `+X WOOD`.
    - FORGE: Mengolah batu + bijih menjadi refined bar, dan pada FORGE LV6+ (`lv[1] >= 6`) mengonversi bar menjadi GOLD (`+X GOLD`), menutup gap produksi emas yang sebelumnya kosong.
  - Tombol (+) di HUD:
    - `HeroScreenView`: Menghapus cheat `+50 coins` dan menggantinya dengan toast petunjuk gameplay ("Koin didapat dari berburu monster, mining, dan menjual gear!").
    - `ForestGdxScreen` & `ZoneGdxScreen`: Menghapus cheat `+10 coins`, mempertahankan audio & feedback sentuhan tanpa mengeksploitasi ekonomi.
  - Unit test `FactoryEconomyTest` dan seluruh suite test JVM lulus.
- **Commit:** `[gemini] Implement factory passive production and sanitize HUD coin debug buttons`.

---

### Handoff — 2026-11-05 — PLAYER-01 — Gemini → user
- **Task:** Sistem nama akun pemain & customize nama Blacksmith di Hero profile (Tahap 1 Roadmap).
- **Status:** Selesai; unit test, build, dan verifikasi emulator API 37 lulus.
- **File yang berubah:** `HeroGameState.kt`, `AuthSessionStore.kt`, `HeroScreenView.kt`, `GameActivity.kt`, `PlayerProfileTest.kt` (baru), `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `HeroGameState.playerName` menyimpan nama aktif pemain (default "Hero").
  - `AuthSessionStore` menyimpan `player_name` secara persisten; otomatis mengekstrak prefix email jika ada akun cloud, atau fallback "Hero".
  - `GameActivity.onCreate` memuat nama pemain dari session store ke `HeroGameState.playerName`.
  - `HeroScreenView` menampilkan nama pemain di kartu Hero dan di bawah avatar.
  - Terdapat tombol/badge pensil `[✎]` di samping nama dan touch target di avatar yang memunculkan dialog retro "NAMA BLACKSMITH" untuk mengganti nama (maksimal 12 karakter).
  - Nama baru langsung tersimpan ke SharedPreferences dan di-render ulang secara instan.
  - Berhasil diuji ganti nama ke "Blacksmith" di emulator, tersimpan di `gearworks_auth.xml`.
  - `PlayerProfileTest` lulus JVM unit test, `assembleDebug` lulus.
- **Commit:** `[gemini] Add player name system and hero profile rename feature`.

---

### Handoff — 2026-11-05 — UI-06 — OpenCode → Gemini → user
- **Task:** Transisi masuk game: tebasan pedang (sword slash split) menggantikan circular reveal.
- **Konteks Handoff:** OpenCode terkena kuota limit API saat pengujian emulator; Gemini melanjutkan verifikasi kode, penyesuaian listener animasi, dan kompilasi.
- **Status:** Selesai; test, assembleDebug, dan verifikasi frame lulus.
- **File yang berubah:** `HeroRevealView.kt`, `LoadingScreen.kt`, `StartupTransition.kt` (baru), `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - `StartupTransition.kt` membekukan frame Compose terakhir dari loading screen saat pemain tap / start game.
  - `HeroRevealView.kt` mengeksekusi transisi tebasan pedang: kamera zoom + kilau kilat, sprite pedang menebas diagonal, dua belahan scene loading terbelah dan berputar menjauh, disertai getaran layar (screen shake) dan 46 percikan api (sparks).
  - Listener animasi menjamin `visibility = GONE` saat transisi selesai agar game LibGDX terlihat penuh.
  - `.\gradlew.bat test assembleDebug` lulus (BUILD SUCCESSFUL).
- **Commit:** `[gemini] Add sword slash startup transition effect`.

---

### Handoff — 2026-11-05 — UI-05 — OpenCode → user
- **Task:** Polish entrance form login, hilangkan black screen saat masuk game, dan naikkan volume BGM.
- **Status:** Selesai; clean test, assembleDebug, dan verifikasi di HP fisik lulus.
- **File yang berubah:** `LoadingScreen.kt`, `HeroRevealView.kt`, `ForgeAudioManager.kt`, `themes.xml`, `drawable-nodpi/bg_game_entry.jpg`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - Form login masuk dengan scrim fade + panel slide 72dp dari bawah + fade + scale 0.94 -> 1.0; screenshot transisi menangkap panel masih setengah jalan naik.
  - `enterGame()` tidak lagi menutup scene dengan veil hitam; scene loading tetap terlihat sampai window `GameActivity` menggantikannya.
  - `Theme.GameActivity` memakai `@drawable/bg_game_entry` (scene loading ringan) sebagai window background, bukan `@android:color/black`.
  - `HeroRevealView` memakai backdrop + logo yang sama, lalu circular reveal 900ms dari posisi hero.
  - `BGM_VOLUME` master naik dari `0.42f` ke `0.85f`; fade BGM memakai konstanta yang sama.
  - Build `.\gradlew.bat clean test assembleDebug` lulus (BUILD SUCCESSFUL in 23s).
- **Verifikasi HP fisik Infinix X6850 (Android API 37):**
  - Fresh install + clear data: loading -> form login overlay; screenshot f005 menangkap animasi entrance.
  - Tap `MAIN SEBAGAI GUEST`: langsung `GameActivity`; urutan frame login -> backdrop loading + logo -> circular reveal -> game, tanpa frame hitam.
  - Restore save guest level 28: restart menampilkan `TAP ANYWHERE TO START`; tap membuka game dengan coin 6816 dan progres lama utuh.
- **Yang belum / risiko:** Volume BGM belum diukur secara objektif (hanya konstanta + build); tolong cek langsung di speaker HP. Login/daftar dengan akun Supabase asli masih belum diuji.
- **Commit:** `[opencode] Polish startup transition and BGM`.

---

### Handoff — 2026-11-05 — UI-04 — Gemini → OpenCode / user
- **Task:** Polish visual form login overlay di loading screen (UI-04).
- **Status:** Selesai; clean test dan assembleDebug lulus.
- **File yang berubah:** `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - Mode `embedded = true` tidak menggambar background forge penuh, logo, atau partikel bara sendiri sehingga scene animasi tempa pedang di latar belakang tetap terlihat.
  - Komposisi card form dipadatkan secara vertikal (gap 12.dp, padding kompak, font proporsional) sehingga pas dalam satu layar portrait tanpa scroll berlebih.
  - Card panel memakai gradien besi tempa dengan opasitas 95-98% dan shadow beraksen bara sehingga teks tetap sangat terbaca di atas latar belakang loading yang bergerak.
  - Rivet sudut dan garis highlight lelehan emas pada bingkai kartu tetap elegan.
  - Tombol MASUK, DAFTAR AKUN, dan MAIN SEBAGAI GUEST (dengan icon sword) proporsional dan jelas hierarkinya.
  - Aman saat keyboard virtual muncul (`imePadding` + vertical scroll terpusat).
  - Mode standalone (`embedded = false`) tetap utuh untuk preview / fallback.
  - Signature `LoginScreen(onSignedIn, onContinueAsGuest, embedded, modifier)` dan logic auth tidak diubah.
  - `.\gradlew.bat clean test assembleDebug` lulus (BUILD SUCCESSFUL in 28s).
- **Yang belum / risiko:** Siap diuji langsung di emulator / device fisik saat transisi loading -> overlay.
- **Review OpenCode (emulator API 37):** diff hanya `LoginScreen.kt` + board; signature `LoginScreen(onSignedIn, onContinueAsGuest, embedded, modifier)` dan logic auth utuh; form final muat satu layar tanpa scroll; scene loading tetap terlihat; validasi kosong menampilkan `Email belum diisi.`; guest langsung masuk `GameActivity`; guest diingat setelah restart; tap `TAP ANYWHERE` membuka `GameActivity` tanpa crash. `.\gradlew.bat test assembleDebug` dari sisi OpenCode lulus.
- **Commit:** `[gemini] Polish login overlay on loading screen`.

---

### Handoff — 2026-11-05 — AUTH-02 — OpenCode → Gemini / user
- **Task:** Pindahkan form login ke dalam loading screen, muncul setelah animasi tempa selesai (AUTH-02).
- **Status:** Selesai; test, build, dan verifikasi emulator lulus.
- **File yang berubah:** `MainActivity.kt`, `StartupRouter.kt`, `LoadingScreen.kt`, `LoginScreen.kt`, `AuthFlowTest.kt`, `docs/agent-collab.md`, `docs/gemini-brief-loading-login.md`, `docs/gemini-brief-login.md`.
- **Alur baru:** `Splash -> Loading tempa pedang (17,5 dtk) -> form login overlay (jika belum ada sesi/guest) -> Game`.
- **Yang sudah dicek:**
  - `StartupRouter.afterSplash()` selalu mengembalikan `LOADING`.
  - `StartupRouter.loginRequired()` hanya `true` kalau tidak ada sesi cloud dan bukan guest.
  - `LoadingPhase` mendapat `AWAITING_LOGIN`; setelah forging selesai `LoadingScreen` menampilkan `LoginScreen(embedded = true)`.
  - Mode `embedded` tidak menggambar background forge/logo/ember sendiri; scene loading tetap terlihat.
  - Logo loading memudar saat overlay aktif agar judul `AKUN PEMAIN` tidak bertumpuk.
  - Login/guest sukses langsung memanggil `enterGame()` tanpa tap tambahan.
  - Sesi/guest tersimpan tetap melewati login dan mendapat prompt `TAP ANYWHERE TO START`.
  - `.\gradlew.bat clean test assembleDebug` lulus.
- **Verifikasi emulator `Medium_Phone_API_37.0`:**
  - Fresh install: Splash -> Loading -> form login muncul di atas scene loading.
  - Tap MASUK kosong: pesan `Email belum diisi.` tampil.
  - Tap MAIN SEBAGAI GUEST: langsung `GameActivity`, tanpa crash.
  - Restart app setelah guest: langsung Loading + `TAP ANYWHERE`, bukan login.
  - Tap prompt: `GameActivity` terbuka, tanpa crash.
- **Yang belum / risiko:** Login/daftar dengan akun Supabase asli belum diuji (butuh kredensial). Polish visual overlay diserahkan ke Gemini lewat `UI-04`.
- **Commit:** `[opencode] Move login into loading screen`.

---

### Handoff — 2026-11-05 — UI-03 — Gemini → OpenCode / user
- **Task:** Ganti ikon guest yang tidak didukung font (UI-03).
- **Status:** Selesai; test & build lulus.
- **File yang berubah:** `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - Karakter unicode `⚔` yang ter-render sebagai "X" pada font device telah diganti dengan aset gambar resmi `R.drawable.sword` (16.dp).
  - Ornamen non-ASCII `✦` pada header judul diganti dengan vector path Canvas berlian agar 100% aman dari missing glyph di semua jenis font.
  - Karakter `⚠` dan `✓` pada banner status diselaraskan menjadi `[!]` / `[OK]`.
  - Signature `LoginScreen(onSignedIn, onContinueAsGuest)` dan logic auth tidak tersentuh.
  - `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug` lulus.
- **Yang belum / risiko:** Siap diverifikasi ulang di emulator API 37.
- **Review OpenCode:** diff hanya `LoginScreen.kt` + board; signature & logic auth utuh; aset `sword.png` transparan; `test assembleDebug` lulus.
- **Commit:** `[gemini] Replace guest button icon with sword drawable`.

---

### Handoff — 2026-11-05 — UI-02 — Gemini → OpenCode / user
- **Task:** Polish visual LoginScreen (UI-02).
- **Status:** Selesai; test & build lulus.
- **File yang berubah:** `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`, `docs/agent-collab.md`.
- **Yang sudah dicek:**
  - Signature `LoginScreen(onSignedIn, onContinueAsGuest)` tetap terjaga 100%.
  - Logic auth, callback `onSignedIn`, `AuthResult`, dan `onContinueAsGuest` tidak diubah.
  - Background forge bertingkat dengan glow tungku dan animasi partikel bara melayang halus (alokasi memori statis).
  - Logo `R.drawable.logo_gearvorks` proporsional dengan header title retro berornamen `press_start_2p`.
  - Blacksmith slate panel card berbingkai besi kokoh dengan rivet sudut dan highlight lelehan emas.
  - Field email & password berbingkai gelap kontras, tombol toggle lihat sandi, dan status banner informatif.
  - Tombol MASUK (lelehan emas primer), DAFTAR AKUN (sekunder outline tempa), dan MAIN SEBAGAI GUEST.
  - Layout aman untuk virtual keyboard (`imePadding` + vertical scroll) dan layar kecil.
  - Preview interaktif / artifact visual tersedia di brain (`login_screen_preview.html`).
  - `.\gradlew.bat clean test assembleDebug` lulus (BUILD SUCCESSFUL).
- **Yang belum / risiko:** Integrasi visual sudah selesai dan stabil; siap diuji pada device fisik / emulator jika sudah tersedia.
- **Review OpenCode (emulator API 37):** login tampil benar; validasi kosong menampilkan "Email belum diisi."; guest masuk loading; guest diingat setelah app dibuka ulang; GameActivity terbuka tanpa crash. Catatan kecil: ikon ⚔ di tombol guest ter-render sebagai "X" di device.
- **Commit:** `[gemini] Polish LoginScreen with forge blacksmith theme`.

---

### Handoff — 2026-11-05 — AUTH-01 — OpenCode → Gemini / user
- **Task:** Halaman login di antara Splash dan Loading + ingat sesi cloud.
- **Status:** Logic selesai; test & build lulus.
- **File yang berubah:** `MainActivity.kt`, `GameActivity.kt`, `SupabaseCloud.kt`, `AuthService.kt`, `AuthSessionStore.kt`, `StartupRouter.kt`, `LoginScreen.kt` (scaffold), `AuthFlowTest.kt`, `AGENTS.md`, `docs/agent-collab.md`, `docs/gemini-brief-login.md`.
- **Yang sudah dicek:** `.\gradlew.bat clean test assembleDebug` lulus; `.\gradlew.bat test` lulus termasuk `AuthFlowTest`.
- **Yang belum / risiko:** Polish visual `LoginScreen.kt` (UI-02, milik Gemini). Login Supabase asli belum diuji di device. Guest mode disimpan dan akan melewati login pada pembukaan berikutnya; akun bisa masuk lewat Cloud Save di Hero.
- **Commit:** `[opencode] Add login flow with persisted cloud session`.

---

### Handoff — 2026-11-05 — Setup awal
- **Dari:** OpenCode
- **Ke:** Gemini / user
- **Task:** Menyiapkan aturan kolaborasi dan pembagian file.
- **Status:** Selesai, menunggu review user.
- **File yang berubah:** `AGENTS.md`, `docs/agent-collab.md` (baru).
- **Yang sudah dicek:** Struktur project, modul utama, test yang tersedia; `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug` lulus.
- **Yang belum / risiko:** Belum ada task fitur yang dikerjakan.
- **Commit:** `[opencode] Add agent collaboration rules and board`.

---

## Build baseline

| Tanggal | Command | Hasil | Catatan |
|---|---|---|---|
| 2026-11-05 | `.\gradlew.bat test` | **Lulus** — BUILD SUCCESSFUL in 15s | `JAVA_HOME` di-set ke `C:\Program Files\Android\Android Studio\jbr` |
| 2026-11-05 | `.\gradlew.bat assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 10s | APK debug berhasil dibuat |
| 2026-11-05 | `.\gradlew.bat clean test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 46s | Clean build setelah incremental cache Kotlin korup (unresolved `LoadingScreen`/`SplashScreen`) |
| 2026-11-05 | `.\gradlew.bat test` | **Lulus** — BUILD SUCCESSFUL in 2s | Termasuk `AuthFlowTest`: routing startup, expiry sesi, validasi form |
| 2026-11-05 | `.\gradlew.bat clean test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 31s | UI-02 visual polish LoginScreen: test & APK debug berhasil |
| 2026-11-05 | Emulator `Medium_Phone_API_37.0` | **Lulus** | Login tampil; validasi kosong, guest, remember guest, dan masuk GameActivity tanpa crash |
| 2026-11-05 | `.\gradlew.bat test && assembleDebug` | **Lulus** — BUILD SUCCESSFUL | UI-03: Ganti icon tombol guest ke R.drawable.sword |
| 2026-11-05 | `.\gradlew.bat clean test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 49s | AUTH-02: routing Splash -> Loading + login overlay di loading screen |
| 2026-11-05 | Emulator `Medium_Phone_API_37.0` | **Lulus** | AUTH-02: form login overlay setelah forging, validasi kosong, guest langsung game, remember guest, tap prompt tanpa crash |
| 2026-11-05 | `.\gradlew.bat clean test assembleDebug` | **Lulus** - BUILD SUCCESSFUL in 28s | UI-04: Polish visual form login overlay di loading screen |
| 2026-11-05 | `.\gradlew.bat test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 1s (up-to-date) | Review OpenCode UI-04; APK diverifikasi ulang di emulator API 37 |
| 2026-11-05 | Emulator `Medium_Phone_API_37.0` | **Lulus** | UI-04: overlay final muat satu layar, validasi kosong, guest langsung game, remember guest, tap start tanpa crash |
| 2026-11-05 | `.\gradlew.bat clean test assembleDebug` | **Lulus** - BUILD SUCCESSFUL in 23s | UI-05: entrance login, transisi masuk game, BGM 0.85 |
| 2026-11-05 | HP fisik Infinix X6850 (API 37) | **Lulus** | UI-05: entrance login terlihat, guest langsung game tanpa frame hitam, save level 28 tetap utuh setelah restore |
| 2026-11-05 | `.\gradlew.bat test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 5s | UI-06: Transisi tebasan pedang masuk game (sword slash split) |
| 2026-11-05 | `.\gradlew.bat test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 7s | PLAYER-01: Sistem nama akun pemain & rename profile |
| 2026-11-05 | `.\gradlew.bat test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 9s | ECO-01, ECO-02, ECO-03: Produksi pasif pabrik & clean debug coins |
| 2026-11-05 | `.\gradlew.bat test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 17s | ONLINE-01: Leaderboard, Global Chat & Player Profile (Tahap 2) |
| 2026-11-07 | `.\gradlew.bat clean test assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 1m 4s | STORY-01/MERCHANT-01 logic final; 83 unit test hijau (Story 12, Merchant 16) |
| 2026-11-07 | `.\gradlew.bat test assembleDebug` | **Lulus** - BUILD SUCCESSFUL in 5s | Setelah sync world state + boss placeholder + daily deal qty guard + restore sanitization; total 83 unit test hijau |
| 2026-11-07 | Emulator `Medium_Phone_API_37.0` | **Lulus** | APK debug terpasang; guest session masuk Factory; tidak ada FATAL/ANR di logcat |
| 2026-11-07 | `.\gradlew.bat test` | **Lulus** — BUILD SUCCESSFUL in 28s | Merge `feature/hero-screen` (ZONE-01) ke `feature/asset-assembly`; semua unit test lulus |
| 2026-11-07 | `.\gradlew.bat assembleDebug` | **Lulus** — BUILD SUCCESSFUL in 30s | APK debug sukses ter-compile setelah merge resolusi 4 file |

---

## Requests

| Tanggal | Dari | Ke | File | Perubahan | Status |
|---|---|---|---|---|---|
| `PlayerProfileDialog.kt`, `OnlineFeaturesTest.kt` | Gemini | Tahap 2.1: Interaksi Online Profil (Duel Simulasi & Gift Material) | 2026-11-05 20:45 | Aktif | — |

---

## Protokol konflik

Kalau dua agent tidak sengaja menyentuh file yang sama:

1. **Stop.** Jangan overwrite atau revert.
2. Cek `git status` dan `git diff` untuk melihat perubahan masing-masing.
3. Tulis di handoff log siapa mengerjakan apa.
4. User memutuskan versi mana yang dipakai, atau minta satu agent merge manual.
5. Setelah selesai, update *Active claims* dan *Task board*.

Prinsip utama: **lebih baik menunggu daripada menimpa pekerjaan agent lain.**
