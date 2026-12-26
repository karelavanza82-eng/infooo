package com.akira.island.island

internal class SiriGuide(val label: String, val alias: List<String>, val kind: String, val id: String, val en: String, val menu: String = "Notification Center")

internal val NOTIF_GUIDES = listOf(
    SiriGuide("Aktifkan Notification Center", listOf("aktifkan notif center", "enable notif center", "matikan notif center"), "s", "Menyalakan atau mematikan panel notifikasi Hiosly.", "Turns the Hiosly notification panel on or off."),
    SiriGuide("Tembus saat ditarik", listOf("tembus", "transparan notif", "see through notif"), "s", "Latar ikut terlihat saat panel ditarik.", "Shows what is behind while you pull the panel."),
    SiriGuide("Wallpaper Notification Center", listOf("wallpaper notif"), "b", "Pilih gambar latar khusus untuk Notification Center.", "Choose a background just for Notification Center."),
    SiriGuide("Pakai wallpaper Home lagi", listOf("wallpaper home notif"), "b", "Latar kembali sama dengan layar utama.", "Uses the home screen wallpaper again."),
    SiriGuide("Wallpaper tetap saat menutup", listOf("wallpaper tetap", "wallpaper still notif"), "s", "Wallpaper diam saat panel ditutup.", "The wallpaper stays still while closing."),
    SiriGuide("Posisi area geser (dari atas)", listOf("posisi area geser", "posisi geser notif", "swipe area position notif"), "g", "Mengatur di mana area tarik berada.", "Sets where the swipe area starts."),
    SiriGuide("Tinggi area geser", listOf("tinggi area geser", "tinggi geser notif", "swipe area height notif"), "g", "Mengatur seberapa besar area tarik.", "Sets how tall the swipe area is."),
    SiriGuide("Tampilkan garis bantu area", listOf("garis bantu", "guide line notif"), "s", "Menampilkan garis supaya area tarik kelihatan.", "Draws guides so you can see the swipe area."),
    SiriGuide("Tutup: wallpaper ikut naik", listOf("wallpaper ikut naik", "wallpaper naik"), "s", "Wallpaper ikut bergerak ke atas saat ditutup.", "The wallpaper moves up as the panel closes."),
    SiriGuide("Animasi pegas di Home", listOf("pegas", "spring notif", "bounce notif"), "s", "Layar utama ikut memantul.", "Adds a spring bounce to the home screen."),
    SiriGuide("Bisa dipakai di semua aplikasi", listOf("notif semua aplikasi", "notif all aplikasi"), "s", "Panel bisa ditarik dari aplikasi lain juga.", "Lets you pull the panel from any app."),
    SiriGuide("Aktif saat landscape", listOf("notif landscape"), "s", "Panel tetap bisa dipakai saat HP miring.", "Keeps the panel working in landscape."),
    SiriGuide("Tinggi strip", listOf("tinggi strip notif", "strip height notif"), "g", "Mengatur tebal strip tarik di aplikasi lain.", "Sets the height of the pull strip over apps."),
    SiriGuide("Tampilkan strip (merah tipis)", listOf("strip merah", "tampilkan strip notif", "red strip"), "s", "Menampilkan posisi strip dengan warna merah tipis.", "Shows the strip as a thin red line."),
    SiriGuide("Rasa tarikan", listOf("rasa tarikan notif", "gaya tarikan notif", "pull feel notif"), "c", "Pilih satu gaya gerakan yang paling enak.", "Pick the motion style you like."),
    SiriGuide("Kecepatan ikut jari", listOf("ikut jari", "follow finger notif"), "g", "Seberapa cepat panel mengikuti jarimu.", "How quickly the panel follows your finger."),
    SiriGuide("Jarak tarik supaya tetap terbuka", listOf("jarak tetap terbuka", "jarak tarik notif", "stay open notif"), "g", "Sejauh apa harus ditarik supaya tidak menutup lagi.", "How far to pull so it stays open."),
    SiriGuide("Kecepatan lempar (flick)", listOf("flick", "kecepatan lempar notif"), "g", "Seberapa cepat usapan agar langsung terbuka.", "How fast a flick must be to open it."),
    SiriGuide("Jarak sebelum tarikan mulai", listOf("jarak mulai notif", "sebelum tarikan mulai"), "g", "Jarak geser minimum sebelum panel bergerak.", "Minimum drag before the panel moves."),
    SiriGuide("Kecepatan animasi buka / tutup", listOf("animasi notif", "kecepatan notif", "animation speed notif"), "g", "Mengatur cepat lambatnya buka dan tutup.", "Sets how fast it opens and closes."),
    SiriGuide("Kembalikan setelan Notification Center", listOf("reset notif", "kembalikan notif", "default notif"), "b", "Semua setelan panel ini kembali ke awal.", "Puts all these settings back to default."),
)

