# Poin Diskusi (update: 31 Des 2026)

## Riwayat
1. Animasi gelembung cokelat diubah ke merah 4K (video).
2. Keluhan: preview video pertama terlihat pecah.
3. Diminta: ganti animasi lockscreen "bunga" di Hoisly dengan animasi gelembung, semua warna, plus depth effect.

## Dikerjakan (Hoisly-gabungan-v33.zip)
- 5 warna: merah, pink, nude, emas, tosca. Ganti warna dengan geser di mode edit.
- Animasi digambar langsung di HP (tajam, meminta 120 Hz), durasi sekitar 2,1 detik.
- Depth effect: hanya gelembung besar tengah (tanda centang) yang menutupi jam; gelembung atas (X) tidak.
- Susunan digeser sedikit ke atas agar gelembung tengah bisa mengenai jam.
- Bagian gelembung yang terpotong/tertutup di foto asli dibuat ulang (perkiraan).
- Wallpaper aset 1440x3280, diperbesar dari foto 736x1472 (detail asli tidak bertambah).
- File diubah: LockBloom.kt, BubbleMotion.kt (baru), FactoryWallpaper.kt, HoislyWallpaperSwipe.kt, LockScreenWallpaper.kt, StepScaffold.kt, drawable-nodpi.

## Pratinjau
- gelembung_<warna>_120fps.mp4 (1800x4100, 120 fps)

## Belum / perlu dicek
- Kode BELUM dikompilasi atau dites di HP. Build lewat GitHub Actions.
- Jika jam belum tertutup gelembung: perbesar/tarik jam di mode edit.
- Mode performa mematikan animasi.

## Tanya: kalau HP 60 Hz apakah bug?
- Tidak dari sisi frame rate: animasi berbasis waktu, durasi tetap sekitar 2,1 detik, hanya frame-nya lebih sedikit. Permintaan 120 Hz diabaikan.
- Risiko lain (belum dites): di HP lambat, layar bisa hitam sebentar saat gambar dimuat, lalu animasi mulai agak di tengah.
- Opsi: muat gambar dulu sebelum animasi dimulai (belum dikerjakan).

## Update v34 (Hoisly-gabungan-v34.zip)
- Semua perubahan sudah ada di source code.
- Pemasangan baru: Home + lockscreen pakai foto merah asli, DIAM, depth effect aktif.
- Animasi baru aktif setelah warna dipilih dengan geser di mode edit (termasuk merah).
- Di foto asli posisi gelembung lebih rendah, jadi jam mungkin perlu diperbesar agar tertutup.
- Belum dikompilasi/dites. Perbaikan "gambar dimuat dulu" belum dikerjakan.

## Update v35 (Hoisly-gabungan-v35.zip)
- Fix: geser slider warna widget di lockscreen tidak lagi mengganti wallpaper.
- Jarak antar baris: default 22 dp (sebelumnya 18). "22%" diartikan 22 dp; kalau maksudnya 22% dari slider = sekitar 40 dp.
- Pengguna lama yang masih di 15/18 dp dipindah sekali ke 22 dp.
- Belum dikompilasi/dites.

## Tanya: versinya masih sama?
- v35 adalah nama file zip. Isinya kelanjutan dari v32, termasuk semua perubahan sebelumnya.
- versionCode/versionName di app/build.gradle.kts tidak diubah.

## Update v36 (Hoisly-gabungan-v36.zip)
- Semua wallpaper & animasi gelembung dihapus; kembali ke wallpaper dan animasi bunga bawaan v32.
- Fix bingkai hitam di Control Center: efek "aplikasi di belakang mengecil" dihapus (ShadePanel.kt).
- Tetap ada: fix slider warna widget, jarak antar baris 22 dp.
- HP yang sudah terpasang gelembung: geser wallpaper di mode edit lockscreen untuk kembali ke bunga, atau pilih wallpaper lain.
- Belum dikompilasi/dites.

## Update v37 (Hoisly-gabungan-v37.zip)
Permintaan: hapus wallpaper bunga + wallpaper garis-garis.
- Wallpaper bunga (3 gambar), animasi bunga, dan depth bunga dihapus.
- Hoisly tidak lagi memasang wallpaper sendiri; yang dipakai wallpaper HP.
- Latar layar setup awal jadi gelap polos.
- Wallpaper garis-garis lama: file gambarnya sudah tidak ada di source. Jika masih terpasang di HP (bunga juga), sekali saja dikembalikan ke wallpaper bawaan HP. Foto pilihan sendiri tidak disentuh.
- Geser samping di mode edit lockscreen tidak lagi mengganti wallpaper. Geser widget tetap bisa; ganti foto lewat editor.
- Belum dikompilasi/dites.

## Perlu dipastikan
- Jika "garis2" yang dimaksud adalah efek meliuk saat buka kunci ("Wallpaper bergerak saat buka kunci", default mati), itu belum dihapus.

## Update v38 (Hoisly-gabungan-v38.zip)
Permintaan: ikon liquid glass mode Clear jangan diberi hitam-hitam di tepi.
- Garis hitam di sisi kiri-kanan dimatikan khusus ikon Clear (AppIcon.kt).
- Kilau putih tepi tetap. Control Center, folder, dan mode ikon lain tidak diubah.
- Semua perubahan v37 tetap ada.
- Belum dikompilasi/dites.

## Preview jam kaca 3D (belum masuk kode)
Permintaan: jam lockscreen kaca transparan, timbul tegas 3D seperti foto referensi, tepi putih dan hitam tegas; bukan outline, bukan bubble. Preview pakai foto asli.
- File: preview_jam3d_gelap.jpg dan preview_jam3d_gedung.jpg.
- Parameter preview (foto lebar 1080 px): bevel 13 px berpuncak rata, garis putih sekitar 1,5 px, sisi hitam di arah kiri-bawah/kanan-atas, garis hitam luar 2 px, bayangan geser ke kanan-bawah.
- Font preview: sfpro_compressed_soft.otf, posisi disamakan dengan jam lama.
- Menunggu persetujuan sebelum diterapkan ke source (v38 belum berubah).

## Preview v2 (belum masuk kode)
Keluhan: putih/hitam v1 rata keliling, terlihat seperti outline.
- Diubah: kilau putih dan hitam hanya di sebagian tepi (kiri-atas, kanan-bawah, sisi tertentu), memudar seperti pantulan. Tepi lain dibuat sangat samar.
- File: preview_jam3d_gelap_v2.jpg, preview_jam3d_gedung_v2.jpg.
- Menunggu persetujuan sebelum diterapkan.

## Preview v3 (belum masuk kode)
Keluhan: 3D v1/v2 aneh (terlalu tebal seperti logam). Target: persis foto kaca gelap (Sun 4 Jan 22:07).
- Badan angka bening, sedikit terang.
- Garis cahaya tipis terutama di tepi bawah dan lengkung kiri-atas, bayangan lembut di dalam bibir.
- Bevel tebal dan bayangan jatuh dihapus.
- File: preview_jam3d_gelap_v3.jpg, preview_jam3d_gedung_v3.jpg.
- Menunggu persetujuan sebelum diterapkan.

## Update v39 (Hoisly-gabungan-v39.zip)
Keluhan: icon pack lain yang diwarnai sebagian rusak/belang (Maps, Jam, Kamera dll), tidak solid seperti TikTok/IG/X.
- Penyebab: hanya piksel yang mirip warna latar yang diwarnai; gradasi/gambar asli tersisa.
- Fix: SolidGlyphTile.kt (baru) + IconLoader.kt. Semua ikon pack lain digambar ulang: logo solid di atas kotak berwarna.
- Ikon bawaan Hoisly (default) dan mode Clear tidak diubah.
- Slider kekuatan warna pack: nilai di atas 0 sekarang langsung penuh.
- preview_ikon_solid.png = simulasi (bukan dari HP, bukan pack milik pengguna).
- Jam kaca 3D (preview v3) belum diterapkan.
- Belum dikompilasi/dites.

## Update v40 (Hoisly-gabungan-v40.zip), 31 Des 2026
Permintaan: jam kaca 3D persis referensi (screenshot iOS 13:00 + Sun 4 Jan 22:07), versi TRANSPARAN, bukan blur.
- Shader kaca Transparan diganti (HoislyGlyphGlass.kt): tanpa blur, bias wallpaper kuat di tepi, sedikit pecahan warna, badan angka sedikit terang, garis cahaya tipis.
- ClearGlassClock.kt: lebar lensa 0.042, bias 2.2x lebar lensa.
- LockScreenClock.kt: default jam = Kaca + Transparan; pengguna lama dipindah sekali (pilihan Padat/Blur masih bisa dipilih lagi).
- Efek penuh butuh Android 13+; di bawahnya pakai versi kaca sederhana.
- Bentuk angka mengikuti font jam yang dipilih; font tidak diubah.
- preview_jam_kaca_bening.png = simulasi rumus di komputer (font sfpro_compressed_soft), BUKAN dari HP.
- Belum dikompilasi/dites. Build lewat GitHub Actions.

### Lanjutan berikutnya
- Cek di HP, bandingkan dengan referensi: tebal garis, kekuatan bias, terang badan angka.

## Update v41 (Hoisly-gabungan-v41.zip)
Permintaan: ketebalan kaca di tepi angka agak dikelihatkan sedikit.
- HoislyGlyphGlass.kt (kaca Transparan): tambah pita sisi tebal + garis batas dalam, halus; badan tetap bening tanpa blur.
- preview_jam_kaca_tebal.png = simulasi komputer, BUKAN dari HP.
- Belum dikompilasi/dites.
- Jika kurang/terlalu tebal: atur kekuatan "wall" dan "lip" di shader.

## Kembali ke v40
- v41 (sisi tebal kaca) ditolak: bukan itu yang dimaksud. Versi yang dipakai: Hoisly-gabungan-v40.zip.
- Masih terbuka: bagian "ketebalan yang kelihatan" yang dimaksud belum jelas. Perlu screenshot referensi yang dilingkari.
- v40 belum dikompilasi/dites.

## Tanya: versi blur?
- Ada di v40, tidak diubah. Pilih di editor jam: Kaca, lalu Blur.
- preview_jam_kaca_blur.png = simulasi komputer (perkiraan), bukan dari HP.

## Update v42 (Hoisly-gabungan-v42.zip)
Maksud "ketebalan" sudah jelas: garis pantulan di pinggir angka yang tebal-tipis (contoh 22:07).
- Dibuat dari v40 (bukan v41). HoislyGlyphGlass.kt, kaca Transparan saja; versi Blur tidak diubah.
- Pantulan tebal di sisi atas/bawah, tipis di samping, dengan bayangan lembut di dalamnya.
- Arah cahaya kaca Transparan dibuat tetap (tidak mengikuti miringnya HP).
- preview_jam_pantulan.png: atas = referensi, bawah = simulasi komputer (bukan dari HP; latar berbeda).
- Belum dikompilasi/dites. Menunggu penilaian.

## Update v43 (Hoisly-gabungan-v43.zip)
Permintaan: warna pantulan jangan terlalu ngejreng, biasa saja.
- Kaca Transparan: kilau tepi diturunkan sekitar 40%, warna pelangi di tepi dikurangi, bayangan dalam dilembutkan.
- Bentuk tebal-tipis tetap seperti v42. Versi Blur tidak diubah.
- preview_jam_pantulan.png diperbarui (simulasi komputer, bukan dari HP).
- Belum dikompilasi/dites. Menunggu penilaian.

## Update v44 (Hoisly-gabungan-v44.zip)
Permintaan: putih pantulan masih terlalu terang, gelapkan sedikit; kirim juga preview blur.
- Kaca Transparan: pantulan jadi abu terang (bukan putih murni) dan lebih lemah.
- Versi Blur: kode tidak diubah, hanya dibuatkan preview.
- preview_jam_pantulan.png (bening) dan preview_jam_blur.png (blur) = simulasi komputer, bukan dari HP.
- Belum dikompilasi/dites. Menunggu penilaian.

## Tanya: ikon sudah?
- Ikon pack berwarna solid (v39) dan ikon Clear tanpa garis hitam (v38) sudah ada di kode sampai v44.
- Belum dikompilasi/dites di HP.

## Update v45 (Hoisly-gabungan-v45.zip)
Keluhan: launcher makin lama makin berat, sering frame drop.
- Dugaan penyebab (dari baca kode, belum diukur di HP): jam kaca menghitung ulang peta tebalnya di thread utama tiap tampilan disusun ulang. Terasa sejak v40 karena kaca jadi default.
- Fix: hasil hitungan disimpan (cache) dan dipakai bersama; ClearGlassClock.kt. Tampilan tidak diubah.
- Masih ada: hitungan sekali saat menit berganti / ukuran jam berubah.
- Penyebab lain (termasuk "makin lama") belum diperiksa menyeluruh.
- Belum dikompilasi/dites. Tes pembanding: ganti jam ke Padat, lihat masih patah-patah atau tidak.

## Update v46 (Hoisly-gabungan-v46.zip)
Keluhan: patah-patah saat buka folder, kadang buka/tutup aplikasi.
- Folder: animasi buka sekarang menunggu 2 frame (isi folder tergambar dulu) supaya tidak melompat di awal. FolderOverlay.kt.
- Buka/tutup aplikasi: BELUM diubah, penyebabnya belum ketemu.
- Belum dikompilasi/dites di HP.
- Tes: matikan "blur di belakang folder" di pengaturan tampilan; nyalakan penunjuk FPS di UI Lab, catat angka saat lag.

## Update v47 (Hoisly-gabungan-v47.zip)
Info: blur dimatikan tetap patah-patah. Dugaan pengguna: dari animasinya.
- Folder: efek ikon muncul bergantian dan pantulan (overshoot) dihapus; semua bergerak bersama.
- Buka/tutup aplikasi: belum diubah.
- APK dari GitHub Actions (release.yml) sudah jenis release, jadi bukan karena build debug.
- Belum dikompilasi/dites. Penyebab pasti belum ketemu; perlu angka FPS atau rekaman layar.

## Update v48 (Hoisly-gabungan-v48.zip)
Keluhan (screenshot HP, 13:45 dan 13:48): jam aneh/burik, isi angka bergelombang dan pecah.
- Dugaan sebab: bias terlalu kuat dan lebar untuk angka yang ramping.
- Kaca Transparan: lensa dipersempit (0.042 -> 0.028), bias diturunkan (2.2x -> 0.8x), tengah angka tidak dibias, tepi dihaluskan, warna pelangi dihapus.
- preview_jam_v48.png = simulasi komputer, BUKAN dari HP.
- Belum dikompilasi/dites.
- Cara cepat di versi lama: matikan "Refraksi" di editor jam.

## Update v49 (Hoisly-gabungan-v49.zip)
Keluhan (dilingkari di screenshot): tepi angka bengkok-bengkok, garis agak hitam.
- Garis bayangan gelap di dalam tepi dihapus (HoislyGlyphGlass.kt).
- Tepi kaca Transparan dihaluskan lebih banyak (LockScreenClock.kt, ClearGlassClock.kt).
- Sudah termasuk pengurangan bias dari v48.
- Lekuk di garis luar belum pasti penyebabnya; perlu dicek di HP.
- Belum dikompilasi/dites. Screenshot dari HP sebelumnya kemungkinan versi sebelum v48.

## Update v50 (Hoisly-gabungan-v50.zip), 31 Des 2026
Permintaan: launcher jauh lebih smooth dan ringan; sebutkan yang bikin berat.

Yang bikin berat (dari baca kode, BELUM diukur di HP):
1. Loop screenshot aplikasi depan (ShadeService): bangun tiap 20 ms (juga di Home / layar mati), dan screenshot tiap 0,4 detik saat memakai aplikasi lain. Aktif secara default.
2. Kaca Liquid (default): shader berat + sensor kemiringan.
3. Jam kaca (default): hitung peta tebal tiap menit / ukuran berubah.
4. Banyak layanan jalan bersamaan: beberapa accessibility service, 3 notification listener, Dynamic Island, status bar, Control Center, keyboard; largeHeap.

Diubah:
- Loop screenshot: tidur sampai jadwal (maks 150 ms); jarak 1,5 detik (0,6 detik tepat setelah aplikasi dibuka); mati di mode Performa.
- Default kaca = Frosted, sensor pantulan mati (pengguna lama dipindah sekali; Liquid bisa dipilih lagi).
- File: ShadeService.kt, LauncherViewModel.kt, SettingsState.kt, LauncherSettings.kt.
- Jam kaca dan fitur lain TIDAK diubah.
- Efek samping mungkin: gambar aplikasi di animasi buka/tutup bisa sedikit lebih lama (kurang baru).

Belum dikompilasi/dites. Build lewat GitHub Actions.

Saran tes: nyalakan Mode Performa; ganti jam ke Padat; matikan Dynamic Island / Control Center yang tidak dipakai, bandingkan.

## Kembali ke v49
- Perubahan v50 (optimasi ringan) dibatalkan atas permintaan. Versi yang dipakai: Hoisly-gabungan-v49.zip (asli, tidak diubah).
- Daftar penyebab berat di bagian v50 tetap bisa dipakai sebagai catatan; tidak ada yang diterapkan.

## Tanya: ada yang berat karena berdiri sendiri-sendiri dengan akses sendiri?
(Cek v49, kode tidak diubah, belum diukur di HP)
- 3 pembaca notifikasi terpisah: akira NotifListener, controlcenter NotifListener, IslandListenerService. Notifikasi yang sama bisa diproses 3 kali; milik Control Center menyusun ulang daftar tiap ada perubahan.
- Pemantau musik juga dibuat di beberapa tempat terpisah.
- Aksesibilitas hanya SATU (IslandService mewarisi ShadeService). Koreksi dari jawaban sebelumnya yang menyebut "beberapa".
- Keyboard berdiri sendiri, jalan saat dipakai mengetik. Perekam layar hanya saat merekam.
- Opsi (belum dikerjakan): gabung 3 pembaca notifikasi jadi 1.

## Tanya: aman kalau dijadikan satu?
- Bisa, tapi risiko sedang: akses notifikasi mungkin harus diberikan ulang; satu error bisa mematikan notifikasi di island, Control Center, dan badge sekaligus; perlu tes di HP.
- Manfaat ke kelancaran kemungkinan kecil (belum diukur). Loop screenshot lebih layak didahulukan.
- Belum dikerjakan; v49 tetap.

## Tanya: apa yang harus dibuang? (makin lama makin berat)
(Cek v49, kode tidak diubah, belum diukur di HP)
- Temuan: gambar aplikasi untuk animasi buka/tutup disimpan di RAM sampai 140 MB, menumpuk seiring aplikasi dipakai; tidak ada onTrimMemory. Dugaan kuat "makin lama makin berat".
- Urutan buang: 1) screenshot aplikasi + gambarnya, 2) kaca Liquid + sensor, 3) jam kaca (pakai Padat), 4) fitur yang tidak dipakai (Island / status bar / Control Center / keyboard).
- Menunggu pilihan. v49 tidak diubah.

## Tanya: maksud screenshot apa?
- Gambar otomatis aplikasi yang sedang dibuka, hanya di memori (tidak masuk Galeri, menurut kode tidak dikirim), untuk animasi buka/tutup.

## Tanya: apakah screenshot itu logo saat buka aplikasi?
- Bukan. Logo saat membuka adalah layar pembuka; screenshot adalah gambar isi aplikasi terakhir.

## Update v50-tanpa-screenshot (Hoisly-gabungan-v50-tanpa-screenshot.zip)
- Disetujui: hapus screenshot aplikasi. Dibuat dari v49 asli.
- Dihapus: loop screenshot di ShadeService.kt dan pengambilan gambar recent di MainActivity.kt. Kaca, jam, dan lainnya tidak diubah.
- Animasi buka/tutup sekarang memakai kartu warna + logo.
- Screenshot sesaat untuk efek lain (blur Control Center / notifikasi, transisi buka) tetap ada.
- Belum dikompilasi/dites. Cadangan: v49.

## Update v51 (Hoisly-gabungan-v51.zip)
Keluhan (screenshot 13:57): warna diubah, ikon icon pack jadi putih polos / rusak. Maunya hanya kotak yang berubah warna, logo tetap warna icon pack.
- Sebab: sejak v39 logo digambar ulang jadi putih.
- Fix: SolidGlyphTile.kt (keepGlyphTile) + IconLoader.kt: hanya latar yang diganti; logo memakai piksel asli pack. Ikon bawaan Hoisly tidak diubah.
- Termasuk penghapusan screenshot aplikasi (v50-tanpa-screenshot).
- Belum dikompilasi/dites. Ikon bergambar penuh (Maps, Kamera) mungkin tidak sempurna.

