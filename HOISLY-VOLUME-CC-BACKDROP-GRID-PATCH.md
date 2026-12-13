# Patch v29 - volume HUD, CC backdrop, iOS grid
Belum dikompilasi. Build lewat GitHub Actions.
- controlcenter/HoislyVolumeHud.kt: pencet 1 = pill besar, pencet 2 = bar tipis, diam 2,5 dtk = hilang; drag 1:1 halus.
- controlcenter/ShadePanel.kt: backdrop penuh di 14% buka, ganti gambar tanpa fade bertumpuk (anti-ghost).
- ui/theme/Tokens.kt: grid ikut proporsi iOS (top 48->20dp, side 15->14dp, tinggi sel maks 102->97dp).
  Kalau grid lama tersimpan: Pengaturan > Grid > Reset.
- ui/glass/FactoryWallpaper.kt (baru) + SettingsActivity.completeOnboarding + WallpaperBlur.readWallpaper:
  selesai onboarding -> wallpaper pabrik dipasang sekali; glass Liquid dibaca dari aset aplikasi (tanpa izin)
  selama itu masih wallpaper aktif. Ganti wallpaper -> jalur lama (butuh izin baca wallpaper).
- Margin grid: Samping/Atas/Bawah maksimal 100 -> 180 dp. Baru: "Jarak antar baris" (rowGap, 0-180 dp, default 15 dp),
  terpisah dari margin Bawah. Tinggi sel = ikon + nama + rowGap (dibatasi tinggi layar yg tersedia).
  Files: Tokens.kt, HomeLayoutPrefs.kt, GridMetrics.kt, LauncherSettings.kt, GridSettingsScreen.kt, strings (16 bahasa).
  Folder tetap memakai aturan lama (rowGap null).
- controlcenter/A11yKeeper.kt (baru): aksesibilitas yg mati karena "clear all" (force-stop) dinyalakan lagi otomatis saat
  Hiosly start/resume (tekan Home). Butuh: adb shell pm grant com.hoisly.launcher android.permission.WRITE_SECURE_SETTINGS (sekali).
  Hook: IslandApp.onCreate, MainActivity.onResume, ShadeService.onServiceConnected/onDestroy.
- v33 grid: "Jarak antar baris" kini benar-benar dp (tidak lagi dipotong tinggi layar, sebelumnya 180 = sama saja).
  "Bawah" = jarak widget -> ikon di bawahnya saja (tidak lagi mengurangi tinggi baris). Perubahan jarak antar baris tidak
  menggeser jarak widget-ikon (dikompensasi). Files: GridMetrics, GridGeometry, HomeLayoutParts, HomePageParts, strings en/in.
