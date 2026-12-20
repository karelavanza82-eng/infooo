# v140 - Studio Lockscreen (preview langsung)
Belum dikompilasi / dites di HP (tidak ada Gradle/Android di sini). Kalau build error, kirim baris errornya.

## Halaman baru: Pengaturan > Lock Screen > Studio Lockscreen
- ATAS (dikunci, tidak ikut scroll, tidak pernah tertutup): preview layar kunci besar. Wallpaper asli, tanggal, jam, riasan jam,
  dan slot widget dengan data live. Ketuk elemen untuk memilih, geser untuk memindahkan.
- BAWAH (satu-satunya yang scroll): menu kategori jejer ke samping: Stiker, Teks, Bentuk, Gambar, Data, Widget, Tanggal, Atur.
  Isinya tampil sebagai gambar aslinya (stiker lucu, font "Aa", cincin, bar, nilai live), ketuk = langsung muncul di preview.
- Baris "Edit:" di atas menu menentukan apa yang sedang diedit: Jam (riasan jam) atau salah satu widget Smith.
  "＋ Bulat" / "＋ Teks" membuat widget baru dan langsung memasangnya ke slot.
- Tanpa batas jumlah elemen. Slider ukuran dilonggarkan (sampai 400).
- Semua tersimpan otomatis ke SmithStore (data yang sama dengan layar kunci asli), jadi tidak ada tombol "terapkan".

## Perbaikan bug dari v139
- Riasan jam (id "smclock") tidak ikut terbaca saat aplikasi dibuka ulang karena decodeDesigns membuang id yang bukan
  smr_/smt_. Sekarang id "smclock" dikecualikan dari filter itu (SmithStore.kt).

## File
- BARU: ui/settings/LockStudioScreen.kt
- UBAH: lockscreen/SmithStore.kt (fix di atas), ui/settings/SettingsApp.kt (rute LockStudio), ui/settings/LockScreenSettingsScreen.kt (tombol menu)

## Catatan / batasan
- Preview memakai tampilan Hoisly 1 (jam mendatar). Preset Hoisly 2 (jam tumpuk) belum ditiru; slotnya tetap benar (grid 2).
- Jam di preview memakai GlassClock bawaan. Di luar Notification Center sumber kacanya belum ada, jadi tampilannya bisa sedikit
  beda dari layar kunci asli. Kalau terlihat janggal, kabari.
- Setiap geseran menyimpan ke SharedPreferences (apply, async). Kalau terasa berat saat menggeser, tinggal dibuat simpan saat jari diangkat.
- Editor lama di Pengaturan > Smith tetap ada.
