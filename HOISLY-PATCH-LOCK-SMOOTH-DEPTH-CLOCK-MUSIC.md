# Patch: hapus notif mulus, depth effect, tepi jam, kedip musik

1. LockScreenNotifications.kt – setelah kartu digeser keluar, tinggi kartu + jarak di atasnya mengecil dengan ease (360 ms)
   baru notifikasi dihapus. Kartu di bawahnya meluncur naik, tidak lagi loncat. Tumpukan tertutup (kartu depan dihapus)
   juga di-blend: kartu berikutnya naik dan membesar ke depan. Berlaku di lockscreen dan Notification Center.
2. LockScreenSubjectLayer.kt – depth effect: lapisan depan (gunung, pita/gelombang) selalu dicari dan digabung dengan ML Kit,
   dibuat dari downscale area-average (garis tipis tidak hilang), lalu dibesarkan bilinear -> tepi halus, bukan blok.
   Key cut-out diganti v2 -> v3, jadi cut-out lama dibuat ulang otomatis.
4. NotificationCenter.kt – pause kembali langsung ke wallpaper Notification Center (seperti v90). Wallpaper cover disimpan per lagu (bukan per objek),
   dan gambar + blur-nya diganti bersamaan setelah blur siap, jadi semua kaca tidak kedip.
3. LockScreenClock.kt – tepi digit anti-alias: glass digambar ke layer, lalu semua di LUAR digit dihapus (path dibalik, BlendMode.Clear). Tanpa outline, tanpa kotak.
