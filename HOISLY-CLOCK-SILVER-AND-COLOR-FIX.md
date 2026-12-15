# Jam besar: silver persis + warna editor lockscreen berfungsi

- Default (putih) = SILVER polos: gradasi silver hampir opaque (transparan minim), bevel putih timbul di tepi kiri-atas,
  bayangan tipis. Berlaku untuk lockscreen, widget Big Clock, dan Notification Center.
- Warna pilihan (kuning dll) menimpa badan angka (68%), silver tetap samar di bawahnya. Blur/bevel/bayangan tidak berubah.
- Penyebab warna dulu tidak mau berubah: (1) warna hanya jadi tint glass yang sangat tipis, di mode Liquid hampir tak terlihat;
  (2) tab "Background" di panel mengubah warna kartu yang tidak ada pada jam. Sekarang tab itu disembunyikan (hanya "Teks").
- Relief/bevel di-cache sehingga geser slider warna tidak membangun ulang bitmap tiap frame.

File: lockscreen/LockScreenClock.kt, ui/widgets/WidgetColors.kt
