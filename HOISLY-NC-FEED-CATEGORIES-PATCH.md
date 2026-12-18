# HOISLY patch - Notification Center: feed notifikasi berkategori (swipe-up) + zona tutup kapsul

Status: ditulis manual, BELUM dikompilasi / dites (tidak ada Kotlin/Gradle di lingkungan ini). Build lewat GitHub Actions lalu tes.

## SUDAH
- NC ditarik ke bawah = POLOS (jam + tanggal saja, tanpa notif), sampai bezel. Notif tidak langsung muncul.
- Swipe ATAS di area musik/widget (45%-90% tinggi layar, di atas baris kapsul) = tampilkan feed notifikasi. Jam/tanggal ikut naik & memudar.
- Feed berkategori ala iOS: Time Sensitive, Messages, Mail, Social, Promotions, Updates, Notifications (berdasar Notification.category, lalu tebakan dari nama paket / channel).
- Header "Notification Center" + tombol "Clear All"; tiap kategori punya tombol ✕ (clear per kategori). Grup notif: ketuk = buka isi grup.
- Animasi MENYAMPING bertahap: kartu masuk dari kanan satu per satu (stagger); Clear All = kartu keluar ke kiri satu per satu, baru dihapus.
- Ketuk kartu = buka aplikasinya (contentIntent) lalu NC menutup.
- Feed ditutup (kembali polos) dengan swipe BAWAH saat daftar sudah di paling atas.
- TUTUP NC: hanya dari area kapsul / baris bawah (110 dp dari tepi bawah). Swipe di tempat lain tidak lagi menutup. Gain tutup 1.5 -> 1.0 dan jarak minimal 24 dp, supaya tidak sensitif.
- Tiap NC ditarik lagi, feed mulai tersembunyi (polos).

## BELUM / PERLU DICEK
- Belum dikompilasi: kemungkinan ada error kecil import / tipe.
- Kartu dan tombol memakai glass Hoisly (kapsul, ikut setelan Frosted/Liquid, blur, tint).
- Semua teks panel sudah bahasa Indonesia (hardcode, belum di strings.xml).
- Belum ada: "While in Reduce Interruptions Focus" (ringkasan Focus), swipe-geser per kartu untuk hapus satu notif, tombol aksi / balas di kartu, landscape (feed dimatikan di landscape).
- Posisi zona buka (45%-90%) & zona tutup (110 dp) = konstanta, belum ada slider di pengaturan.
- Pemblokiran lama `allNotifications.take(0)` dan "playingNow" tidak diubah; panel baru membaca NotifListener langsung.

## File
BARU  lockscreen/NcNotificationPanel.kt
UBAH  lockscreen/NotificationCenter.kt, controlcenter/NotifListener.kt (field `category`)
