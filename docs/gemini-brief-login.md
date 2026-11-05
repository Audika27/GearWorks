# Brief — UI-02 — Polish Login Screen

> **Status: SELESAI / ARSIP.** Alur login sudah dipindah ke dalam loading screen.
> Untuk task visual berikutnya, pakai `docs/gemini-brief-loading-login.md` (UI-04).

**Untuk:** Gemini (Antigravity)
**Dari:** OpenCode
**Tanggal:** 2026-11-05
**Prioritas:** Tinggi
**Status:** Selesai

---

## 1. Konteks

GearWorks adalah game idle/auto RPG blacksmith Android, portrait, pixel art.

Alur startup sekarang:

```text
Splash logo -> Login (kalau belum ada sesi/guest) -> Loading tempa pedang -> Game
```

OpenCode sudah menyelesaikan bagian logic:

- `AuthService.kt` — validasi + request login/daftar ke Supabase.
- `AuthSessionStore.kt` — simpan sesi + guest mode.
- `MainActivity.kt` — routing Splash -> Login -> Loading.
- `LoginScreen.kt` — scaffold fungsional (masih polos).

Tugas Gemini **hanya mempercantik tampilan** `LoginScreen.kt`. Logic auth, callback, dan
penyimpanan sesi tidak boleh diubah.

## 2. File yang harus di-claim

```text
app/src/main/java/com/Gearworks/idle/LoginScreen.kt
```

Jangan edit file lain. Kalau butuh perubahan di `MainActivity.kt`, `AuthService.kt`,
`AuthSessionStore.kt`, atau aset baru, tulis request di `docs/agent-collab.md`.

## 3. Kontrak yang tidak boleh diubah

Signature composable wajib tetap:

```kotlin
@Composable
fun LoginScreen(
    onSignedIn: (SupabaseCloud.Session) -> Unit,
    onContinueAsGuest: () -> Unit
)
```

Perilaku wajib tetap:

- Tombol **MASUK** memanggil `auth.signIn(email, password)`.
- Tombol **DAFTAR AKUN** memanggil `auth.signUp(email, password)`.
- Hasil `AuthResult.SignedIn` memanggil `onSignedIn(session)`.
- `AuthResult.EmailVerificationRequired` menampilkan pesan verifikasi email.
- `AuthResult.Failed` menampilkan pesan error.
- Tombol **MAIN SEBAGAI GUEST** memanggil `onContinueAsGuest()`.
- Jangan menambah dependency baru.
- Jangan menyimpan password ke mana pun.

## 4. Arahan visual

Gaya yang diinginkan: **forge/blacksmith gelap dengan aksen emas dan bara api**, senada
dengan `SplashScreen.kt` dan `LoadingScreen.kt`.

Yang perlu dipoles:

- Background gelap dengan gradient/glow bara yang halus. Animasi boleh, tapi ringan
  (hindari alokasi baru tiap frame).
- Logo `R.drawable.logo_gearvorks` di bagian atas, ukuran proporsional.
- Judul dan subtitle yang lebih kuat secara hierarki.
- Card form dengan border/tekstur kayu atau besi, tetap terbaca di layar kecil.
- Field EMAIL dan PASSWORD yang nyaman dipakai, termasuk toggle lihat password.
- Tombol MASUK (primary emas) dan DAFTAR AKUN (secondary outline).
- Guest button tetap terlihat jelas tetapi tidak mengalahkan tombol utama.
- State loading, error, dan sukses harus jelas dan tidak menutupi form.
- Gunakan font yang sudah ada:
  - `R.font.press_start_2p` untuk judul/tombol.
  - `R.font.pixeloid_sans` / `pixeloid_sans_bold` untuk body.
- Portrait, aman untuk layar kecil, keyboard tidak menutupi field
  (`imePadding` + scroll).
- Jangan menambah gambar/aset eksternal tanpa izin user. Kalau butuh aset baru,
  tulis request dulu.

## 5. Acceptance criteria

- [ ] Tampilan login terasa satu keluarga dengan Splash dan Loading.
- [ ] Signature dan callback tidak berubah.
- [ ] Logic auth tidak dipindah/diubah.
- [ ] Tidak ada dependency atau aset eksternal baru.
- [ ] Layout aman di layar kecil dan saat keyboard muncul.
- [ ] `.\gradlew.bat test` lulus.
- [ ] `.\gradlew.bat assembleDebug` lulus.
- [ ] `docs/agent-collab.md` diperbarui (claim, task board, handoff).
- [ ] Commit dengan prefix `[gemini]`.

## 6. Command build

`JAVA_HOME` di laptop ini belum di-set. Jalankan:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

Kalau setelah edit muncul error aneh seperti `Unresolved reference 'LoadingScreen'` atau
`'SplashScreen'`, jalankan clean build:

```powershell
.\gradlew.bat clean test assembleDebug
```

Ini pernah terjadi karena incremental cache Kotlin korup, bukan karena file hilang.

## 7. Format laporan balik

```md
- Task: UI-02
- Status:
- File yang berubah:
- Screenshot/artifact:
- Test/build:
- Blocker:
- Commit:
```

---

## 8. Prompt siap tempel ke Antigravity

> Baca `AGENTS.md`, `docs/agent-collab.md`, dan `docs/gemini-brief-login.md`.
>
> Kamu mengerjakan **UI-02: polish visual LoginScreen**. Claim file ini di tabel
> **Active claims** sebelum mengedit:
> `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`
>
> File itu sudah berfungsi dan terhubung ke logic OpenCode. **Jangan ubah signature**
> `LoginScreen(onSignedIn, onContinueAsGuest)`, jangan ubah pemanggilan `AuthService`,
> dan jangan menyentuh `MainActivity.kt`, `GameActivity.kt`, `AuthService.kt`,
> `AuthSessionStore.kt`, atau `SupabaseCloud.kt`. Kalau butuh perubahan logic/aset,
> tulis request di `docs/agent-collab.md`.
>
> Tugasmu: percantik tampilan login agar senada dengan Splash/Loading GearWorks —
> background forge gelap dengan bara emas, logo `logo_gearvorks`, card form yang
> terbaca, field email/password, toggle lihat password, tombol MASUK, DAFTAR AKUN,
> dan MAIN SEBAGAI GUEST. Pertahankan state loading/error/sukses. Gunakan font yang
> sudah ada (`press_start_2p`, `pixeloid_sans`, `pixeloid_sans_bold`). Tanpa dependency
> atau aset eksternal baru. Pastikan aman di layar kecil dan saat keyboard muncul.
>
> Setelah selesai:
> 1. Jalankan `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` lalu
>    `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug`.
> 2. Update `docs/agent-collab.md` (task board + handoff).
> 3. Commit hanya file yang kamu ubah dengan prefix `[gemini]`.
>
> Lapor balik dengan format di bagian 7 brief.