## Update v52 (Hoisly-gabungan-v52.zip)
Keluhan: Maps, Catatan, dll. seperti tidak full.
- Perbaikan di kode v51: bagian gambar yang sampai ke tepi (kepala Catatan, jalan Maps) tidak lagi ditimpa warna kotak. SolidGlyphTile.kt.
- Screenshot keluhan sebelumnya adalah hasil versi lama (logo dipaksa putih).
- Belum dikompilasi/dites. Perlu screenshot setelah build.

## Update v53 (Hoisly-gabungan-v53.zip)
Keluhan (video): jam berubah warna (jadi putih susu) saat lockscreen digeser.
- Sebab: saat digeser, sumber wallpaper untuk kaca dimatikan, jam pindah ke tampilan cadangan.
- Fix: jam tetap diberi wallpaper lockscreen saat digeser (LockScreenRoot.kt). Kaca lain tidak diubah.
- Berisi juga perbaikan v52 (ikon) dan penghapusan screenshot aplikasi.
- Belum dikompilasi/dites.

## Update v54 (Hoisly-gabungan-v54.zip), 31 Des 2026
Permintaan: buka folder berat; ganti animasinya jadi super smooth. Sekalian: semua poin diskusi dicatat di file .md.

Penyebab (dari baca kode, belum diukur di HP):
- Panel melar tidak seragam + tiap ikon dianimasikan sendiri-sendiri.
- Panel dipotong dengan bentuk path (squircle) tiap frame; kaca bisa digambar ulang saat bergerak.
- Frame berat pertama jatuh di awal animasi; ujung animasi "meloncat" sekitar 1%.

Diubah:
- Satu gerakan saja: panel + isinya membesar dari ikon folder (skala seragam), tanpa pantulan.
- Ikon tidak punya animasi sendiri. Posisi kaca dikunci. Potongan pakai sudut bundar biasa.
- Isi folder digambar dulu sebelum bergerak. Tutup folder sedikit lebih cepat dari buka.
- File: FolderOverlay.kt, FolderContents.kt, Motion.kt, Glass.kt, GlassNode.kt.
- Blur layar di belakang folder TIDAK diubah.
- Belum dikompilasi/dites. Cadangan: v53.

## Untuk lanjut di akun lain
- Upload zip versi terakhir (v54) + file catatan ini, lalu minta lanjutkan.
- Proyek: launcher Android Hoisly (Kotlin/Compose), build lewat GitHub Actions (release.yml).
- Gaya kerja: perubahan dikirim sebagai zip bernomor versi; poin diskusi dicatat di point.md.

## Update v55 (Hoisly-gabungan-v55.zip), 31 Des 2026
Permintaan: jam kaca dibuat bertingkat (transparan, ringan, sedang, blur kuat). Tepi putih seperti tepi CC: tipis, tegas, hanya sebagian (bukan seluruh angka), memantulkan warna sekitar. Minta preview lengkap.
- Editor jam > Glass: 4 pilihan: Transparan / Ringan / Sedang / Kuat (blur 0 / 5 / 13 / 26 dp).
- Pilihan lama "Blur" otomatis menjadi Sedang.
- Tepi: garis tipis hanya di sisi kiri-atas dan kanan-bawah, warnanya campuran putih + warna sekitar.
- File: HoislyGlyphGlass.kt, ClearGlassClock.kt, LockScreenClock.kt, LockClockFontPanel.kt.
- Efek penuh Android 13+. Blur lebih kuat bisa sedikit lebih berat (belum diukur).
- Preview: preview_jam_angsa.jpg, preview_jam_biru.jpg, preview_tepi_zoom.jpg (simulasi komputer, BUKAN dari HP).
- Belum dikompilasi/dites. Menunggu penilaian. Cadangan: v54.

## Update v56 (Hoisly-gabungan-v56.zip), 31 Des 2026
Keluhan: lag parah saat Ringan/Sedang/Kuat, launcher terasa makin berat.
- Sebab (kesalahan di v55): blur dihitung per piksel tiap frame (64 sampel).
- Fix: wallpaper buram dihitung sekali per tingkat (gambar 1/4 layar), disimpan, lalu 1 sampel per piksel. HoislyGlyphGlass.kt.
- Mungkin ada jeda sangat singkat saat pertama memilih tingkat / ganti wallpaper.
- Tampilan bisa sedikit beda dari preview v55.
- Belum dikompilasi/dites; kelancaran belum diukur. Darurat: pilih Transparan atau Solid.

## Update v57 (Hoisly-gabungan-v57.zip), 31 Des 2026
Permintaan: tepi putih jam dibuat tegas seperti tepi CC, lengkap dengan preview font jam. Keluhan: saat jam ditarik/digeser ke atas, isi jam tidak mengikuti wallpaper di belakangnya (normal lagi saat dilepas).
- Sebab (dari baca kode, belum dites di HP): posisi jam untuk kaca tidak diperbarui saat lembar lockscreen digeser, jadi gambar lama "ikut terbawa".
- Fix: posisi dibaca ulang tiap menggambar selama ada gerakan. ClearGlassClock.kt, LockScreenClock.kt, LockScreenRoot.kt.
- Tepi: lebih lebar, hampir putih murni, garis samar di semua sisi, paling terang kiri-atas & kanan-bawah. HoislyGlyphGlass.kt, ClearGlassClock.kt.
- Tampilan "susu"/rata di wallpaper gelap berasal dari tingkat blur Kuat (selubung putih 24%); tidak diubah. Pakai Ringan/Transparan kalau mau lebih tembus.
- Preview: preview_tepi_v57.jpg (simulasi di atas screenshot, BUKAN dari HP).
- Belum dikompilasi/dites. Cadangan: v56.

## Update v58 (Hoisly-gabungan-v58.zip), 31 Des 2026
Koreksi: v57 salah, tepinya jadi outline keliling. Yang diminta: pantulan putih yang SUDAH ADA di sudut-sudut angka dipertegas dan lebih putih, tanpa outline.
- Sebaran pantulan dikembalikan seperti v56 (hanya kiri-atas & kanan-bawah); dibuat sedikit lebih tebal, lebih kuat, lebih putih. HoislyGlyphGlass.kt, ClearGlassClock.kt.
- Perbaikan isi jam saat digeser (v57) tetap ada.
- Preview: preview_pantulan_v58.jpg (simulasi dari screenshot, BUKAN dari HP). Belum dikompilasi/dites.

## Update v59 (Hoisly-gabungan-v59.zip), 31 Des 2026
Permintaan: pantulan/tepi dikembalikan seperti source v56; perbaikan saat jam ditarik/digeser tetap dipakai.
- Tampilan tepi = v56 (perubahan v57 dan v58 pada pantulan dibatalkan).
- Tetap ada: posisi kaca diperbarui saat jam bergerak (ClearGlassClock.kt, LockScreenClock.kt, LockScreenRoot.kt).
- Belum dikompilasi/dites di HP. Cadangan: v56.

## Update v60 (Hoisly-gabungan-v60.zip), 31 Des 2026
Permintaan: warna jam putih (blur Kuat) hampir tidak kelihatan; putihkan lagi untuk Ringan sampai Kuat. Transparan tetap. Pantulan dll TIDAK boleh diubah. Minta preview sebelum/sesudah.
- Selubung putih: Ringan 11->28%, Sedang 15->38%, Kuat 24->50%, warnanya juga lebih putih. HoislyGlyphGlass.kt, ClearGlassClock.kt (Android <13).
- Pantulan, blur, bentuk, dan Transparan tidak diubah.
- Preview: preview_putih_v60.jpg (simulasi dari screenshot, BUKAN dari HP). Belum dikompilasi/dites.

## Update v61 (Hoisly-gabungan-v61.zip), 31 Des 2026
Permintaan: matikan animasi wallpaper yang bergerak di Notification Center.
- Zoom + geser dari samping saat NC dibuka dihapus; wallpaper diam. Animasi drift tak terpakai juga dihapus. NotificationCenter.kt.
- Gerakan panel turun/naik, notif, dan animasi Home/buka kunci tidak diubah.
- Berisi juga v60 (jam lebih putih). Belum dikompilasi/dites.

## Update v62 (Hoisly-gabungan-v62.zip), 31 Des 2026
Permintaan: wallpaper bawaan Hoisly (lingkaran ungu-pink) langsung terpasang di lock screen, home, NC untuk yang BARU pertama install; yang menimpa/update tidak. Launcher dioptimasi, sebutkan yang berat.
- Wallpaper dipasang sekali saat pemasangan baru. FactoryWallpaper.kt, IslandApp.kt, drawable-nodpi/hoisly_default_wallpaper.jpg. Tes: uninstall dulu lalu install.
- Optimasi: saat ukuran jam ditarik, hitungan bentuk kaca dibuat kasar (penuh lagi saat dilepas). ClearGlassClock.kt, LockScreenClock.kt.
- Yang berat (dari baca kode, BELUM diukur): bentuk kaca jam dihitung di thread utama (tiap ganti menit & tarik ukuran); blur jam saat pertama pilih tingkat; wallpaper resolusi penuh + salinan blur di memori; kaca Liquid di banyak elemen; Island + status bar + CC berjalan sekaligus.
- Release build sudah pakai R8 dan baseline profile. Langkah berikut: ukur dengan rekaman/FPS dari HP.
- Belum dikompilasi/dites.

## Update v63 (Hoisly-gabungan-v63.zip), 31 Des 2026
Video FPS (15:18-15:19): normal 54-58 FPS; buka/tutup app sekitar 25-27; folder 21-31; Pustaka Aplikasi 25-43.
- Fix: blur layar Home (dipakai saat folder/overlay terbuka dan sebagian animasi app) sekarang dihitung pada salinan 1/4 ukuran. HomeBlur.kt. Perkiraan lebih ringan, BELUM diukur.
- Belum diubah: kaca Liquid di kartu Pustaka Aplikasi (8 kartu). Tes: nyalakan Mode Performa (kaca Frosted) lalu bandingkan FPS.
- Belum dikompilasi/dites. Cadangan: v62.

## Update v64 (Hoisly-gabungan-v64.zip), 31 Des 2026
Keluhan: "kaca buram" sudah dimatikan di setelan tapi masih buram; dugaan pengguna karena kaca tepi disamakan dengan CC.
- Temuan (dari baca kode): garis tepi CC hanya menggambar garis, TIDAK menambah blur.
- Fix: saklar "Efek buram" sekarang juga dipatuhi oleh slider blur kaca Cair (Glass.kt, LockScreenRoot.kt, NotificationCenter.kt), layar editor Control Center (GlassKit.kt), dan layar pengaturan utama/island (akira MainActivity.kt, termasuk saklar tepi).
- Tidak diubah: panel Control Center (memang selalu buram, sengaja di kode); Pustaka Aplikasi & widget gaya Auto/Frosted dipaksa gaya "Buram" walau gaya kaca dipilih "Cair".
- Belum dikompilasi/dites.

### Masih terbuka
- Elemen mana yang masih buram menurut pengguna? (perlu screenshot)
- Apakah blur Control Center mau dibuat bisa diatur?

## Catatan cara kerja
- Setiap poin diskusi dicatat di file ini, supaya bisa diunduh dan dilanjutkan di akun lain.

## Update v65 (Hoisly-gabungan-v65.zip), 31 Des 2026
Aturan dari pengguna: SEMUA kaca (Buram/Cair/blur) ikut setelan Hoisly, KECUALI Control Center (tetap buram apa adanya) dan jam lock screen.
- Sekarang ikut setelan: Pustaka Aplikasi, widget (Auto/Frosted/Liquid), ikon pack liquid & frosted + pratinjaunya, panel editor lock screen, layar pengaturan utama, blur di belakang Island (saklar Efek buram).
- Tidak diubah: CC, jam lock screen, ikon mode Clear (memang bening tanpa blur).
- Frame drop: belum diukur. Pustaka dengan kaca Cair kemungkinan LEBIH berat saat digulir (sebelumnya sengaja dipaksa Buram). Kalau lag, pilih Buram / Mode Performa.
- Belum dikompilasi/dites. Cadangan: v64, v63.

## Tanya: bisa dibuat mode grafik Rendah / Sedang / Tinggi? (31 Des 2026)
- Bisa. Yang berubah hanya tampilan dan beban; fitur tetap. Belum dikerjakan.
- Rencana Rendah: kaca tanpa blur & tanpa efek Cair, sensor kilau mati, animasi sederhana, blur folder & Island mati.
- Rencana Sedang: kaca Buram, blur ringan, animasi normal, sensor kilau mati.
- Rencana Tinggi: kaca Cair penuh, sensor kilau, animasi penuh.
- CC dan jam lock screen: tampilan tidak diubah (menunggu keputusan untuk mode Rendah).
- FPS belum diukur untuk tiap mode.

## Rencana mode Rendah (31 Des 2026) - menunggu persetujuan, belum dikerjakan
1. Kaca polos tembus tanpa blur/Cair (Home, dock, folder, widget, Pustaka, menu, setelan, notifikasi); salinan wallpaper buram tidak dibuat.
2. Blur belakang folder/menu dan belakang Island mati.
3. Sensor kilau dan bayangan kaca mati.
4. Animasi buka app/folder/buka kunci dipersingkat, tanpa blur.
5. Cahaya hias yang bergerak terus (notifikasi, Island) dibuat diam.
6. Mode Performa lama diganti pilihan Rendah/Sedang/Tinggi (yang dikerjakan dulu: Rendah). Setelan lama pengguna tidak ditimpa.
Tidak diubah: semua fitur, CC, jam lock screen, ikon, wallpaper, tata letak.

## Update v66 (Hoisly-gabungan-v66.zip), 31 Des 2026 - Grafik Rendah
Disetujui pengguna; syarat: harus benar-benar terasa beda.
- Menu baru: Setelan > Kaca & Buram > Kualitas grafik: Rendah / Normal. (Mode Performa = Grafik Rendah.)
- Rendah: kaca polos tembus (tanpa buram/Cair), blur belakang folder/menu & Island mati, animasi 40% lebih singkat, cahaya notifikasi diam.
- Sudah dari Mode Performa lama: parallax wallpaper mati, sensor kilau tidak jalan.
- Tidak diubah: fitur, CC, jam lock screen, ikon, wallpaper.
- Beda dari rencana: salinan wallpaper buram TETAP dibuat (masih dipakai jam & CC), jadi tidak ada penghematan memori dari situ. Blur transisi IslandSurface tidak diubah.
- Belum dikompilasi/dites; FPS belum diukur. Cadangan: v65.
- Berikutnya: Sedang dan Tinggi (belum dikerjakan).

## Update v67 (Hoisly-gabungan-v67.zip), 31 Des 2026
Keluhan: bagikan preset/tema, ikonnya belum ikut.
- Sebab yang ketemu (dari baca kode): kalau pengirim memakai ikon bawaan (tanpa icon pack / tanpa ikon ganti manual), pilihan itu tidak tertulis di file, jadi icon pack lama penerima tetap dipakai. Juga berlaku saat menerapkan preset tersimpan.
- Fix: LauncherSettings.kt (applyPreset).
- Belum dikompilasi/dites. Cadangan: v66.
- Temuan lain, belum diubah: pilihan "Hoisly White" / "Hoisly 2 Frosted" dibuang saat setelan dibaca ulang (LauncherSettings.kt, takeUnless "hoisly:"); teks layar preset menyebut tombol QR yang tidak ada di kode.
- Perlu info: pengirim pakai icon pack apa, dan apa yang muncul di HP penerima.

## Update v68 (Hoisly-gabungan-v68.zip), 31 Des 2026
Keluhan: penerima tema tanpa APK icon pack, ikonnya hampir semua tidak ikut.
- Temuan dari tema.hiosly pengguna: daftar icon pack 4.673 nama ikon, yang tersimpan di file hanya 690. WhatsApp, Instagram, YouTube, Chrome, dll. tidak ada.
- Dugaan sebab (belum dibuktikan di HP): memori penuh saat ribuan ikon dimuat, gagalnya diam-diam.
- Fix: ikon dibaca satu per satu tanpa cache, dicoba ulang bila gagal; muncul laporan "Ikon ikut: X dari Y"; ekspor digagalkan bila kurang dari 90% ikon yang ada bisa dibaca. ThemePackage.kt, BackupSettingsScreen.kt.
- File tema lama TIDAK bisa diperbaiki: pembuat harus ekspor ulang di HP yang terpasang icon pack-nya.
- Penerima tidak perlu APK icon pack, tapi tidak bisa mengedit ikon dari pack (sesuai keinginan).
- Belum dikompilasi/dites. Cadangan: v67.

## Update v69 (Hoisly-gabungan-v69.zip), 31 Des 2026
Screenshot: sebagian besar ikon sudah ikut tema; masih lama: FaceTime, Calendar, Podcast. Pengguna bilang di icon pack asli semuanya berubah.
- Fix (belum pasti cukup): ikon tetap Home mencoba semua nama gambar (termasuk alias dan kalender per tanggal), dan alias ikut dikemas. HomeSlots.kt, IconLoader.kt, ThemePackage.kt.
- Menu Cadangan > Tema: "Bagikan Tema" dan "Terapkan Tema" terpisah.
- Pop-up persen saat membuat dan menerapkan tema. BackupSettingsScreen.kt.
- Tema perlu dibuat ulang di HP pembuat. Belum dikompilasi/dites. Cadangan: v68.
- Kalau masih ada ikon lama: kirim file tema baru + nama ikonnya. Cara manual: ganti ikon itu di HP pembuat (ikon ganti manual ikut tema).

## Update v70 (Hoisly-gabungan-v70.zip), 31 Des 2026
Permintaan:
1. Bias (pembiasan kaca) widget "Jam Tebal" di Home harus seperti jam lock screen.
2. Wallpaper harus ikut preset/tema. Semua tampilan (Home, lock screen, jam) ikut; Dynamic Island dan Control Center tidak perlu.
3. Jam Home punya setelan sendiri (tidak ikut lock screen), warna harus bisa diganti, tipe: Transparan, Ringan, Sedang, Blur kuat.

Dikerjakan:
- Sebab bias meleset (dari baca kode): widget diskalakan lewat graphicsLayer, jadi potongan wallpaper di dalam angka tidak pas. Sekarang diskalakan lewat density (WidgetFrame.kt).
- Jam Tebal: tahan lama > Tipe kaca, Bias tepi (nyala/mati), Kepekatan warna, Ubah warna (angka + tanggal). Tersimpan per widget. Slider "Kecerahan jam" lama diganti (tidak berpengaruh ke jam kaca).
- Wallpaper Home masuk file tema dan dipasang di HP penerima (Home + lock). Preset lokal juga memakai cara baca yang sama.
- Tema juga membawa setelan dan gambar Notification Center; gambar lock screen lama penerima dibuang kalau pembuat tidak memakainya.
- Status bar, Control Center, Dynamic Island: tidak dimasukkan ke tema.

Catatan:
- Belum dikompilasi/dites (tidak ada Android SDK di sini).
- Tema harus DIBUAT ULANG di HP pembuat. Kalau muncul "Wallpaper TIDAK ikut": beri izin Semua file, atau wallpapernya wallpaper bergerak.
- Cadangan: v69.

## Update v71 (Hoisly-gabungan-v71.zip), 31 Des 2026
Permintaan: di panel warna, khusus widget jam, tambahkan tile Transparan / Ringan / Sedang / kuat. Widget lain tidak.
- Ditambah 4 tile: Transparan, Ringan, Sedang, Blur kuat (WidgetColors.kt, BoldClockWidget.kt). Ketuk = jam langsung berubah, tersimpan per widget.
- Screenshot masih menampilkan tab "Background", yang di v70 sudah disembunyikan untuk jam: kemungkinan yang terpasang masih v69. v71 sudah berisi semua isi v70.
- Belum dikompilasi/dites. Cadangan: v70.

