package com.akira.island.island

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Penjawab offline: hanya setelan Hoisly. Data ada di assets/hoisly_help.json. */
internal class HoislyBrain(context: Context, private val en: Boolean = false) {
    class Reply(val text: String, val target: String = "")
    private class Guide(val title: String, val keys: String, val steps: List<String>, val target: String, val more: String)

    private val data = JSONObject(context.assets.open(if (en) "hoisly_help_en.json" else "hoisly_help.json").bufferedReader().use { it.readText() })
    private fun JSONArray.strings() = List(length()) { getString(it) }
    private val guides = data.getJSONArray("g").let { a -> List(a.length()) { i -> a.getJSONObject(i).let {
        Guide(it.getString("t"), it.getString("k"), it.getJSONArray("s").strings(), it.getString("o"), it.getString("m"))
    } } }
    private val rows = data.getJSONArray("a").let { a -> List(a.length()) { i -> a.getJSONArray(i).let {
        val info = it.getString(4)
        it.getString(5) to Guide(it.getString(0), it.getString(1), it.getJSONArray(3).strings(), it.getString(2), if (info.isEmpty()) "" else "${if (en) "What it does: " else "Fungsinya: "}$info")
    } } }
    private var last: Guide? = null
    private var at = -1

    private val synonyms = mapOf("batre" to "baterai", "batere" to "baterai", "battery" to "baterai", "ikonnya" to "ikon", "icon" to "ikon",
        "notip" to "notifikasi", "wipi" to "wifi", "kontol" to "kontrol", "hidupin" to "aktifkan", "aktifin" to "aktifkan", "nyalain" to "aktifkan") +
        "gimana cara dong nya saya mau yang di ke dan untuk".split(" ").associateWith { "" }
    private val weak = setOf("ikon", "status", "bar", "aktifkan", "ubah", "ganti")

    private fun norm(s: String) = s.lowercase().replace("wi-fi", "wifi").split(Regex("[^a-z0-9]+"))
        .map { synonyms[it] ?: if (it.length > 5) it.removeSuffix("nya") else it }.filter { it.length > 1 }

    private fun find(q: String): Guide? {
        val words = norm(q)
        var best: Guide? = null
        var score = 0
        for (g in guides) {
            val keys = norm(g.keys)
            val n = words.filter { it in keys }.sumOf { if (it in weak) 1 else 3 }
            if (n > score || (n == score && n > 0 && best != null && keys.size < norm(best.keys).size)) { score = n; best = g }
        }
        if (score >= 3) return best
        var row: Guide? = null
        var top = 0
        for ((section, g) in rows) {
            val label = norm(g.title)
            val n = words.count { it in label }
            if (n == 0) continue
            val path = norm(g.keys + " " + section)
            val v = n * 1000 + words.count { it in path } * 900 - label.joinToString("").length
            if (v > top) { top = v; row = g }
        }
        val r = row ?: return if (score > 0) best else null
        return Guide("${r.title} (${r.keys})", r.keys, r.steps, r.target, r.more)
    }

    private fun t(id: String, english: String) = if (en) english else id

    private fun tip(s: String) = when {
        ("Buka aplikasi" in s || "Settings app" in s) -> t("Cari ikon Hoisly di layar utama atau App Library lalu ketuk. Tab ada di deretan paling bawah layar.", "Find the Hoisly icon on the home screen or App Library. Tabs are at the very bottom.")
        ("Ketuk menu" in s || "menu." in s) -> t("Menu itu berupa satu baris dengan tanda panah di kanan. Kalau belum kelihatan, usap layar ke atas.", "A menu is a row with an arrow on the right. Swipe up if you can't see it.")
        ("Gulir" in s || "Scroll" in s) -> t("Usap dari bawah ke atas pelan-pelan sambil membaca judul tiap baris.", "Swipe up slowly and read each row title.")
        ("saklar" in s || "switch" in s) -> t("Saklar adalah tombol lonjong di ujung kanan baris. Ketuk sekali saja.", "The switch is the oval button at the right end. Tap once.")
        ("penggeser" in s || "slider" in s) -> t("Penggeser adalah garis dengan bulatan. Tahan bulatannya, jangan diketuk cepat.", "A slider is a line with a knob. Hold and drag the knob.")
        else -> t("Lakukan pelan-pelan, lalu lihat apa yang berubah di layar.", "Go slowly and watch what changes.")
    }

