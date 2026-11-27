# GearWorks — Story VN Redesign

Status: **approved — logic & visual implemented, siap demo review**
Owner logic/narrative: **OpenCode**
Owner visual: **Gemini (Antigravity)**
Branch: `feature/asset-assembly`

---

## 1. Masalah story sekarang

Story saat ini adalah `AlertDialog` berisi:

- 3 baris intro chapter,
- daftar objective + progress bar,
- tombol klaim hadiah.

Prolog juga masih dialog teks 5 langkah dengan icon anvil sebagai "siluet".

Akibatnya:

- Hero tidak punya suara atau kepribadian.
- NPC cuma narrator, bukan karakter.
- Story terpisah dari gameplay; pemain membaca checklist, bukan mengalami cerita.
- Tidak ada pilihan, reaksi, atau konsekuensi.
- Tidak ada momen "karakter gw bener-bener ada di cerita ini".

Target baru: **visual novel layer** yang membuat hero dan cast benar-benar berinteraksi,
tanpa harus membuang loop idle/management yang sudah ada.

---

## 2. Riset: apa yang bikin VN terasa hidup

Ringkasan dari referensi desain VN (Arimia, Arcweave, diskusi game design):

1. **VN tidak wajib punya banyak ending.** Kinetic novel (satu jalur) tetap sah.
   Yang penting adalah karakter, pacing, dan momen yang terasa personal.
2. **ADV mode** paling cocok untuk mobile: background full screen, sprite karakter
   di atas, dialogue box di bawah, choice di atas dialogue box.
3. **3–5 ekspresi per karakter sudah cukup** untuk terasa hidup:
   netral, senang, sedih/khawatir, marah/serius, kaget.
4. **Speaker highlight**: karakter yang bicara terang, yang diam diredupkan.
   Ini bikin adegan 2–3 karakter tetap kebaca tanpa voice acting.
5. **Pilihan yang baik = reaksi langsung + callback.** Pilihan tidak harus
   mengubah seluruh chapter; cukup mengubah reaksi NPC, affinity, dan satu
   adegan lanjutan di chapter berikutnya.
6. **Typewriter + tap-to-complete + auto + skip + log** adalah standar VN.
   Tanpa ini, dialog terasa seperti popup biasa.
7. **Mobile portrait**: sprite bust besar, teks minimal 16–18sp, safe area,
   choice maksimal 3–4 dan bisa scroll.

Kesimpulan: kita tidak perlu bikin 4 chapter bercabang penuh. Kita perlu
**satu jalur utama + 3–4 choice penting per chapter + karakter yang hadir
di gameplay**, bukan cuma di dialog.

---

## 3. Konsep baru: **“Bara yang Mengingat”**

### Logline

> Kamu adalah murid terakhir Bengkel Tempa GearWorks. Setiap mesin yang kamu
> nyalakan memutar kembali ingatan tentang malam bengkel ini hancur — dan salah
> satu ingatan itu adalah ingatanmu sendiri, yang sengaja kamu lupakan.

### Kenapa cocok dengan GearWorks

- Loop utama game (upgrade mesin, tambang, craft, lawan monster) langsung
  menjadi **pintu masuk cerita**.
- Setiap level mesin = satu fragmen memori. Jadi grinding terasa punya makna.
- Hero bukan penonton: dia yang memutuskan apakah ingin tahu kebenaran,
  apakah melindungi Mera, dan apakah mempercayai Kakek.
- Villain bukan monster abstrak: Stone Golem adalah jantung bengkel yang rusak,
  dan Guild yang dulu memicunya.

### Empat pilar

1. **Hero punya suara.** Pemain memilih dialog; NPC memanggil nama player.
2. **Mesin adalah album memori.** Smelter, Forge, Conveyor, dan Saw masing-masing
   menyimpan satu kenangan.
3. **Bengkel adalah karakter.** Api, suara tempa, dan Mera bereaksi ke kondisi
   pabrik.
