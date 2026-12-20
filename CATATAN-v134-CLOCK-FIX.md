# v134 - perbaikan jam SF Pro (belum dikompilasi/dites di HP)
- Angka "kroak" (6, 9, dll): font variabel menggambar digit dari kontur yang tumpang-tindih. Sekarang path digit di-union dulu (LiquidClock.simplifyOverlaps) sehingga tidak ada tonjolan/notch.
- Titik dua gepeng: oval dulu berukuran pecahan lebar/tinggi ink, jadi di kotak lebar jadi pipih. Sekarang BULAT di layar (diameter = tebal batang "0" x 0.92), radius dibagi skala kotak.
- Batang atas/bawah terlalu besar saat ditarik mentok: wdth sudah 30 tapi masih kelebaran, digit dipepatkan sehingga batang vertikal menipis dan horizontal tetap tebal. Sekarang tebal batang horizontal dikurangi secara vertikal (erosi) sebesar selisih skala, jadi simetris.
- Tarik patah-patah: selama jari menarik, jam digambar mode ringan (isi kaca datar, tanpa relief/height-map per frame). Kaca penuh kembali saat dilepas (parameter `lite` di GlassClock).
- Swipe notifikasi: jam tidak hilang lagi, tapi menyusut ke atas (scaleY ~0.42, scaleX 0.9, alpha 0.7) dengan easing smoothstep.
