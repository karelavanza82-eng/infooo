# Performance mode v6 (koreksi dari rekaman v5)

## Island
- Bentuk telur bulat penuh (radius = setengah tinggi), lebar +30%, tinggi = 0.82 x lebar. Bukan kotak/pill datar lagi.
- Bagian atas hitam pekat. Pelangi (cyan, biru, ungu, merah, oranye, putih panas) berupa goresan lensa horizontal di garis 60% tinggi, warnanya mengalir.
- Liquid glass ada DI DALAM island, di bawah pelangi: overlay tidak mengecat apa pun di sana (hanya tint tipis + rim terang), dan shader home screen memperbesar/menekan isi layar di balik kaca itu (PerformanceShockwave.kt). Tidak ada lagi pita glass di luar island.

## Sedot
- Semua tersedot lurus KE ATAS keluar layar (status bar, widget, baris ikon pertama; baris kedua sedikit), bukan masuk ke island. Status bar juga naik keluar layar.
- Dihaluskan dengan blur sesuai tingkat tekanan, jadi tidak ada lagi salinan/bayangan ikon.
- Haze putih membesar di bagian atas lalu flash putih, seperti video 3.

## Gelombang balik
- Satu pita gelombang air turun dari atas ke bawah, baris layar hanya bergeser vertikal (gepeng/memanjang). Dorongan dibatasi 12% lebar pita supaya gambar tidak pernah terlipat. Tidak ada bayangan, kilau, atau pecah warna.

Versi HOISLY tetap 2.2.1.
