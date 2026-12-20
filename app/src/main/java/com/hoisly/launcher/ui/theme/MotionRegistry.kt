package com.hoisly.launcher.ui.theme

/**
 * Every editable animation of Hoisly. Defaults equal the values that used to be hard coded at the call sites, so a
 * target that was never edited behaves exactly like before. Group names are the section titles of the editor.
 */
internal object MotionRegistry {
    const val G_APP = "Buka & tutup aplikasi"
    const val G_HOME = "Home, ikon & tile"
    const val G_FOLDER = "Folder & App Library"
    const val G_CC = "Control Center"
    const val G_LOCK = "Layar kunci & unlock"
    const val G_SURFACE = "Sheet, Island & Pengaturan"
    const val G_CONTROL = "Kontrol & sentuhan"

    private fun bz(x1: Float, y1: Float, x2: Float, y2: Float) = Curve.bezier(x1, y1, x2, y2)
    private fun sp(stiffness: Float, damping: Float) = Curve.spring(stiffness, damping)
    private val Mat = bz(0.4f, 0f, 0.2f, 1f)
    private val Ios = bz(0.2f, 0.9f, 0.25f, 1f)

    private fun pm(c: Curve, from: Float = 0f, to: Float = 1f, delay: Int = 0, dur: Int = 300) = PropMotion(c, from, to, delay, dur)

    /** A target with one curve ("motion") that replaces a spring/tween used all over the app. */
    private fun token(
        id: String, label: String, group: String, info: String, c: Curve, dur: Int, preview: PreviewKind,
    ) = TargetDef(
        id, label, group, info,
        listOf(PropDef("motion", "Gerakan", info, pm(c, 0f, 1f, 0, dur), 0f, 1f)),
        preview,
    )

    private fun num(id: String, label: String, info: String, v: Float, min: Float, max: Float, fmt: Fmt) =
        PropDef(id, label, info, pm(Curve.Linear, 0f, v), min, max, fmt, hasCurve = false)

