# Gemini Brief — Story VN Redesign (Prologue + Chapter 1)

Tanggal: 2026-11-12
Owner logic: **OpenCode**
Owner visual: **Gemini (Antigravity)**
Branch: `feature/asset-assembly`

---

## 0. Baca dulu

1. `AGENTS.md`
2. `docs/agent-collab.md`
3. `docs/story-vn-redesign.md`

Kamu **hanya** mengerjakan visual/aset/UI. Jangan mengubah logic cerita,
save, atau test. File logic yang **tidak boleh disentuh**:

- `StoryScene.kt`
- `StoryDirector.kt`
- `StoryScenes.kt`
- `StoryQuestManager.kt`
- `LocalGameStore.kt`
- `StoryDirectorTest.kt`
- `GameActivity.kt` (kecuali diminta eksplisit)
- `StoryDialog.kt` (kecuali diminta eksplisit)

File visual yang menjadi milikmu untuk task ini:

- `app/src/main/java/com/Gearworks/game/StoryOverlayView.kt`
- `app/src/main/assets/game/object/CHAR/portrait/**` (baru)
- `app/src/main/assets/game/object/OTHER/BG/**` (baru)

Sebelum menulis, claim file di tabel *Active claims* di `docs/agent-collab.md`.
Commit dengan prefix `[gemini]`. Jangan push tanpa konfirmasi user.

---

## 1. Kondisi sekarang

Logic VN sudah jalan dan sudah terintegrasi ke `GameActivity`:

- Prologue otomatis diputar setelah startup veil.
- Chapter 1 intro diputar setelah prologue.
- Scene Mera muncul saat Smelter Lv1.
- Scene memori pertama muncul saat Wooden Sword selesai ditempa.
- Outro muncul saat hadiah Chapter 1 diklaim.
- Pilihan menyimpan flag + affinity, dan sudah ada unit test.

Renderer `StoryOverlayView.kt` masih **shell fungsional**:

- background dari aset BG yang ada,
- karakter digambar sebagai **siluet placeholder** (lingkaran + kotak),
- dialogue box digambar dengan `Canvas` (bukan frame pixel-art),
- typewriter, AUTO, SKIP, choice, dan continue arrow sudah berfungsi.

Tugasmu: mengganti seluruh presentasi visual dengan pixel-art yang layak demo,
dan **membuat 6 karakter dari nol** karena belum ada asset portrait.

---

## 2. Deliverable utama: 6 karakter

### 2.1 Aturan umum portrait

- Format: **PNG transparan**, bust 3/4 view, potongan dari dada ke atas.
- Ukuran source: **900 × 1200 px** (boleh 2x: 1800 × 2400, loader downscale).
- Gaya: pixel art konsisten dengan GearWorks, outline tebal 2–4 px,
  shading 3–4 tone, rim light hangat dari bawah kiri (arah tungku).
- Jangan memakai background, bayangan lantai, atau teks di dalam PNG.
- Karakter menghadap sedikit ke tengah panggung; ruang kosong di sisi luar.
- Ekspresi harus terbaca dari siluet kepala + mata + mulut, bukan hanya warna.
- **Jangan** memakai aset AI generatif mentah; gambar/retrace manual supaya
  konsisten dengan style game. Kalau memakai referensi, tulis sumbernya di handoff.

Path dan nama file **wajib** persis seperti ini (loader membacanya):

```
assets/game/object/CHAR/portrait/hero/<expression>.png
assets/game/object/CHAR/portrait/smith/<expression>.png
assets/game/object/CHAR/portrait/mera/<expression>.png
assets/game/object/CHAR/portrait/barnaby/<expression>.png
assets/game/object/CHAR/portrait/ardan/<expression>.png
assets/game/object/CHAR/portrait/shadow/<expression>.png
```

Fallback otomatis: kalau file ekspresi tidak ada, loader memakai
`neutral.png` di folder yang sama. Tetap buat `neutral.png` untuk semua karakter.

### 2.2 Daftar file minimum (20 PNG)

| Karakter | File wajib |
|---|---|
| Hero | `neutral.png`, `worried.png`, `determined.png` |
| Kakek Smith | `neutral.png`, `warm.png`, `stern.png`, `worried.png`, `proud.png` |
| Mera | `neutral.png`, `curious.png`, `cheerful.png`, `weak.png` |
| Barnaby | `neutral.png`, `smug.png`, `nervous.png` |
| Ardan | `neutral.png`, `smug.png`, `stern.png` |
| Sang Bayangan | `neutral.png`, `silhouette.png` |

Ekspresi di atas adalah yang benar-benar dipakai naskah. Kalau mau menambah
`happy`, `angry`, `sad`, tidak masalah, tapi 20 file di atas wajib ada.

