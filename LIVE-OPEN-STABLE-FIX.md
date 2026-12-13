# Live open: stabil (fix animasi kadang tidak muncul)

Penyebab "kadang ada, kadang tidak" dan perbaikannya:

1. Gambar app terakhir (snapshot) bisa HITAM / polos (diambil saat app masih start; dua gambar hitam "terlihat sama" jadi lolos) -> kartu buka/tutup jadi kotak hitam.
   Fix: `AppSnapshotStore.isUsable()` menolak gambar polos/hitam; gambar buka per-app diambil SEKALI saat halaman utama app sudah muncul (stabil + beda dari splash; fallback 2.5 dtk untuk app statis), lalu dipakai terus tiap buka -> animasi konsisten. Dibuang hanya kalau app keluar dari Recents.
2. Screenshot Home kena batas Android (1 per ~333 ms) lalu gagal -> diam-diam pindah ke jalur animasi lama (tampilan beda tiap tap).
   Fix: `captureScreenFull()` menunggu jeda, retry sekali, dan loop snapshot latar menyingkir (`fxBusyUntil`).
3. Persiapan tap berurutan (icon, hasTask 250 ms, snapshot 300 ms) -> bisa ~0.5 dtk tidak terjadi apa-apa. Sekarang paralel.
   Tap ulang pada icon yang sama saat persiapan tidak lagi me-restart launch.
4. `startMainActivity` jalan di main thread SEBELUM kartu bergerak (overlay hidup di thread yang sama) -> frame awal macet.
   Fix: kartu mulai bergerak dulu, app distart di IO (`startAppAsync`, NonCancellable).
5. Screenshot Home diambil setelah `delay(40)` tetap -> kadang icon yang ditekan masih ada di gambar. Sekarang menunggu 3 frame (Choreographer).
6. Overlay: batas tunggu frame pertama 300 -> 700 ms (jangan jatuh ke jalur lama hanya karena Compose dingin), + 2 frame sebelum app distart.
7. Overlay tidak menahan kartu penuh 1.5 dtk kalau jendela pertama app bukan dari package yang sama.

Belum di-build (tidak ada Gradle/jaringan di sini): build lewat GitHub Actions lalu tes di HP.
Masih ada: tap icon lain SAAT animasi tutup masih jalan memakai jalur lama (bukan live), jadi tampilannya beda.