internal val CC_GUIDES get() = listOf(
    SiriGuide("Aktifkan Control Center", listOf("aktifkan control center", "matikan control center"), "s", "Menyalakan atau mematikan panelnya.", "Turns the panel on or off.", "Control Center & Recent Apps"),
    SiriGuide("Volume Hoisly", listOf("volume hoisly"), "s", "Memakai tampilan volume Hiosly.", "Uses the Hiosly volume display.", "Control Center & Recent Apps"),
    SiriGuide("Tinggi area swipe", listOf("tinggi area control center", "tinggi swipe control center"), "g", "Ada di bagian Swipe Control Center.", "Under the Control Center swipe section.", "Control Center & Recent Apps"),
    SiriGuide("Lebar area swipe", listOf("lebar area control center", "lebar swipe control center"), "g", "Mengatur lebar area usap.", "Sets the width of the swipe area.", "Control Center & Recent Apps"),
    SiriGuide("Jarak area swipe dari bawah", listOf("jarak area swipe", "swipe dari bawah"), "g", "Menaikkan atau menurunkan area usap.", "Moves the swipe area up or down.", "Control Center & Recent Apps"),
    SiriGuide("Tampilkan area swipe", listOf("tampilkan area control center", "tampilkan area swipe"), "s", "Area usap jadi kelihatan.", "Makes the swipe area visible.", "Control Center & Recent Apps"),
    SiriGuide("Recent Apps bergaya iOS", listOf("recent apps ios", "aplikasi terbaru ios", "kartu bertumpuk"), "s", "Kartu aplikasi tampil bertumpuk.", "Shows recent apps as stacked cards.", "Control Center & Recent Apps"),
    SiriGuide("Tinggi area swipe", listOf("tinggi recent", "tinggi aplikasi terbaru"), "g", "Ada di bagian Swipe Recent Apps.", "Under the Recent Apps swipe section.", "Control Center & Recent Apps"),
    SiriGuide("Lebar area swipe", listOf("lebar recent", "lebar aplikasi terbaru"), "g", "Ada di bagian Swipe Recent Apps.", "Under the Recent Apps swipe section.", "Control Center & Recent Apps"),
    SiriGuide("Tampilkan area swipe", listOf("tampilkan area recent", "tampilkan area aplikasi terbaru"), "s", "Ada di bagian Swipe Recent Apps.", "Under the Recent Apps swipe section.", "Control Center & Recent Apps"),
    SiriGuide("Matikan swipe saat layar mendatar", listOf("swipe landscape", "swipe mendatar", "swipe game"), "s", "Mencegah panel kebuka saat main game.", "Stops accidental swipes while gaming.", "Control Center & Recent Apps"),
    SiriGuide("Jernih / Glass / Solid", listOf("jenis control center", "gaya control center", "kaca control center", "solid control center"), "c", "Pilih tampilan panel.", "Pick the panel style.", "Control Center & Recent Apps"),
    SiriGuide("Kekuatan blur", listOf("blur control center"), "g", "Mengatur seberapa buram latarnya.", "Sets how blurry the background is.", "Control Center & Recent Apps"),
    SiriGuide("Transparansi panel", listOf("transparan control center"), "g", "Mengatur seberapa tembus panelnya.", "Sets how see-through the panel is.", "Control Center & Recent Apps"),
    SiriGuide("Gelapkan latar", listOf("gelap control center", "gelap latar"), "g", "Mengatur gelapnya latar belakang.", "Sets how dark the background is.", "Control Center & Recent Apps"),
    SiriGuide("Otomatis / Biru / Hijau / Oranye", listOf("warna control center"), "c", "Pilih warna panel.", "Pick the panel color.", "Control Center & Recent Apps"),
    SiriGuide("Ukuran panel", listOf("ukuran control center", "ukuran panel"), "g", "Memperbesar atau memperkecil panel.", "Makes the panel bigger or smaller.", "Control Center & Recent Apps"),
    SiriGuide("Geser kiri / kanan", listOf("geser control center", "posisi control center"), "g", "Ada juga Geser atas / bawah.", "There is also an up/down slider.", "Control Center & Recent Apps"),
    SiriGuide("Bulat sudut panel", listOf("sudut control center", "bulat panel"), "g", "Mengatur lengkung sudut.", "Sets the corner rounding.", "Control Center & Recent Apps"),
)

internal val SETUP_GUIDES get() = listOf(
    SiriGuide("Aktifkan semua", listOf("izin control center", "aktifkan semua control center"), "b", "Memberi izin yang dibutuhkan panel.", "Grants the permissions the panel needs.", "Pusat Kontrol"),
    SiriGuide("Edit tombol", listOf("edit tombol", "atur tombol control center", "susun tombol"), "b", "Mengatur isi tombol panel.", "Arranges the panel buttons.", "Pusat Kontrol"),
    SiriGuide("Buka Pusat Kontrol", listOf("buka control center"), "b", "Mencoba panelnya langsung.", "Opens the panel to try it.", "Pusat Kontrol"),
)

