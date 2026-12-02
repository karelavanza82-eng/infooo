# v9: ikon status bar ala iOS + lock screen tanpa delay
Belum diverifikasi build. Jalankan: ./gradlew assembleDebug testDebugUnitTest

## Ikon status bar baru (Pengaturan > Status bar > Elemen, masing-masing bisa dimatikan)
- Bluetooth (saat ada perangkat tersambung; tanpa izin BLUETOOTH_CONNECT = saat Bluetooth menyala)
- Hotspot / tethering (broadcast WIFI_AP_STATE_CHANGED dan TETHER_STATE_CHANGED)
- Alarm (AlarmManager.nextAlarmClock)
- VPN (label "VPN" berbingkai, dari NetworkCapabilities.TRANSPORT_VPN)
Urutan dari sinyal ke kiri: Bluetooth, hotspot, alarm, VPN. Ikon lokasi sengaja tidak ada (lihat jawaban).

## Lock screen
- Dulu: LockScreenActivity baru dijalankan saat SCREEN_ON, jadi lock screen bawaan HP tampil dulu lalu Hoisly muncul di atasnya (delay + terlihat overlay).
- Sekarang: Activity disiapkan saat SCREEN_OFF (EXTRA_PREWARM, tanpa menyalakan layar), jadi sudah tersusun dan ada di atas keyguard ketika layar menyala.
- Jalur lama saat SCREEN_ON tetap ada sebagai cadangan.
