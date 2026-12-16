# Hoisly v52 — Liquid Glass blur kuat sampai ke pinggir

Masalah: blur Liquid Glass lemah dan hanya di tengah objek (notifikasi, player, dll).

Penyebab:
1. Lock Screen + Notification Center mode Liquid memakai wallpaper TAJAM sebagai "body blur" -> slider blur tidak berefek.
2. Body Liquid di Home hanya 40% blur (`Frost = 0.4`), jadi blur maksimal mentok 40%.
3. Shader mencampur area tepi (bevel) 80% dengan gambar tajam -> pinggir tidak pernah ter-blur.

Perbaikan:
- `LiquidGlassShader.kt`: kekuatan blur memakai kurva (0.65 -> ~0.88), tepi bevel ikut ter-blur (ketajaman tepi memudar sesuai blur).
- `WallpaperBlur.kt`: body Liquid 100% blur (slider yang mengatur campuran), radius 12 -> 20, tambah `liquidBody()`.
- `LockScreenRoot.kt`, `NotificationCenter.kt`: mode Liquid sekarang membuat body blur asli saat "Blur" aktif.

Catatan: slider "Kekuatan Blur Liquid Glass" aktif hanya kalau saklar Blur menyala. Slider 0% = kaca jernih seperti sebelumnya.
Belum bisa dikompilasi di sini (tanpa jaringan); build lewat GitHub Actions/Termux.
