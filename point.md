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
Permintaan:
1. Hilangkan garis putih tipis di tepi ikon.
2. Widget: saat pakai pipet ("pensil"), titik slider ikut pindah.
3. Warna jam lock screen jauh lebih banyak, jangan susah digeser.
4. Slider terang/putih LOGO ikon (bukan kotaknya), default 40%, slider Aurora, hanya putih.

Dikerjakan:
- Tepi: kilap tepi kaca mode Clear dimatikan; tepi terang pada ikon berkotak warna dibersihkan (ui/icon/IconPolish.kt). Folder belum diubah.
- Pipet/tombol warna widget: kedua slider ikut pindah.
- Warna jam: 8 bawaan + 144 warna, 3 baris geser samping, plus 2 slider Aurora (warna, gelap-terang).
- Panel Customize: slider "Terang logo" di mode Dark, Clear, Tinted (tidak ada di Default). Logo berwarna tidak diubah.

Status: belum dikompilasi/dites. Cadangan: v79.

Perlu dikonfirmasi: "tile editor" saya anggap panel Customize ikon Home. Kalau maksudnya Edit tiles Control Center, beri tahu.

Cek: tepi ikon Clear/Dark/Tinted; geser "Terang logo" 0/40/100%; pipet lalu lihat slider; panel warna jam muat di layar.

## Update v81 (Hoisly-gabungan-v81.zip), 31 Des 2026
Permintaan: pensil di warna ikon untuk mengambil warna wallpaper yang benar-benar dominan, cukup sekali ketuk.

Dikerjakan:
- Panel Customize: ikon pensil di samping matahari. Sekali ketuk, mode Tinted aktif dengan warna yang paling banyak di wallpaper Home (ui/widgets/WallpaperDominant.kt).
- Warna terang digelapkan (rona tetap) supaya logo putih terbaca.
- Pipet di panel warna widget memakai cara deteksi yang sama (tanpa digelapkan).
- Wallpaper bergerak / tidak terbaca: memakai warna utama dari sistem (bisa kurang pas).

Status: belum dikompilasi/dites. Cadangan: v80.

## Tanya: pertegas pantulan putih jam lock screen, 31 Des 2026
Permintaan: HANYA pantulan yang sudah putih di jam dipertegas (tanpa blur, seputih garis tepi ikon). Bagian tanpa putih jangan diubah. Minta preview sebelum/sesudah.

- Bisa. Preview dibuat dari screenshot asli: preview_full.png dan preview_zoom.png (editan gambar, bukan hasil render APK).
- Garis samar di kaki angka 2 tidak dianggap putih, jadi dibiarkan.
- Kode BELUM diubah (masih v81). Menunggu persetujuan preview.
- Berikutnya jika setuju: ubah penggambar tepi jam (cek jalur aktif: ClearGlassClock.kt / LockScreenClock.kt), jadi v82.

## Revisi preview 2
- Permintaan: hapus garis putus-putus di kaki angka 2. Dihapus di preview_full_v2.png dan preview_zoom_v2.png.
- Kode masih belum diubah (v81). Saat diterapkan, kaki angka 2 dibuat tanpa garis tepi.

## Revisi preview 3
- Permintaan: putih pantulan digelapkan sedikit.
- Warna garis: (228,233,242) -> (198,204,217), tetap tegas. Kaki angka 2 tetap polos.
- File: preview_full_v3.png, preview_zoom_v3.png. Kode belum diubah (v81).

## Update v82 (Hoisly-gabungan-v82.zip), 31 Des 2026
- Preview 3 disetujui, diterapkan ke kode: HoislyGlyphGlass.kt (shader jam kaca).
- Garis pantulan tanpa gradasi, warna RGB 198,204,217, lebar sekitar 1,2 dp; kaki angka 2 polos.
- Berlaku untuk jam kaca Android 13+ (jalur ini juga dipakai jam kaca di tempat lain). Warna pantulan tidak lagi mengikuti wallpaper.
- Belum dikompilasi/dites. Cadangan: v81.

## Update v83 (Hoisly-gabungan-v83.zip), 31 Des 2026
Keluhan: ikon yang diganti manual tidak putih (mis. ikon panah dekat widget mobil); ikon "Ca" pecah/tidak tegas saat dibuat putih.
- Penyebab dari baca kode: ikon ganti manual dilewati dari pemutihan.
- Perbaikan: solidWhiteCustom() di SolidWhite.kt, dipanggil di IconLoader.kt. Logo netral/gradasi jadi putih solid, tepi halus; ikon berwarna tetap.
- Belum dikompilasi/dites. Cadangan: v82.
- Kalau "Ca" masih pecah: minta file gambar ikon aslinya dan cara membuat putih yang dipakai.
