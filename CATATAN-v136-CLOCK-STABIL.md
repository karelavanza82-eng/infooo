# v136 - jam SF Pro stabil saat ditarik (belum dikompilasi/dites di HP)
- AKAR bug: batas tarik (`variableMaxRatio`), rasio acuan wght, dan kotak jam dihitung dari ANGKA JAM saat ini. Hasil simulasi font asli: batas tarik 0.51 (08:08) s/d 0.65 (11:11) -> tinggi jam loncat tiap ganti menit dan wght pada tarikan yang sama ikut berubah.
- Sekarang semuanya dihitung dari teks acuan tetap (`stableClockText`: semua digit jadi 0). Kotak, batas, dan kurva wght tidak lagi bergantung menit. Hanya `wdth` yang tetap mengikuti angka supaya digit mengisi lebar kotak.
- Zona mati: nilai tarik dulu menumpuk melewati batas dan hanya dipotong saat menggambar. Sekarang `onResize` memotong stretchY di batas (`capY`), jadi balik arah langsung mengecil.
- Tidak mengubah font, shader kaca, atau font jam lain.