## Update v72 (Hoisly-gabungan-v72.zip), 31 Des 2026
Permintaan: hapus tulisan "Jam Tebal" dan tanggal, khusus widget jam di home screen.
- Nama "Jam Tebal" di bawah widget dan tanggal di atas jam dihapus (HomeWidget.kt, BoldClockWidget.kt). Widget lain, lock screen, dan Notification Center tidak diubah.
- Nama "Jam Tebal" di galeri tambah widget tetap ada.
- Belum dikompilasi/dites. Cadangan: v71.

## Update v73 (Hoisly-gabungan-v73.zip), 31 Des 2026
Permintaan: warna ikon hanya yang gelap (tidak terlalu gelap), lengkap 50 warna, slider dihapus, berupa kotak kecil seperti contoh cuaca.
- Menu Customize ikon > Tinted: 3 slider (warna, kepekatan, gelap-terang) dan pop-up palet lama dihapus, diganti 50 kotak warna (6 per baris, bisa digulir).
- Warna lama yang terlalu terang otomatis diganti burgundy saat Tinted diketuk.
- Tombol Default, Dark, Clear, Tinted tetap.
- Screenshot masih menampilkan "Jam Tebal" + tanggal: belum memakai v72. v73 sudah berisi v70 sampai v72.
- Belum dikompilasi/dites. Cadangan: v72.

## Preview 50 warna ikon, 31 Des 2026
- Dibuat gambar preview-50-warna-ikon.png dari daftar warna di kode v73 (simulasi, bukan tangkapan layar HP). Kode tidak diubah. Menunggu pendapat soal warnanya.

## Update v74 (Hoisly-gabungan-v74.zip), 31 Des 2026
Keluhan: 50 warna kurang lengkap; tanya berapa yang paling lengkap.
- Jawaban: tidak ada batas pasti; dipakai 125 (24 warna dasar x 5 tingkat + 5 abu-abu).
- Menu Customize ikon > Tinted sekarang 125 warna, 5 per baris (satu baris = satu warna dasar). Preview: preview-125-warna-ikon.png (simulasi).
- Belum dikompilasi/dites. Cadangan: v73.

## Update v75 (Hoisly-gabungan-v75.zip), 31 Des 2026
Pertanyaan: isi preset apa saja, apakah depth effect ikut. Permintaan: ikon yang ketindihan area swipe tidak bisa dipencet.

Isi preset (dari baca kode):
- Home: layout ikon, widget, dock, halaman; warna widget; foto widget; ikon custom; warna teks; badge custom; widget iScreen.
- Setelan launcher: icon pack, kaca/blur, animasi, dock, folder, Dynamic Island.
- Wallpaper Home (wallpaper bergerak tidak ikut).
- Lock screen: setelan jam, font impor, wallpaper sendiri, DEPTH EFFECT (on/off per Hoisly 1/2/3 + gambar potongan subjek).
- Notification Center + gambarnya, status bar, Control Center + tata letak tile.
- Tidak ikut: PIN, izin, keyboard.
- File tema (untuk dibagikan): tanpa status bar, Control Center, dan widget aplikasi Android.
- Celah: slot widget lock screen (hoisly1_widget_slots, hoisly_widgets) dan posisi pintasan (lock_shortcut_edit) tidak ada di daftar simpan preset/tema. Preset lokal juga tidak menyimpan geometri dan kaca jam. BELUM diperbaiki.

Perbaikan ketukan:
- ShadeService.kt: jeda penerusan ketukan 6 ms -> 90 ms.
- Belum dikompilasi/dites. Kalau masih gagal: kecilkan "Tinggi area swipe" (sekarang 82 dp) ke sekitar 30 dp. Cadangan: v74.

## Update v76 (Hoisly-gabungan-v76.zip), 31 Des 2026
Permintaan: tambahkan data lock screen yang belum ikut preset. Tanya arti jeda 6 -> 90 ms.
- Preset lokal sekarang juga menyimpan: slot widget lock screen, posisi widget, pintasan senter/kamera (ikon dan sembunyi), efek 3D wallpaper, geometri dan kaca jam.
- File tema: ditambah slot widget, posisi widget, pintasan, efek 3D.
- Preset/tema lama harus DISIMPAN ULANG supaya data ini ikut.
- 90 ms = jeda sebelum ketukan diteruskan ke ikon di bawah area swipe; bukan membuat lebih responsif, hanya supaya ketukannya sampai.
- Belum dikompilasi/dites. Cadangan: v75.

## Tanya jawab, 31 Des 2026: tema berisi aplikasi yang tidak dimiliki penerima
- Dari baca kode (LayoutModel.kt, reconcile): ikon aplikasi yang tidak terpasang dibuang dari layout; folder tinggal 1 aplikasi dibubarkan; aplikasi penerima yang tidak ada di tema ditambahkan di halaman terakhir.
- Tema tidak membawa APK dan tidak memberi daftar aplikasi yang kurang.
- Usul (belum dikerjakan): tampilkan ikon abu-abu/daftar "aplikasi belum terpasang" dengan tombol Play Store.
- Kode tidak diubah.

## Update v77 (Hoisly-gabungan-v77.zip), 31 Des 2026
Permintaan: atasi nama paket aplikasi bawaan yang beda antar merek; daftar aplikasi yang kurang + Play Store.
- File baru data/ThemeApps.kt. Tema menyimpan nama dan jenis tiap aplikasi; saat dipasang, kamera/telepon/pesan/galeri/jam/kalkulator/catatan/email/maps/kalender/browser ditukar ke bawaan HP penerima.
- Aplikasi lain yang belum ada: muncul daftar di Home dengan tautan Play Store (tombol Nanti / Selesai).
- Tema lama tetap dicoba dicocokkan (tanpa nama aplikasi, tampil nama paket).
- Posisi ikon aplikasi yang belum ada TIDAK disimpan: setelah dipasang, ikonnya masuk halaman terakhir.
- Hanya untuk file tema, bukan preset lokal. Belum dikompilasi/dites. Cadangan: v76.

## Tanya jawab, 31 Des 2026: perlu buat tema baru?
- Ya, ekspor ulang dari APK v77 supaya data lock screen (v76) dan nama/jenis aplikasi (v77) ikut. Penerima juga perlu APK v77.
- Tema lama tetap bisa dipasang; pencocokan aplikasi bawaan hanya berdasarkan nama paket yang dikenal.

## Update v78 (Hoisly-gabungan-v78.zip), 31 Des 2026
Permintaan: hapus "Mode tanpa jeda"; Control Center hanya pakai wallpaper, pengguna tetap bisa ganti wallpaper CC. Ada bug lain tapi belum ingat.
- Saklar dan seluruh jalur tangkap layar Control Center dihapus (CcProjection.kt dihapus, CcOneShot tinggal fungsi buram).
- "Wallpaper sendiri" tetap ada; ganti gambar = matikan lalu nyalakan. Gambar CC ikut preset lokal.
- Notification Center, Recent Apps, dan animasi buka aplikasi masih memakai screenshot aksesibilitas (tidak diubah).
- Belum dikompilasi/dites. Cadangan: v77.

Daftar cek bug: ketuk ikon di bawah area swipe; buka CC dari aplikasi lain; ganti wallpaper CC; simpan + terapkan preset (widget lock screen, depth); pasang tema di HP lain.

## Tanya jawab, 31 Des 2026: widget iScreen kustom di lock screen
- Dari baca kode: widget iScreen = widget aplikasi Android, hanya bisa ditambah di Home. Lock screen belum mendukungnya.
- File tema membuang widget aplikasi Android (termasuk iScreen); hanya setelan nama/logo grup yang ikut.
- Letak: Home > mode edit > tambah widget > bagian aplikasi (grup "iScreen", perlu aplikasi iScreen terpasang).
- Usul (belum dikerjakan): dukung widget iScreen di lock screen. Kode tidak diubah.

## Update v79 (Hoisly-gabungan-v79.zip), 31 Des 2026
Keluhan: tombol "+ Add Widgets" di editor lock screen diketuk, daftar widget tidak muncul. Tanya: apakah daftar widget butuh unduhan data.
- Daftar widget dibuat di HP, tidak perlu unduh. Isi cuaca/UV/udara butuh internet + lokasi; Activity dan Calendar butuh izin.
- Penyebab belum pasti. Perbaikan: posisi tombol sekarang dibaca langsung dari tombolnya (LockAddBox), bukan lewat daftar posisi slot.
- Belum dikompilasi/dites. Kalau masih gagal: minta rekaman layar. Cadangan: v78.

## Update v80 (Hoisly-gabungan-v80.zip), 31 Des 2026
Permintaan: pensil khusus ikon Tinted + 2 slider (kotak gelap/cerah, terang logo default 40), warna ikut warna dominan wallpaper; pensil warna wallpaper untuk jam lock screen + slider gelap/cerah. Clear/Dark/Default tidak diubah.

### Sudah dipasang di kode
- Customize > Tinted: ikon pensil. Ditekan = warna dominan wallpaper diterapkan + 2 slider muncul (grid warna disembunyikan sementara). Tekan lagi = tutup.
- Slider 1: kotak gelap/cerah (50% = asli). Slider 2: terang logo (40 = tampilan sekarang). Bentuk/transparansi ikon tidak diubah.
- Panel warna jam: pensil di baris warna = ambil warna dominan wallpaper + slider gelap/cerah.

### Belum / perlu dicek
- BELUM dikompilasi, BELUM dites di HP. Belum ada APK.
- Kalau wallpaper tidak bisa dibaca (izin), dipakai warna sistem, bisa keabu-abuan.
- Tampilan kaca (Glass) jam mungkin membuat warna terlihat lebih pudar; coba juga Solid.
- Slider terang logo belum berlaku untuk icon pack APK luar.
- Posisi slider warna jam mulai dari 50% tiap panel dibuka.
- Lanjutan: build GitHub Actions (release), kirim error/rekaman kalau gagal. Cadangan: v79.

## Update v81 (Hoisly-gabungan-v81.zip), 31 Des 2026
Permintaan: kerjakan yang belum, maksimalkan yang kurang.
### Sudah
- Terang logo juga berlaku di jalur icon pack luar (yang kotaknya diwarnai) dan ikon Shizuku.
- Jam mode Glass: warna wallpaper yang lembut kini mendapat tint kuat (ambang 0.35 > 0.12).
- Wallpaper tak terbaca: pilih warna sistem paling berwarna + muncul pemberitahuan.
- Slider warna jam mengingat posisi terakhir. Reset setelan ikon ikut mereset 2 slider.
### Belum
- Kompilasi, tes HP, dan APK: tidak bisa di lingkungan chat (tanpa Android SDK/internet). Build lewat GitHub Actions (release).
- Cadangan: v80 / v79.
- Kekuatan warna jam Glass dinaikkan (0.30 + 0.12 per tingkat); pilihan warna lain di mode Glass ikut lebih pekat.

## Update v82 (Hoisly-gabungan-v82.zip), 31 Des 2026
Permintaan: pensil jam lockscreen pakai wallpaper lockscreen; glyph Tinted solid/cerah seperti Clear (Android 12 juga); garis tepi putih/hitam tegas seperti CC + slider; pratinjau.

### Sudah dipasang di kode
- Pensil warna jam membaca wallpaper LOCKSCREEN (kalau belum pilih foto lockscreen sendiri, sama dengan Home).
- Tinted memakai mesin glyph Clear (iosTile) di atas kotak warna solid (file baru ui/icon/TintedTile.kt). Gambar bitmap biasa, tanpa Liquid Glass, jalan di Android 12.
- Icon pack luar di mode Tinted ikut jadi glyph putih (sebelumnya warna asli pack). Mode Dark/Clear/Default tidak diubah.
- Tepi Tinted pola CC: putih atas-bawah, hitam kiri-kanan. Pensil > slider "Sorot tepi putih" (default 85) dan "Sorot tepi hitam" (default 38) = takaran CC; bisa sampai 100, 0 = mati.

### Belum / perlu dicek
- BELUM dikompilasi, BELUM dites di HP. Build lewat GitHub Actions (release).
- preview-v82.png = simulasi dari screenshot, bukan hasil HP. Detail ikon (Wallet, Maps, Kamera) harus dicek di HP.
- Cadangan: v81.

## Update v83 (Hoisly-gabungan-v83.zip), 31 Des 2026
Laporan: ada ikon bug; minta default tepi putih/hitam 50% dengan terang sama seperti CC.
- Slider tepi default 50/50. 50 = persis takaran CC, 0 = mati, 100 = penuh.
- Gumpalan putih di preview-v82 (mis. Wallet) berasal dari cara membuat simulasi; preview-v83 diperbaiki. Kode mesin glyph tidak diubah.
- Kalau ikon bug terjadi di HP: perlu screenshot + nama ikonnya.
- BELUM dikompilasi/dites. Cadangan: v82 / v81.

## Update v84 (Hoisly-gabungan-v84.zip), 1 Jan 2027
Laporan: widget kepotong; volume tidak ada saat buka status WA; indikator rekam di Dynamic Island tidak muncul; semua palet warna diambil dari wallpaper (hitam & putih selalu ada). Versi tetap 2.2.1.

### Sudah dipasang di kode
- Palet wallpaper (file baru ui/icon/WallpaperPalette.kt): Customize > Tinted, Pengaturan ikon, warna jam lock screen & Notification Center, panel warna widget (Home + lock screen), Smith widget, warna Dynamic Island.
- Kotak ikon yang terang (putih/pink muda): logo otomatis jadi gelap supaya terlihat.
- Volume: di WhatsApp / WA Business tombol volume diteruskan ke sistem (panel volume bawaan HP, bukan HUD Hoisly).
- Indikator rekam: notifikasi yang menyebut "perekaman layar / screen recording" dikenali walau aplikasinya belum terdaftar.

### Belum / perlu info
- Widget kepotong: BELUM diperbaiki. Perlu screenshot (widget mana, di Home atau lock screen).
- Indikator rekam: penyebab di HP belum pasti. Kalau masih gagal: merek/tipe HP + screenshot notifikasi perekam.
- Belum ikut palet wallpaper: keyboard, palet kartu widget Countdown.
- BELUM dikompilasi, BELUM dites di HP. Build lewat GitHub Actions (release). Cadangan: v83.

## Update v87 (Hoisly-gabungan-v87.zip), 1 Jan 2027
Permintaan: "perbaiki ini" + rekaman layar (1001357890.mp4, 17 dtk).
Temuan di video: aplikasi yang dibuka dari folder, saat ditutup ikonnya mendarat di posisi dalam folder (mengambang dekat WhatsApp/TikTok), bukan masuk ke ikon folder.
Catatan: kode v86 sudah punya target folder (folderReturn). Belum diketahui apakah APK di video dibuat dari v86.
### Diubah
- Target folder disimpan langsung di data transisi saat aplikasi dibuka (returnTo), tidak dicocokkan ulang saat ditutup.
- Ketukan susulan setelah folder tertutup tidak lagi menghapus target.
- Pencocokan posisi ikon dibuat toleran (tidak harus persis).
- File: AppTransition.kt, LauncherViewModel.kt, HomeCallbacks.kt.
### Belum / perlu dicek
- BELUM dikompilasi, BELUM dites di HP. Build lewat GitHub Actions (release.yml). Cadangan: v86.
- Tes: buka aplikasi dari folder Alat / Produktivitas lalu kembali ke Home.
- Perlu konfirmasi: apakah masalah yang dimaksud memang ini, dan APK di video dari versi berapa.
- Catatan v85 dan v86 tidak ada di file ini.

## Update v88 (Hoisly-gabungan-v88.zip), 1 Jan 2027
Laporan: build GitHub Actions gagal (screenshot 01:04) — `:app:compileReleaseKotlin`, "Cannot infer type for type parameter 'R'" di ui/icon/WallpaperPalette.kt:40.
### Diubah
- WallpaperPalette.kt: `accent?.let { ... }.orEmpty()` diganti `if/else` dengan tipe `List<Int>` eksplisit. Perilaku sama.
### Belum / perlu dicek
- BELUM dikompilasi ulang. Upload v88, jalankan release.yml. Kalau masih merah, kirim screenshot bagian "What went wrong" / baris "Location:".
- Perubahan v87 (ikon kembali ke folder) juga belum dites di HP.
- Masih terbuka: widget kepotong (perlu screenshot), indikator rekam, keyboard & widget Countdown belum ikut palet wallpaper.

## Kebiasaan kerja
- Setiap poin diskusi dicatat di point.md, supaya bisa diunduh dan dilanjutkan di akun lain.

## Diskusi: liquid glass untuk Android 11/12 (1 Jan 2027)
- Refraksi AGSL butuh Android 13+; blur bawaan (RenderEffect) mulai Android 12.
- Kandidat: QWEA0/Liquid-Glass-Android (sistem View, klaim API 24–32 lewat fallback C++/NEON). Belum dites.
- Hoisly minSdk = 31, jadi Android 11 belum bisa memasang APK.
- Saran: coba dulu di satu elemen (dock) untuk Android 12. Belum ada perubahan kode.

## Diskusi: tile "Aktifkan efek kaca" hilang di Home (1 Jan 2027)
- Tidak dihapus: kartu GlassPrompt masih ada (HomePageParts.kt, syarat di HomeScreen.kt).
- Hanya muncul di halaman 1 jika blur aktif, akses wallpaper belum ada, dan tidak sedang mode edit (serta tidak ada sumber kaca lain).
- Kalau "Akses semua file" sudah diizinkan (onboarding / layar izin), kartunya otomatis hilang. Itu normal.
- Tidak ada perubahan kode.

## Diskusi: liquid glass di Android 15+ (1 Jan 2027)
- Android 13+ mendukung shader AGSL; modul glasmio-glass di Hoisly sudah punya jalur itu, jadi Android 15+ tidak perlu library baru.
- Belum diverifikasi di HP. Tidak ada perubahan kode.

## Diskusi: kenapa liquid glass dulu tidak muncul (source cc-kapsul-ios-v11_1), 1 Jan 2027
- Liquid butuh piksel wallpaper + Android 13+. Di Android 13+ izin Foto biasanya tidak membuka wallpaper; perlu "Akses semua file" atau wallpaper dipasang dari dalam Hoisly.
- v11_1 sudah punya salinan wallpaper bawaan (dipasang setelah onboarding) dan pilihan dari dalam Hoisly. Penyebab pasti di HP lama belum diketahui.
- v88: wallpaper bawaan hanya dipasang otomatis pada instalasi baru (bukan update). Kalau wallpaper diganti dari luar Hoisly, perlu izin lagi.
- Koreksi: kaca di launcher memakai ui/glass/LiquidGlassShader.kt (bukan hanya modul glasmio-glass seperti disebut sebelumnya).

## Update v89 (Hoisly-gabungan-v89.zip), 1 Jan 2027
Laporan: build v88 gagal (screenshot 01:13) — OVERLOAD_RESOLUTION_AMBIGUITY `mix` di WallpaperPalette.kt:41.
- Penyebab: ada dua fungsi `mix(Int, Int, Float)` di package ui.icon.
- Fix: fungsi di WallpaperPalette.kt diganti nama jadi `shadeMix`.
- BELUM dikompilasi ulang; jalankan release.yml lagi.

## Update v90 (Hoisly-gabungan-v90.zip), 1 Jan 2027
Laporan: di v89 saat rekam layar tidak ada pil/titik merah, di infooo-main-fixed ada.
- Penyebab (dari kode): v89 pakai perekam bawaan Hoisly; NotifListener melewati notifikasi paket sendiri, dan pil status bar disembunyikan saat island aktif. Jadi tidak ada yang menampilkan indikator.
- Fix: ScreenRecorder.kt mendaftarkan rekaman langsung ke IslandBus.chrono; IslandOverlay.kt tidak menyembunyikannya saat Hoisly di layar depan.
- BELUM dikompilasi/dites. Perekam eksternal pilihan pengguna tetap dideteksi lewat notifikasi (tidak diubah).

