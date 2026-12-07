# Performance mode v5 — disamakan dengan video referensi

Video 2 (island) dan video 3 (sedot + gelombang) dianalisis frame demi frame.

## Island (PerformanceIslandBlob.kt)
- Bentuk silinder: atas datar menempel, bawah sangat bulat (radius bawah ~0.62 tinggi). Lebih lebar +40%, lebih tinggi +125%.
- Pelangi mengalir di tepi bawah (cyan, biru, ungu, magenta, merah, oranye, kuning), glow keluar dan masuk.
- Liquid glass tepat di bawah pelangi: pita frosted + tepi specular (digambar di overlay) + pembiasan/dispersi warna pada ikon (shader di PerformanceShockwave.kt, memakai kotak yang sama lewat PerformanceFx.publishRest + PerformanceTimeline.blobBox).

## Sedot (PerformanceShockwave.kt, AGSL)
- Hanya area atas: status bar, widget, baris ikon pertama di bawah widget (penuh), baris kedua kena sedikit. Baris ke-3 dst tidak ikut. Konstanta: FULL_REACH = 0.28, END_REACH = 0.44 (porsi tinggi layar).
- Blur + redup hanya di area itu, haze putih membesar pelan lalu flash putih saat area jadi titik.
- Status bar ikut tersedot lebih dulu dan muncul lagi paling akhir.

## Gelombang balik
- Cincin air bergelombang dari island ke seluruh layar: ikon terdorong, terpecah warna (dispersi), puncak gelombang berkilau, sehingga bentuk ikon langsung berubah saat tersapu.

## Timing
Morph 2600 ms, sedot 1500 ms (haze pelan lalu menukik), gelombang 1100 ms. Island kembali jadi pill di tengah sedot (seperti video 3).

Belum bisa dibuild/diuji di sini (tidak ada Gradle/internet): jalankan build GitHub Actions. Versi HOISLY tetap 2.2.1.
