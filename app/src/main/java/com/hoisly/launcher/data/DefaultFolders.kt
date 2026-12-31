package com.hoisly.launcher.data

/** Pengelompokan folder otomatis untuk halaman 2 pada pemasangan pertama. */
internal object DefaultFolders {
    private const val OTHER = "Lainnya"

    /** Kata kunci nama paket, diperiksa sebelum kategori dari Android (banyak aplikasi tidak mengisinya). */
    private val KEYWORDS: List<Pair<String, List<String>>> = listOf(
        "Game" to listOf("game", "mobile.legends", "freefire", "dts.freefire", "tencent.ig", "roblox", "supercell", "mojang", "miHoYo", "gameloft", "moonton"),
        "Media Sosial" to listOf("whatsapp", "telegram", "instagram", "facebook", "musically", "ugc.trill", "twitter", "discord", "snapchat", "jp.naver.line", "messenger", "threads", "pinterest", "reddit"),
        "Keuangan" to listOf("id.dana", "gojek.gopay", "ovo.id", "bank", "bca", "bri.", "bni", "mandiri", "seabank", "neobank", "wallet", "flip"),
        "Belanja" to listOf("shopee", "tokopedia", "lazada", "bukalapak", "blibli", "tiktokshop", "amazon.mShop", "alibaba"),
        "Hiburan" to listOf("youtube", "netflix", "spotify", "vidio", "iqiyi", "wetv", "disney", "music", "video", "radio", "podcast"),
        "Foto & Video" to listOf("camera", "gallery", "photo", "capcut", "lemon.lvoverseas", "picsart", "snapseed", "lightroom", "alightcreative", "kinemaster"),
        "Produktivitas" to listOf("docs", "office", "openai", "chatgpt", "anthropic", "notion", "drive", "zoom", "meetings", "classroom"),
        "Alat" to listOf("shizuku", "zarchiver", "filemanager", "file", "calculator", "cleaner", "vpn", "termux", "macrodroid", "canta", "settings"),
    )

    fun nameFor(packageName: String, category: Int): String {
        val pkg = packageName.lowercase()
        KEYWORDS.firstOrNull { (_, words) -> words.any { pkg.contains(it.lowercase()) } }?.let { return it.first }
        // Angka = ApplicationInfo.CATEGORY_*.
        return when (category) {
            0 -> "Game"
            1, 2 -> "Hiburan"
            3 -> "Foto & Video"
            4 -> "Media Sosial"
            5 -> "Berita"
            6 -> "Navigasi"
            7 -> "Produktivitas"
            else -> OTHER
        }
    }

    /** Folder berisi minimal dua aplikasi; kategori yang hanya punya satu digabung ke "Lainnya". */
    fun group(apps: List<AppInfo>): List<HomeItem> {
        val groups = apps.groupBy { nameFor(it.packageName, it.category) }
        val folders = groups.filter { it.key != OTHER && it.value.size >= 2 }
        val rest = groups.filterKeys { it !in folders }.values.flatten()
        val all = folders.entries.map { it.key to it.value } +
            if (rest.isEmpty()) emptyList() else listOf(OTHER to rest)
        return all.mapIndexed { i, (name, list) ->
            if (list.size == 1) AppItem(list[0].key)
            else FolderItem("folder-default-$i", name, list.map { it.key })
        }
    }
}
