# HOISLY v112 - gabungan v109 + v111, halaman notifikasi Control Center dihapus

Status: ditulis manual, BELUM dikompilasi / dites. Build lewat Gradle / GitHub Actions lalu tes.

## Penggabungan
- Basis: Hoisly-v109-dim-NC-feed-merged
- Ditimpa dengan 4 file dari Hoisly-v111-NC-ios-cards-patch:
  LockScreenNotifications.kt, LockScreenWidgets.kt, NotificationCenter.kt, LockMusicCapsule.kt
- Catatan: v111 sengaja menghapus feed notifikasi samping dari v109 di NotificationCenter.kt
  (notifikasi sekarang memakai tumpukan kartu seperti lockscreen, dengan header "Pusat Notifikasi" + tombol hapus semua).
  NcNotificationPanel.kt dari v109 masih ada di folder tapi tidak dipanggil lagi.

## Perubahan baru: halaman notifikasi di Control Center dihapus
File: controlcenter/ShadePanel.kt
- HorizontalPager (sidePager) dibuang. Dulu swipe ke samping dari Control Center membuka halaman "Notifications" (daftar kartu + Clear all).
- Composable NotificationPage dihapus.
- Control Center sekarang langsung satu panel (halaman Main / Connectivity / Settings lewat rail kanan tetap ada).
- Status bar di dalam shade tidak lagi bergantung pada sidePager.currentPage.
- Semua notifikasi sekarang hanya ada di Notification Center (lockscreen/NotificationCenter.kt).
