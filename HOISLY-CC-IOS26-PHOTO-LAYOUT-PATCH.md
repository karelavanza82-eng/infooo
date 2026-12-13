# HOISLY patch - Control Center layout + UI foto iOS 26, di source yang punya pengaturan area swipe

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Gradle/Android SDK di lingkungan penulisan).
Build lewat GitHub Actions, lalu tes. Kalau ada error compile, kirim lognya.

Basis: Hiosly-CC-v2 (punya swipe Control Center dengan area yang bisa diatur: tinggi, lebar, tampilkan area).
Pengaturan swipe TIDAK diubah sama sekali.

## 1. Layout sama seperti foto pertama (CcPresets.kt)
- Blok konektivitas (airplane, hotspot, Wi-Fi besar + 4 tombol kecil) + kartu Now Playing di atas.
- Rotation lock + Screen Mirroring, pill Focus, slider kecerahan + volume.
- Baris bulat: stopwatch, kalkulator, kamera, QR; flashlight di baris bawahnya.
- Rail kanan 4 ikon seperti foto: hati, musik, antena, gear (halaman Shortcuts kembali jadi halaman ke-2).
- Tile lebar lama (Wi-Fi, Bluetooth, Cellular, AirDrop, dll. versi video) dihapus.

## 2. Tombol + di shortcut dihapus
- Slot putus-putus "+" di baris shortcut tidak ada lagi (PresetCanvas.kt, AddSlot dihapus).
- Tombol + kiri atas (buka editor) tetap ada seperti di foto.

## 3. Tile default bisa diganti
- Semua tile bulat dan pill Focus adalah slot yang bisa diganti di Edit tiles (stopwatch, kalkulator, kamera, QR, senter,
  rotation lock, mirroring, Focus -> tile lain atau aplikasi). Slot mengikuti urutan layout.
- Tile / aplikasi tambahan dari editor lanjut mengisi halaman Shortcuts (ikon musik di rail).
- Penyimpanan susunan naik ke `_v4` supaya susunan lama tidak mengacak slot baru.

## 4. Glass: bagian dalam blur, tepi tajam + kilap (Liquid maupun Frosted)
- Liquid: bagian tengah tile memakai gambar yang diblur penuh (WallpaperBlur.deepFrost / fromScreenshot(deepFrost = true)),
  bukan wallpaper tajam yang dicampur blur ringan. Isi tile tidak bisa dikenali lagi; hanya tepi (lensa Liquid) yang
  tajam dan membiaskan latar.
- Frosted: tetap blur, tepi diberi glassShine.
- Warna tile jadi lapisan putih tipis di atas blur (seperti foto), bukan abu gelap pekat. Tile aktif tetap putih susu.
- Tile aplikasi (shortcut) sekarang ikut Liquid juga (tidak dipaksa Frosted lagi), tetap dengan isi blur.
- Fallback wallpaper (HP tanpa screenshot) juga memakai body blur penuh.

## File
UBAH  controlcenter/{CcPresets,PresetCanvas,ShadePanel,Glass,TileLayout,ShadeBackdrop}.kt,
      ui/glass/WallpaperBlur.kt, test/.../controlcenter/CcLayoutTest.kt
BARU  HOISLY-CC-IOS26-PHOTO-LAYOUT-PATCH.md