4. **Pilihan adalah janji.** Setiap choice penting dicatat dan dibayar di
   chapter berikutnya.

---

## 4. Cast

| Karakter | Peran | Suara / kepribadian | Arc | Ekspresi MVP |
|---|---|---|---|---|
| **Hero** (nama player) | Protagonis | Kering, berani, sering menutupi rasa takut dengan jokes | Dari "murid yang lupa" jadi "pandai besi yang memilih" | netral, serius, terluka, senyum |
| **Kakek Smith** | Mentor | Hangat, sabar, tapi selalu menghindar kalau ditanya soal masa lalu | Dari mentor sempurna jadi manusia yang pernah salah | hangat, tegas, khawatir, bangga |
| **Mera** | Roh bara / jantung bengkel | Ingin tahu, ceria, takut ditinggalkan | Dari "aku alat" jadi "aku memilih" | penasaran, ceria, lemah, tegas |
| **Barnaby** | Pedagang keliling | Cerewet, oportunis, tapi setia | Dari cari untung jadi ikut berjuang | nyengir, panik, serius |
| **Ardan** | Rival dari Guild | Angkuh, disiplin, menghormati kekuatan | Dari musuh jadi sekutu yang ragu | sombong, marah, hormat |
| **Sang Bayangan** | Penjaga reruntuhan | Dingin, menguji, tidak pernah bohong | Mengungkap kebenaran di Ch3 | siluet, mata menyala |

Untuk demo 5 orang, cukup 4 karakter dulu: **Hero, Kakek, Mera, Bayangan**.
Barnaby dan Ardan masuk fase berikutnya.

---

## 5. Arc chapter

Objective gameplay tetap seperti sekarang. Story hanya membungkusnya.

### Prologue — “Kamu terbangun”

- Hero terbangun di bengkel gelap. Bayangan menyapa.
- **Choice pertama** (menentukan tone hero):
  - “Di mana aku?” → Hero lebih hati-hati.
  - “Siapa kamu?” → Hero lebih berani.
  - “Aku tidak takut.” → Hero lebih defensif / keras kepala.
- Bayangan menyebut nama hero (dari akun). Layar memudar ke Chapter 1.

### Chapter 1 — Warisan Sang Pandai Besi

Gameplay: 25 kayu, Smelter Lv1, Wooden Sword.

Beat:
1. Kakek menyambut hero, mengakui hero sebagai penerus.
2. Hero boleh bertanya soal masa lalu; Kakek menghindar.
3. Saat Smelter menyala, Mera muncul dari tungku — kecil, panik, tidak punya nama.
4. **Choice:** memberi nama Mera (Mera / Bara / Kiki) atau membiarkannya tanpa nama.
5. Saat Wooden Sword selesai ditempa, fragmen memori pertama: suara anak kecil
   menangis, tangan Kakek menariknya dari api. Kakek langsung memutus koneksi.

### Chapter 2 — Menggali Reruntuhan Batu & Gua

Gameplay: 30 batu, Stone Axe, Stone Armor, Level 5, unlock Barnaby.

Beat:
1. Barnaby datang membawa kontrak Guild; dia tidak tahu isi kontrak sebenarnya.
2. Di tambang, hero menemukan retakan di “jantung” bengkel.
3. Mera melemah setiap mesin dinyalakan.
4. **Choice:** lapor ke Kakek / sembunyikan dari Kakek / tanya Barnaby.
5. Kakek berbohong untuk pertama kalinya. Hero menyadarinya.

### Chapter 3 — Revolusi Besi & Otomasi Pabrik

Gameplay: Conveyor Lv3, Smelter Lv3, **20 Iron Ore**, 5 monster.

Beat:
1. Bayangan menampilkan memori penuh: malam kebakaran, mesin Guild, Kakek
   menukar jantung bengkel untuk menyelamatkan hero.
2. Hero tahu Mera adalah jantung itu — dan mesin yang dia nyalakan
   mempercepat Mera menghilang.