### 2.3 Desain karakter

#### Hero (player-named)

- Remaja akhir belasan, pandai besi magang, agak androgini supaya netral untuk
  nama pemain apa pun.
- Rambut cokelat gelap berantakan, mata amber, wajah kotor abu di pipi.
- Pakaian: kemeja krem lusuh, celemek kulit cokelat, lengan digulung,
  sarung tangan kain dan perban di tangan.
- Aksesori: palu kecil di pinggang, liontin bara/koin tembaga.
- Ekspresi:
  - `neutral` — lelah tapi waspada.
  - `worried` — mata melebar, mulut sedikit terbuka, tangan menegang.
  - `determined` — alis turun, mata fokus, rahang keras, api memantul di mata.

#### Kakek Smith

- Lelaki 60-an, bahu lebar, brewok putih-abu tebal, kepala botak dengan sisa
  rambut di samping, bekas luka bakar di lengan kiri.
- Pakaian: celemek kulit tua, kemeja wol, sarung tangan tempa, palu besar.
- Ekspresi:
  - `neutral` — tenang, lelah.
  - `warm` — senyum lembut, mata mengerut.
  - `stern` — alis tajam, mulut datar, tatapan menekan.
  - `worried` — mata sedih, alis naik, seperti menyembunyikan sesuatu.
  - `proud` — dada sedikit membusung, senyum tipis, mata berbinar.

#### Mera

- Roh bara berbentuk gadis kecil/remaja, bukan manusia penuh.
- Rambut seperti api oranye-emas, kulit hangat dengan tepi transparan,
  bintik ember di pipi, gaun sederhana dari abu dan kain gelap.
- Kakinya tidak menyentuh tanah (melayang), ujung rambut berasap.
- Jangan sexualized. Kesannya polos, penasaran, dan rapuh.
- Ekspresi:
  - `neutral` — penasaran, kepala miring.
  - `curious` — mata besar, mulut "o", tangan mendekat.
  - `cheerful` — senyum lebar, mata berbinar, api lebih terang.
  - `weak` — api mengecil, mata setengah tertutup, tepi tubuh memudar.

#### Barnaby

- Pedagang keliling 30-an, kurus tinggi, jenggot tipis, topi kulit usang
  dengan bulu, mantel tambal sulam, tas punggung besar penuh koin dan botol.
- Ekspresi:
  - `neutral` — senyum dagang tipis.
  - `smug` — alis naik, senyum miring, memegang koin.
  - `nervous` — mata ke samping, keringat, tangan mengangkat.

#### Ardan

- Perwira Guild pandai besi, 20-an, disiplin, tatapan tajam.
- Rambut gelap pendek rapi, seragam biru tua-perak, emblem Guild di dada,
  sarung tangan logam, jubah pendek.
- Ekspresi:
  - `neutral` — datar, menilai.
  - `smug` — senyum mengejek, dagu terangkat.
  - `stern` — alis turun, mata tajam, siap konfrontasi.

#### Sang Bayangan

- Sosok tinggi berjubah, wajah tidak terlihat, hanya dua mata bara oranye.
- Tubuh seperti asap yang menahan bentuk manusia, tepi robek, tanpa kaki jelas.
- Palette: charcoal, ungu gelap, aksen oranye.
- `silhouette.png` — versi paling misterius (hampir hitam, mata menyala).
- `neutral.png` — versi sedikit lebih jelas (lipatan jubah, tangan berasap).

### 2.4 Konsistensi ukuran di layar

Renderer menempatkan portrait dengan tinggi `56%` layar, bottom di sekitar
`65%` layar (di atas dialogue box). Pastikan:

- kepala tidak terpotong,
- bahu tidak menutupi nameplate,
- 3 karakter muat berdampingan di layar 20:9,
- karakter yang sama tetap proporsional di 720×1280 dan 1080×1920.

---

## 3. Deliverable background

### 3.1 Wajib

`assets/game/object/OTHER/BG/BG FORGE.png`

- Interior bengkel tempa: tungku batu, anvil, rak palu, besi menggantung,
  jendela sempit, abu dan bara.
- Portrait orientation, minimal **1080 × 1920**, ideal **1354 × 3014**.
- Warm forge light dari tungku, sudut gelap, debu/ember halus.
- Tanpa karakter, tanpa teks, tanpa UI.

### 3.2 Opsional (bagus untuk demo)

- `BG FORGE DARK.png` — bengkel rusak, tungku mati, atap bocor, abu.
  Dipakai prologue (`background = "forge_dark"`).
