# HOISLY patch - Notification Center: tembus penuh sampai bawah + tepi bawah kaca cekung

Status: ditulis & ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Gradle/Android SDK di lingkungan penulisan).
Build lewat GitHub Actions / Android Studio, lalu cek di HP.

## Masalah
- Wallpaper (dan plat kaca layar-penuh yang memburamkannya) sudah muncul saat panel baru setengah jalan, jadi jam / notif
  sudah punya latar wallpaper sebelum panel sampai bawah.
- Tepi bawah panel polos: plat kaca ikut di-nol-kan oleh `reveal` saat mode tembus, jadi lengkungan + efek kaca tidak kelihatan.

## Perbaikan
- `lockscreen/NotificationCenter.kt`
  - Wallpaper panel HANYA digambar setelah panel sampai bawah (fraction >= 0.995, fade-in 280 ms). Sebelum itu jam, notif, widget,
    musik, tombol bawah ada di atas Home yang tetap kelihatan. Aturan ini tidak lagi bergantung saklar.
  - Plat kaca layar-penuh dihapus (kaca selalu menggambar badan opak, jadi menutupi Home dan membuat latar pucat/buram).
- BARU `lockscreen/NotificationCenterGlassLip.kt`
  - "Bibir kaca" di tepi bawah panel yang bergerak: pita 132 dp, memudar ke atas (mask DstIn), jadi hanya lensa di tepi yang kaca,
    sisanya tetap tembus. Sudut bawah melengkung sampai 48 dp (sama dengan lockscreen), mengecil saat hampir sampai.
  - Renderer bersama: mode Liquid -> lensa cekung (refraksi maks) + highlight + bayangan; mode Frosted -> frosted (wallpaper
    blur + tint) + garis rim terang tambahan supaya lengkungan kebaca. Tint / mode mengikuti pengaturan Liquid Glass Hoisly.
  - Menghilang waktu panel sudah hampir penuh (tepinya keluar layar).
- Saklar "Tembus saat ditarik (portrait / landscape)" dihapus (field, key prefs, baris pengaturan, tes) karena sekarang selalu tembus.

## Tidak diubah
- Gestur, spring, backdrop saat menutup, pengaturan jam / notifikasi.

## File
BARU  lockscreen/NotificationCenterGlassLip.kt, HOISLY-NC-SEETHROUGH-GLASS-LIP-PATCH.md
UBAH  lockscreen/NotificationCenter.kt, lockscreen/NotificationCenterPreferences.kt,
      ui/settings/NotificationCenterSettingsScreen.kt, test/.../NotificationCenterPreferencesTest.kt