3. Ardan datang mengklaim bengkel atas nama Guild.
4. **Choice:** lawan Ardan / cari kompromi / serahkan bengkel demi Mera.
5. Promise dari Chapter 1 dipanggil: “Kamu janji melindungiku, kan?”

### Chapter 4 — Kilauan Emas Sang Legenda

Gameplay: Forge Lv6, gold gear, Stone Golem.

Beat:
1. Stone Golem adalah jantung bengkel yang membusuk, dipanggil Guild.
2. Kakek mengakui semuanya; Bayangan ternyata adalah rasa bersalah Kakek sendiri.
3. **Final choice** (3 varian ending):
   - **Reforge**: Mera menjadi jantung baru. Bengkel hidup, Mera lenyap sebagai roh.
   - **Release**: Mera dibebaskan. Bengkel mati, Kakek bisa beristirahat.
   - **Share** (butuh affinity tinggi): hero membagi bara hidupnya. Bengkel hidup
     tapi tidak lagi abadi; Mera tetap ada, Kakek menjadi api abadi.
4. Epilog menyesuaikan choice + promise + affinity.

---

## 6. Sistem interaksi

### 6.1 Full VN scene

Dipakai untuk: prologue, intro/outro chapter, first meeting character,
boss intro/outro, final choice.

Presentasi:

- background full screen (reuse BG yang ada / BG baru),
- sprite bust kiri/kanan/tengah,
- dialogue box bawah + nameplate,
- typewriter, tap-to-complete, auto, skip (hanya scene yang sudah pernah dilihat),
- choice muncul di atas dialogue box,
- letterbox bar untuk momen sinematik,
- ember particles, vignette, screen shake untuk impact.

### 6.2 Barks (in-game, non-blocking)

Dialog pendek 1–2 baris yang muncul sebagai speech bubble + portrait kecil
saat gameplay. Tidak menghentikan game.

Contoh trigger:

- pertama kali dapat Iron Ore → Mera: “Bijih ini... hangat. Aku bisa dengar dia bernyanyi.”
- HP < 30% → Kakek: “Jangan keras kepala! Mundur dulu!”
- pertama kali masuk Monster Zone → Mera: “Mereka mencium bau bara kita.”
- boss muncul → Bayangan: “Jangan biarkan dia menyentuh tungku.”
- hero mati → Kakek: “Bangun. Api kita belum padam.”

### 6.3 Bond scenes (opsional)

Setelah chapter selesai, muncul tombol “Campfire” di Hero screen.
Pemain bisa memilih 1 dari 2–3 karakter untuk ngobrol. Scene pendek 30–60 detik,
meningkatkan affinity, membuka side story. Ini yang bikin cast terasa hidup
tanpa mengganggu loop utama.

### 6.4 Memory fragments

Setiap milestone mesin membuka 1 fragmen memori (scene 20–40 detik).
Bisa diputar ulang dari Story Log. Ini reward non-stat untuk upgrade.

### 6.5 Flags, affinity, promise

- **Flags**: `told_kakek_about_crack`, `named_mera`, `trusts_shadow`, dll.
- **Affinity**: Kakek / Mera / Barnaby / Ardan (0–100).
- **Promise**: pilihan janji di Ch1/Ch2 disimpan dan dipanggil di Ch3/Ch4.
- **Ending** ditentukan kombinasi flag + affinity + final choice.

### 6.6 Story Log / Codex

- daftar scene yang sudah dilihat,
- profil karakter yang update setelah reveal,
- ringkasan chapter,
- tombol replay untuk scene yang sudah unlock.

---

## 7. Trigger map (MVP)

