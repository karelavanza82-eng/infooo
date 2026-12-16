# v53 - Musik ga ke-crop + Jam besar Prismal Liquid Glass

## 1. Musik ke-crop (LockScreenNotifications.kt -> LockFeed)
Penyebab: `LockFeed` pakai `.clipToBounds()`. Saat tinggi area feed lebih kecil dari isi (musik + tumpukan notif),
kartu musik ditaruh di atas batas feed -> bagian atas (cover, sudut atas) kepotong.
Fix: `clipToBounds()` dihapus, diganti clip custom: saat tumpukan menutup tidak ada clip sama sekali (batas hilang),
saat list dibuka (spread) hanya sisi ATAS yang di-clip supaya kartu yg discroll tidak menimpa jam.
Kiri/kanan/bawah bebas, jadi rim glass + shadow kartu tidak kepotong.

## 2. Jam besar -> Prismal (LockScreenClock.kt -> GlassClock)
Khusus jam (tanggal, musik, widget lain tidak diubah). Dipakai di: lock screen, widget Bold Clock Big, Notification Center.
Render: wallpaper di dalam digit dibelokkan lensa AGSL ala Prismal `rect_refraction_dispersion`
(arc-lift refraction + dispersi warna) + vibrancy saturasi 1.45, bevel/specular lama tetap di atasnya.
Shader di-retarget dari SDF rounded-rect ke kontur digit (pakai mask blur sebagai normal tepi).
API 33+ pakai Prismal; di bawah itu otomatis balik ke tampilan lama. Parameter `prismal = false` untuk mematikan.
Tidak perlu modul KMP Prismal (build tetap sama); shader-nya di-port langsung ke app.

Catatan: belum di-build di sini. Jalankan GitHub Actions / ./gradlew :app:assembleDebug dulu.
Kalau efek bias terlalu kuat/lemah: `amount` (11.dp) dan `dispersion` (0.14f) di GlassClock.