## Diskusi: volume tidak jalan di HP lain, 1 Jan 2027
- HUD volume bergantung pada layanan aksesibilitas ShadeService (Control Center) + saklar HUD volume. Di WhatsApp sengaja memakai volume bawaan.
- Dugaan (belum terbukti): aksesibilitas belum aktif / dibatasi karena APK sideload (Android 13+), atau dimatikan penghemat baterai ROM.
- Perlu dari HP itu: merek/tipe, versi Android, gejalanya. Tidak ada perubahan kode.
- Lanjutan: di HP lain aksesibilitas sudah aktif. Tes: kalau Dynamic Island / Control Center jalan tapi volume tidak, kemungkinan bukan penghemat baterai.
- Gejala: panel volume muncul tapi suara tidak berubah. Dugaan kuat jika HP itu Android 17: "background audio hardening" mengabaikan perubahan volume dari aplikasi yang tidak tampil di layar (tanpa error). Sumber: developer.android.com/about/versions/17/changes/bg-audio
- Tes: tekan volume di Home Hoisly vs di aplikasi lain (mis. YouTube). Menunggu hasil + versi Android. Rencana fix: foreground service saat HUD aktif. Belum ada perubahan kode.

## Update v91 (Hoisly-gabungan-v91.zip), 1 Jan 2027
Permintaan: fitur yang tidak jalan di suatu HP diberi keterangan "tidak didukung".
- Volume: kalau 2x perubahan volume ditolak sistem, muncul pesan, HUD dimatikan di HP itu, tombol kembali ke volume bawaan. Keterangan juga di setelan Volume Hoisly; saklar mati-nyala untuk coba lagi.
- Liquid glass: di Android < 13 tampil "Cair: HP tidak mendukung".
- BELUM dikompilasi/dites. Fitur lain belum diberi keterangan. Perbaikan foreground service (Android 17) belum dikerjakan.

## Update v92 (Hoisly-gabungan-v92.zip), 1 Jan 2027
Permintaan: semua fitur yang tidak bisa jalan diberi keterangan; yang jalan tidak.
- Tile Control Center (senter, NFC, Bluetooth, Wi-Fi, hotspot, data seluler): kalau HP tidak punya hardwarenya, tertulis "Tidak didukung" + pesan saat ditekan.
- Sudah ada dari v91: Volume Hoisly, liquid glass.
- BELUM semua fitur diaudit (Island, lockscreen, status bar, gestur, widget, dll). BELUM dikompilasi/dites.

## Update v93 (Hoisly-gabungan-v93.zip), 1 Jan 2027
- Keterangan "HP tidak mendukung" ditambah di saklar cahaya kaca mengikuti kemiringan dan parallax wallpaper (kalau sensornya tidak ada).
- Sudah ada sebelumnya: step counter (pesan jika tanpa sensor); beberapa tile (mis. NFC, hotspot) memang disembunyikan aplikasi kalau tidak didukung.
- Fitur bagikan preset: pengguna suka, tidak diubah.
- BELUM dikompilasi/dites.
- Perkiraan cakupan keterangan "tidak didukung" (v93): kira-kira 20-30% dari fitur yang bergantung pada HP; tebakan kasar, belum ada daftar fitur lengkap.

## Update v94 (Hoisly-gabungan-v94.zip), 1 Jan 2027
Permintaan: lengkapi semua keterangan "tidak didukung".
- Baru: Setelan > Tentang > bagian "Tidak didukung di HP ini" (ui/settings/DeviceSupport.kt). Hanya menampilkan yang tidak didukung: fitur Android 13, volume, senter, NFC, Bluetooth, Wi-Fi, seluler, kamera, sensor, getaran, Shizuku.
- Tidak bisa dideteksi otomatis: kegagalan karena ROM/izin merek HP.
- BELUM dikompilasi/dites.

## Update v100 (Hoisly-v100.zip), 1 Jan 2027
Permintaan: (1) widget lockscreen liquid glass = ikonnya yang jadi kaca, bukan kotaknya; latar tembus total. (2) perekam pihak ketiga tidak memunculkan pil merah di Dynamic Island.
### Diubah
- Gaya "Glass": kartu kotak dihapus. Ikon aplikasi digambar sebagai kaca sesuai bentuknya (LockGlassMark.kt). Widget teks/cincin: tanpa kotak, belum jadi kaca.
- IslandService.kt: Android 15+ memakai deteksi rekaman dari sistem, jadi pil merah muncul walau notifikasi perekam tidak dikenali.
### Catatan
- Panel "Privasi" bukan penyebabnya (dari kode: terpisah dari island).
- Pil dari deteksi sistem tidak punya tombol stop; bisa juga muncul saat layar dicerminkan. Android 12-14 masih bergantung pada notifikasi perekam.
- BELUM dikompilasi/dites.

## Diskusi: cakupan v100 (1 Jan 2027)
- Perubahan kaca ikon HANYA untuk widget lockscreen di baris slot (bersama ikon TikTok/Twitter). Tombol senter & kamera tetap sama.

## Update v101 (Hoisly-v101.zip), 1 Jan 2027
Permintaan: slider blur di widget pakai slider Aurora; tanggal belum liquid glass.
- Slider "Bening -> blur kuat" diganti AuroraSlider (yang sudah ada di Hoisly).
- Tanggal liquid glass: bawaannya dulu mati; sekarang menyala otomatis (bisa dimatikan di "Atur tampilan"). Ikut slider, minimal "Ringan". Berlaku juga di Notification Center.
- BELUM dikompilasi/dites.

## Diskusi: ganti wallpaper bawaan (1 Jan 2027)
- Ingin wallpaper bawaan Hoisly diganti yang terasa iOS dan keren. Referensi: gambar dua cincin pink-ungu.
- Saran: buat versi orisinal 1440x3200 bergaya sama. Menunggu keputusan; belum ada perubahan kode.

## Wallpaper baru (1 Jan 2027)
- Dibuat 3 wallpaper orisinal 1440x3200: pink_ungu, biru, merah + preview dengan ikon Home.
- Menunggu pilihan untuk dipasang sebagai wallpaper bawaan Hoisly; kode belum diubah.

## Revisi wallpaper (1 Jan 2027)
- Versi pertama (pink_ungu, biru, merah) dinilai jelek. Gaya dipilih: kaca cair bening 3D.
- Dibuat wallpaper_kaca_pink dan wallpaper_kaca_biru + preview_kaca.jpg. Menunggu pendapat; kode belum diubah.

## Update v102 (Hoisly-v102.zip), 1 Jan 2027
Permintaan: wallpaper kiriman pengguna (gelombang kaca cokelat-biru) jadi bawaan Home, lockscreen, Notification Center; jam kaca seterang iOS asli.
- res/drawable-nodpi/hoisly_default_wallpaper.jpg diganti. Hanya terpasang otomatis pada instalasi baru. Notification Center mengikuti wallpaper sistem.
- HoislyGlyphGlass.kt: level Ringan/Sedang/Kuat diterangkan (screen + cahaya tepi + garis tepi keliling). Transparan tidak berubah. Berlaku juga untuk tanggal dan ikon widget kaca.
- Belum: depth effect (jam di belakang gelombang). Perlu dicek hak pakai gambar sebelum aplikasi disebar.
- BELUM dikompilasi/dites.

## Update v103 (Hoisly-v103.zip), 1 Jan 2027
Permintaan: preview sebelum/sesudah (Transparan - Kuat) dan depth effect (gelombang menutupi jam).
- Instalasi baru: depth effect wallpaper bawaan langsung aktif (FactoryWallpaper.kt, potongan mengikuti garis gelombang).
- File depth_gelombang.png bisa dipasang manual lewat setelan lock screen tanpa instal ulang.
- preview_sebelum_sesudah.jpg = simulasi di komputer, bukan tangkapan HP. BELUM dikompilasi/dites.

## Update v104 (Hoisly-v104.zip), 1 Jan 2027
Permintaan: default sesuai SS, perbaiki strip Recent, ikon bawaan HD seperti contoh.
- Default instalasi baru: 4 kolom, 6 baris, samping 13 dp, dari status bar 34 dp, antar baris 24 dp. Efek buram ON, teks khusus OFF (100%), jarak label 3 dp (sudah sama sebelumnya).
- Strip: ketuk 2x = Recent Apps (ketuk 1x/geser di strip tidak membuka). Kejelasan di bawah 5% = tidak digambar sama sekali, juga saat diseret.
- Area sentuh strip diperbesar (28 -> 36 dp).
- Syarat: Swipe Recent Apps ON, Pakai strip ON, layanan aksesibilitas aktif. Nonaktif di landscape/lock screen.
- Ikon: TIDAK diubah. Tiruan ikon Apple tidak dibuatkan (desain milik Apple). Opsi: set ikon orisinal bergaya kaca untuk 13 aplikasi itu (menunggu keputusan).
- BELUM dikompilasi/dites.

## Catatan untuk akun lain
- Unggah Hoisly-v104.zip + file point ini. Minta: setiap poin diskusi dicatat di point.md.

## Lanjutan v104
- Pengguna setuju: bawaan Kejelasan strip = 0% (instalasi baru). Sudah diubah.
- preview_ikon_orisinal.jpg: 13 ikon orisinal Hoisly. BELUM dipasang ke aplikasi, menunggu persetujuan desain.
- simulasi_di_screenshot.jpg: ikon orisinal ditempel di screenshot pengguna (simulasi). Menunggu balasan "pasang".
- Keputusan: ikon orisinal TIDAK jadi dipasang. Ikon tetap seperti semula. Hoisly-v104.zip = default grid + strip (2x ketuk, Kejelasan 0%), belum dikompilasi.
- Cek pasang ulang: allowBackup=false, instalasi baru memakai default baru. Tombol Auto Grid iOS punya hitungan sendiri (tidak diubah).
- Lengkungan widget Jam Digital disamakan dengan widget lain (29 -> 22 dp), mengikuti SS iOS. Di Hoisly-v104.zip, belum dikompilasi.

## Update: panel warna widget (di Hoisly-v104.zip)
- Slider pelangi + terang dibuang; diganti 3 AuroraSlider: gelap/terang warna palet, pantulan putih (bawaan 85%), pantulan hitam (bawaan 38%).
- Berlaku untuk semua ukuran widget (bukan hanya persegi), diatur per widget. Kecuali Jam Tebal, foto transparan; lock screen hanya slider gelap/terang.
- preview_pantulan_widget.jpg = simulasi. BELUM dikompilasi/dites.
- Pantulan widget diganti memakai shader Control Center yang sama (ccRim), Android 13+. Android lama pakai versi gradasi. preview_pantulan_cc.jpg = simulasi. Belum dikompilasi.

## Update lock screen (di Hoisly-v104.zip), 1 Jan 2027
- Tanggal: kaca dihapus, kembali teks biasa ukuran semula.
- Widget lock screen (TikTok dll): pilihan Glass dihapus; tinggal Tanpa / Solid.
- Depth wallpaper bawaan: garis potong turun 2,5 px ke dalam tepi putih (menghilangkan garis gelap). Hanya berlaku setelah hapus APK lalu pasang ulang.
- BELUM dikompilasi/dites.
- Jam kaca dibuat mendekati iOS: Sedang blur 8->2,5 dp, saturasi 1,3->1,5, selubung putih 38%->30%. Ringan 1,2 dp/1,25/22%. Transparan & Kuat tetap. Belum dikompilasi.
- Koreksi: hangat harus dari pantulan wallpaper, bukan warna. Sedang: saturasi 1,1 dan selubung 24%; Ringan 1,1/18%. preview_kaca_sedang.jpg = simulasi.

## Tracking ulang font jam (1 Jan 2027, Hoisly-v104)
Permintaan: font jam ditracking ulang, bentuk benar-benar persis, preview dari ukuran pendek sampai panjang. Poin diskusi selalu dicatat di point.md yang bisa diunduh.
- Acuan: font bawaan jam sekarang, res/font/hoisly_lock_clock.otf (tepinya bergelombang).
- Angka 0-9 ditracking ulang dengan garis bersih. Kecocokan dengan font lama pada tinggi asli: 93-98% (dihitung di komputer).
- Saat dipanjangkan hanya bagian tengah yang memanjang; lengkungan dan tebal garis mendatar tetap.
- Preview: preview_jam_pendek_ke_panjang.png, preview_semua_angka.png, preview_cocokkan_lama_vs_baru.png (simulasi di komputer, bukan dari HP).
- Status: BELUM dipasang ke kode aplikasi, menunggu persetujuan bentuk. Setelah setuju: pasang ke jam lockscreen (AOD dan Notification Center ikut).

## Banding ukuran dengan foto lockscreen (1 Jan 2027)
Pertanyaan: jam paling pendek di preview vs foto 1001357988.jpg (18:24), lebih besar mana?
- Jawab: pada lebar yang sama, jam paling pendek kita masih sekitar 1,8x lebih tinggi. Angka di foto jauh lebih lebar/gemuk (font berbeda).
- Preview: preview_banding_foto.png (atas = foto, bawah = jam paling pendek). Kode belum diubah.
- Menunggu keputusan: tracking ulang bentuk angka mengikuti foto ini atau tidak.

## Jam paling pendek disamakan dengan foto (1 Jan 2027)
Permintaan: "yang paling pendek samakan" dengan foto 1001357988.jpg.
- Bentuk diambil dari data angka SF Pro yang sudah ada di proyek (assets/jam_sf.json): wght 620, wdth 100; lebar dan posisi tiap angka mengikuti foto.
- Saat dipanjangkan: lebar tetap, angka makin ramping, tebal batang angka dijaga sama.
- Preview: preview_pendek_samakan_foto.png dan preview_foto_pendek_ke_panjang.png (simulasi di komputer). Efek kaca belum ditiru di preview.
- Status: kode aplikasi BELUM diubah, menunggu "pasang".

## Update v105: font jam lockscreen diganti (1 Jan 2027)
Permintaan: pasang hasil tracking baru di jam lockscreen, tepi tegas tidak bergerigi, perbaiki angka 2 di ukuran paling pendek, preview 0-9 lengkap dari paling pendek sampai paling panjang.
- Patch: Hoisly-patch-v105-jam.zip (SfVar.kt, LockScreenClock.kt). Salin menimpa file di Hoisly-v104.
- Jam bawaan sekarang digambar dari titik vektor (bukan hoisly_lock_clock.otf), termasuk AOD. Bentuk angka tidak berubah saat menit berganti.
- Paling pendek mengikuti foto acuan; titik dua tetap bulat.
- Cacat angka 2 ada di gambar preview sebelumnya; preview baru sudah bersih.
- Preview: preview_0-9_pendek_ke_panjang.png, preview_jam_18-24.png, preview_angka_2_dekat.png (simulasi di komputer).
- BELUM dikompilasi/dites di HP. Jika build gagal, kirim screenshot errornya.
- Belum diubah: gambar contoh font di panel pilihan font.

## Update v106: angka tarik diganti (1 Jan 2027)
Permintaan: ukuran paling kecil tetap (v105); saat ditarik pakai bentuk angka di gambar 1001357991.png, semua angka seimbang (termasuk 5, 6, 9 dan sudutnya), lebar konsisten; sertakan HTML untuk dicoba tarik.
- Angka tarik ditracking ulang: semua lebar 160 (angka 1 di tengah kotak yang sama), tebal batang, lengkungan dan sudut seragam; sisi kiri angka 5 diluruskan.
- Paling kecil tetap bentuk v105. Begitu ditarik sedikit, berganti ke angka tinggi (pergantian bentuk, bukan berubah bertahap).
- Tinggi maksimal jam dinaikkan: MAX_CLOCK_SCREEN_HEIGHT 0,454 -> 0,62. Perlu dicek apakah jam paling panjang menimpa notifikasi/widget.
- Patch: Hoisly-patch-v106-jam.zip (sudah termasuk isi v105), salin menimpa Hoisly-v104.
- HTML: preview_tarik_jam_v106.html (sudah dicoba di browser komputer). Preview angka: preview_v106_0-9.png.
- Kode BELUM dikompilasi/dites di HP.

## Gabung patch v106 ke source: Hoisly-v106.zip (1 Jan 2027)
Permintaan: gabungkan patch font jam baru jadi 1, dan ingatkan obrolan terakhir.
- Dasar: Hoisly-v104 + Hoisly-patch-v106-jam (sudah termasuk isi v105).
- File diganti: LockScreenPreferences.kt, LockScreenClock.kt, SfVar.kt, LockScreenRoot.kt. File baru: TallClockGlyph.kt.
- Dibandingkan dulu: hanya perubahan font/tinggi jam, perubahan v104 lain tidak tertimpa.
- versionName di app/build.gradle.kts tetap 2.4.1.
- BELUM dikompilasi/dites di HP.

### Posisi terakhir / langkah berikutnya
- Build Hoisly-v106.zip lewat GitHub Actions (release.yml). Jika gagal, kirim screenshot errornya.
- Cek di HP: bentuk angka paling pendek, saat ditarik, dan apakah jam paling panjang menimpa notifikasi/widget.
- Belum diubah: gambar contoh font di panel pilihan font.

## Catatan untuk akun lain
- Unggah Hoisly-v106.zip + point.md ini. Setiap poin diskusi dicatat di point.md.

## Tanya: jam bisa ditarik ke bawah pakai gagang garis Hoisly? (1 Jan 2027)
- Bisa (dari baca kode): di editor lockscreen, tahan garis lengkung tebal di pojok kanan bawah bingkai jam, lalu tarik ke bawah.
- Hanya tinggi yang berubah, lebar tetap. Begitu ditarik sedikit, bentuk angka berganti ke angka tinggi v106.
- Maksimal sekitar 62% tinggi layar (bisa lebih rendah karena dibatasi rasio bentuk jam).
- Bentuk angka tinggi untuk Hoisly 1 dengan font bawaan; Hoisly 2 dan 3 punya batas sendiri.
- Kode tidak diubah. BELUM dites di HP.

## Tanya: font baru sudah dipakai liquid glass? (1 Jan 2027)
- Ya (dari baca kode): jalur kaca (ClearGlassClock.kt) mengambil bentuk angka dari SfVar, jadi bentuk v105/v106 ikut, termasuk saat ditarik.
- Berlaku untuk font jam bawaan dengan mode Kaca (bawaannya menyala).
- Efek kaca penuh butuh Android 13+; di bawah itu versi kaca sederhana.
- Kode tidak diubah. BELUM dikompilasi/dites di HP.

## HTML tarik jam v106 + cek font diganti (1 Jan 2027)
Permintaan: HTML yang bisa ditarik pakai font baru; pastikan font jam lockscreen benar-benar terganti.
- File: tarik_jam_hoisly_v106.html (bentuk angka dihitung dari data di kode v106; efek kaca hanya tiruan browser). Dicoba di browser komputer.
- Kode: font jam bawaan sudah memakai angka baru, dan gagang di editor mengatur panjang ke bawah.
- Kalau sebelumnya memilih font lain (Antonio/Bebas/impor), tetap font itu; pilih font bawaan di editor jam.
- Slider tebal tidak ditiru di HTML. Kode aplikasi tidak diubah, BELUM dikompilasi/dites di HP.

## v107: batang angka 4 dipanjangkan (1 Jan 2027)
Permintaan (screenshot, dilingkari): ujung batang angka 4 saat jam panjang terlalu pendek.
- TallClockGlyph.kt: ujung mendatar di kanan batang tegak jadi 2x (12 -> 24 satuan). Batang tegak digeser sedikit ke kiri; lebar angka tetap.
- Hanya bentuk tinggi (ditarik). Ukuran paling pendek tidak berubah.
- File: Hoisly-v107.zip, tarik_jam_hoisly_v107.html (pratinjau browser). BELUM dikompilasi/dites di HP.
- Unggah berikutnya: Hoisly-v107.zip + point.md.

## Tanya: apakah APK Hoisly sekarang jamnya sudah baru? (1 Jan 2027)
- Yang baru adalah source code (Hoisly-v107.zip). APK di HP belum berubah sampai di-build (GitHub Actions, release.yml) dan dipasang.
- Setelah build: jam bawaan digambar dari vektor (tetap tajam di semua ukuran), bentuk angka baru, dan tinggi maksimal naik dari 45,4% ke 62% layar.
- versionName masih 2.4.1. Kode BELUM dikompilasi/dites.

## Tanya: liquid glass diubah? (1 Jan 2027)
- Dicek v104 vs v107: file shader/kaca (HoislyGlyphGlass.kt, ClearGlassClock.kt, ui/glass) tidak berubah. Yang berubah: bentuk angka dan tinggi jam.
- Catatan: AOD untuk font bawaan sekarang lewat jalur gambar lain (bukan FixedGlassClock), jadi tampilannya bisa sedikit beda. Cek di HP.
- BELUM dikompilasi/dites.

