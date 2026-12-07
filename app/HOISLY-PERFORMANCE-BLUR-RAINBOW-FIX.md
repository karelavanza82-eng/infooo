
## v15 - sedot dan hentak lebih mulus
- Shader: blur 20 sampel (dulu 40) dengan jitter; span dihitung rumus tertutup (bukan bisection kedua); iterasi 14 -> 11; hitungan warna fringe hanya saat bloom ada. Beban GPU per frame turun kira-kira setengah.
- PerformanceFrameRate.kt: selama efek jalan, minta refresh rate tertinggi layar (120 Hz) lewat requestedFrameRate (Android 15+) dan preferredRefreshRate jendela; dilepas saat efek selesai.
