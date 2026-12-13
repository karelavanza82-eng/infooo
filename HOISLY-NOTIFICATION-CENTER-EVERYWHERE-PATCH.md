# HOISLY patch 2026-12-09 - Notification Center di semua aplikasi + sensitivitas + landscape + spring (versi tetap 2.2.1)

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions seperti biasa lalu tes.

## 1. Tutup: wallpaper tetap ada
- Begitu panel sampai di bawah, wallpaper "terkunci" tampil. Saat digeser ke atas / Back, wallpaper ikut naik bersama panel
  (tirai), tidak lagi hilang dalam 110 ms. Tarikan berikutnya mulai tembus lagi.
- Pengaturan: "Tutup: wallpaper ikut naik" (mati = perilaku lama).

## 2. Sensitivitas (Pengaturan > Notification Center)
- Profil jadi: Lambat / Normal / Cepat.
- Slider: kecepatan ikut jari (0.5x-2.2x), jarak tarik supaya tetap terbuka (10-60% layar), kecepatan lempar (120-900 dp/dtk),
  jarak sebelum tarikan mulai (1-4x touch slop), kecepatan animasi buka/tutup (stiffness 120-900).
- Dipakai oleh tarikan di Home DAN tarikan di semua aplikasi.

## 3. Semua aplikasi (TikTok dll)
- ShadeService (layanan aksesibilitas) kini punya 2 jendela overlay baru: strip tipis di tepi atas (default 24 dp) dan jendela
  sheet layar penuh yang menampung composable yang sama dengan Home. Geser ke bawah dari strip = tarik panel di atas app apa pun.
- Strip hilang di Lock Screen, saat Control Center / app switcher terbuka. Panel menutup sendiri kalau app lain naik ke depan.
- Catatan: jendela tidak bisa meneruskan sentuhan, jadi ketukan di strip tidak sampai ke app. Makanya tipis dan tingginya bisa diatur.
- Saklar: "Bisa dipakai di semua aplikasi", tinggi strip, "Tampilkan strip (merah tipis)".

## 4. Landscape
- Saklar "Aktif saat landscape" (seperti strip Control Center). Mati = tidak ada strip di landscape.
- Panel punya layout dua kolom di landscape (jam/tanggal kiri, notifikasi + kontrol kanan), skala dihitung dari layar miring.

## 5. Spring di Home saat menutup
- Saat panel mulai menutup di atas Home, ikon / widget / dock memainkan separuh Home dari animasi unlock PIN (spring), tanpa
  lompat ke halaman 1. Lewat NotificationCenterBridge.homeSpring. Berlaku untuk panel Home maupun panel overlay saat Home di depan.
- Pengaturan: "Animasi pegas di Home". Di app lain tidak ada ikon Home untuk dianimasikan.

## File
BARU  HOISLY-NOTIFICATION-CENTER-EVERYWHERE-PATCH.md
UBAH  lockscreen/NotificationCenter.kt, lockscreen/NotificationCenterPreferences.kt (NcTuning, NcFeel, field baru),
      controlcenter/ShadeService.kt, ui/home/HomeScreen.kt, ui/settings/NotificationCenterSettingsScreen.kt,
      test/.../NotificationCenterPreferencesTest.kt
