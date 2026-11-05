# Template Brief — Gemini (Visual)

Dokumen ini diisi oleh OpenCode setiap ada task visual, lalu **user copy-paste ke Antigravity**.
Tujuannya supaya Gemini dapat konteks lengkap tanpa perlu membaca percakapan OpenCode.

---

## 1. Identitas task

- **ID task:** `<mis. UI-02>`
- **Judul:** `<ringkas>`
- **Prioritas:** `<Tinggi / Sedang / Rendah>`
- **Referensi desain:** `<path screenshot / link Figma / deskripsi>`

## 2. Konteks

GearWorks adalah game idle/auto RPG blacksmith Android, portrait, pixel art.
Task ini murni **visual/UI**. Logic, economy, save, AFK, dan cloud tetap milik OpenCode.

`<1–3 kalimat konteks spesifik task>`

## 3. Scope visual

- `<perubahan yang diminta>`
- `<perubahan yang diminta>`
- `<batasan tampilan, mis. tetap 1354×3014>`

## 4. File yang harus di-claim

```text
<path/file/yang/ boleh/diedit>
```

Jangan mengedit file di luar daftar ini. Kalau butuh file lain, tulis request di
`docs/agent-collab.md`, jangan edit sendiri.

## 5. Jangan diubah

- Logic/economy/save/AFK/cloud.
- Skema JSON `LocalGameStore` versi 3.
- `build.gradle.kts`, `settings.gradle.kts`, dependency.
- Path aset yang tidak disebut di task ini.
- File yang sedang di-claim agent lain.

## 6. Acceptance criteria

- [ ] `<hasil visual yang diharapkan>`
- [ ] `<hasil visual yang diharapkan>`
- [ ] Tidak ada perubahan logic/perilaku yang tidak diminta.
- [ ] `.\gradlew.bat test` lulus.
- [ ] `.\gradlew.bat assembleDebug` lulus.
- [ ] `docs/agent-collab.md` diperbarui.
- [ ] Commit dengan prefix `[gemini]`.

## 7. Batasan desain

- Portrait, kanvas desain **1354 × 3014**.
- Gunakan font pixel dan aset yang sudah ada di `app/src/main/assets/game/object/`.
- Jangan menambah dependency atau aset eksternal tanpa persetujuan user.
- Jaga performa: hindari alokasi baru per frame di render loop.

## 8. Langkah kerja

1. Baca `AGENTS.md` dan `docs/agent-collab.md`.
2. Claim file di tabel **Active claims**.
3. Implement perubahan visual.
4. Jalankan `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug`.
5. Update task board + tulis handoff.
6. Commit dengan prefix `[gemini]`.

## 9. Format laporan balik

```md
- Task:
- Status:
- File yang berubah:
- Screenshot/artifact:
- Test/build:
- Blocker:
- Commit:
```

## 10. Prompt siap tempel

> Baca `AGENTS.md` dan `docs/agent-collab.md`. Kamu fokus visual/UI; jangan mengubah logic, economy, save, AFK, atau cloud. Claim file berikut di **Active claims** sebelum mengedit: `<file>`. Kerjakan: `<ringkasan task>`. Batasan: portrait 1354×3014, pakai aset existing, tanpa dependency baru. Acceptance: `<kriteria>`. Setelah selesai jalankan `.\gradlew.bat test` dan `.\gradlew.bat assembleDebug`, update board, lalu commit dengan prefix `[gemini]`. Kalau butuh perubahan logic, tulis request di board — jangan edit file OpenCode.