## v108: kaca Sedang baru, jarak angka, solid di Android 12 (1 Jan 2027)
Permintaan: kaca persis foto (1001357995.jpg) di mode Sedang, dirombak dari awal; slider kerenggangan angka; kaca jam hanya Android 13+; tarik jam lebih smooth; pratinjau dengan font Hoisly.
- Baru: ChromeClockGlass.kt (kaca asap + pantulan perak tegak + tepi putih tipis), dipakai mode Sedang. Transparan/Ringan/Kuat tidak diubah.
- Slider "Jarak angka" di editor jam (-14..24), untuk font bawaan.
- Android 12: jam (lockscreen dan widget jam) solid saja; pilihan Glass disembunyikan.
- Saat ditarik: hitungan tepi dibuat lebih kasar (0,25x), penuh lagi saat dilepas. Kelancaran BELUM diukur.
- "radius foot" diartikan "referensi foto"; koreksi kalau maksudnya lain.
- Pratinjau: tarik_jam_hoisly_v108.html (simulasi browser; mirip foto, belum identik).
- File: Hoisly-v108.zip. BELUM dikompilasi/dites di HP.

## Fix build gagal di WidgetColors.kt (1 Jan 2027)
Masalah (screenshot 1001358041.jpg): compileReleaseKotlin gagal, "Expecting a top level declaration" di WidgetColors.kt:251.
- Penyebab: ada satu kurung kurawal `}` berlebih setelah slider kaca widget Jam Tebal (baris 220).
- Perbaikan: kurung itu dihapus. Tidak ada perubahan lain di kode.
- Cek: jumlah kurung semua file .kt seimbang. BELUM dikompilasi (tidak bisa di sini), jadi masih mungkin muncul error lain.
- File: Hoisly-v113-fix.zip (dari Hoisly-v113-aurora-slider.zip). Build ulang lewat GitHub Actions; kalau gagal, kirim screenshot bagian "What went wrong".

## v114: kaca jam dikembalikan ke model v104 (1 Jan 2027)
Permintaan: balikin model liquid glass jam lockscreen; yang di v113 pakai slider, sekarang ikuti v104.
- Slider kaca diganti lagi jadi 4 pilihan: Transparan, Ringan, Sedang, Kuat (editor lockscreen dan widget Jam Tebal).
- Shader kaca (HoislyGlyphGlass.kt) sama persis dengan v104. Gaya "chrome" di Sedang (ChromeClockGlass.kt) dihapus.
- Bawaan kembali Transparan. Pilihan dari slider v113 tidak terbawa; pilih ulang sekali.
- Tetap dari v113: bentuk angka + tarik jam, jarak angka, slider ukuran/ketebalan, format 12/24 jam, solid di Android 12.
- File: Hoisly-v114.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build lewat GitHub Actions; kalau gagal kirim screenshot "What went wrong". Unggah Hoisly-v114.zip + point.md.

## Tanya: mode Sedang warnanya hitam? (1 Jan 2027)
- Di v113: ya, Sedang memakai kaca asap gelap + pantulan perak (ChromeClockGlass, dibuat di v108 dari foto referensi).
- Di v114: gaya itu dihapus; Sedang kembali seperti v104 (kaca blur sedang dengan selubung putih tipis, bukan hitam). Belum dites di HP.
- Kalau mau kaca hitam itu dikembalikan di Sedang, tinggal minta.

## v115: kaca hitam dikembalikan di mode Sedang (1 Jan 2027)
Permintaan: balikin lagi kaca hitamnya.
- Sedang kembali memakai ChromeClockGlass (kaca asap gelap + pantulan perak), kode sama dengan v113.
- Transparan, Ringan, Kuat tetap seperti v104. Tetap 4 tombol, bukan slider.
- File: Hoisly-v115.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build lewat GitHub Actions. Unggah Hoisly-v115.zip + point.md.

## v116: mode kaca baru "iOS" dari foto referensi (1 Jan 2027)
Permintaan: efek liquid glass persis seperti foto 1001358038.jpg.
- Tombol ke-5 "iOS" (editor lockscreen dan widget Jam Tebal). File baru: IosClockGlass.kt.
- Isi: buram lembut, selubung putih keunguan, bias tepi, garis tepi terang tipis. Mode lain tidak diubah (Sedang tetap kaca hitam).
- pratinjau_kaca_ios.png = simulasi komputer dengan wallpaper tiruan, bukan tangkapan layar HP.
- Gelombang yang menutupi bawah angka di foto itu efek depth wallpaper, bukan bagian kaca.
- File: Hoisly-v116.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build lewat GitHub Actions, pilih Glass > iOS, kirim screenshot untuk disetel.

## v117: kaca iOS diukur dari piksel foto (1 Jan 2027)
Keluhan: hasil belum sama dengan referensi.
- Blur dan warna kaca mode iOS dihitung dari foto 1001358038.jpg: buram lebih kuat, wallpaper x0,89 + cahaya (0,31 0,31 0,344), tanpa tambahan saturasi dan pendar dalam.
- banding_asli_vs_kaca_v117.png: kiri foto asli, kanan simulasi di wallpaper dari foto itu sendiri. Bentuk angka di simulasi dijiplak tangan (angka 2 tidak rapi); yang dibandingkan hanya efek kacanya.
- File: Hoisly-v117.zip. BELUM dikompilasi/dites di HP. Radius blur di HP belum tentu sama persis.
- Berikutnya: build, pilih Glass > iOS dengan wallpaper yang sama, kirim screenshot.

## v118: kaca iOS mengikuti warna wallpaper (1 Jan 2027)
Referensi tambahan: 1001357980, 1001358026 (emas), 1001357988.
- Masalah v117: warna kaca dikunci ke cahaya ungu, jadi di wallpaper emas/krem tidak cocok.
- Sekarang warna diambil dari wallpaper (saturasi 1,2; x1,15 + 0,23), plus garis teduh di dalam tepi.
- banding_v118.png: kiri asli, kanan simulasi (atas emas, bawah ungu). Bentuk angka dijiplak tangan.
- Bentuk angka di aplikasi tidak diubah di versi ini.
- File: Hoisly-v118.zip. BELUM dikompilasi/dites di HP.

## v119: kaca jam dan editor jam kembali ke Hoisly v104, font tidak disentuh (1 Jan 2027)
Permintaan: isi tile editor pakai punya v104; hapus liquid buatan baru; font jangan diubah.
- Panel "Font & Color" (lockscreen dan notification center) = file v104 persis.
- Kaca jam = shader v104, 4 tile: Transparan, Ringan, Sedang, Kuat. Mode iOS dan kaca hitam dihapus.
- Widget Jam Tebal (homescreen): tile kaca v104; tombol format 12 jam di dialognya dihapus.
- Bentuk angka/font tidak diubah.
- Ikut hilang karena tidak ada di v104: slider "Jarak angka" (nilai tersimpan tetap dipakai) dan tombol format 12/24 jam (setelan tersimpan tetap dipakai).
- File: Hoisly-v119.zip. BELUM dikompilasi/dites di HP.

## v120: jam membesar lurus di tengah, lebih lebar, slider ketebalan dihapus (1 Jan 2027)
Keluhan: jam miring/geser ke samping saat dibesarkan; ingin dari kecil ke besar tanpa gerak samping; jarak kiri-kanan seimbang; ukuran 100% harus besar; hapus slider di bawah tile font.
- Penyebab: bentuk angka dipusatkan menurut sel, bukan tinta asli ("1" sempit, jadi kiri lebih lebar).
- SfVar.kt + MorphClockPath.kt: tinta dipusatkan/dipaskan, jarak kiri = kanan.
- Ukuran 100% diperlebar (sekitar 86% lebar layar, hitungan kode).
- LockClockFontPanel.kt: slider ketebalan dihapus (juga di Notification Center). Ketebalan tersimpan tetap dipakai.
- Slider paling bawah (jarak jam dari status bar) dan slider Ukuran tetap ada.
- File: Hoisly-v120.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build lewat GitHub Actions, kirim screenshot jam kecil, sedang, dan panjang.

## v121: pengaturan ukuran jam dihapus, ada preview (1 Jan 2027)
Permintaan: tidak usah ada ukuran jam, cukup segitu; minta preview.
- Slider dan tulisan "Ukuran" dihapus; ukuran jam dikunci 100% (nilai lama diabaikan).
- Tarikan sudut (kecil ke panjang) tetap ada.
- preview_jam_v121.png: simulasi komputer, latar tiruan, efek kaca tidak sama persis.
- File: Hoisly-v121.zip. BELUM dikompilasi/dites di HP.

## v122: jarak jam ke tepi layar disamakan dengan referensi (1 Jan 2027)
Penjelasan: tarikan kecil ke panjang TETAP BISA. "Ukuran besar" yang dimaksud = jarak ke tepi layar (ref. 1001357988).
- SfVar.kt: kecil ditarget 72,5% lebar layar (jarak tepi sekitar 14%), panjang ditarget 84% (sekitar 8%). Sebelumnya panjang di HP 93%.
- Angka target dihitung dari screenshot, belum dipastikan di HP.
- Ukuran slider tetap tidak ada.
- File: Hoisly-v122.zip. BELUM dikompilasi/dites di HP.

## v123: jarak pinggir jam panjang dikembalikan seperti screenshot 14:40 (1 Jan 2027)
Koreksi: jam di 1001357979 tidak mepet; bagian bawah yang tertutup itu efek depth. Jangan ubah hal di luar permintaan.
- SfVar.kt: TALL_W 470 -> 520 (sama dengan build di screenshot). Lebar tetap saat ditarik.
- Jam kecil tetap seperti referensi 18:24. Efek depth tidak diubah.
- File: Hoisly-v123.zip. BELUM dikompilasi/dites di HP.

## Tanya: slider apa yang tersisa (1 Jan 2027)
- Dihapus: slider ketebalan angka dan slider Ukuran.
- Tersisa: slider jarak jam dari status bar (paling bawah) dan slider gelap-cerah warna wallpaper (muncul setelah tombol pensil).
- Tidak ada perubahan kode. File terakhir: Hoisly-v123.zip.

## Tanya: apa saja yang masih ada di panel Font & Color (1 Jan 2027)
- Tombol bola dunia dan kecilkan jam, pilihan font + Tambah, warna + pensil, Glass/Solid, 4 tingkat kaca, slider jarak dari status bar.
- Tidak ada perubahan kode.

## Tanya: ketebalan angka sekarang (1 Jan 2027)
- Nilai tersimpan ada di HP; dicek dari kode slider dan nilai bawaan. Tidak ada perubahan kode.

## Keluhan: slider ketebalan tidak mengubah apa-apa, malah jam ke-crop (1 Jan 2027)
- Slider sudah dihapus sejak v120 (ada di v123).
- Nilai tebal lama masih tersimpan di HP; penyebab crop belum dipastikan.
- Menunggu jawaban: kunci tebal ke bentuk font asli (0) atau biarkan. Tidak ada perubahan kode.

## v124: slider tebal kembali, bolongan angka tetap besar; isi tile dirapikan (1 Jan 2027)
Permintaan: tebal seperti iOS (ref. 1001358026), berlaku di Glass dan Solid.
- Penyebab: penebalan lama menutup bolongan (Solid); bentuk kaca mengabaikan slider.
- TallClockGlyph.kt, MorphClockPath.kt, SfVar.kt, ClearGlassClock.kt: batang menebal ke luar, jarak pinggir tetap.
- Tile: font, slider tebal, warna (tanpa pensil), Glass/Solid (Android 12: solid saja), tipe glass, jarak dari status bar.
- Dihapus: tombol bola dunia, tombol kecilkan jam, pensil + slider warna wallpaper.
- File: Hoisly-v124.zip. BELUM dikompilasi/dites di HP.

## v125: tombol bola dunia dan kecilkan jam dikembalikan (1 Jan 2027)
Permintaan: jangan dihapus, tetap berfungsi. Bola dunia memang belum berfungsi, biarkan.
- LockClockFontPanel.kt: dua tombol disalin kembali dari v119.
- File: Hoisly-v125.zip. BELUM dikompilasi/dites di HP.

## v126: angka kecil terpotong + angka tinggi mepet bezel (1 Jan 2027)
Permintaan: saat slider full, jam kecil ke-crop; jam tinggi lebih dekat ke bezel samping (garis merah di foto).
- Penyebab (dari foto + kode): angka pas dengan batas atas/bawah kotak, lengkung angka dan tepi kaca terpotong.
- SfVar.kt: ruang aman atas/bawah 16 satuan (ukuran angka tetap, posisi turun sedikit); kotak lebih lebar (572); angka tinggi dilebarkan 520 -> 548.
- LockScreenRoot.kt, LockScreenClock.kt, HoislyFreshClockGlass.kt: ukuran kotak disesuaikan. Notification Center ikut.
- Angka kecil lebarnya tetap. Bingkai editor jadi sedikit lebih lebar.
- File: Hoisly-v126.zip. BELUM dikompilasi/dites di HP.
- Perlu dicek di HP: crop hilang di slider tebal penuh; jarak samping sudah pas.

## Preview v125 vs v126 (1 Jan 2027)
Permintaan: lihat preview perbedaan ukuran.
- preview-v125-v126.png: simulasi dari rumus kode di layar lebar 1080 px, bukan screenshot HP.
- Jam kecil: lebar angka tetap 792 px; v125 terpotong atas-bawah, v126 utuh.
- Jam tinggi: lebar 904 -> 952 px, jarak samping 88 -> 64 px per sisi.
- Tidak ada perubahan kode. File terakhir: Hoisly-v126.zip (belum dites di HP).
- Menunggu jawaban: jarak samping sudah pas atau mau lebih mepet.

## v127: hanya perbaikan angka kecil yang terpotong (1 Jan 2027)
Permintaan: ukuran/lebar tidak usah diubah, perbaiki crop di jam kecil saja.
- Lebar kotak dan lebar angka dikembalikan seperti v125 (menggantikan pelebaran di v126).
- Tetap dipakai: ruang aman atas/bawah 16 satuan (tinggi angka sama).
- File: Hoisly-v127.zip. BELUM dikompilasi/dites di HP.

## v128: tebal paling tipis jam tinggi disamakan dengan jam kecil (1 Jan 2027)
- Penyebab: saat ditipiskan, angka tinggi menyempit lalu dibesarkan lagi agar penuh, jadi batang tetap gemuk.
- SfVar.kt: lebar tidak ikut menyempit; batang dikikis bertahap di bawah tebal bawaan. Tebal bawaan ke atas tidak berubah.
- File: Hoisly-v128.zip. BELUM dikompilasi/dites di HP. preview-tipis.png = simulasi.

## v129: jam kaca dengan slider transparan - blur tebal (1 Jan 2027)
Permintaan: target foto 1-3; transparan hanya angka + kilau tepi (tanpa pembiasan); blur tebal timbul, tebal ke belakang hanya sebagian sudut, warna menyatu, tanpa garis tepi lain; titik dua simetris; widget jam besar.
Dikerjakan:
- HoislyGlyphGlass.kt: mode jam baru. Kilau tepi memakai rumus lama; bias 0 di slider 0; blur 3 tingkat; tebal belakang di sudut.
- LockClockFontPanel.kt: 4 tombol tingkat kaca diganti slider 0-100% (kiri transparan, kanan blur tebal).
- ColonCenter.kt (baru), MorphClockPath.kt, SfVar.kt: titik dua di tengah jarak dua angka.
- BoldClockWidget.kt: ukuran Besar memakai angka tinggi penuh (geser ke ukuran ketiga saat menambah widget).
- Widget Home tetap 4 pilihan (0/33/66/100%).
File: Hoisly-v129.zip, preview-jam-hiosly-v129.html (simulasi angka tinggi, bukan screenshot HP).
Status: BELUM dikompilasi/dites di HP (build lewat GitHub Actions). Glass hanya Android 13+.
Perlu dicek di HP: hasil slider 0/50/100%, titik dua, widget Besar.
Kalau build gagal: kirim log error.

## v200: putih jam = widget Home, slider pembiasan/tepi, wallpaper default baru (1 Jan 2027)
Permintaan:
- Putih jam lock screen disamakan dengan widget jam Home.
- Slider pembiasan, tepi putih, tepi hitam; tebal-tipis sama dengan CC / Liquid Glass Hoisly (tipis, bukan outline).
- Wallpaper default baru (1001358970.jpg) di Home, lock screen, Notification Center, langsung depth effect.

Dikerjakan:
- ClearGlassClock.kt: swatch putih dipilih = selubung putih 0.55 (nilai bawaan widget).
- HoislyGlyphGlass.kt: garis tepi jam 0.5-0.9 dp (sama CC). Putih mengatur kilau yang sudah ada; hitam hanya di lekukan tanpa pantulan putih.
- LockClockFontPanel.kt + LockScreenClock.kt: Pembiasan 0-100% (awal 50%), Tepi putih dan Tepi hitam 0-200% (awal 100% = CC 100%). Pilih salah satu, lalu geser.
- FactoryWallpaper.kt: gambar baru + garis depth diukur ulang. Update dari versi lama: wallpaper diganti hanya kalau bawaan lama masih terpasang.
- Widget Home tidak diubah.

Status: BELUM dikompilasi/dites di HP (build lewat GitHub Actions).
Perlu dicek di HP: putih sama dengan widget, tiga slider, depth effect (terlihat kalau jam cukup tinggi sampai kena gelombang), wallpaper baru.
Kalau wallpaper lama masih muncul: pilih manual atau pasang ulang aplikasi (backup dulu).
Kalau build gagal: kirim log error.

## v201: kaca jam lebih cerah, garis tepi lebih kuat, default baru (2 Jan 2027)
Permintaan:
- Warna bawaan (swatch gradasi) secerah foto referensi 13:53; blur dll tetap.
- Garis tepi: 100% lama = 40% baru (putih), mentok 100%; hitam 200% lama = 90/100% baru.
- Default: ukuran, tebal, blur transparan seperti screenshot; depth effect aktif; warna tanggal = swatch yang dipanah.

Dikerjakan:
- HoislyGlyphGlass.kt: pencerahan 60% hanya untuk warna bawaan. Blur tidak diubah. Putih/warna lain dan widget Home tidak diubah.
- Tepi putih 0-100% (100% = 2,5x lama, di atas 40% garis juga menebal). Tepi hitam 0-100% (100% = 200% lama). Pembiasan tetap 0-100%.
- Default: tepi putih 80% (= 200% lama), tepi hitam 20% (= sekitar 39% lama), pembiasan 100%, blur 27%, tebal 0,82, tinggi 2,4, depth aktif, tanggal #E3DAD3.
- Pemasangan lama: default baru dipasang SEKALI saat pertama dibuka (warna jam & tanggal lockscreen direset).
- File: LockScreenPreferences.kt, LockScreenClock.kt, ClearGlassClock.kt, HoislyGlyphGlass.kt, LockClockFontPanel.kt, LockScreenRoot.kt, NotificationCenter.kt.

Status: BELUM dikompilasi/dites di HP. File: Hoisly-v201.zip.
Perlu dicek di HP: kecerahan, ketebalan garis tepi, tinggi/tebal jam, depth, warna tanggal.
Kalau build gagal: kirim log error.

## v202: jarak default, depth Notification Center, warna jam hangat (2 Jan 2027)
Permintaan:
- Jarak jam/tanggal bawaan (Lock Screen + Notification Center) seperti slider yang dilingkari.
- Notification Center juga depth effect.
- Warna bawaan (swatch yang dipanah) seperti foto iOS, bukan perak rata.

Dikerjakan:
- Jarak bawaan 56 dp (perkiraan dari screenshot). Dipasang SEKALI di pemasangan lama (Hoisly 1). Tombol reset ikut 56.
- Depth Notification Center menyala bawaan (sekali juga di pemasangan lama). Kalau wallpaper NC = lock screen, pakai potongan depth lock screen. Muncul saat panel terbuka penuh.
- Warna bawaan: gradasi champagne (kiri) ke putih mutiara (kanan), kilap lembut di tepi dalam, pencerahan 60% -> 50%. Warna lain & widget Home tetap.
- File: LockScreenPreferences.kt, LockScreenRoot.kt, NotificationCenterPreferences.kt, NotificationCenter.kt, HoislyGlyphGlass.kt, ClearGlassClock.kt.

Status: BELUM dikompilasi/dites di HP. File: Hoisly-v202.zip.
Perlu dicek: jarak, depth NC, warna (hanya mode Glass, Android 13+).
Lanjutan kalau warna kurang pas: atur warna champagne() di HoislyGlyphGlass.kt.

