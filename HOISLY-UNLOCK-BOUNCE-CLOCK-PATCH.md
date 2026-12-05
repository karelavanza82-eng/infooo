# Patch: jam 2 digit, jam turun, unlock mantul (versi tetap 2.2.1)

- Jam lockscreen selalu 2 digit: 03:01, 04:23, 09:41 (mode 12 jam & 24 jam). Editor preview ikut "hh:mm".
- Blok kunci/tanggal/jam dijaga minimal 54 dp dari atas layar (LOCK_TOP_SAFE_DP) supaya tidak ketutup
  Dynamic Island; dihitung dari inset status bar/cutout, jadi berlaku di semua device. Tidak ada setelan baru.
- Unlock: pager langsung loncat (tanpa animasi) ke halaman utama sebelum animasi mulai.
- Unlock: hanya halaman yang terlihat yang beranimasi; halaman samping disembunyikan (alpha 0) selama animasi.
- Unlock: zoom ikon/widget sekarang pegas under-damped (ζ 0.72): lewat 1x, turun ke ~0.92x, lalu settle (mentul).
  Dock juga sedikit lebih mantul (ζ 0.42). Durasi sedikit lebih panjang (HOME_TOTAL_S 1.15 s).
- versionName tetap 2.2.1 / versionCode 20105.

File berubah: LockScreenModel.kt, LockScreenRoot.kt, LockScreenVisualEditor.kt, HomeScreen.kt,
UnlockMotion.kt, UnlockLayers.kt, LockScreenModelTest.kt, UnlockMotionTest.kt.
Belum dibuild/diuji di sini (tidak ada Gradle/jaringan); build lewat GitHub.
