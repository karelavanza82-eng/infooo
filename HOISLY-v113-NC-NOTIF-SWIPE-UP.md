# HOISLY v113 - Notification Center: notifikasi semua aplikasi, polos dulu, geser ke atas untuk buka

Status: ditulis manual, BELUM dikompilasi / dites (tidak ada Kotlin/Gradle di lingkungan penulisan). Build lewat Gradle / GitHub Actions lalu tes.

## Perubahan
- NotificationCenter.kt: blokir `allNotifications.take(0)` dibuang. Semua notifikasi aplikasi (dari NotifListener) tampil di
  Notification Center; lockscreen sudah memakai daftar yang sama. Notifikasi musik tidak ikut (NotifListener sudah memisahkannya jadi player).
- NC awalnya POLOS: hanya jam, tanggal, senter dan kamera. Tumpukan kartu baru muncul (fade-in cepat) begitu jari mulai geser ke atas,
  lalu menyebar ikut jari memakai deck yang sama dengan lockscreen (LockFeed): numpuk di satu titik, naik mengikuti jari.
- Area geser: sudah ada (pointerInput di NotificationCenterContent, semua area di atas zona bawah 190 dp). Dulu mati karena daftar kosong.
  Sekarang aktif juga untuk 1 notifikasi. Geser ke bawah saat daftar di paling atas = kembali polos.
- Kartu = NotificationCard yang sama dengan lockscreen (kapsul besar). Kartu kategori penting (alarm, telepon, pengingat, event)
  berlabel "TIME SENSITIVE" dan diurutkan paling atas. Kategori lain tetap berlabel nama aplikasi.
- Header saat terbuka: "Notification Center" + tombol ✕ (hapus semua).
- Kartu musik tidak ditampilkan di feed NC (media = null), baik sedang play maupun tidak.
- Notifikasi sekarang juga tampil saat musik diputar (dulu NC dipolosin total saat play).

## File
UBAH lockscreen/NotificationCenter.kt, lockscreen/LockScreenNotifications.kt (param baru plainUntilSpread, sectionLabelOf, sectionLabel)

## Belum
- Kartu ringkasan "While in Reduce Interruptions Focus" dan header "Notification Center" di tengah daftar (seperti foto) belum ada;
  header masih di atas daftar.
- Label kategori selain Time Sensitive (Messages, Mail, dll) belum jadi label kartu.
