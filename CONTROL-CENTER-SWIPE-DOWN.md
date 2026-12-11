# Control Center: geser turun dari atas (gestur seperti Notification Center)

## Cara kerja
Ada jendela area geser baru (`OpControlCenterSwipe`) di sisi kanan tepi atas layar. Dibuat sama persis dengan strip
Notification Center: tipe `TYPE_ACCESSIBILITY_OVERLAY`, di y=0 di atas status bar, `fitInsetsTypes = 0`, flag yang
sama, jadi sentuhan jatuh ke jendela kita dan SystemUI (kontrol/shade bawaan HP) tidak pernah menerimanya, jadi tidak ikut terbuka.

- Tarik ke bawah: panel Control Center ikut jari (`ShadeController.dragBy`), lepas: terbuka atau menutup sesuai kecepatan
  dan posisi (`settle`). Klaim gestur sama "pemaaf" seperti Notification Center: sedikit miring masih dihitung.
- Area geser hanya aktif di portrait, saat HP tidak terkunci, panel tertutup, dan Notification Center/app switcher tidak
  sedang tampil. Di landscape/game tidak ada jendelanya sama sekali (tidak menutup sentuhan).
- Di bagian tepi atas yang sama, sisi kiri tetap Notification Center (area geser CC ada di atasnya hanya di sisi kanan).
- Ketukan biasa di area geser yang jatuh tepat di strip ketuk Control Center diteruskan ke strip itu.

## Pengaturan (Pengaturan Hoisly > Control Center > Strip & Recent Apps > Geser dari atas)
- Geser turun buka Control Center (hidup/mati, bawaan hidup)
- Lebar area geser, dari tepi kanan (20-100%, bawaan 50%)
- Tinggi area geser (10-60 dp, bawaan 20 dp)
- Tampilkan area geser (warna tipis supaya kelihatan)

## Batasan yang jujur
- Android tidak punya cara meloloskan sentuhan lewat sebuah jendela. Jadi area geser selalu menelan ketukan di dalamnya,
  sama seperti strip Notification Center. Karena itu dibuat tipis (bawaan 20 dp) di tepi paling atas, tempat aplikasi
  hampir tidak punya tombol. Kalau ada aplikasi yang tombolnya terhalang, kecilkan tinggi atau lebarnya.
- Belum dikompilasi atau diuji di perangkat (tidak ada jaringan untuk Gradle). Jalankan GitHub Actions dulu lalu uji di HiOS.

## File
`controlcenter/ShadeService.kt`, `controlcenter/ControlCenterPreferences.kt`,
`controlcenter/ControlCenterAppearanceSettingsScreen.kt`.
