# AGENTS.md — GearWorks

> Kontrak kerja untuk semua AI agent yang mengedit repo ini (OpenCode, Gemini/Antigravity, atau agent lain).
> **Baca file ini dan `docs/agent-collab.md` sebelum mengubah apa pun.**
> Terakhir diperbarui: 2026-11-05 oleh OpenCode.

## 1. Ringkasan project

GearWorks adalah game **idle/auto RPG bertema blacksmith** untuk Android, portrait, pixel art.

Loop inti:

**kumpulkan material → pabrik mengolah ore jadi iron bar → craft gear → equip ke hero → AFK farming & combat lebih cepat → upgrade mesin → craft gear tier lebih tinggi.**

Fakta penting:

- Package: `com.Gearworks.game`
- Bahasa: Kotlin
- Engine/render:
  - **LibGDX** untuk Home/Forest, Mining, dan Monster Zone.
  - **Android Canvas View** untuk layar Factory dan Hero.
  - **Jetpack Compose** untuk Splash dan Loading screen.
- Desain memakai kanvas **1354 × 3014** (portrait).
- Save lokal: `SharedPreferences` JSON versi 3.
- Cloud backup: Supabase (email/password, RLS, optimistic revision).
- minSdk 24, target/compile SDK 37, Gradle 9.5.0.
- Branch aktif saat ini: `feature/asset-assembly`.
- Remote: `https://github.com/Audika27/GearWorks.git`.

## 2. Command penting

Jalankan dari root project. Di laptop ini `JAVA_HOME` belum di-set, jadi gunakan JBR bawaan Android Studio:

