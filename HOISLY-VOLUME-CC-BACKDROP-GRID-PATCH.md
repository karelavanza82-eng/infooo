# Patch v29 - volume HUD, CC backdrop, iOS grid
Belum dikompilasi. Build lewat GitHub Actions.
- controlcenter/HoislyVolumeHud.kt: pencet 1 = pill besar, pencet 2 = bar tipis, diam 2,5 dtk = hilang; drag 1:1 halus.
- controlcenter/ShadePanel.kt: backdrop penuh di 14% buka, ganti gambar tanpa fade bertumpuk (anti-ghost).
- ui/theme/Tokens.kt: grid ikut proporsi iOS (top 48->20dp, side 15->14dp, tinggi sel maks 102->97dp).
  Kalau grid lama tersimpan: Pengaturan > Grid > Reset.
