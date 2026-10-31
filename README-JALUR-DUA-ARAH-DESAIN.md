# Jalur dua arah + layar FACTORY sesuai desain (update 2)

- Bar PRODUCTION mengikuti lama pembuatan: kosong saat diam, terisi sampai penuh selama satu craft.
- Lama craft: kayu 15 dtk, batu 30, besi 45, emas 60 (dikalikan faktor level CONVEYOR).
- Craft hanya jalan bila bahan cukup dan mesin sudah di-upgrade (besi: SMELTER LV.4, emas: FORGE LV.6).
- Selama proses, slot FORGE kosong; gambar hasil baru muncul setelah kedua bahan bertemu dan berbenturan.
- Tombol bulat di bawah PRODUCTION = menu, kembali ke layar utama (bukan pause).
- Bahan dasar bertambah pasif di latar (tanpa menggerakkan sabuk); emas baru dihasilkan setelah FORGE LV.6.
- Slot SMELTER, FORGE, dan SAW kosong sampai bahan datang: bahan muncul dari IN lalu bergerak menuju mesin.
- Benturan di FORGE selalu terjadi 3,5 detik terakhir, jadi pengerjaan yang lama tidak membuat efeknya lambat.
- Level hasil craft = rata-rata level mesin yang dilalui (FORGE selalu, SMELTER bila ada bahan kiri, SAW bila pakai kayu). Tampil sebagai "LV.n" di baris CRAFT dan di slot FORGE.
- Resep kayu: bahan hanya dari IN kanan (SAW); IN kiri kosong, jalur kiri tidak bergerak.
- ARMOR batu/besi/emas tidak memakai kayu: bahan hanya dari IN kiri (SMELTER); IN kanan kosong.
- Kalau hanya satu jalur terpakai, bahan berhenti di tengah FORGE dan ditempa (kilat, percikan, FORGE bergetar).
