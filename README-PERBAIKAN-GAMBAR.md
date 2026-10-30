# GearWorks – penyesuaian layar Factory

## Perubahan
- Aplikasi sekarang langsung membuka layar FACTORY seperti gambar referensi, tidak lagi berhenti di layar hutan terlebih dahulu.
- Tata letak kanvas disusun ulang agar header, panel tick/production, tiga mesin, conveyor, tab, panel isi, dan navigasi bawah mengikuti proporsi screenshot portrait yang dikirim.
- Logo kastil digunakan pada header FACTORY.
- Panel Material, Upgrade, dan Craft diringkas agar empat baris konten muat di area yang terlihat seperti referensi.
- Tombol MATERIAL / UPGRADE / CRAFT dan sub-tab SWORD / AXE / PICKAXE / ARMOR tetap interaktif.
- HOME kembali ke tampilan hutan; dari hutan tombol perbesar membuka Factory lagi.
- Gambar pixel art tetap dimuat dari folder assets asli dan ditampilkan dengan rasio aspek terjaga.

## Cara membuka
1. Ekstrak ZIP.
2. Android Studio → Open → pilih folder `GearWorks-feature-asset-assembly`.
3. Tunggu Gradle Sync.
4. Jalankan pada emulator portrait atau HP portrait.

## Catatan build
Build APK tidak dapat diverifikasi di lingkungan pembuatan ZIP karena Gradle Wrapper perlu mengunduh Gradle 9.5.0 dari internet dan koneksi ke `services.gradle.org` tidak tersedia. Jalankan Gradle Sync/Run dari Android Studio dengan koneksi internet.

## Efek crafting sinematik
- Material bergerak dari kiri dan kanan menuju titik tempa.
- Api dan percikan muncul selama proses penempaan.
- Palu bergerak memukul, disertai sambaran petir.
- Ledakan energi dengan gelombang kejut sebelum hasil muncul.
- Pedang/alat hasil crafting muncul dengan aura dan efek kilau.
- Efek digambar langsung menggunakan Android Canvas agar tidak membutuhkan aset atau dependensi tambahan.

Catatan verifikasi: build belum dapat dijalankan di lingkungan ini karena Gradle 9.5.0 belum tersedia secara lokal dan koneksi ke services.gradle.org tidak tersedia. Jalankan Gradle Sync dan Run dari Android Studio saat internet aktif.
