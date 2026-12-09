# HOISLY patch: Notification Center = real liquid glass + concave glass edge

Status: written by hand, NOT compiled. Version stays 2.2.1 (20105).

- `lockscreen/NotificationCenter.kt` (NotificationCenterSheet):
  - Glass plate under the moving sheet (same idea as the lock screen swipe up): shared Liquid/Frosted renderer, refraction forced to
    max + edge on, rounded bottom corners follow the pull. The bottom edge becomes a concave lens with glass highlight and outside
    shadow. Visible while pulling down / putting away, fades out once the sheet has arrived.
  - Glass elements (flashlight/camera discs, notification stack, widgets) now ALWAYS get the glass source, so during the see-through pull
    they are real glass following Pengaturan > Liquid Glass (mode, tint, edge, refraction) instead of a flat transparent tint.

## Fix: Home tidak boleh kelihatan di area yang sudah dilewati tepi cekung
- Sebelumnya wallpaper panel tidak digambar saat ditarik (mode "tembus dulu"), jadi ikon Home tembus di dalam panel.
- Sekarang `NotificationCenterSheet` menggambar wallpaper + gradasi gelap DI BAWAH plat kaca, diam di layar dan hanya dipotong oleh
  tepi bawah panel yang bergerak (`revealedAreaShape`). Area yang sudah dilewati langsung tertutup penuh, saat ditarik turun maupun naik.
- Wallpaper dan gradasi dihapus dari `NotificationCenterContent` (kalau tidak, menutupi rim cekung plat kaca).
- Saklar "Tembus saat ditarik" tidak lagi berpengaruh.
