# v134 - perbaikan jam SF Pro (belum dikompilasi/dites di HP)
- Angka "kroak" (6, 9, dll): font variabel menggambar digit dari kontur yang tumpang-tindih. Sekarang path digit di-union dulu (LiquidClock.simplifyOverlaps) sehingga tidak ada tonjolan/notch.
- Titik dua gepeng: oval dulu berukuran pecahan lebar/tinggi ink, jadi di kotak lebar jadi pipih. Sekarang BULAT di layar (diameter = tebal batang "0" x 0.92), radius dibagi skala kotak.
- Batang atas/bawah terlalu besar saat ditarik mentok: wdth sudah 30 tapi masih kelebaran, digit dipepatkan sehingga batang vertikal menipis dan horizontal tetap tebal. Sekarang tebal batang horizontal dikurangi secara vertikal (erosi) sebesar selisih skala, jadi simetris.
- Tarik patah-patah: selama jari menarik, jam digambar mode ringan (isi kaca datar, tanpa relief/height-map per frame). Kaca penuh kembali saat dilepas (parameter `lite` di GlassClock).
- Swipe notifikasi: jam tidak hilang lagi, tapi menyusut ke atas (scaleY ~0.42, scaleX 0.9, alpha 0.7) dengan easing smoothstep.

## v134b
- Lubang angka 0 hilang / paku di angka 3: operasi path Skia (union overlap + erosi batang) bisa gagal dan merusak bentuk. Sekarang hasilnya dicek luasnya (Region); kalau janggal, dibuang dan path asli dipakai. Erosi batang dibatasi maks 30% tebal batang.

## v134c (menggantikan v134b)
- AKAR "kroak" di hampir semua angka: font SF variabel menggambar digit dari kontur yang tumpang-tindih (aman untuk aturan nonzero). `aaClip` memotong kaca dengan path "luar" even-odd, sehingga area tumpang-tindih ikut terhapus (tonjolan, celah, lubang). Sekarang `aaClip` memakai mask glyph nonzero lewat layer DstIn.
- Semua operasi boolean Skia (union overlap, erosi batang) DIBUANG dari jalur digit: tidak andal untuk glyph ini dan merusak 0/3 di v134/v134b.
- Batang tegak vs datar saat diperas: batang tegak ditebalkan dengan menambah salinan path digit yang digeser kiri/kanan (tanpa boolean op); titik dua ikut membulat sesuai tebal batang.
- Belum dicoba di HP. Look "silver" (bukan kaca) masih memakai Path.op di ClockGlassRelief/bevelOverlay; kalau di look itu masih ada garis, kabari.

## v135
- Referensi (video iOS 18): lebar kotak tetap, angka makin ramping & tipis, batang tetap seimbang sampai mentok. Di Hoisly tarikan dulu boleh melewati titik di mana wdth font sudah 30 (paling sempit), jadi angka dipepatkan -> batang tegak menipis, batang datar tetap tebal.
- Sekarang tinggi kotak jam dibatasi (`variableMaxRatio`) tepat di titik wdth 30 tercapai: tidak ada pepatan, jadi proporsi batang sama seperti desain font di semua tinggi. Tarikan "mentok" di titik itu.
- Catatan: jari yang terus menarik melewati batas tidak mengubah apa-apa (zona mati); balik arah baru mulai mengecil setelah melewati nilai tarik yang sudah terkumpul.