## v203: warna ikut wallpaper, pembiasan 5x, titik dua, badge notifikasi (2 Jan 2027)
Permintaan:
- Gradasi warna lock screen dimaksimalkan dan mengikuti wallpaper (tidak permanen).
- Bulatan titik dua dan jaraknya diperbaiki.
- Cahaya wallpaper masuk ke dalam batang angka.
- Pembiasan: 100% lama = 20% baru (bawaan 20%).
- Badge notifikasi yang tampil hanya saat ada notifikasi.

Dikerjakan:
- HoislyGlyphGlass.kt: warna bawaan diambil dari wallpaper di belakang angka (gradasi champagne tetap dihapus); cahaya wallpaper di dalam batang.
- Pembiasan: skala 0-100% = sampai 5x lama; di atas 20% jangkauan lebih dalam dan pantulan lebih tajam. Dipasang 20% sekali di pemasangan lama. Widget Home dijaga tetap kekuatannya.
- Titik dua: sekitar 1,35-1,4x lebih besar, jarak atas-bawah lebih renggang (tafsiran "bulatan kecil, dan jarak").
- Badge "● N Notifikasi" di antara senter dan kamera; hilang saat tidak ada notifikasi; saat ada musik, yang tampil kapsul musik.
- File: ClearGlassClock.kt, LockScreenClock.kt, HoislyGlyphGlass.kt, SfVar.kt, TallClockGlyph.kt, MorphClockPath.kt, LockScreenRoot.kt, LockScreenWidgets.kt.

Status: BELUM dikompilasi/dites di HP. File: Hoisly-v203.zip.
Perlu dijawab: maksud "jadi off, ga riset, riset"; apakah "jarak" = jarak titik dua.
Kalau build gagal: kirim log error.

## Preview v203 (2 Jan 2027)
- preview-v203.png: simulasi dari rumus kode (wallpaper bawaan 20% dan 100%, plus wallpaper bawaan yang warnanya dibalik jadi kebiruan), bukan screenshot HP.
- Terlihat di simulasi: pada 100% tepi angka tampak bergaris/pecah dan titik dua bercincin.
- Tidak ada perubahan kode. Menunggu pendapat: apakah 100% perlu dihaluskan.

## v204: badge ikon aplikasi bisa reset (2 Jan 2027)
Klarifikasi: "badge" = bulatan angka di ikon aplikasi, bukan pil di lock screen. Keluhan: angka tidak bisa hilang.
- Penyebab: angka badge adalah total menumpuk yang disimpan, tidak dikurangi saat notif dihapus.
- Pil "N Notifikasi" di lock screen dibatalkan.
- Opsi "Hilang otomatis saat notif habis" (bawaan aktif; bisa dimatikan untuk perilaku lama).
- "Reset semua badge" di setelan Ikon > Badge.
- "Reset badge" di menu tahan ikon aplikasi (muncul kalau ada badge).
- Reset juga mengosongkan angka badge Custom.
- File: NotificationBadgeFeed.kt, MenuEntries.kt, IconParts.kt. File: Hoisly-v204.zip.
Status: BELUM dikompilasi/dites di HP. preview-v203.png masih menampilkan pil lama.
Masih menunggu: apakah pembiasan 100% perlu dihaluskan.

## v205: titik dua dikembalikan, badge dua pilihan (2 Jan 2027)
- Ukuran dan jarak titik dua jam dikembalikan seperti v202 (tafsiran "jarak jam gausah diubah").
- Setelan Ikon > Badge: pilih "Tampil hanya saat ada notif" (bawaan) atau "Selalu tampil, tidak reset otomatis". Reset manual tetap ada.
- Warna ikut wallpaper dan pembiasan v203 tetap.
- File: Hoisly-v205.zip. BELUM dikompilasi/dites di HP. preview-v203.png sudah usang untuk titik dua dan pil notif.

## v206: perbaikan force close dan onboarding putih (2 Jan 2027)
Keluhan: force close saat buka lock screen / Notification Center; onboarding hitam.
- Penyebab yang ditemukan di kode (bug dari v204): setelan badge dibaca saat layanan notifikasi baru dibuat, sebelum Context siap. Dipindah ke saat layanan tersambung. Belum dipastikan dengan log dari HP.
- Onboarding: latar putih, teks dan "hello" hitam, kartu abu muda.
- File: Hoisly-v206.zip. BELUM dikompilasi/dites di HP.
- Kalau masih force close: kirim log crash.

## v207: perbaikan force close lock screen / Notification Center (2 Jan 2027)
Keluhan (video 1001359066.mp4): "Hiosly terus berhenti" saat buka lock screen / Notification Center di v206.
- Penyebab (dari kode): HoislyGlyphGlass.kt mengisi uniform "spanW" yang sudah tidak ada di shader jam (sisa gradasi v202 yang dihapus di v203). Android melempar error saat jam kaca digambar.
- Perbaikan v206 (badge) menyasar hal lain, jadi force close masih muncul.
- Fix: baris spanW dihapus; gambar kaca diberi pengaman supaya error serupa tidak mematikan launcher.
- File: Hoisly-v207.zip. BELUM dikompilasi/dites di HP.

### Langkah berikutnya
- Build lewat GitHub Actions (release.yml), pasang, tes: matikan-nyalakan layar dan buka Notification Center.
- Cek juga jam kaca: tampilan v203 (warna ikut wallpaper, pembiasan) kemungkinan baru pertama kali tampil di HP.
- Kalau masih force close: kirim log crash. Kalau build gagal: kirim screenshot "What went wrong".
- Lanjut di akun lain: unggah Hoisly-v207.zip + point.md.

## Tanya: apakah ada bagian lain yang diubah? (2 Jan 2027)
- Dibandingkan v206 vs v207: hanya HoislyGlyphGlass.kt (kode) dan point.md (catatan) yang berbeda.

## Perbandingan jam v207 dengan referensi (2 Jan 2027)
Foto: 1001359079.jpg (HP) vs 1001358026 dan 1001357980 (referensi). Jam sudah tampil, tidak force close di screenshot.
- Beda: kaca di HP lebih tembus (garis wallpaper kelihatan di dalam angka), kurang terang dan kurang padat; tepinya dobel/tebal; kilau vertikal di batang kurang; bentuk angka dan titik dua juga beda.
- Kode jam BELUM diubah. Usul: naikkan buram + terang, perkaya warna, tipiskan tepi, tambah kilau batang (khusus warna bawaan). Menunggu persetujuan.

## v208: efek kaca jam + depth Notification Center (2 Jan 2027)
Permintaan: efek jam seperti referensi (1001358026, 1001357980); depth Notification Center sama seperti lock screen (saat swipe angka tidak keluar dari depth, langsung naik).
- HoislyGlyphGlass.kt: warna bawaan jadi kaca susu krem lebih padat, ada kilau pita di batang, satu garis tepi tipis, tebal belakang dimatikan. Warna pilihan lain dan widget Home tetap.
- Untuk warna bawaan: slider Tepi hitam tidak lagi berpengaruh; slider blur 0 = bening.
- NotificationCenter.kt, LockClockGeometry.kt: potongan depth diam di layar selama lembar digeser.
- Bentuk angka, titik dua, ukuran, wallpaper tidak diubah.
- File: Hoisly-v208.zip, preview-v208-jam.png (simulasi komputer tanpa depth, BUKAN dari HP).
- BELUM dikompilasi/dites di HP.
- Berikutnya: build, cek jam + swipe Notification Center (buka dan tutup). Gagal build: kirim screenshot error.

## v209: titik dua, warna gradasi, putih (2 Jan 2027)
Permintaan: titik dua simetris di tengah; warna pilihan (mis. biru) penuh bergradasi; putih lebih putih; depth tetap diubah; efek liquid glass tidak usah.
- Dibatalkan: efek kaca v208 (shader kembali ke v207). Depth Notification Center v208 tetap.
- Titik dua: di tengah sisi terluar kedua angka (sebelumnya terdorong ke kanan oleh bagian tengah angka 3).
- Warna pilihan di lock screen/NC: lebih pekat dengan gradasi terang ke penuh.
- Swatch putih: selubung 55% -> 80%.
- File: Hoisly-v209.zip. BELUM dikompilasi/dites di HP.
- Perlu dipastikan: "putih" = swatch putih atau swatch bawaan (gradasi).

## Preview v209 (2 Jan 2027)
Permintaan: preview, dan titik dua tengah di semua angka.
- Rumus titik dua berlaku untuk semua angka (bukan khusus 3). Dicek di simulasi 0-9: jarak kiri = kanan.
- Pada angka 7 di kiri titik dua, titik bawah tampak lebih renggang karena batang 7 miring.
- File: preview-v209.png (simulasi angka tinggi, warna tanpa efek kaca, BUKAN dari HP). Kode tidak berubah.

## Preview liquid glass vs solid (2 Jan 2027), belum masuk kode
Target (1001358952.jpg): liquid glass beda jelas dari solid; tebal ke belakang hanya di sebagian lengkung; kilau tepi berbeda tiap angka, bukan outline; warna = isi buram, sedikit lebih putih.
- File: preview-liquid-vs-solid.png (simulasi komputer; angka ditebalkan sedikit). Kode tidak diubah (masih Hoisly-v209.zip).
- Beda yang masih ada dari referensi: putih bercahaya di tengah kurang kuat, titik dua lebih kecil.
- Menunggu persetujuan atau koreksi sebelum dipasang.

## Preview v3 liquid glass (2 Jan 2027), belum masuk kode
Keluhan: warna bawaan masih bergradasi/tidak rata; tebal belakang preview terlihat seperti 2 garis, belum menyatu; harus persis foto referensi.
- Tebal belakang dilebur jadi satu bentuk dengan angka (tanpa garis kedua).
- Warna bawaan: satu warna krem rata, sinar putih hanya di sebagian area.
- File: preview-liquid-v3.png (simulasi komputer). Kode tidak diubah (masih v209).
- Menunggu persetujuan ("pasang").

## v210: liquid glass dipasang ke kode (2 Jan 2027)
Permintaan: perbaiki lagi, preview baru, dan file. Tanya: preview bergerigi (hanya dari simulasi, bukan dari aplikasi).
- Jam mode Glass di lock screen/NC: warna rata (satu warna dari wallpaper), sinar putih di sebagian area, tebal belakang menyatu, kilau tepi berbeda tiap angka. Warna pilihan tetap bergradasi. Solid dan widget Home tidak diubah.
- Slider Tepi hitam tidak berpengaruh pada tampilan baru.
- File: Hoisly-v210.zip, preview-liquid-v4.png (simulasi komputer; hasil HP bisa beda).
- BELUM dikompilasi/dites. Jika jam tampil polos/lama: kemungkinan shader gagal, kirim screenshot.

## v211: PIN default OFF, tombol galeri lock screen, preset baru (2 Jan 2027)
Permintaan: PIN lock screen default off; kapsul "Sesuaikan" (model kapsul CC) dan "+" diberi tepi putih-hitam + frosted seperti CC; "+" di halaman Tambah Baru menghasilkan lock screen seperti foto bawaan (1001359087.jpg); berlaku Android 12-17, Android 12 jam otomatis solid.
- HoislyPinSecurity.kt: default ENABLED = false. Pengguna yang pernah membuat PIN lewat Pengaturan tetap ON (matikan sakelar sekali).
- LockThemes.kt: kapsul IosShape(50) + ccEdge, tombol + pakai ccEdge; isi putih 16% (frosted di latar hitam).
- LockThemes.create + LockScreenOwnWallpaper.saveDefault: preset baru = wallpaper bawaan Hoisly, jam pendek (stretch 1.0), tanggal krem.
- Jam kaca: Android 13+ saja; di bawah itu otomatis solid (sudah ada di LockScreenClock.kt).
- File: Hoisly-v211.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build (GitHub Actions release.yml), tes tombol galeri, "+", dan PIN. Lanjut di akun lain: unggah Hoisly-v211.zip + point.md.
- Preview: preview-v211-tombol.png (simulasi komputer, BUKAN dari HP; tombol + layar galeri). Preset baru ditargetkan sama dengan 1001359087.jpg.

## v212: Customize, efek cair, blur Control Center (2 Jan 2027)
Permintaan: teks "Sesuaikan" -> "Customize" (user menulis "costumize"); semua tile/menu popup memakai efek morph cair seperti Add Shortcut CC, KECUALI tile warna; slider "Kekuatan blur" CC tidak berfungsi.
- LockThemes.kt: "Customize".
- Baru ui/glass/LiquidMorph.kt. Dipakai: menu Edit Home (EditModeParts.kt), menu tahan ikon/widget (ContextMenu.kt, buka+tutup), dialog kaca (GlassDialog.kt), sheet widget lock screen (LockWidgetStock.kt). Dikecualikan: WidgetColors.kt, IconColorCustomizePanel.kt, panel warna lock screen.
- Dialog & sheet memakai versi skala (lebar/tinggi), menu memakai morph ukuran asli.
- Blur CC: penyebab = CcWallpaperCache memakai angka tetap 80%. Sekarang ikut slider (0% = tajam, 72% bawaan sama seperti sebelumnya).
- File: Hoisly-v212.zip. BELUM dikompilasi/dites di HP.
- Preview efek cair: preview-efek-cair.gif (simulasi komputer, diperlambat ~2x, BUKAN dari HP).

## v213: efek cair di tile Depth Effect (2 Jan 2027)
Pertanyaan: tile Depth Effect bagaimana? Ternyata terlewat di v212.
- LockScreenEditor.kt (LockDepthTile): morph ukuran asli, tumbuh dari tengah. Hanya animasi buka.
- File: Hoisly-v213.zip. BELUM dikompilasi/dites di HP.

## v214: animasi efek cair diringankan (2 Jan 2027)
Keluhan: animasinya berat.
- LiquidMorph.kt: tanpa blur; kaca digambar sekali ukuran penuh, animasi hanya skala + transparansi (GPU), tanpa susun/ukur ulang per frame.
- Durasi buka 500 -> 340 ms, tutup 420 -> 260 ms. Bentuk kurva sama. Sudut gelembung di awal agak lonjong.
- File: Hoisly-v214.zip. BELUM dikompilasi/dites di HP.

## v215: warna pilihan jadi penuh (2 Jan 2027)
Permintaan (screenshot dilingkari): campuran/gradasi putih HANYA untuk 2 swatch yang dilingkari (gradasi bawaan dan putih); warna lain full warna.
- ClearGlassClock.kt: warna selain 2 itu dilukis polos penuh, tanpa sinar putih, kilau tepi, gradasi, atau tebal kaca. Berlaku di jam lock screen / Notification Center.
- Akibatnya slider Transparan-Blur tidak berpengaruh untuk warna tersebut.
- Swatch gradasi, swatch putih, tanggal, dan widget Home tidak diubah.
- File: Hoisly-v215.zip. BELUM dikompilasi/dites di HP.
- Berikutnya: build (GitHub Actions release.yml), tes tiap warna. Lanjut di akun lain: unggah Hoisly-v215.zip + point.md.

## Tanya: apakah Hoisly sudah punya edit warna ikon? (2 Jan 2027)
- Jawaban: sudah ada, panel "Customize" (ui/icon/IconColorCustomizePanel.kt). Kode tidak diubah.

## Usulan: warna tile per aplikasi (2 Jan 2027)
Permintaan: satu warna tile untuk semua aplikasi, plus aplikasi tertentu bisa dibedakan.
Usulan: Customize > Tinted = semua; tahan ikon > "Warna tile" = satu aplikasi, ada pilihan "Ikuti semua". Menunggu persetujuan, kode belum diubah.

## v216: warna tile per aplikasi (2 Jan 2027)
Disetujui: tahan ikon > "Warna tile" membuka editor yang sama dengan Customize, khusus aplikasi itu. Setelan semua aplikasi tidak ikut berubah.
- Baru: ui/icon/AppTiles.kt. Diubah: IconLoader, IconColorCustomizePanel, MenuEntries, ContextMenu, HomeOverlays.
- "Ikuti semua" = hapus setelan khusus aplikasi itu.
- Belum ikut tersimpan di preset/cadangan Hoisly.
- File: Hoisly-v216.zip. BELUM dikompilasi/dites di HP.
- Lanjut di akun lain: unggah Hoisly-v216.zip + point.md.

## v217: warna jam Notification Center terpisah (2 Jan 2027)
Permintaan: warna jam lock screen, Notification Center, dan widget jam besar Home bisa beda-beda; tanya lag dan letak fitur.
- Notification Center: warna jam sendiri; sebelum dipilih masih mengikuti lock screen.
- Widget jam besar Home: sudah punya warna sendiri per widget (tidak diubah; warnanya masih bercampur efek kaca, belum "full").
- Letak: lock screen = tahan > Customize > tap jam; NC = buka edit NC > tap jam; widget = tahan widget > Ubah warna; ikon = tahan ikon > Warna tile.
- Glass/Solid dan slider blur masih dipakai bersama lock screen + NC.
- Lag: perkiraan sama saja, belum dites.
- File: Hoisly-v217.zip. BELUM dikompilasi/dites di HP.

## v218: warna yang beda-beda ikut tersimpan di preset (2 Jan 2027)
- Preset Home dan ekspor tema: warna tile per aplikasi sekarang ikut (app_tiles). Warna jam NC dan widget sudah ikut lewat widget_colors / bold_clock_widget.
- Preset lock screen: warna lock screen + NC sudah ikut.
- Preset/tema lama tidak menyimpan tile per aplikasi, jadi warna tile yang sedang dipakai tidak dihapus. Simpan ulang presetnya.
- File: Hoisly-v218.zip. BELUM dikompilasi/dites di HP.

## v219: warna widget jam disamakan (2 Jan 2027)
Permintaan: jelaskan 2 catatan; buat aplikasi lebih stabil dan konsisten.
- Widget jam Home: warna selain bawaan dan putih sekarang full polos, sama seperti lock screen. Slider "Kepekatan warna" tidak berpengaruh untuk warna tersebut.
- Panel warna Notification Center: tanda pilihan sekarang sesuai warna yang tampil.
- Glass/Solid + blur tetap dipakai bersama lock screen dan NC (belum diminta dipisah).
- Stabilitas: belum bisa dipastikan tanpa build; kalau force close kirim log crash.
- File: Hoisly-v219.zip. BELUM dikompilasi/dites di HP.

## v220: glass + warna penuh, 3 ukuran widget jam Home (2 Jan 2027)
Foto 1001359104 / 102 / 103 = contoh kecil, sedang, besar.
- Mode Glass: warna pilihan isi penuh, efek kaca hanya di tepi (kilau tipis + tebal), berlaku lock screen, NC, widget Home. Solid tetap polos.
- Widget jam Home: hanya Kecil (4x2, angka pendek), Sedang (4x3), Besar (4x4). Ukuran 2x2 lama jadi Kecil; kalau posisinya berantakan, hapus dan tambah lagi.
- Pratinjau galeri memakai widget asli (jam berjalan).
- File: Hoisly-v220.zip. BELUM dikompilasi/dites di HP.

## v221: efek lensa Notification Center di atas aplikasi lain (2 Jan 2027)
Keluhan: efek tepi kadang ada, kadang tidak.
- Penyebab (dari kode): screenshot untuk efek dibatalkan begitu jari mulai menarik; sampler status bar juga bisa memakai jatah screenshot Android.
- Fix: tarikan menunggu screenshot maksimal 220-250 ms; sampler status bar ditahan sebentar. ShadeService, BackdropSampler, NotificationCenter.
- Tidak bisa 100%: aplikasi yang memblokir screenshot (bank, video berbayar) dan Android < 13.
- File: Hoisly-v221.zip. BELUM dikompilasi/dites di HP.

## Tanya: tema/preset menyimpan apa saja? (2 Jan 2027)
- Dijelaskan dari kode (3 jenis: preset Home, ekspor tema, preset lock screen). Kode tidak diubah.

## Tanya: layout Control Center ikut preset? (2 Jan 2027)
- Dicek di kode. Tidak diubah.