- `BG FORGE MEMORY.png` — versi memutih/berasap dengan siluet anak dan
  mesin berbentuk jantung, dipakai scene `ch1_first_sword` (`background = "memory"`).

Kalau membuat dua file ini, update mapping di `StoryOverlayView.kt`:

```kotlin
"forge_dark" -> "game/object/OTHER/BG/BG FORGE DARK.png"
"memory" -> "game/object/OTHER/BG/BG FORGE MEMORY.png"
```

Jangan hapus fallback ke BG lama supaya build tetap aman kalau file belum ada.

---

## 4. Deliverable UI di `StoryOverlayView.kt`

Ganti bagian gambar programatik dengan frame pixel-art. **Pertahankan API dan
urutan input** berikut:

- `showScene(scene)` — tampilkan overlay + background.
- `showBeat(beat)` — tampilkan dialog / pilihan / narasi.
- `hideOverlay()` — sembunyikan overlay.
- `director?.advance()` saat tap di area dialog.
- `director?.choose(index)` saat tap pilihan.
- Semua teks wajib lewat `resolveStoryText()` supaya `{player}` terganti.
- Jangan mengubah `StoryDirector` atau memanggil method lain.

### 4.1 Dialogue box

- Panel kayu/besi gelap dengan rivet, border ganda, warm ember glow.
- Nameplate tab kecil di atas panel, warna per karakter:
  - Hero `#EEBA56`, Smith `#A6744C`, Mera `#FF8A36`,
    Barnaby `#70AA68`, Ardan `#6892D6`, Shadow `#5C4484`.
- Teks body minimal setara 28–30 px di design width 1354, line height 1.4.
- Continue arrow kecil berkedip di kanan bawah.
- Tombol `AUTO` dan `SKIP` di kanan atas, minimal 44dp, state disabled jelas.
- Choice button: lebar 86% layar, maksimal 3–4 pilihan, state normal/pressed/
  disabled, tidak menutupi nameplate.

### 4.2 Animasi

- Portrait masuk: slide 24px + fade 250ms.
- Speaker aktif: brightness 100%; yang diam: 65% + sedikit desaturasi.
- Idle breathing: scale 1.0–1.01, loop 2s (boleh via `sin` di `onDraw`).
- Blink: opsional, 120ms tiap 3–5 detik.
- Typewriter: 30–40 karakter/detik, tap = langsung penuh.
- Ember particles: 20–30 partikel halus, tidak mengganggu teks.
- Screen shake / flash: hanya kalau beat-nya mendukung; jangan hardcode ke
  scene tertentu tanpa koordinasi.

### 4.3 Performa

- Cache bitmap background dan portrait (jangan decode tiap frame).
- Jangan alokasi `Paint`/`RectF` baru di `onDraw`.
- Target 60fps di device mid-range.
- Jangan memuat bitmap lebih besar dari yang perlu; loader sudah downscale.

---

## 5. Urutan kerja yang disarankan

1. Claim `StoryOverlayView.kt` + folder portrait/BG di board.
2. Buat 6 karakter versi `neutral` dulu, cek proporsi di overlay.
3. Lanjut ekspresi lain per karakter.
4. Buat `BG FORGE.png` (dan opsional dark/memory).
5. Polish dialogue box, nameplate, choice, AUTO/SKIP, arrow.
6. Animasi masuk, breathing, ember.
7. Jalankan `.\gradlew.bat testDebugUnitTest` dan `.\gradlew.bat assembleDebug`
   dengan `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`.
8. Update `docs/agent-collab.md` + handoff, commit `[gemini] ...`.

---

## 6. Acceptance checklist

- [ ] 20 file portrait wajib ada di path yang benar.
- [ ] Tidak ada placeholder siluet yang tersisa di 5 scene MVP.
- [ ] `{player}` terganti nama pemain di dialog dan nameplate.
- [ ] Teks terbaca di 720×1280 dan 1080×1920.
- [ ] Portrait tidak terpotong di aspect ratio 20:9.
- [ ] Choice tidak menutupi nameplate dan bisa ditekan.
- [ ] AUTO, SKIP, typewriter, continue arrow berfungsi.
- [ ] `testDebugUnitTest` hijau.
- [ ] `assembleDebug` sukses.
- [ ] Tidak ada file logic yang berubah.

---

## 7. Catatan handoff

Kalau ada ekspresi yang belum siap, **tetap sediakan `neutral.png`** supaya
fallback bekerja. Jangan mengubah naskah atau menambah scene baru tanpa
koordinasi OpenCode. Kalau butuh beat baru (mis. `sfx`, `camera shake`),
tulis request di `docs/agent-collab.md`, jangan edit `StoryScene.kt` sendiri.
