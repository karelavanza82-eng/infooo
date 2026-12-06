# Patch: jam lockscreen, widget bawah, status bar style + Duo

Ekstrak ke root project (timpa file dengan path yang sama). BELUM di-compile (Gradle tidak bisa jalan di lingkungan ini) — jalankan build normal.

## Lockscreen
- LockScreenClock.kt: garis hairline gelap di luar digit dan rim specular di dalam dihapus; tersisa shadow tipis + bevel.
- LockScreenWidgets.kt: font widget bawah pakai SF (ios_sf_*), ikon iPhone digambar vektor (bukan Material Smartphone).
- lock_ic_spotify.png / lock_ic_tiktok.png: dibuat ulang resolusi tinggi (512px).

## Status bar
- Prefs baru: signalStyle, wifiStyle, batteryStyle (0 = bawaan, 1 = iOS foto), duoMode.
- Settings: pilihan desain muncul tepat di bawah switch Batang sinyal / Wi-Fi / Baterai (hanya saat switch aktif). Ada switch "Mode iOS Duo".
- StatusBarView: signal titik2-per-kolom, Wi-Fi ujung bawah membulat, baterai translusen + angka; mode Duo = animasi 2,6 dtk
  (baterai menyempit -> melingkar mengelilingi Wi-Fi, panjang busur = persen baterai; sinyal jadi titik -> turun di bawah Wi-Fi).
  Ikon lain (pesawat, VPN, BT, dst) ikut bergeser merapat dengan animasi yang sama. Mode normal tetap menambah ikon saja.
