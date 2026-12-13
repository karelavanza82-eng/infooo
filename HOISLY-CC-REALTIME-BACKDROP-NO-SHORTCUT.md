# HOISLY patch - latar real-time, hapus halaman musik/shortcut, strip instan

Status: BELUM dikompilasi / dites (tidak ada Gradle + jaringan). Build lewat GitHub Actions lalu tes di HP.
WAJIB matikan lalu nyalakan lagi layanan aksesibilitas Hiosly setelah update.

## 1. Halaman musik + "Tambah shortcut" dihapus
- Halaman ke-2 (ikon not musik) hilang. Halaman sekarang: utama, konektivitas, pengaturan. Rail: hati, sinyal, gear.
- Teks "Belum ada shortcut..." dihapus (PresetCanvas), tile "+" putus-putus di grid dihapus, dan tombol
  "Tambah shortcut" di editor tile (TileEditActivity) dihapus. Tombol + kiri atas di halaman utama tetap = editor tile.

## 2. Latar belakang real-time (ShadeBackdrop)
- Penyebab merah terus: screenshot sebelum buka sering ditolak Android (jarak antar screenshot < 333 ms karena loop
  snapshot app juga memakai slot yang sama) dan gagal diam-diam, jadi yang tampil wallpaper (merah).
- Sekarang: gagal -> otomatis diulang (retry). Foto yang telat datang setelah panel tutup dibuang (epoch).
- Selama panel tampil, app di belakang difoto terus (~tiap 0,4 dtk) lewat takeScreenshotOfWindow (Android 14+),
  jadi panel TIDAK ikut masuk foto. Ganti app (TikTok dll) -> refresh langsung dari event window.
- Backdrop memakai Crossfade (bukan fade dari 0 tiap foto), jadi tidak berkedip. Tile glass + warna teks ikut berubah.
- Android 13 ke bawah tidak bisa memfoto 1 window: dipakai foto sesaat sebelum buka (dengan retry).
- Perangkat dengan cross-window blur aktif tetap memakai blur window sungguhan (sudah real-time per frame).

## 3. Strip instan
- Sentuh strip -> screenshot + tile langsung disiapkan saat jari menyentuh (ACTION_DOWN), bukan menunggu tarikan.
- Ambang tarik diturunkan (slop 0.75 -> 0.4, klaim 0.5 -> 0.35), replay ketukan ke app 24 ms -> 6 ms.
- Strip muncul lagi begitu panel mulai menutup (ShadeController.wantsOpen + expansion < 0.3), tidak menunggu
  animasi pegas tutup selesai.

## File
UBAH controlcenter/{ShadePanel,PresetCanvas,TileEditActivity,ShadeBackdrop,ShadeService,ShadeController}.kt