## v222: layout CC ikut tema; pengaturan tidak ikut (2 Jan 2027)
- Preset Home + ekspor tema: layout, kustomisasi, efek kaca, dan latar Control Center ikut.
- Tidak ikut: status bar, Dynamic Island, PIN, pengaturan Hoisly (kunci layout, aplikasi tersembunyi, menu, App Library, mode performa, orientasi dll), saklar dan gestur CC/Recents.
- File: Hoisly-v222.zip. BELUM dikompilasi/dites di HP. Preset lama tidak perlu dihapus; ekspor tema harus diekspor ulang.

## v223 (2 Jan 2027)
Permintaan:
- Notification Center (NC) dan lockscreen dipisah, termasuk warna jam.
- Pensil di panel ikon hanya menyamakan warna dengan wallpaper.
- Di Tinted ada menu lipat "Atur garis tepi" dan "Atur warna" (global dan per app).
- Palet warna diringkas, kapsul slider transparan.
- Angka Liquid Glass supaya mirip foto referensi.
Dikerjakan:
- NC tidak lagi menyalin setelan lockscreen (warna, font, ketebalan, dll). Tampilan NC bisa berubah sekali setelah update, atur ulang.
- Menu lipat, pensil, dan kapsul slider transparan selesai.
Belum:
- Setelan kaca jam (Transparan/Pembiasan/Tepi) masih dipakai bersama lockscreen dan NC.
Saran angka jam kaca (belum diuji di HP): warna putih, Glass, slider Transparan-Blur 5%, Pembiasan 70%, Tepi putih 65%, Tepi hitam 20%.
Status: BELUM dikompilasi/dites. File: Hoisly-v223.zip

## v224 (2 Jan 2027)
- Keluhan: jam kaca kurang premium; mau lebih bening, timbul, tegas seperti referensi.
- Penyebab dari kode: pilihan warna putih membuat isi susu (alpha 0.80), plus bercak sinar putih. Saran "warna putih" sebelumnya keliru.
- Diubah (HoislyGlyphGlass.kt, ClearGlassClock.kt): isi bening, pembiasan tajam, tepi terang + garis gelap dalam, bayangan depan.
- Status: BELUM dikompilasi/dites. File: Hoisly-v224.zip
- Preview simulasi before/after v224 dibuat (preview-jam-v224.png). Hasil: jauh lebih bening, tapi isi angka mungkin terlalu tipis; menunggu pendapat user.

## v225 (2 Jan 2027)
- Keluhan: ada garis tepi hitam. Dihapus garis gelap dan teduh tepi; bayangan dihaluskan. BELUM dites. File: Hoisly-v225.zip

## v226 (2 Jan 2027)
- Keluhan: putih masih seperti outline, maunya pantulan cahaya. Garis tepi diganti pantulan lembut. BELUM dites. File: Hoisly-v226.zip
- v226 dinilai masih TIDAK sama dengan referensi. Menunggu user memilih satu foto acuan (11.03 bening / 9:41 gelap / 13:53 putih padat) sebelum kode diubah lagi.

## v227 (2 Jan 2027)
- User kirim decompile Liquid Glass Lock 2.6.6: jam pakai res/raw/liquid_digit_glass.agsl (AGSL sendiri: bevel bulat, refraksi tepi, chroma, specular kiri atas, fresnel; tanpa selimut putih).
- Teknik ditulis ulang di HoislyGlyphGlass.kt (file mereka tidak disalin). BELUM dites. File: Hoisly-v227.zip

## v228 (2 Jan 2027)
- User kirim screenshot aplikasi acuan (preset Klasik): isi jam buram + putih tipis, garis tepi halus. Ditambahkan ke Hoisly (angka perkiraan mata). BELUM dites. File: Hoisly-v228.zip

## Hasil gali dex Liquid Glass Lock 2.6.6 (2 Jan 2027)
- 10 shader di classes*.dex. Jam = shader di dex (bukan hanya res/raw): plate (wallpaper diproses) -> vibrancy (saturasi) -> bevel bulat (refraksi + chroma) -> cahaya (shade 0.06, specular 0.45 pangkat 16, fresnel 0.40) -> surface (lapisan warna) -> sheen (gradasi putih dari atas) -> glyphMask.
- Panel/tombol: shader refractionHeight/refractionAmount/depthEffect, cocok dengan pola library Kyant Backdrop (Apache-2.0).
- Nilai blur/vibrancy/surface/sheen ada di bytecode, belum terbaca.
- Belum diterapkan di v228: vibrancy dan sheen. Kode tidak diubah di langkah ini.

## v229 (2 Jan 2027)
- User minta kode aplikasi acuan dimasukkan. Tidak disalin mentah (milik pembuat lain); lapisan vibrancy (1.4) dan sheen (0.20, 45% atas) ditulis sendiri. Angka perkiraan. BELUM dites. File: Hoisly-v229.zip
- Preview v229 dibuat (preview-jam-v229.png), simulasi.

## v230 (2 Jan 2027)
- User menyatakan sudah izin ke pembuat Liquid Glass Lock via Instagram: khusus developer, tidak disebarkan.
- Shader jam asli dipasang di VendorDigitGlass.kt. Nilai blur/vibrancy/surface/sheen tetap perkiraan.
- PENTING: jangan push ke repo publik atau rilis APK. BELUM dites. File: Hoisly-v230.zip

## Update v236 (Hoisly-v236.zip), 2 Jan 2027
Permintaan:
- Jam lockscreen & Notification Center pakai liquid glass yang sama dengan widget jam Home.
- Takaran transparan/blur sama; bedanya pakai slider kapsul transparan Hoisly.
- Bug: widget (mis. Sedang) jadi solid saat warna diganti.

Dikerjakan:
- Fix solid: warna kini hanya mewarnai kaca (kepekatan maks 65%). Jalur cadangan juga tidak solid lagi.
- Lockscreen & NC: liquid glass aktif lagi (sebelumnya dipaksa Solid di kode), resep sama dengan widget.
- Slider "Kaca" di panel Font & Color (lockscreen & NC): Transparan - Ringan - Sedang - Blur kuat. Bawaan: Transparan.
- Nilai slider dipakai bersama lockscreen & NC; warna tetap terpisah seperti sebelumnya.
- File: ClearGlassClock.kt, LockScreenClock.kt, LockClockFontPanel.kt.

Status / perlu dicek:
- BELUM dikompilasi/dites di HP. Build lewat GitHub Actions.
- Kaca butuh Android 13+; di bawahnya jam tetap solid.
- Cek: widget + warna di tiap tingkat kaca; slider di lockscreen & NC; AOD.

## Update v237 (Hoisly-v237.zip), 2 Jan 2027
Permintaan: Android 12 langsung solid tanpa pilihan kaca; kaca putih = putih perak (referensi 13:53); preview dengan slider blur & warna.
- Kaca putih/bawaan jadi perak di lockscreen, NC, widget Home. Transparan: hanya tepi. Perak muncul bertahap sampai penuh di Ringan, terus ke Blur kuat.
- Warna lain tidak berubah.
- Android 12 ke bawah: pilihan kaca, bias tepi, dan kepekatan disembunyikan; jam solid.
- preview_jam_perak.html = simulasi di browser, BUKAN render dari HP.
- Bawaan lockscreen tetap Transparan (geser slider untuk perak).
- Belum dikompilasi/dites.

## Update v238 (Hoisly-v238.zip), 2 Jan 2027
Keluhan: kaca perak jadi seperti abu-abu solid; latar buram harus tetap tembus.
- Perak tidak lagi menimpa warna: latar buram hanya diterangkan tipis, terang-gelap wallpaper tetap terlihat.
- File: HoislyGlyphGlass.kt, preview_jam_perak.html (simulasi, bukan dari HP).
- Belum dikompilasi/dites.

## Update v239 (Hoisly-v239.zip), 2 Jan 2027
Permintaan: font pertama diganti persis seperti gambar angka 0-9; font kedua dilebarkan; Android 13+ pilihan Kaca/Solid, Android 12 hanya Solid; preview before/after.
- Font 1: angka ditelusuri dari gambar (RefDigits.kt). Titik dua tidak ada di gambar, jadi dibuat bulat.
- Font 2: lock screen & Notification Center dilebarkan 8,5% (angka ikut sedikit lebih tebal). Widget Home sudah selebar kotaknya, tidak diubah.
- Kaca/Solid: di panel Font & Color (lock screen & NC, dipakai bersama) dan per widget jam Home.
- Catatan: widget jam ukuran kecil memakai font tinggi yang melebur ke bentuk lama saat pendek; bagian itu belum diganti.
- preview_font_jam.png = simulasi komputer, BUKAN dari HP.
- Belum dikompilasi/dites.

- Ditanya lebar di screenshot (1080 px): sisa tepi 113 px -> sekitar 76 px per sisi (preview_lebar_ss.jpg, simulasi).

## Update v240 (Hoisly-v240.zip), 2 Jan 2027
Permintaan: lebar ditambah + slider px; kaca seperti screenshot tapi agak cerah + slider terang (bawaan 20%); sama di NC dan editor widget; thumbnail "12" diperbesar.
- Slider "Lebar samping" 0-68 px per sisi (acuan layar 1080), bawaan 40. Hanya font tinggi di lock screen/NC. Di widget: mengurangi padding sampai tepi kartu (efeknya lebih kecil).
- Slider "Terang perak", bawaan 20%, hanya putih/bawaan, Ringan-Kuat. 0% = kaca tanpa tambahan. Transparan tidak berubah.
- NC memakai panel yang sama; editor warna widget dapat slider yang sama.
- Thumbnail 12: font 1 angka baru, font 2 bentuk terpendek, mengisi kotak.
- Belum dikompilasi/dites.

## Update v241 (Hoisly-v241.zip), 2 Jan 2027
Permintaan: bentuk dock + pil cari persis foto acuan, jarak pil-dock sama, teks "Search".
- Ukuran dari foto (lebar layar 604 px), diskalakan ke lebar HP. Setara di 1080 px: pil 218x82, jarak ke dock 52, tinggi dock 263, margin 34, sudut 93.
- Teks pil selalu "Search".
- Jarak di atas pil tidak diubah. Bila HP memakai bilah navigasi, jarak dock ke bawah layar ikut bertambah.
- Belum dikompilasi/dites.

## Update v242 (Hoisly-v242.zip), 2 Jan 2027
Permintaan: teks cari diperbesar; pil & dock kapsul seperti mode Focus (panjang tetap); terang perak untuk semua warna; lebar samping maks 100 px.
- Teks "Search" 18 -> 21, ikon 15 -> 18 (satuan foto acuan). Ukuran pil tidak diubah.
- Pil & dock memakai bentuk yang sama dengan kapsul Focus (ujung bulat, sisi melengkung 8%). Panjang & tinggi tetap. Pratinjau di pengaturan ikut.
- "Terang perak" (jam) berlaku untuk semua warna; warna tidak dibuat abu-abu. Bawaan 20% -> jam berwarna jadi sedikit lebih terang. 0% = tanpa tambahan. Level Transparan tetap tidak berefek.
- "Lebar samping" maks 68 -> 100. Di widget Home efeknya mentok di padding 10 dp (sekitar 30 px).
- BELUM dikompilasi/dites. Perlu dicek di HP: bentuk dock/pil, ikon ujung dock, jam di lebar 100.
- Preferensi: point.md diperbarui tiap balasan dan bisa diunduh.

- Diminta preview: dibuat preview_v242.png (simulasi komputer dari screenshot, BUKAN render HP; lebar 100 px tidak disimulasikan).

## Tanya: panel warna/slider widget menutupi widget
- Usulan: panel dibatasi sekitar separuh layar dan bisa di-scroll; saat slider digeser panel jadi hampir transparan.
- Belum dikerjakan, menunggu persetujuan.

## Update v243 (Hoisly-v243.zip), 2 Jan 2027
Disetujui: panel setengah layar + tembus saat geser + pindah posisi. Dock v242 terlalu melengkung.
- Panel editor widget dan panel jam: tinggi maks 48% layar, bisa di-scroll; saat slider disentuh panel jadi 15% terlihat.
- Widget di separuh bawah: panel editor muncul dari atas (widget dalam tumpukan mungkin tetap dari bawah).
- Panel jam: geser ke bawah untuk menutup sekarang lewat garis pegangan di atas.
- Dock: sudut kembali seperti semula, tengah atas-bawah gendut 7%. Pil Search tidak diubah.
- preview_v243.png = simulasi dock, bukan dari HP.
- BELUM dikompilasi/dites.

## Update v244 (Hoisly-v244.zip), 2 Jan 2027
Dock v243 sudah pas, hanya ujungnya masih terlalu melengkung.
- Radius sudut dock dikurangi 25%; gendut tengah 7% tetap.
- preview_v244.png = simulasi, bukan dari HP. BELUM dikompilasi/dites.
- preview_full_v244.png = before/after layar penuh termasuk Search (simulasi).

## Update v245 (Hoisly-v245.zip), 2 Jan 2027
- Teks "Search" dikecilkan sedikit: 21 -> 20. Belum dikompilasi/dites.
- Diminta: ikon bawaan Maps, Galeri, Wallet diganti dengan gambar ikon Apple. Tidak dikerjakan (karya ikon milik Apple). Ditawarkan: ikon rancangan sendiri tanpa tepi putih.
- preview_ikon_v245.png: usulan 3 ikon rancangan sendiri (peta, galeri, dompet) + ukuran Search. Ikon BELUM dipasang di app.
- Keputusan: ikon TIDAK diubah, usulan ikon dibatalkan. Versi terbaru tetap Hoisly-v245.zip.
- Konfirmasi: hanya perubahan selain ikon yang dipakai; semuanya sudah ada di Hoisly-v245.zip.

## Update v246 (Hoisly-v246.zip) - 2 Jan 2027
Permintaan: perbaiki error build; ganti icon bawaan dengan icon kiriman (harus sama persis, tanpa pinggiran putih/hitam); foto iPhone hanya referensi; catat poin di point.md yang bisa diunduh.

Dikerjakan:
- Error `Unresolved reference 'contentAlignment'` (LockClockFontPanel.kt:176): ada koma yang hilang, sudah ditambahkan.
- Icon diganti dari file kiriman: Maps, Galeri/Foto, Wallet, FaceTime, Pesan, Podcast, Email (di res/drawable-nodpi, 384x384). Pinggiran luar dibuang, sudut dibentuk sama dengan icon lain.

Catatan / belum:
- BELUM di-build (tidak bisa di sini). Jalankan GitHub Actions; kalau ada error baru, kirim screenshot-nya.
- Gambar asli Wallet kecil (sekitar 260 px), jadi bisa sedikit kurang tajam.
- Kalau tema icon "White Glass/Frosted" dipakai, sebagian icon tetap diputihkan oleh tema. Lihat dengan tema default.
- Icon ini desain milik Apple: aman untuk pemakaian pribadi, berisiko kalau APK disebarkan.

## Update v247 (Hoisly-v247.zip) - 2 Jan 2027
Permintaan: kenapa depth effect hilang saat wallpaper default dipilih lagi; 7 warna baru disamakan lipatannya dengan default; ganti warna dengan geser kanan/kiri; slider tidak boleh ikut mengganti wallpaper; transisi menyatu, bukan fade.

Temuan: wallpaper kiriman (coklat terang) sudah SAMA PERSIS dengan wallpaper default Hoisly. Depth default memakai garis lipatan yang diukur manual; saat dipilih lagi dari galeri dipakai ML Kit yang tidak mengenali gelombang, jadi "Gagal".

Dikerjakan:
- Gelombang bawaan sekarang dikenali walau dipilih dari galeri, depth memakai garis lipatan yang sama.
- 7 warna (hoisly_wave_1..7) dibentuk ulang agar lipatannya pas dengan default.
- Ganti warna: edit lock screen (preset dengan slot widget), geser area KOSONG ke kiri/kanan. Nonaktif saat panel/slider terbuka. Cancel mengembalikan.
- Transisi: warna baru merembes mengikuti jari, tepi sangat lembut.

Belum / perlu dicek:
- BELUM di-build atau dites di HP.
- Transisi dihitung di resolusi penuh, mungkin agak patah di HP lambat.
- Hanya lock screen; Home tidak ikut berubah.

## Update v248 (Hoisly-v248.zip) - 2 Jan 2027
Permintaan: pakai icon Wallet baru; transisi ganti wallpaper jangan patah-patah.
- Icon Wallet diganti dengan file kiriman (pinggiran putih dibuang).
- Penyebab patah: tiap frame memicu ulang blur, tint, dan potong depth, plus alokasi gambar baru dan render di thread UI.
- Perbaikan: pekerjaan berat ditahan selama digeser; render di thread latar; 3 buffer dipakai ulang; gambar warna tujuan dimuat di latar; kedip di akhir geseran dicegah.
- BELUM di-build atau dites di HP. Setelah lepas jari ada jeda sekitar 1 detik (menyimpan) sebelum bisa geser lagi.

## Tanya: default sudah pakai depth effect? - 2 Jan 2027
- Ya. Pasang baru: wallpaper default langsung depth effect aktif.
- Update di atas versi lama: wallpaper dan pengaturan tidak diubah paksa; nyalakan Depth Effect di menu layers jika mati.
- Default yang dipilih lagi dari galeri sekarang dikenali. Belum dites di HP.

## Tanya: sidebar lockscreen itu apa? - 2 Jan 2027
- Tidak ditemukan fitur bernama "sidebar" di source. Perkiraan: maksudnya tombol layers (kiri) di mode edit lock screen. Menunggu konfirmasi.

## Tanya: sidebar lockscreen iOS seperti apa? - 2 Jan 2027
- Perkiraan: panel widget (Today View) yang muncul saat lock screen iPhone digeser ke kanan. Ditampilkan contoh gambar. Belum ada permintaan membuatnya.

## Update v249 (Hoisly-v249.zip) - 2 Jan 2027
Tanya/permintaan: font jam (yang solid) tidak bisa diatur ukurannya?
- Penyebab: pengaturan Ukuran sebelumnya dihapus; tarikan sudut hanya memanjangkan font tinggi (font kedua).
- Ditambah slider "Ukuran" 50-100% di panel Font & Color (lock screen), berlaku untuk semua font.
- BELUM di-build atau dites.

## Update v250 (Hoisly-v250.zip) - 2 Jan 2027
- Font jam pertama: pegangan/garis tebal tarik di sudut dihilangkan, bingkai jam jadi biasa. Tarik hanya untuk font kedua (tinggi).
- Slider Ukuran dari v249 masih ada (bisa dihapus kalau tidak diinginkan).
- BELUM di-build atau dites.

## Update v251 (Hoisly-v251.zip) - 2 Jan 2027
Permintaan: putih icon seperti foto iPhone; kamera lebih putih; teks TV lebih tajam; tampilan lock screen & NC di screenshot jadi default; ganti wallpaper bawaan masih berat/patah.
- Icon Notes, Reminder, Health, Calendar, App Store, Telepon, Mail, Jam, Kamera dicerahkan; TV dipertajam; disimpan 384 px. Gambar aslinya kecil, jadi detail tidak bertambah.
- Default (sekali pasang, juga untuk update): font jam tinggi, panjang penuh, Ketebalan 65%, Kaca 0.1 (transparan), Terang perak 100%, Lebar samping 100 px, depth aktif.
- Transisi wallpaper ditulis ulang: digambar GPU, tanpa membuat bitmap per gerakan jari. Kaca jam pindah warna di tengah geseran.
- BELUM di-build atau dites.

## Update v252 (Hoisly-v252.zip) - 2 Jan 2027
Permintaan: grid default disamakan dengan foto iPhone (jarak widget-ikon, jarak ikon terbawah-kapsul Search), Search Hoisly dinaikkan sedikit saja.
- Jarak baris sedikit dirapatkan, ikon ditarik mendekati widget, widget+ikon digeser turun (layar Hoisly lebih tinggi), dock+Search naik sekitar 40 px.
- Angkanya dihitung dari screenshot (perkiraan); BELUM di-build atau dites.

## Update v253 (Hoisly-v253.zip) - 2 Jan 2027
Permintaan: glyph icon Telepon putih solid seperti foto iPhone; kotak widget persis foto pertama (ukuran + lengkungan); minta before/after.
- Telepon: gagang dijadikan putih solid, latar hijau tetap.
- Widget: dibesarkan (di layar 1080 px: sekitar 432 -> 445 px, 41,2% lebar seperti foto iPhone).
- Lengkungan: radius 29.4 -> 27.6 (sudut sedikit lebih penuh/"gendut"), hasil ukur foto iPhone.
- Sisi samping/bawah di foto iPhone terukur LURUS (tidak cembung); kesan gendut dari ukuran dan sudutnya.
- Perbaikan error build dari v252: Tokens.ref masih private padahal dipakai file lain.
- BELUM di-build atau dites di HP. Gambar before/after adalah simulasi dari screenshot.