    fun build(): List<TargetDef> = listOf(
        // ---------------------------------------------------------------- APP (Hoisly Elastic, the video style)
        TargetDef(
            "app_open", "Buka app (Hoisly Elastic)", G_APP,
            "Ikon tumbuh jadi jendela dengan pantulan. Setiap sisi punya kurvanya sendiri. Dipakai saat gaya \"Hoisly Elastic\" dipilih.",
            listOf(
                PropDef("x", "Posisi X", "Geser tengah kartu dari ikon ke tengah layar.", pm(Ios, 0f, 1f, 0, 440), -0.3f, 1.5f, Fmt.Plain, role = Role.TranslateX),
                PropDef("y", "Posisi Y", "Geser tengah kartu dari ikon ke tengah layar.", pm(Ios, 0f, 1f, 0, 420), -0.3f, 1.5f, Fmt.Plain, role = Role.TranslateY),
                PropDef("width", "Lebar", "0 = lebar ikon, 1 = lebar layar. Di atas 1 = kartu melebihi layar (pantulan).", pm(sp(300f, 0.66f), 0f, 1f, 20), -0.3f, 1.6f, Fmt.Plain, role = Role.Scale),
                PropDef("height", "Tinggi", "0 = tinggi ikon, 1 = tinggi layar. Dibuat memantul lebih kuat dari lebar, seperti di video.", pm(sp(300f, 0.58f), 0f, 1f, 0), -0.3f, 1.6f, Fmt.Plain, role = Role.Scale),
                PropDef("corner", "Radius sudut", "0 = sudut ikon yang bulat, 1 = sudut layar.", pm(bz(0.3f, 0f, 0.2f, 1f), 0f, 1f, 0, 360), 0f, 1f, Fmt.Percent),
                PropDef("icon_fade", "Ikon memudar", "Gambar ikon di dalam kartu: 1 = terlihat, 0 = hilang.", pm(bz(0.4f, 0f, 1f, 1f), 1f, 0f, 0, 170), 0f, 1f, Fmt.Percent, role = Role.Alpha),
                PropDef("picture", "Gambar app", "Tampilan terakhir app di dalam kartu (0 = tidak dipakai saat membuka).", pm(bz(0.4f, 0f, 0.2f, 1f), 0f, 0f, 120, 200), 0f, 1f, Fmt.Percent, role = Role.Alpha),
                PropDef("scrim", "Gelap di belakang", "Lapisan hitam di atas Home.", pm(Mat, 0f, 0.22f, 0, 420), 0f, 0.7f, Fmt.Percent, role = Role.Alpha),
                PropDef("home_scale", "Home mengecil", "Seberapa kecil Home saat app naik (0.05 = 5%).", pm(Ios, 0f, 0.05f, 0, 460), 0f, 0.25f, Fmt.Percent, role = Role.Scale),
                PropDef("home_blur", "Home blur", "0 = tajam, 1 = blur penuh.", pm(Mat, 0f, 1f, 0, 420), 0f, 1f, Fmt.Percent, role = Role.Blur),
            ),
            PreviewKind.PhoneApp,
        ),
        TargetDef(
            "app_close", "Tutup app (Hoisly Elastic)", G_APP,
            "Jendela menyusut kembali ke ikon. Nilai awal = keadaan app terbuka, nilai akhir = ikon.",
            listOf(
                PropDef("x", "Posisi X", "Dari tengah layar ke ikon.", pm(bz(0.3f, 0f, 0.1f, 1f), 1f, 0f, 0, 380), -0.3f, 1.5f, Fmt.Plain, role = Role.TranslateX),
                PropDef("y", "Posisi Y", "Dari tengah layar ke ikon.", pm(bz(0.3f, 0f, 0.1f, 1f), 1f, 0f, 0, 380), -0.3f, 1.5f, Fmt.Plain, role = Role.TranslateY),
                PropDef("width", "Lebar", "1 = lebar layar, 0 = lebar ikon.", pm(sp(380f, 0.9f), 1f, 0f, 0), -0.3f, 1.6f, Fmt.Plain, role = Role.Scale),
                PropDef("height", "Tinggi", "1 = tinggi layar, 0 = tinggi ikon.", pm(sp(380f, 0.86f), 1f, 0f, 0), -0.3f, 1.6f, Fmt.Plain, role = Role.Scale),
                PropDef("corner", "Radius sudut", "1 = sudut layar, 0 = sudut ikon.", pm(bz(0.3f, 0f, 0.2f, 1f), 1f, 0f, 0, 340), 0f, 1f, Fmt.Percent),
                PropDef("icon_fade", "Ikon muncul", "Ikon mengisi kartu lagi di akhir.", pm(bz(0.4f, 0f, 0.2f, 1f), 0f, 1f, 190, 170), 0f, 1f, Fmt.Percent, role = Role.Alpha),
                PropDef("picture", "Gambar app", "Tampilan terakhir app, memudar saat menyusut.", pm(bz(0.4f, 0f, 0.2f, 1f), 1f, 0f, 0, 200), 0f, 1f, Fmt.Percent, role = Role.Alpha),
                PropDef("scrim", "Gelap di belakang", "Lapisan hitam di atas Home.", pm(Mat, 0.22f, 0f, 0, 380), 0f, 0.7f, Fmt.Percent, role = Role.Alpha),
                PropDef("home_scale", "Home membesar", "Home kembali ke ukuran normal.", pm(Ios, 0.05f, 0f, 0, 400), 0f, 0.25f, Fmt.Percent, role = Role.Scale),
                PropDef("home_blur", "Home blur", "Blur Home menghilang.", pm(Mat, 1f, 0f, 0, 380), 0f, 1f, Fmt.Percent, role = Role.Blur),
            ),
            PreviewKind.PhoneApp,
        ),

        // ---------------------------------------------------------------- HOME, ICONS, TILES
        token("press", "Tekan tile / tombol (scale)", G_HOME, "Ikon, tile dan tombol mengecil saat disentuh, lalu kembali.", sp(600f, 1f), 280, PreviewKind.Press),
        token("pop", "Menu tahan lama & angkat ikon", G_HOME, "Menu konteks muncul dan ikon terangkat saat ditahan.", sp(500f, 0.8f), 300, PreviewKind.Press),
        token("settle", "Ikon pindah & mendarat (spring ikon)", G_HOME, "Ikon bergeser ke slot baru, penanda drop, ruang mode edit.", sp(420f, 0.82f), 320, PreviewKind.Slide),
        token("bouncy", "Folder / stack mengundang drop", G_HOME, "Pantulan lincah saat ikon diseret ke atas folder atau stack.", sp(400f, 0.6f), 360, PreviewKind.Press),
        TargetDef(
            "lift", "Ukuran ikon terangkat", G_HOME,
            "Seberapa besar ikon membesar saat diangkat dari grid.",
            listOf(num("scale", "Scale angkat", "1.15 = 15% lebih besar.", 1.15f, 1f, 1.6f, Fmt.Mult)),
            PreviewKind.Press,
        ),
        token("fade", "Fade, scrim & blur overlay", G_HOME, "Latar gelap dan blur Home di balik folder, menu dan pencarian.", sp(400f, 1f), 300, PreviewKind.Fade),
        token("quick_fade", "Fade cepat (jiggle, halo)", G_HOME, "Fade pendek untuk jumlah jiggle dan halo merge.", Mat, 150, PreviewKind.Fade),

        // ---------------------------------------------------------------- FOLDER & LIBRARY
        token("expand", "Folder / Library membuka (expand)", G_FOLDER, "Permukaan tumbuh dari sumbernya: folder, kategori App Library, kembali ke Home.", sp(380f, 0.86f), 380, PreviewKind.Surface),
        token("folder", "Folder membuka (pop)", G_FOLDER, "Panel folder muncul dari tile dengan sedikit pantulan.", sp(330f, 0.72f), 380, PreviewKind.Surface),

        // ---------------------------------------------------------------- CONTROL CENTER
        token("cc_page", "CC: pindah halaman", G_CC, "Halaman Control Center menyetel setelah di-swipe.", sp(260f, 0.82f), 420, PreviewKind.Slide),
        token("cc_reveal", "CC: reveal panel", G_CC, "Panel dan backdrop Control Center muncul.", Mat, 140, PreviewKind.Fade),
        token("cc_incoming", "CC: konten masuk", G_CC, "Kartu / konten baru memudar masuk.", bz(0.4f, 0f, 0.2f, 1f), 320, PreviewKind.Fade),
        token("cc_backdrop", "CC: backdrop menutup", G_CC, "Backdrop gelap menghilang saat ditutup.", Curve.Linear, 70, PreviewKind.Fade),
        token("cc_blur", "CC: blur overlay", G_CC, "Blur di belakang overlay Control Center.", Mat, 240, PreviewKind.Fade),
        token("cc_tile_zoom", "CC: tile membesar (zoom)", G_CC, "Tile Control Center tumbuh jadi panel penuh.", sp(380f, 0.78f), 400, PreviewKind.Surface),
        token("cc_zoom_blur", "CC: blur saat tile zoom", G_CC, "Blur latar ketika tile membesar.", Mat, 220, PreviewKind.Fade),
        token("cc_toggle", "CC: tile ditekan", G_CC, "Skala tile Control Center saat ditekan.", sp(440f, 1f), 260, PreviewKind.Press),
        token("cc_stretch", "CC: slider meregang", G_CC, "Slider kecerahan / volume meregang lalu kembali.", sp(500f, 0.7f), 320, PreviewKind.Toggle),

        // ---------------------------------------------------------------- LOCK + UNLOCK
        TargetDef(
            "unlock_lock", "Layar kunci keluar", G_LOCK,
            "Jam dan isi layar kunci mengecil dan memudar saat PIN benar.",
            listOf(
                PropDef("exit", "Kurva keluar", "Waktu dan kurva layar kunci menghilang.", pm(Mat, 0f, 1f, 0, 120), 0f, 1f, Fmt.Plain),
                num("shrink", "Mengecil", "0.08 = isi layar kunci mengecil 8%.", 0.08f, 0f, 0.4f, Fmt.Percent),
            ),
            PreviewKind.Lock,
        ),
        TargetDef(
            "unlock_home", "Spring ikon setelah PIN", G_LOCK,
            "Semua ikon dan widget mulai besar dan mengecil ke tempatnya. Waktu bisa diatur, bentuk pantulan mengikuti rekaman referensi.",
            listOf(
                num("total", "Lama total", "Lama seluruh animasi Home.", 1.12f, 0.3f, 3f, Fmt.Sec),
                num("start_scale", "Ukuran awal", "Ikon mulai sebesar ini (6x = hampir satu layar).", 6f, 1.2f, 10f, Fmt.Mult),
                num("start_ease", "Awal lembut", "Lama gerak mulai dari diam sampai kecepatan penuh.", 0.24f, 0.01f, 0.8f, Fmt.Sec),
                num("blur", "Blur awal", "Blur ikon saat besar (dp).", 9f, 0f, 30f, Fmt.Dp),
            ),
            PreviewKind.Generic,
        ),
        TargetDef(
            "unlock_dock", "Dock naik (spring dock)", G_LOCK,
            "Dock naik dari bawah dengan spring teredam. Spring-nya kurva penuh.",
            listOf(
                PropDef("rise", "Spring dock", "Kekakuan dan redaman dock. 1 = sampai di tempat.", pm(sp(207.36f, 0.42f), 0f, 1f, 0), 0f, 1f, Fmt.Plain, role = Role.TranslateY),
                num("travel", "Jarak awal", "Dock mulai sejauh ini di bawah posisinya (persen tinggi layar).", 0.092f, 0f, 0.4f, Fmt.Percent),
                num("delay", "Mulai setelah", "Jeda sebelum dock bergerak.", 0.15f, 0f, 1f, Fmt.Sec),
                num("glass_fade", "Kaca dock muncul", "Lama kaca dock memudar masuk.", 0.2f, 0.02f, 1f, Fmt.Sec),
            ),
            PreviewKind.Dock,
        ),
        TargetDef(
            "unlock_dock_icons", "Ikon dock masuk", G_LOCK,
            "Ikon dock masuk satu per satu: membesar, memudar, naik sedikit.",
            listOf(
                PropDef("enter", "Kurva masuk", "Kurva tiap ikon dock (lama = durasi).", pm(bz(0.33f, 1f, 0.68f, 1f), 0f, 1f, 0, 380), 0f, 1f, Fmt.Plain, role = Role.Scale),
                num("scale_from", "Scale awal", "Ikon dock mulai dari ukuran ini.", 0.82f, 0.2f, 1.2f, Fmt.Mult),
                num("rise_dp", "Naik", "Jarak naik ikon dock (dp).", 10f, 0f, 60f, Fmt.Dp),
                num("stagger", "Selang antar ikon", "Jeda antar ikon dock.", 0.03f, 0f, 0.3f, Fmt.Sec),
            ),
            PreviewKind.Dock,
        ),

        // ---------------------------------------------------------------- SHEETS, ISLAND, SETTINGS
        token("sheet", "Sheet: galeri widget, editor stack", G_SURFACE, "Sheet bawah meluncur masuk dan keluar.", sp(400f, 0.9f), 380, PreviewKind.Slide),
        token("island", "Dynamic Island: bentuk", G_SURFACE, "Bentuk island membesar dan mengecil.", sp(260f, 0.72f), 420, PreviewKind.Surface),
        token("island_in", "Dynamic Island: isi masuk", G_SURFACE, "Isi baru mengurai blur saat bentuk tumbuh.", bz(0.2f, 0.9f, 0.25f, 1f), 280, PreviewKind.Fade),
        token("island_out", "Dynamic Island: isi keluar", G_SURFACE, "Isi lama memudar lebih dulu.", bz(0.4f, 0f, 0.2f, 1f), 120, PreviewKind.Fade),
        token("push", "Pindah halaman pengaturan", G_SURFACE, "Dorong dan tarik antar halaman.", Ios, 420, PreviewKind.Slide),

        // ---------------------------------------------------------------- CONTROLS
        token("control", "Switch & segmen", G_CONTROL, "Knob switch dan penanda segmen berpindah.", sp(500f, 0.75f), 300, PreviewKind.Toggle),
        token("gel", "Liquid glass (gel) di bawah jari", G_CONTROL, "Kaca bergoyang seperti gel saat disentuh.", sp(300f, 0.5f), 420, PreviewKind.Press),
    )
}
