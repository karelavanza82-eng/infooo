# v129k — Pager Control Center ala iOS 26 beta 5 + liquid glass Hiosly di semua menu/editor

Versi app tetap 2.2.1. Belum dikompilasi di sini (tidak ada Gradle/Kotlin di lingkungan ini): build lewat CI/Termux seperti biasa.

## 1. Animasi pindah halaman Control Center (PageLag.kt, ShadePanel.kt)
Penyebab di video: baris tile memakai filter lag sendiri-sendiri (per-row stagger) dan memakai dua filter (maju/mundur), jadi baris
sebuah halaman terpisah, saling tumpuk dan "robek" (teks Airplane Mode menabrak Wi-Fi/status bar). iOS 26 beta 5 menggerakkan satu halaman sebagai SATU blok.
- `PageLagState.rowLag` 0.045 -> 0: `step()` langsung berhenti (tanpa 16 filter per frame). Semua baris mengikuti posisi asli.
- `ccPageLag()` memakai posisi asli `pos()` (bukan nilai lag): geser, mengecil 5 %, dan pudar identik untuk semua tile satu halaman.
- Spring pindah halaman: bounce 0.6 -> 0.82 (satu pantulan lembut, tidak bergoyang), stiffness 225 -> 260 (lebih sigap, tetap soft).

## 2. Liquid glass Hiosly di semua menu / dialog / editor
Baru: `ui/glass/GlassDialog.kt`
- `Modifier.glassSurface(shape)`: kaca Hiosly (Panel) yang sama dengan lockscreen dan Control Center.
- `GlassDialogHost`: Dialog yang memberi posisi jendelanya ke kaca, jadi kaca membaca wallpaper tepat di bawah panel.
- `GlassAlertDialog`: pengganti AlertDialog Material (slot sama, teks putih).
Dipakai di:
- Semua AlertDialog: Backup, Home Setups (2), Icon Settings, UiLab, Cek update, Kelola widget, Edit kutipan, Edit tanggal/referensi, Jam digital, Bold clock.
- Dialog custom: Hapus aplikasi, Simpan preset, Ganti nama aplikasi, pilih aplikasi shortcut lockscreen, edit grup widget (iScreen), editor warna ikon (+ palet), editor warna widget (selalu kaca, termasuk edit warna Background/Teks).
- Control Center: `GlassScreen` (editor tile, tambah shortcut, nama preset) sekarang memakai wallpaper blur + `LocalGlassSource` asli (dulu hitam polos, sumber kaca null), dan `glassCard()` (dulu kartu 0xFF1C1C1E polos) sekarang kaca Hiosly.
