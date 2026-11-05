# Brief — UI-04 — Polish Login Overlay di Loading Screen

**Untuk:** Gemini (Antigravity)
**Dari:** OpenCode
**Tanggal:** 2026-11-05
**Prioritas:** Tinggi
**Status:** Siap dikerjakan

---

## 1. Konteks

GearWorks adalah game idle/auto RPG blacksmith Android, portrait, pixel art.

Alur startup sekarang sudah diubah:

```text
Splash logo -> Loading tempa pedang (17,5 dtk) -> Form login muncul di atas scene loading -> Game
```

Form login **tidak lagi** berupa halaman penuh terpisah. Setelah animasi tempa selesai,
form muncul sebagai overlay di atas scene loading yang sama. Pemain lama yang punya sesi
cloud atau sudah memilih guest tidak melihat form; mereka langsung melihat prompt
`TAP ANYWHERE TO START` seperti sebelumnya.

OpenCode sudah menyelesaikan logic:

- `MainActivity.kt` — routing `Splash -> Loading`, lalu simpan sesi/guest.
- `StartupRouter.kt` — `loginRequired(hasSession, guestMode)`.
- `LoadingScreen.kt` — fase `FORGING -> AWAITING_LOGIN` (atau `READY_TO_START`), scrim,
  fade logo, dan pemanggilan `LoginScreen(embedded = true)`.
- `LoginScreen.kt` — mode `embedded` yang membuang background forge penuh dan hanya
  menampilkan heading + card form di atas scene loading.
- `AuthFlowTest.kt` — test routing baru.

Tugas Gemini **hanya mempercantik tampilan overlay** di `LoginScreen.kt`. Logic auth,
routing, callback, dan `LoadingScreen.kt` tidak boleh diubah.

## 2. File yang harus di-claim

```text
app/src/main/java/com/Gearworks/idle/LoginScreen.kt
```

Jangan edit `LoadingScreen.kt`, `MainActivity.kt`, `StartupRouter.kt`, `AuthService.kt`,
`AuthSessionStore.kt`, atau `SupabaseCloud.kt`. Kalau butuh perubahan scrim/logo/fase di
`LoadingScreen.kt`, tulis request di `docs/agent-collab.md`.

## 3. Kontrak yang tidak boleh diubah

Signature composable wajib tetap:

```kotlin
@Composable
fun LoginScreen(
    onSignedIn: (SupabaseCloud.Session) -> Unit,
    onContinueAsGuest: () -> Unit,
    embedded: Boolean = false,
    modifier: Modifier = Modifier
)
```

Perilaku wajib tetap:

- `embedded = true` **tidak boleh** menggambar background forge penuh, logo besar, atau
  ember background sendiri — scene loading harus tetap terlihat di belakang.
- `embedded = false` tetap boleh memakai tampilan full-screen lama (dipakai preview).
- Tombol **MASUK** memanggil `auth.signIn(email, password)`.
- Tombol **DAFTAR AKUN** memanggil `auth.signUp(email, password)`.
- Hasil `AuthResult.SignedIn` memanggil `onSignedIn(session)`.
- `AuthResult.EmailVerificationRequired` menampilkan pesan verifikasi email.
- `AuthResult.Failed` menampilkan pesan error.
- Tombol **MAIN SEBAGAI GUEST** memanggil `onContinueAsGuest()`.
- Jangan menambah dependency baru.
- Jangan menyimpan password ke mana pun.

## 4. Arahan visual

Gaya yang diinginkan: **forge/blacksmith gelap dengan aksen emas**, senada dengan
`LoadingScreen.kt`. Overlay harus terasa seperti panel yang muncul di scene loading,
bukan halaman baru.

Yang perlu dipoles:

- Komposisi overlay di layar portrait 1080x2400: heading `AKUN PEMAIN`, subtitle singkat,
  card form besi, dan catatan guest.
- Card tetap terbaca di atas scene loading yang ramai (cloud, hutan, bara). Scrim sudah
  ditangani `LoadingScreen`; jangan menambah background opak penuh di `LoginScreen`.
