# Hoisly Lockscreen — Clock Style + Widget System Patch

## File yang diubah/ditambah

| File | Status | Keterangan |
|------|--------|------------|
| `lockscreen/LockClockStyle.kt` | **BARU** | Sistem gaya jam lengkap |
| `lockscreen/LockWidgetSystem.kt` | **BARU** | Widget iOS lockscreen + drag/resize |
| `lockscreen/LockScreenPreferences.kt` | **UPDATE** | Tambah semua field baru, backward-compat |
| `lockscreen/LockScreenRoot.kt` | **UPDATE** | Integrasi StyledClock + LockWidgetLayer |
| `ui/settings/LockScreenSettingsScreen.kt` | **UPDATE** | Settings lengkap dengan sub-pages |

> **HAPUS** `lockscreen/LockScreenClock.kt` lama — semua isinya sudah dipindah ke `LockClockStyle.kt`.
> `GlassClock` dan `LockDate` tetap ada di `LockClockStyle.kt` sebagai backward-compat wrapper.

---

## Fitur Baru

### 🕐 Gaya Jam (Clock Style)

#### Font Model (ClockFontModel)
Font bawaan project langsung berjalan:
- **iOS Glass** — `hoisly_lock_clock.otf` (default)
- **Rothe Fight** — `lock_rothefight.otf` (grafiti street)
- **Disclaimer** — `lock_disclaimer.otf` (tebal rounded)
- **HY Wen Hei** — `lock_hywenhei.ttf` (Han bold)
- **SF Pro** — `lock_sf_ui.ttf`

Font tambahan (download dulu dari Google Fonts, letakkan di `res/font/`):
- **Marker** — Permanent Marker (grafiti spontan)
- **Boogaloo** — retro poster
- **Bebas Neue** — kapital street/banner
- **Righteous** — retro geometric
- **Pixel** — VT323 (game retro)
- **Lobster** — script dekoratif
- **Teko** — sport rampung

Untuk mengaktifkan font tambahan:
1. Download dari fonts.google.com (lisensi OFL)
2. Simpan ke `app/src/main/res/font/<nama>.ttf`
3. Uncomment baris `R.font.lock_<nama>` di `LockClockStyle.kt`

#### Render Style (ClockRenderStyle)
- **Glass / Frosted** — efek transparan berkilau (default iOS)
- **Solid** — warna penuh opaque
- **Outline** — hanya tepi, tengah transparan
- **Gradient** — warna atas–bawah (primer → sekunder)
- **Neon Glow** — cahaya menyebar seperti lampu neon
- **Drop Shadow** — solid + bayangan tebal
- **Bevel 3D** — efek timbul dengan highlight dan bayangan

#### Warna Jam (ClockColorPreset)
9 preset siap pakai + 1 custom:
Putih, Ice Blue, Lavender, Gold, Rose Gold, Cyan Neon, Matrix Green, Orange Flame, Purple Neon, Blood Red, **Custom (hex bebas)**

---

### 📦 Widget Lock Screen (iOS Style)

Widget berbasis slot — posisi & ukuran diatur dalam **fraction of screen** (0.0–1.0) sehingga otomatis scale di semua resolusi.

#### Jenis Widget
1. **Baterai** — ring progress + nama HP + persen
2. **Alarm Berikutnya** — waktu alarm aktif dari sistem
3. **Tanggal** — hari + tanggal
4. **Cuaca** — suhu + kondisi dari WeatherRepository
5. **Musik** — nama lagu yang diputar
6. **Stopwatch** — mulai/stop langsung dari lock screen
7. **Langkah** — step count (butuh ACTIVITY_RECOGNITION permission)
8. **Senter** — toggle torch
9. **Kamera** — buka kamera
10. **Jam Analog** — mini analog clock dengan jarum
11. **Notifikasi** — jumlah notifikasi
12. **Teks Bebas** — teks custom apapun

#### Cara Pakai
- **Edit Mode OFF**: widget hanya tampil, tidak bisa dipindah
- **Edit Mode ON**: drag untuk pindah, handle kanan-bawah untuk resize
- Aktifkan Edit Mode di Settings → Lock Screen → Widget Lock Screen → Edit Mode di Lock Screen
- Atau dari Quick Settings (long-press lock screen) → toggle "Edit mode widget"

#### Default Widget Set (mirip iOS)
```
Baterai     [kiri,  baris 1]
Alarm       [kanan, baris 1]
Tanggal     [kiri,  baris 2]
Cuaca       [kanan, baris 2]
```

---

### ⚙️ Settings Lengkap

Sub-halaman baru di Settings → Lock Screen:
- **Gaya Font Jam** — pilih dari semua model, dikelompokkan per kategori
- **Gaya Efek Jam** — pilih render style
- **Warna Jam** — grid swatch + custom hex input
- **Kelola Widget** — tambah/hapus/enable/disable, tampilkan posisi & ukuran, reset per-slot

Format waktu (12/24 jam) bisa di-toggle dari Settings tanpa sub-halaman.

---

## Backward Compatibility

Semua pengguna lama yang tidak mengubah apapun akan tetap melihat:
- Font: iOS Glass (`hoisly_lock_clock.otf`)
- Efek: Glass / Frosted
- Warna: Putih
- Widget: set default (Baterai, Alarm, Tanggal, Cuaca)

Tidak ada perubahan breaking pada `LockScreenPreferences.kt` —
semua field lama tetap ada dan dibaca dari SharedPreferences dengan key lama.