```powershell
# Wajib di sesi PowerShell baru
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

# Unit test JVM
.\gradlew.bat test

# Build APK debug
.\gradlew.bat assembleDebug

# Lint (opsional, bisa lambat)
.\gradlew.bat lint

# Install ke device/emulator
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Catatan:

- Jangan commit `local.properties`.
- Jangan menambah dependency baru tanpa persetujuan user.
- Jika build/test gagal karena environment (bukan karena perubahan kode), catat di `docs/agent-collab.md`.

## 3. Peta arsitektur

### Startup
- `MainActivity.kt` — Compose: `SplashScreen` → `LoginScreen` (jika belum ada sesi/guest) → `LoadingScreen` → buka `GameActivity`.
- `LoginScreen.kt` — form login/daftar/guest; logic auth ada di `AuthService.kt` + `AuthSessionStore.kt`.
- `GameActivity.kt` — host LibGDX, wiring semua View, AFK tick, save/cloud, transisi.
- `GearWorksGame.kt` — shell LibGDX, shared world/hero, navigasi screen.

### Layar & sistem
- **Home/Forest**: `ForestGdxScreen.kt`, `ForestWorld.kt`, `HeroController.kt`, `ForestProgress.kt`, `HeroRespawn.kt`.
- **Factory**: `FactoryScreenView.kt`, `FactoryProgress.kt`, `EquipmentCatalog.kt`.
- **Zone**: `ZoneGdxScreen.kt`, `MiningZoneManager.kt`, `ZoneTravelOverlay.kt`, `ZoneTravelMotion.kt`.
- **Hero**: `HeroScreenView.kt`, `HeroGameState.kt`.
- **AFK/offline**: `AfkFocus.kt`, `AfkLedger.kt`, `CombatRewards.kt`.
- **Save/cloud**: `LocalGameStore.kt`, `SupabaseCloud.kt`, `supabase/migrations/`.
- **Aset/audio/animasi**: `CharacterAnimations.kt`, `GameAudio.kt`, `ForgeAudioManager.kt`, `app/src/main/assets/`, `app/src/main/res/`.

## 4. Pembagian ownership

### OpenCode — logic / system
File yang menjadi tanggung jawab utama OpenCode:

```text
app/src/main/java/com/Gearworks/game/AfkFocus.kt
app/src/main/java/com/Gearworks/game/AfkLedger.kt
app/src/main/java/com/Gearworks/game/CombatRewards.kt
app/src/main/java/com/Gearworks/game/EquipmentCatalog.kt
app/src/main/java/com/Gearworks/game/FactoryProgress.kt
app/src/main/java/com/Gearworks/game/ForestProgress.kt
app/src/main/java/com/Gearworks/game/ForestWorld.kt
app/src/main/java/com/Gearworks/game/HeroController.kt
app/src/main/java/com/Gearworks/game/HeroGameState.kt
app/src/main/java/com/Gearworks/game/HeroRespawn.kt
app/src/main/java/com/Gearworks/game/AuthService.kt
app/src/main/java/com/Gearworks/game/AuthSessionStore.kt
app/src/main/java/com/Gearworks/game/StartupRouter.kt
app/src/main/java/com/Gearworks/game/LocalGameStore.kt
app/src/main/java/com/Gearworks/game/SupabaseCloud.kt
app/src/main/java/com/Gearworks/game/GameLoop.kt
app/src/test/java/com/Gearworks/game/**
supabase/**
```

### Gemini — visual / UI / aset
File yang menjadi tanggung jawab utama Gemini:

```text
app/src/main/java/com/Gearworks/game/FactoryForestView.kt
app/src/main/java/com/Gearworks/game/GameNavigationRenderer.kt
app/src/main/java/com/Gearworks/game/WorldTravelRenderer.kt
app/src/main/java/com/Gearworks/game/ZoneTravelOverlay.kt
app/src/main/java/com/Gearworks/game/ZoneTravelMotion.kt
app/src/main/java/com/Gearworks/game/HeroRevealView.kt
app/src/main/java/com/Gearworks/game/CharacterAnimations.kt
app/src/main/java/com/Gearworks/game/GameAudio.kt
app/src/main/java/com/Gearworks/idle/LoginScreen.kt
app/src/main/java/com/Gearworks/idle/**
app/src/main/res/**
app/src/main/assets/**
```

Untuk file view campuran (`FactoryScreenView`, `HeroScreenView`, `ForestGdxScreen`, `ZoneGdxScreen`, `MiningZoneManager`), Gemini adalah default owner untuk perubahan visual, tetapi tetap **wajib claim** karena file tersebut juga berisi logic.

### Mixed / hot files — wajib claim
File-file ini mencampur logic dan visual. **Hanya satu agent boleh menulis pada satu waktu.**

```text
app/src/main/java/com/Gearworks/game/MainActivity.kt
app/src/main/java/com/Gearworks/game/GameActivity.kt
app/src/main/java/com/Gearworks/game/GearWorksGame.kt
app/src/main/java/com/Gearworks/game/FactoryScreenView.kt
app/src/main/java/com/Gearworks/game/HeroScreenView.kt
app/src/main/java/com/Gearworks/game/ForestGdxScreen.kt
app/src/main/java/com/Gearworks/game/ZoneGdxScreen.kt
app/src/main/java/com/Gearworks/game/MiningZoneManager.kt
```

Aturan untuk mixed files:

- Perubahan **visual/layout/animasi/input presentation** → Gemini.
- Perubahan **logic/economy/save/combat/AFK** → OpenCode.
- Sebelum edit, tulis claim di `docs/agent-collab.md`.
- Jangan pernah dua agent mengedit file yang sama bersamaan.

### Jangan diubah tanpa koordinasi
- Skema JSON `LocalGameStore` versi 3 (butuh migration + test).
- `supabase/migrations/**` dan kontrak RPC cloud save.
- Path aset di `app/src/main/assets/**` (banyak referensi hardcoded; case-sensitive).
- `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml` (dependency/versi).
- `local.properties`, keystore, secret/service-role key.

## 5. Aturan kolaborasi

1. **Baca dulu** `AGENTS.md` dan `docs/agent-collab.md`.
2. **Claim sebelum menulis.** Isi tabel *Active claims* di `docs/agent-collab.md` dengan file, owner, task, dan waktu mulai.
3. **Satu file = satu penulis.** Kalau file sedang di-claim agent lain, tunggu atau ambil task lain.
4. **Jangan menyentuh file di luar lane.** Kalau butuh perubahan di file agent lain, tulis handoff/request di collab doc.
5. **Jangan revert perubahan agent lain.** Kalau menemukan perubahan uncommitted yang bukan milikmu, berhenti dan lapor.
6. **Commit kecil dan eksplisit.** Gunakan `git add <file>` saja. **Jangan** `git add -A` atau `git add .` karena bisa ikut membawa pekerjaan agent lain.
7. **Prefix commit:**
   - `[opencode] ...` untuk OpenCode.
   - `[gemini] ...` untuk Gemini.
8. **Jangan** `git reset --hard`, `git checkout -- .`, force push, atau menulis ulang history.
9. **Selesaikan dulu** task yang di-claim sebelum pindah task.
10. **Update collab doc** setelah selesai: status, file yang berubah, commit, hasil test, dan handoff note.
11. **User adalah mediator** untuk keputusan desain/economy yang ambigu.

Format handoff:

```md
### Handoff — <tanggal> — <dari> → <ke>
- Task:
- Status:
- File yang berubah:
- Yang sudah dicek:
- Yang belum / risiko:
- Commit:
```

## 6. Konvensi kode

- Kotlin, indent 4 spasi, gaya mengikuti file sekitarnya.
- Jangan refactor besar yang tidak diminta; perubahan kecil dan terfokus.
- Koordinat desain tetap `1354 × 3014`; jangan ubah tanpa alasan kuat.
- Save game harus tetap kompatibel. Setiap perubahan format wajib:
  - naikkan versi save,
  - tambah migration/validasi,
  - tambah unit test.
- Game harus tetap bisa dimainkan offline. Cloud hanya backup opsional.
- Jangan menaruh secret (service-role key, database password) di repo.
- Jangan mengubah teks/UI string di luar task visual yang disepakati.

## 7. Known gaps (jangan dianggap bug baru)

- **Gold belum punya sumber produksi.** `FactoryScreenView.completeCycle()` saat ini hanya mengubah ore → iron bar. README menyebut gold muncul setelah FORGE LV6, tetapi belum diimplementasikan.
- **SAW belum menghasilkan wood pasif.** Wood/stone saat ini dari Forest, Mining, atau AFK.
- **Tombol coin (+)** di HUD masih menambah +10 coin gratis (placeholder/debug).
- **Loading screen** memakai timer tetap ±17,5 detik, bukan progress loading asli.
- **Zona 2** masih "Coming Soon".
- **Cloud save** belum server-authoritative; pengujian 2 akun/cross-device belum selesai.
- Beberapa angka di README tidak sinkron dengan implementasi.

Kalau mau mengerjakan salah satu gap di atas, buat task di collab doc dulu.

## 8. Studio Personas & On-Demand Skills (`.agents/skills/`)

Untuk menjaga efisiensi token (hanya dimuat *on-demand* saat dibutuhkan), sistem persona dan workflow studio diadaptasi ke dalam `.agents/skills/`:

- **`gearworks-economy-balance`** (*Economy & Systems Designer*): Aktif saat mengatur harga upgrade mesin, rumus AFK, harga toko Barnaby, atau keseimbangan stat monster/boss.
- **`gearworks-visual-director`** (*Pixel Art & UI/UX Lead*): Aktif saat membuat/memoles Canvas View, dialog, animasi, palet warna blacksmith, dan aturan *zero-allocation* 60 FPS di `onDraw()`/`render()`.
- **`gearworks-zone-story-architect`** (*Creative & Narrative Lead*): Aktif saat merancang Zona baru (mis. Zona 2), Boss Arena baru, chapter cerita Kakek Smith, atau prolog.
- **`gearworks-qa-gate`** (*Technical Director & QA Gatekeeper*): Aktif saat menjalankan verifikasi satu pintu (`test assembleDebug`), cek kompatibilitas save v3, dan smoke test emulator.

## 9. Definition of done

Sebuah task dianggap selesai jika:

- [ ] Perubahan hanya menyentuh file yang di-claim.
- [ ] `.\gradlew.bat test` lulus (atau kegagalan environment dijelaskan).
- [ ] `.\gradlew.bat assembleDebug` berhasil (untuk perubahan yang memengaruhi build).
- [ ] Save/migration aman bila menyentuh data pemain.
- [ ] Tidak ada perubahan tak terkait ikut ter-commit.
- [ ] `docs/agent-collab.md` sudah diperbarui.
- [ ] Commit dibuat dengan prefix owner.