internal val BAR_GUIDES get() = listOf(
    SiriGuide(siriText("Bilah status kustom", "Custom status bar"), listOf("aktifkan status bar", "matikan status bar", "status bar kustom"), "s", "Memakai status bar buatan Hiosly.", "Uses the Hiosly status bar.", "Status bar"),
    SiriGuide(siriText("Layanan aksesibilitas", "Accessibility service"), listOf("aksesibilitas status bar", "izin status bar"), "b", "Izin agar status bar bisa tampil.", "Permission needed to draw it.", "Status bar"),
    SiriGuide("Paksa tetap aktif", listOf("paksa status bar", "status bar mati sendiri"), "b", "Menjaga status bar tidak mati.", "Keeps the status bar running.", "Status bar"),
    SiriGuide(siriText("Otomatis", "Auto"), listOf("warna status bar"), "s", "Warna ikon menyesuaikan latar.", "Icon color follows the background.", "Status bar"),
    SiriGuide("Mode iOS Duo / Mode iOS Old", listOf("mode status bar", "ios duo", "ios old"), "c", "Pilih gaya status bar.", "Pick the status bar style.", "Status bar"),
    SiriGuide("Hide Status Bar", listOf("sembunyi status bar"), "b", "Atur di mana status bar disembunyikan.", "Choose where the status bar hides.", "Status bar"),
    SiriGuide(siriText("Sembunyikan ikon sistem", "Hide system icons"), listOf("sembunyi ikon sistem"), "s", "Ikon bawaan HP disembunyikan.", "Hides the phone's own icons.", "Status bar"),
    SiriGuide(siriText("Reset tampilan", "Reset look"), listOf("reset status bar"), "b", "Kembali ke tampilan awal.", "Restores the default look.", "Status bar"),
    SiriGuide(siriText("Desain sinyal", "Signal design"), listOf("sinyal status bar", "desain sinyal"), "c", "Pilih bentuk ikon sinyal.", "Pick the signal icon.", "Status bar"),
    SiriGuide(siriText("Desain lokasi", "Location design"), listOf("desain lokasi", "ikon lokasi"), "c", "Pilih bentuk ikon lokasi.", "Pick the location icon.", "Status bar"),
    SiriGuide(siriText("Desain alarm", "Alarm design"), listOf("desain alarm", "ikon alarm"), "c", "Pilih bentuk ikon alarm.", "Pick the alarm icon.", "Status bar"),
    SiriGuide(siriText("Desain headphone", "Headphone design"), listOf("desain headphone", "ikon headphone"), "c", "Pilih bentuk ikon headphone.", "Pick the headphone icon.", "Status bar"),
    SiriGuide(siriText("Desain bulan (Jangan Ganggu)", "Moon (Do Not Disturb) design"), listOf("ikon bulan", "jangan ganggu"), "c", "Pilih ikon mode Jangan Ganggu.", "Pick the Do Not Disturb icon.", "Status bar"),
    SiriGuide(siriText("Desain mode pesawat", "Airplane design"), listOf("ikon pesawat", "mode pesawat"), "c", "Pilih ikon mode pesawat.", "Pick the airplane icon.", "Status bar"),
    SiriGuide(siriText("Desain Wi-Fi", "Wi-Fi design"), listOf("desain wifi", "ikon wifi"), "c", "Pilih bentuk ikon Wi-Fi.", "Pick the Wi-Fi icon.", "Status bar"),
    SiriGuide(siriText("Desain baterai", "Battery design"), listOf("baterai status bar", "desain baterai", "ikon baterai"), "c", "Pilih bentuk baterai.", "Pick the battery icon.", "Status bar"),
    SiriGuide(siriText("Ketebalan jam", "Clock weight"), listOf("tebal jam"), "c", "Mengatur tebal tipis angka jam.", "Sets how bold the clock is.", "Status bar"),
    SiriGuide(siriText("Ukuran", "Size"), listOf("ukuran status bar"), "g", "Memperbesar atau memperkecil ikon.", "Makes icons bigger or smaller.", "Status bar"),
    SiriGuide(siriText("Jarak samping", "Side margin"), listOf("jarak samping status bar", "geser samping status bar"), "g", "Mengatur jarak dari tepi.", "Sets the distance from the edges.", "Status bar"),
    SiriGuide(siriText("Posisi vertikal", "Vertical position"), listOf("posisi status bar", "naik turun status bar"), "g", "Menaikkan atau menurunkan status bar.", "Moves the status bar up or down.", "Status bar"),
)