Berikutnya: build, kirim screenshot untuk dibandingkan.

## Update v254 (Hoisly-v254.zip) - 2 Jan 2027
Permintaan: "belum sama", widget digendutkan lagi.
- Keempat sisi widget dibuat melembung halus (4%), radius 27.6 -> 26.
- Dibesarkan lagi: di layar 1080 px sekitar 445 -> 452 px.
- Catatan: ini sengaja lebih gendut daripada ukuran yang diukur dari foto iPhone (sisinya lurus).
- Pantulan tepi widget kini mengikuti bentuk baru (pakai widgetRim).
- BELUM di-build atau dites di HP; gambar adalah simulasi.

## Update v255 (Hoisly-v255.zip) - 2 Jan 2027
Permintaan: nama widget (maksudnya belum jelas); garis kecil jam disimetriskan; bentuk gendut diterapkan ke semua widget persegi dan dirapikan.
- 60 garis jam: jarak sama rata, mengikuti bentuk gendut, simetris kiri-kanan dan atas-bawah.
- Bentuk gendut dipakai semua widget berkartu (kotak maupun persegi panjang). Jam Tebal dan foto transparan memang tanpa kartu.
- Dirapikan: warna dan garis tepi mengikuti bentuk yang sama; garis tepi ganda pada widget kaca dihilangkan.
- Nama widget BELUM diubah: perlu kepastian (jarak, ukuran huruf, isi nama, atau disembunyikan).
- BELUM di-build atau dites di HP.

## Update v256 (Hoisly-v256.zip) - 2 Jan 2027
Permintaan: bentuk dock persis foto iPhone (timpa/tracking ulang), jarak ke Search disamakan.
- Garis dock di-tracing dari foto: sisi atas-bawah lurus (gendut 7% lama dihapus), sudut = 0,475 x tinggi, pangkat 2,67 (selisih median 0,3 px di foto).
- Ukuran (foto 590 px): lebar 555, tinggi 163, jarak samping 17,5, jarak bawah layar 18. Di layar 1080: sekitar 1016 x 298, samping 32, bawah 33.
- Search 125 x 45 (satuan ref), jarak ke dock disamakan (sekitar 28 px di foto = 51 px di 1080).
- Posisi ikon di dalam dock mengikuti foto (jarak dalam kiri-kanan).
- Dock sekarang lebih tinggi dan lebih turun. Ukuran ikon tidak diubah.
- BELUM di-build atau dites di HP.

## Update v257 (Hoisly-v257.zip) - 2 Jan 2027
Permintaan: saat slider di lock screen digeser, panelnya jangan jadi transparan.
- Penyebab: sengaja dibuat memudar ke 15% saat slider disentuh (PanelPeek), supaya jam terlihat.
- Diperbaiki: panel tetap 100% saat digeser. Berlaku juga untuk panel warna widget (satu pengaturan yang sama).
- Tampilan kaca bawaan panel tidak diubah.
- BELUM di-build atau dites di HP.

## Update v258 (Hoisly-v258.zip) - 2 Jan 2027
Permintaan: "bentuknya disamakan, agak gendut dikit, jangan terlalu gede; kapsul Search jangan diubah". (Dianggap: dock.)
- Dock digendutkan sedikit (5%) di sisi atas-bawah, sudut hasil tracing tetap.
- Tinggi dock diturunkan: di layar 1080 px sekitar 298 -> 272.
- Search dikembalikan ke ukuran dan jarak sebelum v256 (122 x 46, jarak 29).
- BELUM di-build atau dites di HP.

## Update v267 (Hoisly-v267.zip) - 2 Jan 2027
Permintaan:
- Panel editor dibuat seperti contoh foto "Font & Warna" (tab + kolom), tile tetap kecil, tidak makan tempat.
- Berlaku untuk warna ikon, jam/warna di home screen, Notification Center, dan lock screen.
- Panel editor jam home screen muncul dari bawah, bukan dari atas.

Dikerjakan:
- Komponen baru ui/widgets/CompactPanel.kt (tab kapsul, tile kecil, baris "nama + slider").
- Jam lock screen & NC: tab Huruf / Warna / Kaca.
- Widget home: Jam Tebal = Warna / Kaca / Ukuran; widget berkartu = Latar / Teks / Pantulan; selalu dari bawah.
- Warna ikon (mode Tinted): tab Gaya / Warna / Tepi; tile ikon diperkecil.
- Versi app 2.4.2.

Status: BELUM di-build atau dites di HP.

Untuk lanjut di akun lain: upload Hoisly-v267.zip dan point.md ini, lalu kirim hasil build / tangkapan layar.

## Update v268 (Hoisly-v268.zip) - 2 Jan 2027
Permintaan: ikon Mail seperti foto iOS; default (susunan + nama aplikasi) seperti foto pertama; ikon Music dari foto (latar hitam dibuang, putih solid); hapus wallpaper Hoisly selain wallpaper default (cokelat).
Dikerjakan:
- Ikon Mail digambar ulang mengikuti foto. Ikon Music: nada hitam, kotak putih solid.
- Nama: FaceTime, Calendar, Photos, Mail, Notes, Reminders, Clock, Videos, Podcasts, App Store, Maps, Health, Wallet, Settings, Phone, Music, Camera, Safari, Messages.
- Widget default: Calendar + Weather. Dock: Camera, WhatsApp, Safari, Messages. ShopeePay diganti Music. Calculator dan Pinterest tidak lagi di susunan default.
- Wallpaper wave_1..7 dan wallpaper lama dihapus; geser ganti warna di editor lock screen tidak aktif lagi.
Catatan: susunan default baru hanya muncul di pemasangan baru / setelah data aplikasi dihapus. Nama yang pernah diganti manual tetap dipakai.
Status: BELUM di-build atau dites di HP.

## Update v269 (Hoisly-v269.zip) - 2 Jan 2027
Koreksi v268: dari foto pertama HANYA ikon Mail dan ketebalan angka Calendar. Sisanya default Hoisly.
- Dikembalikan: widget default (Jam Digital + Matahari), susunan, dock (Phone, Safari, Messages, Pinterest).
- Tetap: nama aplikasi versi Inggris, ikon Mail baru, ikon Music baru, wallpaper hanya yang cokelat.
- Angka di ikon Calendar ditebalkan.
- Music = YouTube Music, nama "Music"; kalau belum terpasang, ketuk ikon membuka Play Store.
Status: BELUM di-build atau dites di HP.

## Update v270 (Hoisly-v270.zip) - 2 Jan 2027
Nama aplikasi default disamakan dengan foto ketiga: Facetime, Mail, Photo, Clock, Camera, Calculator, Notes, Maps, Videos, Calendar, Reminder, App Store, Health, Wallet, Podcast, Music.
- Foto menulis "Vidios"; dipakai ejaan "Videos".
- Aplikasi asli Kalkulator/Kamera/Jam/Telepon/Pesan juga tampil dengan nama Inggris.
- Nama yang pernah diganti manual di HP tetap dipakai.
Status: BELUM di-build atau dites di HP.

## Update v271 (Hoisly-v271.zip) - 2 Jan 2027
Permintaan: sidik jari buatan Hoisly sendiri (gimik), seperti PIN Hoisly. Disebut bagian dari "project besar" (rincian lain belum dibahas).
Dikerjakan:
- Sakelar baru "Sidik jari Hoisly (gimik)" di Setelan > Lock Screen (bawaan mati).
- Di layar PIN: tahan ikon sidik jari 0,9 detik, cincin hijau terisi, getar, terbuka.
- Saat gimik aktif, dialog sidik jari Android di layar PIN tidak muncul. Setelah HP restart, PIN diminta sekali dulu.
- Bukan pengaman: sentuhan siapa pun membuka PIN Hoisly. Kunci Android tidak berubah.
Status: BELUM di-build atau dites di HP.

## Preview ketuk 2x (belum masuk aplikasi) - 2 Jan 2027
Permintaan: di home screen ketuk 2x untuk kembali ke lock screen, animasi seperti ColorOS; minta preview yang bisa dicoba.
- Dibuat preview-ketuk-2x.html (tahan sidik jari / geser ke atas = buka, ketuk 2x area kosong = kunci).
- Animasi: perkiraan gaya ColorOS (ikon tersedot ke titik ketuk, lock screen mekar melingkar).
- Menunggu pendapat sebelum dipasang ke Hoisly (v272).

## Preview ketuk 2x, revisi 2 - 2 Jan 2027
- Sidik jari: tetap gimik, tanpa lingkaran; hanya logo yang bersinar dengan percikan cahaya saat ditekan.
- Transisi ketuk 2x diminta super halus: dibuat ulang (ikon mengalir ke titik ketuk, cahaya menyebar, lock screen zoom masuk bertahap).
- Belum dipasang ke Hoisly, menunggu persetujuan.

## Preview ketuk 2x, revisi 3 - 2 Jan 2027
- Gaya animasi disetujui. Animasi ikon aplikasi tetap spring, jangan diubah.
- Efek tekan sidik jari warna putih.
- Saat sidik jari aktif, notifikasi disembunyikan; geser ke atas memunculkan notifikasi dan sidik jari hilang sementara; geser ke bawah mengembalikan (arah tutup ini usulan Claude).
- Belum dipasang ke Hoisly.

## Preview ketuk 2x, revisi 4 - 2 Jan 2027
- Diminta cepat dan responsif seperti HP flagship, tetap halus.
- Tahan sidik jari 0,22 detik (dari 0,65); buka kunci sekitar 0,4-0,5 detik; ketuk 2x ke lock screen sekitar 0,5 detik.
- Belum dipasang ke Hoisly.

## Preview ketuk 2x, revisi 5 - 2 Jan 2027
- Keluhan: animasi patah-patah. Mesin animasi ditulis ulang dengan spring yang bisa dipotong; efek berat (blur, glow filter) dibuang.
- Sidik jari langsung membuka saat disentuh; seluruh siklus lock > home > ketuk 2x bisa dilakukan tanpa menunggu animasi.
- File: preview-ketuk-2x-file.html. Belum dipasang ke aplikasi Hoisly (langkah berikutnya).

## Update v272 (Hoisly-v272.zip) - 2 Jan 2027
Permintaan: pasang logo sidik jari (gambar kiriman) + transisi Home <-> Lock Screen seperti ColorOS, tanpa efek lain.

Dikerjakan (dasar: v270):
- Ketuk 2x area kosong Home: Home mengecil ke titik ketuk, lock screen mekar melingkar (0,38 detik). Tanpa blur/cahaya.
- Logo sidik jari putih di tengah, antara senter dan kamera (Hoisly 1/2). Sentuh = buka dengan animasi buka kunci yang sudah ada. Tersembunyi saat ada kapsul musik.
- Pilihan gestur baru "Layar kunci". Pengguna lama yang ketuk 2x-nya kosong otomatis dipasang sekali.
- Versi app 2.4.6.

Catatan:
- Ini bukan kunci Android; sidik jari hanya gimik. Kalau PIN Hoisly aktif, PIN tetap diminta.
- Perlu Lock Screen Hoisly aktif di Setelan.
- v271 (sakelar gimik di layar PIN) TIDAK ada di zip v270 yang dikirim, jadi tidak ada di v272.
- Aturan "sembunyikan notifikasi saat sidik jari aktif" dari preview revisi 3 belum dipasang.
- BELUM dikompilasi/dites di HP. Build lewat GitHub Actions (release.yml); jika gagal kirim screenshot error.

Lanjut di akun lain: unggah Hoisly-v272.zip + point.md.

## Lanjutan v272 - 2 Jan 2027
Permintaan: pratinjau HTML + dicek; versi tetap 2.4.1.
- versionName dikembalikan ke 2.4.1 (koreksi catatan "2.4.6"). versionCode tetap 20406 supaya bisa dipasang menimpa APK sebelumnya.
- preview-hoisly-v272.html: tiruan browser (ikon dan jam contoh, bukan dari HP). Dites di Chromium: ketuk 2x dan sentuh sidik jari jalan, tanpa error.
- Buka kunci di v272 memakai animasi lama gaya iOS (ikon membesar lalu mengendap), bukan ColorOS.
- Kode Kotlin tetap BELUM dikompilasi.

## Revisi v272 - transisi sesuai video (2 Jan 2027)
Permintaan: transisi seperti video 1001359283.mp4; sidik jari di area notifikasi; notif disembunyikan sementara, geser ke atas untuk membuka, sidik jari hilang selama notif tampil.
- Transisi lingkaran diganti pudar silang + zoom (lock 1,10x <-> 1x, Home 1x <-> 0,90x), dua arah: ketuk 2x dan sentuh sidik jari.
- Sidik jari di area notifikasi (Hoisly 1 dan 3). Geser atas = notif, geser bawah = sidik jari kembali. Geser ke atas tidak lagi membuka kunci selama mode ini aktif.
- Sakelar "Sidik jari (gimik)" di Setelan > Lock Screen, bawaan aktif.
- Efek percikan/riak di video TIDAK dipasang (mengikuti "tanpa efek lain").
- preview-hoisly-v272.html diperbarui dan dites di Chromium (tiruan browser).
- versionName 2.4.1. Kode Kotlin BELUM dikompilasi/dites di HP.

## Revisi v272 - responsif (2 Jan 2027)
Permintaan: siklus lock > tahan sidik jari > home > ketuk 2x > lock tanpa menunggu animasi selesai; tahan sidik jari singkat.
- Animasi bisa dibalik di tengah jalan dari posisi terakhirnya; sidik jari merespons begitu tampil.
- Ketuk 2x saat memudar ke Home langsung mengunci lagi.
- Tahan sidik jari 0,22 detik (logo mengecil sedikit saat ditahan). Lepas lebih cepat = batal.
- Animasi dipercepat; wallpaper tidak dibuang setelah buka pakai sidik jari.
- preview-hoisly-v272.html dites di Chromium: potong-balik dan 5 siklus beruntun tanpa error.
- Di HP: kunci dari Home masih perlu membuat layar lock dulu, jadi jeda awalnya tergantung HP (belum diukur). Kalau PIN Hoisly aktif, PIN tetap muncul setelah tahan.
- versionName 2.4.1. BELUM dikompilasi/dites di HP.

## Update v273 (Hoisly-v273.zip) - 2 Jan 2027
Permintaan: animasi ketuk 2x (ikon) dan masuk lock screen dibuat seperti video 1001359289.mp4 (ColorOS 17). Hanya animasinya; animasi ikon muncul tetap pegas asli Hoisly.

Dikerjakan (dasar: v272):
- Ketuk 2x: ikon Home memudar (tanpa mengecil), jam lock screen memanjang dari pendek ke tinggi, lalu layar meredup seperti AOD. Zoom lama dihapus.
- Sentuh layar saat redup = terang lagi; sidik jari bisa langsung ditahan.
- Buka pakai sidik jari: ikon muncul dengan pegas asli Hoisly (sebelumnya pudar silang).
- File: LockEnter.kt, LockEnterFrame.kt, LockScreenActivity.kt, LockScreenRoot.kt. versionName tetap 2.4.1, versionCode 20407.
- preview-hoisly-v273.html: tiruan browser (pegas ikon hanya perkiraan).

Status: BELUM dikompilasi/dites di HP. Build lewat GitHub Actions (release.yml); jika gagal kirim screenshot error.
Perlu dicek: pemanjangan jam, tingkat redup (DIM_ALPHA 0.78), kecepatan (ENTER_MS 420), ketuk 2x berulang.

Lanjut di akun lain: unggah Hoisly-v273.zip + point.md.

## Update v274 (Hoisly-v274.zip) - 2 Jan 2027
Permintaan: ikon Home setelah ketuk 2x "pluppy" (membal halus sambil keluar ke samping), sinkron dengan lock screen masuk; jam tetap jam asli Hoisly (jam panjang + depth effect tidak diubah), hanya transisi turun; tidak boleh ada kedip/redup gelap.

Dikerjakan:
- Redup AOD dan pemanjangan jam dari v273 dihapus.
- Ikon & widget Home: mengembang sedikit, tertarik halus ke dalam, lalu meluncur keluar ke kiri/kanan sambil memudar.
- Lock screen: wallpaper memudar masuk; jam dan UI turun dari atas dengan membal kecil. Depth/wallpaper diam. Durasi 0,52 detik, satu progres untuk semua (sinkron).
- Home tidak lagi dipudarkan seluruh layarnya (kemungkinan sumber kedip gelap).
- File: LockEnter.kt, LockEnterFrame.kt, LockScreenRoot.kt, LockScreenActivity.kt, HomeIcon.kt, HomeWidget.kt, HomeScreen.kt, HomeCommands.kt. versionName 2.4.1, versionCode 20408.
- preview-hoisly-v274.html: tiruan browser.

Status: BELUM dikompilasi/dites di HP.
Perlu dicek: jam kaca saat turun, depth effect, tidak ada kedip, jarak turun (96 dp), kecepatan (ENTER_MS 520).
Lanjut di akun lain: unggah Hoisly-v274.zip + point.md.

## Update v275 (Hoisly-v275.zip) - 2 Jan 2027
Koreksi arah dari pengguna: ikon HANYA ke pojok KIRI bawah (tidak ke kanan); lock screen muncul dari pojok KANAN atas.

Dikerjakan:
- Semua ikon & widget Home meluncur ke pojok kiri bawah, membal halus, mengecil, memudar.
- Lock screen mekar dari pojok kanan atas (tepi lembut); jam & UI meluncur turun miring dari kanan atas. Depth/wallpaper diam, tanpa redup.
- Durasi tetap 0,52 detik. versionName 2.4.1, versionCode 20409.
- preview-hoisly-v275.html: tiruan browser (centang "Lambatkan 5x" untuk lihat arahnya).

Status: BELUM dikompilasi/dites di HP.
Perlu dicek: arah dan kecepatan, jam kaca saat meluncur, kelancaran masker pojok.
Lanjut di akun lain: unggah Hoisly-v275.zip + point.md.

## Update v276 (Hoisly-v276.zip) - 2 Jan 2027
v275 sudah mendekati. Koreksi: ikon jangan masuk terlalu jauh ke pojok kiri, cukup geser sedikit.
- Ikon & widget: geser bersama ke kiri bawah (sekitar 16% lebar, 7% tinggi layar), lalu pudar; tidak menumpuk di pojok.
- Lock screen dari pojok kanan atas tetap seperti v275.
- File: LockEnter.kt, HomeIcon.kt, HomeWidget.kt. versionName 2.4.1, versionCode 20410.
- preview-hoisly-v276.html: tiruan browser.
Status: BELUM dikompilasi/dites di HP.
Lanjut di akun lain: unggah Hoisly-v276.zip + point.md.

## Tanya: versi masih 2.4.1? - 2 Jan 2027
- Ya. versionName 2.4.1, versionCode 20410 (Hoisly-v276.zip). "v276" hanya nomor nama zip.

## Koreksi versi - 2 Jan 2027
Permintaan: version code jangan dinaikkan, kembalikan (2.4.1).
- Hoisly-v276.zip: versionName 2.4.1, versionCode dikembalikan ke 20406 (seperti v272). Menggantikan angka 20410.
- Aturan seterusnya: jangan naikkan versionCode / versionName kecuali diminta.
- Jika di HP sudah terpasang APK build v273-v276 lama (kode 20407-20410), uninstall dulu sebelum memasang yang ini.

## Samakan versi APK dan version code - 2 Jan 2027
Permintaan: versi APK dan version code sama persis; sebelum rilis jangan sampai sudah dianggap ada update.
- versionName tetap 2.4.1, versionCode 20406 > 20401 (pola 2.4.1 = 20401, sama seperti v86). File: app/build.gradle.kts.
- Asumsi: "sama persis" = kode mengikuti angka versi, bukan 241.
- Cek otomatis update sudah mati di kode; cek manual tidak menganggap tag v2.4.1-buildN sebagai versi baru.
- HP yang memasang APK kode 20402-20410 harus uninstall dulu (data aplikasi hilang).
- Hasil: Hoisly-v277.zip. BELUM dikompilasi/dites.
