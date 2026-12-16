# Patch v66: ikon status bar sesuai gambar referensi (bertahap)

BELUM di-compile (tidak ada Gradle/Android SDK di sini).

## SELESAI
- Airplane: Hiosly 1 (lama), Hiosly 2 (pesawat iOS kurus), Hiosly 3 (pesawat iOS gemuk).
- Lokasi: Hiosly 1 (panah solid, lama), Hiosly 2 (panah outline), Hiosly 3 (bulat biru).
- Alarm, Headphone, Bulan (Jangan Ganggu): Hiosly 1 (lama), Hiosly 2 (gaya iOS).
- Kunci rotasi: ikon baru (cincin + gembok), muncul saat auto-rotate mati.
- Service status:
  - titik hijau (kamera) dan oranye (mikrofon): terdeteksi otomatis
  - pil hijau telepon: terdeteksi (mode panggilan telepon / VoIP)
  - pil hijau FaceTime, pil hijau SharePlay, pil merah rekam layar, pil biru navigasi: SUDAH digambar,
    tapi Android tidak punya API untuk mendeteksinya, jadi state-nya (faceTime, sharePlay, screenRecording,
    navigation di StatusBarState) belum ada pemicunya.
  - pil menggantikan jam saat aktif (seperti iOS tanpa notch).
- Pilih desain di Pengaturan Status Bar > Ikon. Saklar baru: Kunci rotasi, Service status.

## BELUM
- Label jaringan: E, 3G, 4G, LTE, 5G, 5G+, 5G UWB, 5G UC, 5GE (ditunda sesuai permintaan).
- Pemicu pil rekam layar / navigasi / FaceTime / SharePlay.
- Sinyal/Wi-Fi/baterai: tidak diubah.

## File
StatusBarPreferences.kt, StatusBarView.kt, DeviceStatusMonitor.kt, StatusBarSettingsScreen.kt, res/values{,-in}/statusbar_strings.xml