    private fun step(g: Guide) = Reply("${t("Langkah ", "Step ")}${at + 1} ${t("dari", "of")} ${g.steps.size}\n\n${g.steps[at]}\n\n" +
        if (at + 1 < g.steps.size) "${t("Kalau sudah, balas ", "When done, reply ")}\"lanjut\". ${t("Kalau bingung, balas ", "If stuck, reply ")}\"bingung\"." else "${t("Itu langkah terakhir. Ada setelan lain?", "That was the last step. Anything else?")}", g.target)

    private fun list(steps: List<String>) = steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")

    fun answer(q: String): Reply {
        val low = q.lowercase().trim()
        last?.let { g ->
            if (Regex("^(pandu|mulai|guide)").containsMatchIn(low)) { at = 0; return step(g) }
            if (at >= 0 && Regex("^(lanjut|sudah|udah|oke|ok|next|done)\\b").containsMatchIn(low)) { at = minOf(at + 1, g.steps.lastIndex); return step(g) }
            if (at >= 0 && Regex("bingung|mana|gak|ga |tidak|belum|confus|stuck|where|not ").containsMatchIn(low))
                return Reply("${t("Tidak apa-apa. Di langkah ", "That's fine. At step ")}${at + 1}: ${g.steps[at]}\n\n${tip(g.steps[at])}\n\n${t("Kalau sudah, balas ", "When done, reply ")}\"lanjut\".", g.target)
        }
        val hit = find(q)
        val confused = Regex("bingung|mana|gak ngerti|ga ngerti|tidak paham|ga paham|belum|gagal|ga bisa|gak bisa|tidak bisa|maksud|confus|stuck|where").containsMatchIn(low)
        val prev = last
        if (confused && prev != null && (hit == null || hit.title == prev.title)) return Reply(
            "${t("Tenang, saya jelaskan pelan-pelan soal ", "No worries, let me go slowly through ")}${prev.title}.\n\n${list(prev.steps)}\n\n${prev.more.ifEmpty { "${t("Ikuti satu langkah dulu, jangan diloncati.", "Take one step at a time.")}" }}\n\n${t("Kamu berhenti di langkah nomor berapa? Balas angkanya saja.", "Which step number did you stop at? Just reply with the number.")}", prev.target)
        val num = Regex("^(?:langkah |nomor |no )?(\\d)$").find(low)?.groupValues?.get(1)?.toInt()
        if (num != null && prev != null && num in 1..prev.steps.size) return Reply(
            "${t("Langkah ", "Step ")}$num: ${prev.steps[num - 1]}\n\n${prev.more}\n\n${t("Apa yang kamu lihat di layar?", "What do you see on the screen?")}", prev.target)
        if (hit != null) {
            last = hit
            at = -1
            return Reply("${t("Ini cara mengatur ", "Here is how to set up ")}${hit.title}:\n\n${list(hit.steps)}\n\n${if (hit.more.isEmpty()) "" else hit.more + "\n\n"}${t("Mau saya pandu satu per satu? Balas ", "Want me to guide you step by step? Reply ")}\"pandu\".", hit.target)
        }
        if (Regex("makasih|terima kasih|sip|mantap|thank").containsMatchIn(low)) return Reply("${t("Sama-sama. Ada setelan lain yang mau diatur?", "You're welcome. Any other setting?")}")
        if (confused || Regex("hoisly|hiosly|setel|seting|setting|atur|ubah|ganti|aktif|ikon|icon|halo|hai|bantu|hello|help|change|icon|turn on").containsMatchIn(low))
            return Reply("${t("Siap saya bantu. Bagian mana yang mau diatur?", "Sure. Which part do you want to set up?")}\n\n• ${t("Status Bar (ikon baterai, Wi-Fi, sinyal)", "Status Bar (battery, Wi-Fi, signal icons)")}\n• ${t("Pusat Kontrol", "Control Center")}\n• Dynamic Island\n• Lock Screen\n• Notification Center\n\n${t("Contoh: ", "Example: ")}\"${t("ganti ikon batre", "change battery icon")}\".")
        return Reply("${t("Maaf, itu di luar setelan Hoisly. Saya hanya bisa membantu mengatur Hoisly.", "Sorry, that is outside Hoisly settings. I can only help with Hoisly.")}")
    }
}