| Trigger | Scene | Kapan | Sekali? |
|---|---|---|---|
| Game start, belum pernah lihat prologue | `prologue_01` | setelah startup veil | ya |
| Chapter 1 start | `ch1_intro` | setelah prologue | ya |
| Smelter Lv1 | `ch1_smelter_memory` | saat upgrade berhasil | ya |
| Wooden Sword crafted | `ch1_first_sword` | setelah craft | ya |
| Chapter 1 claim | `ch1_outro` | tombol klaim | ya |
| Chapter 2 start | `ch2_intro` | setelah claim Ch1 | ya |
| First Iron Ore | `bark_first_iron` | event mine | ya |
| Chapter 2 claim | `ch2_outro` | tombol klaim | ya |
| Chapter 3 start | `ch3_intro` | setelah claim Ch2 | ya |
| First monster kill | `bark_first_kill` | event combat | ya |
| Boss intro | `ch4_boss_intro` | sebelum fight | ya |
| Boss defeated | `ch4_boss_outro` | setelah fight | ya |
| Hero death | `bark_death` | respawn | tidak (cooldown) |
| Merchant first meet | `ch2_barnaby` | saat unlock | ya |

Scene tidak boleh muncul saat:

- navigasi/teleport sedang berjalan,
- overlay lain terbuka,
- boss cinematic sedang jalan,
- game paused / app background.

Kalau trigger datang saat sibuk, scene masuk queue dan diputar setelah aman.

---

## 8. Contoh choice design

### Choice 1 — Prologue

```
Bayangan: "Kamu akhirnya bangun. Apa yang kamu ingat?"
[ A ] "Aku ingat api."        -> flag: remembers_fire, affinity Shadow +1
[ B ] "Aku tidak ingat apa-apa." -> flag: denies_memory, affinity Shadow 0
[ C ] "Aku ingat suara Kakek."  -> flag: remembers_kakek, affinity Kakek +1
```

Reaksi langsung berbeda per pilihan. Di Ch3, Bayangan mengutip pilihan ini.

### Choice 2 — Chapter 2

```
Kakek: "Ada yang ingin kamu tanyakan?"
[ A ] "Kenapa jantung bengkel retak?" -> Kakek panik, flag: asked_crack
[ B ] "Tidak. Aku percaya Kakek."     -> Kakek lega, flag: trusted_kakek
[ C ] "Aku akan cari tahu sendiri."   -> Kakek sedih, flag: independent
```

### Choice 3 — Chapter 3

```
Mera: "Kalau aku hilang, kamu akan tetap menyalakan bengkel ini?"
[ A ] "Tidak. Aku akan matikan semuanya." -> affinity Mera +2, flag: promised_stop
[ B ] "Aku akan cari cara lain."          -> affinity Mera +1, flag: promised_find_way
[ C ] "Bengkel ini lebih penting."        -> affinity Mera -2, flag: chose_forge
```

Pilihan C tidak "salah"; dia membuka scene dan ending yang berbeda.

---

## 9. Arsitektur teknis (OpenCode)

### 9.1 File baru

| File | Isi | Owner |
|---|---|---|
| `StoryScene.kt` | data model scene, beat, choice, condition, effect | OpenCode |
| `StoryDirector.kt` | trigger, queue, state machine, flag/affinity, save | OpenCode |
| `StoryScenes.kt` | authored content prologue + Ch1 (MVP) | OpenCode |
| `StoryOverlayView.kt` | full-screen VN renderer + input | OpenCode shell, Gemini visual |
| `StoryBarkView.kt` | in-game speech bubble | OpenCode shell, Gemini visual |
| `StoryLogDialog.kt` | codex/replay | OpenCode shell, Gemini visual |
| `StoryDirectorTest.kt` | unit test trigger/choice/save | OpenCode |

### 9.2 Data model inti