- Jarak vertikal dan ukuran font dipadatkan agar form tidak terasa sesak atau keluar layar.
- Field EMAIL dan KATA SANDI nyaman dipakai, toggle lihat sandi tetap ada.
- Tombol MASUK (primary emas), DAFTAR AKUN (secondary outline), dan MAIN SEBAGAI GUEST
  tetap jelas hierarkinya.
- State loading, error, dan sukses jelas dan tidak menutupi field.
- Gunakan font yang sudah ada:
  - `R.font.press_start_2p` untuk judul/tombol.
  - `R.font.pixeloid_sans` / `pixeloid_sans_bold` untuk body.
- Aman untuk keyboard (`imePadding` + scroll) dan layar kecil.
- Jangan menambah gambar/aset eksternal tanpa izin user. Kalau butuh aset baru,
  tulis request dulu.

## 5. Acceptance criteria

- [ ] Form tampil sebagai overlay di atas scene loading, bukan halaman penuh.
- [ ] `embedded = true` tidak menggambar background/logo/ember sendiri.
- [ ] Signature, callback, dan logic auth tidak berubah.
- [ ] Tidak ada dependency atau aset eksternal baru.
- [ ] Layout aman di layar kecil dan saat keyboard muncul.
- [ ] `.\gradlew.bat test` lulus.
- [ ] `.\gradlew.bat assembleDebug` lulus.
- [ ] `docs/agent-collab.md` diperbarui (claim, task board, handoff).
- [ ] Commit dengan prefix `[gemini]`.

## 6. Command build

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

Kalau muncul error aneh seperti `Unresolved reference 'HammerStrikeSpec'`,
`'ForgeAudioManager'`, atau `'LoginScreen'`, jalankan clean build:

```powershell
.\gradlew.bat clean test assembleDebug
```

Ini masalah incremental cache Kotlin proyek ini, bukan file yang hilang.

## 7. Format laporan balik

```md
- Task: UI-04
- Status:
- File yang berubah:
- Screenshot/artifact:
- Test/build:
- Blocker:
- Commit:
```

---

## 8. Prompt siap tempel ke Antigravity

> Baca `AGENTS.md`, `docs/agent-collab.md`, dan `docs/gemini-brief-loading-login.md`.
>
> Kamu mengerjakan **UI-04: polish visual form login yang sekarang muncul sebagai overlay
> di loading screen**. Claim file ini di tabel **Active claims** sebelum mengedit:
> `app/src/main/java/com/Gearworks/idle/LoginScreen.kt`
>
> Form sudah berfungsi dan terhubung ke logic OpenCode. **Jangan ubah signature**
> `LoginScreen(onSignedIn, onContinueAsGuest, embedded, modifier)`, jangan ubah pemanggilan
> `AuthService`, dan jangan menyentuh `LoadingScreen.kt`, `MainActivity.kt`,
> `StartupRouter.kt`, `AuthService.kt`, `AuthSessionStore.kt`, atau `SupabaseCloud.kt`.
> Kalau butuh perubahan scrim/logo/fase loading, tulis request di `docs/agent-collab.md`.
>
> Tugasmu: rapikan komposisi mode `embedded = true` agar heading, subtitle, card besi,
> field email/password, tombol MASUK, DAFTAR AKUN, dan MAIN SEBAGAI GUEST terasa menyatu
> dengan scene loading. Jangan menggambar background forge penuh atau logo besar di mode
> embedded — scene loading harus tetap terlihat. Padatkan jarak dan ukuran font bila perlu,
> pertahankan state loading/error/sukses, dan pastikan aman saat keyboard muncul. Gunakan
> font yang sudah ada (`press_start_2p`, `pixeloid_sans`, `pixeloid_sans_bold`). Tanpa
> dependency atau aset eksternal baru.
>
> Setelah selesai:
> 1. Jalankan `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` lalu
>    `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug`.
> 2. Update `docs/agent-collab.md` (task board + handoff).
> 3. Commit hanya file yang kamu ubah dengan prefix `[gemini]`.
>
> Lapor balik dengan format di bagian 7 brief.
