# HOISLY — Mode edit lockscreen (jam)

Versi aplikasi tetap 2.2.1. Kustomisasi lama lockscreen tidak dipakai.

## Cara pakai
1. Di lockscreen, tekan 2x garis bawah (home bar).
2. Date, jam, widget baterai dan shortcut/hello diberi kotak (langsung di lockscreen, bukan halaman lain).
3. Di sudut kanan bawah kotak jam ada garis melengkung tebal: seret dengan jari untuk mengubah lebar dan tinggi jam
   (panjang/pendek/lebar bebas, bukan diatur Hoisly).
4. Ketuk kotak jam: muncul tile dengan bentuk yang sama dengan tile widget homescreen (MenuCard yang sama):
   - slider "Ketebalan angka jam" (Tipis ... Tebal), font tetap font jam yang ada, hanya outline-nya ditebal/ditipiskan
   - "Ubah warna jam" (panel warna yang sama dengan widget homescreen)
   - "Atur ulang jam" (ukuran, ketebalan, warna kembali bawaan)
5. Keluar: tombol "Selesai", atau ketuk area kosong.

Yang bisa dikustomisasi sekarang hanya jam. Kotak date/widget/shortcut baru tampil, belum bisa diubah.

## File
- BARU `lockscreen/LockScreenEditor.kt` (overlay edit, handle resize, tile, `LockClockLayout`)
- `LockScreenRoot.kt` (state edit mode, ukuran jam, overlay)
- `LockScreenClock.kt` (`GlassClock(weight, stretch)`, `clockOutline`, `rememberClockInk`)
- `LockScreenWidgets.kt` (double tap home bar, posisi widget/shortcut)
- `LockScreenPreferences.kt` (`clockWeight`, `clockStretchX/Y`)
- `ui/menu/ContextMenu.kt` (`MenuCard` dibuat internal agar tile sama persis)
- `ui/widgets/WidgetColors.kt` (`WidgetColorPanel(forId, onClose)`, `LOCK_CLOCK_COLOR_ID`)
- `AodClockOnly.kt` (ketebalan ikut)
- Tes baru `LockClockLayoutTest.kt`

Tampilan default (tanpa edit) tidak berubah.