```kotlin
enum class StorySpeaker { HERO, SMITH, MERA, BARNABY, ARDAN, SHADOW, NARRATOR }

sealed interface StoryBeat {
    data class Say(
        val speaker: StorySpeaker,
        val expression: String = "neutral",
        val text: String,
        val side: StorySide = StorySide.AUTO,
        val sfx: String? = null
    ) : StoryBeat

    data class Narrate(val text: String) : StoryBeat

    data class Choose(
        val prompt: String,
        val options: List<StoryChoice>
    ) : StoryBeat

    data class EffectBeat(val effects: List<StoryEffect>) : StoryBeat

    data class Camera(
        val shake: Float = 0f,
        val flash: Boolean = false,
        val letterbox: Boolean = false
    ) : StoryBeat
}

data class StoryChoice(
    val text: String,
    val effects: List<StoryEffect> = emptyList(),
    val reply: String? = null,
    val nextScene: String? = null,
    val requires: List<StoryCondition> = emptyList()
)

data class StoryScene(
    val id: String,
    val chapter: Int,
    val title: String,
    val background: String,
    val music: String? = null,
    val beats: List<StoryBeat>,
    val trigger: StoryTrigger,
    val conditions: List<StoryCondition> = emptyList(),
    val once: Boolean = true,
    val skippable: Boolean = true
)
```

### 9.3 State save

`StorySaveState` ditambah:

```kotlin
val seenScenes: Set<String> = emptySet(),
val flags: Map<String, Int> = emptyMap(),
val affinity: Map<String, Int> = emptyMap(),
val currentSceneId: String? = null,
val currentBeatIndex: Int = 0
```

`LocalGameStore`:

- `encodeStory` / `decodeStory` / `validateStory` ditambah field di atas,
- save version tetap 3 (field opsional, backward compatible),
- validasi: key max 80 char, value range, jumlah scene max 500,
- cloud snapshot tetap memakai JSON yang sama.

### 9.4 Director

```kotlin
object StoryDirector {
    fun onEvent(event: StoryEvent)
    fun onZoneEntered(zone: ActiveZone)
    fun onChapterChanged(chapter: Int)
    fun startScene(id: String)
    fun advance()
    fun choose(index: Int)
    fun reset()

    val activeScene: StoryScene?
    val activeBeat: StoryBeat?
    var onSceneChanged: ((StoryScene?) -> Unit)?
    var onBark: ((StoryBark) -> Unit)?
}
```

Aturan:

- hanya satu scene aktif; trigger lain masuk queue,
- scene `once` tidak diputar ulang,
- skip hanya untuk scene yang sudah ada di `seenScenes`,
- choice yang `requires` tidak terpenuhi disembunyikan,
- effect dijalankan tepat setelah choice,
- kalau app background, simpan `currentSceneId` + `currentBeatIndex`,
- `reset()` dipanggil saat logout/ganti akun.

### 9.5 Integrasi

- `GameActivity`: buat `StoryOverlayView`, set `StoryDirector.onSceneChanged`,
  pause/resume input game saat overlay tampil.
- `GameStory.onX`: teruskan event ke `StoryDirector.onEvent`.
- `travelToZone`: panggil `StoryDirector.onZoneEntered`.
- `claimCurrentChapter`: panggil `StoryDirector.onChapterChanged`.
- `GameActivity.respawnInForest`: trigger bark death.
- `ZoneGdxScreen`: trigger bark first kill / low HP / boss.
- `LocalGameStore`: simpan state director di `saveProgress()`.

### 9.6 Test

- trigger once-only,
- queue saat scene aktif,
- choice effect + flag + affinity,
- condition gate,
- save/restore mid-scene,
- reset saat ganti akun,
- backward compatibility save lama (tanpa field baru),
- tidak ada scene saat navigationLocked.

---

## 10. Kontrak visual untuk Gemini

### 10.1 Portrait

- Format PNG transparan, bust 3/4 view, pixel art, outline tebal.
- Ukuran source: 900×1200 px (bisa di-downscale).
- Design coordinate: 1354×3014 (sama seperti HeroScreenView).
- 4 ekspresi per karakter MVP: netral, senang, sedih/khawatir, serius.
- Naming: `assets/game/object/CHAR/portrait/<karakter>/<ekspresi>.png`
  contoh: `portrait/smith/warm.png`, `portrait/mera/weak.png`.
- Karakter yang bicara: full brightness. Yang diam: 65% brightness + slight blur.

### 10.2 UI dialogue

- Panel bawah: frame kayu/besi gelap, rivet, warm ember glow.
- Nameplate: tab kecil di atas panel, warna per karakter.
- Text: font pixel `04B_03B_.TTF` atau `game_font`, 28–34px design scale.
- Choice button: 3 state (normal, pressed, disabled), lebar 80%, di atas panel.
- Tombol AUTO / SKIP / LOG di kanan atas panel.
- Continue arrow: kecil, blinking, di kanan bawah.

### 10.3 Background

Reuse:

- `game/object/OTHER/BG/BG GRASS.png` (forest),
- `BG MINING.png` (mine),
- `BG DUNGEON.png` (monster/boss),
- `BG GOLD.jpg` (gold cliff).

Baru (Gemini):

- forge interior (anvil, furnace, rack, warm light),
- guild camp / guild hall,
- campfire night scene.

### 10.4 Animasi

- sprite masuk: slide + fade 250ms,
- idle breathing: scale 1.0–1.01, 2s loop,
- blink: frame mata tertutup 120ms tiap 3–5s,
- speaker switch: 150ms crossfade,
- typewriter: 30–40 char/detik, tap = langsung full,
- screen shake: 200ms, 8–16px,
- ember particles: 20–30 partikel, slow float.

### 10.5 Acceptance visual

- semua teks terbaca di layar 1080×1920 dan 720×1280,
- choice tidak menutupi nameplate,
- portrait tidak terpotong di aspect ratio 20:9,
- tombol minimal 44dp,
- tidak ada asset yang stretch,
- scene 16:9 aman di portrait (safe area tengah).

---

## 11. Scope & milestone

### Phase A — Demo cut (yang gw sarankan)

- Prologue VN (5–7 menit) + Chapter 1 intro/outro.
- 4 karakter: Hero, Kakek, Mera, Bayangan.
- 12 portrait (3 ekspresi each) + 1 forge BG.
- Dialogue engine, choice, typewriter, auto/skip/log.
- 3 barks: first iron, low HP, death.
- Save/restore + reset akun.
- Semua logic + test dari OpenCode; visual dari Gemini.

### Phase B — Setelah demo

- Chapter 2–4 intro/outro.
- Barnaby + Ardan.
- Bond scenes / campfire.
- Memory fragments.
- 3 ending varian.

### Phase C — Polish

- Voice-like SFX (grunt, ember), animasi ekspresi,
- gallery/replay,
- codex lengkap,
- localisasi kalau perlu.

---

## 12. Keputusan final

1. **Hero:** player-named, bersuara lewat pilihan dialog. NPC memanggil nama pemain.
2. **Cast demo:** 6 karakter — Hero, Kakek Smith, Mera, Sang Bayangan,
   Barnaby, Ardan. Barnaby & Ardan muncul di outro Chapter 1 sebagai teaser.
3. **Tone:** warm mystery, dengan humor dan taruhan emosional.
4. **Scope demo:** VN MVP Prologue + Chapter 1 (5 scene). Chapter 2–4 tetap
   memakai kerangka quest lama sampai visual siap.
5. **Kerangka story lama dipertahankan:** 4 chapter, objective gameplay yang
   sama; story baru hanya membungkusnya.

---

## 13. Catatan implementasi

- **Chapter 3 iron objective sudah `20 Iron Ore`** di source saat ini
  (`StoryQuestManager.kt` baris 155). Kalau build lama masih menampilkan Iron Bar,
  itu APK lama; cukup rebuild.
- Equipment default sudah kosong di `HeroGameState.resetToDefault()`.
- Banyak fitur lain dari daftar 12 sudah dikerjakan Gemini di branch ini
  (gacha, badge chat, top pill Quest/Toko, zombie, leaderboard money/power).
  Story VN ini tidak boleh menimpa perubahan tersebut.
- Jangan commit/push tanpa konfirmasi user.
