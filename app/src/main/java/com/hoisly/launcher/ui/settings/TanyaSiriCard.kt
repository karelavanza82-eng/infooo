package com.hoisly.launcher.ui.settings

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.theme.Text
import java.util.Locale

/** Satu jawaban Siri. [keys]: tiap kelompok harus kena (salah satu katanya). */
private class SiriTopic(val keys: List<List<String>>, val answer: String, val route: SettingsRoute)

private val ICON = listOf("ikon", "icon")
private val TOPICS = listOf(
    SiriTopic(listOf(listOf("nama", "label", "tulisan"), listOf("sembunyi", "hide", "hilang", "matikan")),
        "Buka menu Ikon, lalu matikan \"Nama aplikasi\".", SettingsRoute.Icons),
    SiriTopic(listOf(listOf("nama"), listOf("ubah", "ganti")),
        "Buka \"Ubah nama aplikasi\", pilih aplikasinya, lalu ketik nama baru.", SettingsRoute.AppNames),
    SiriTopic(listOf(listOf("warna", "tint"), ICON),
        "Buka menu Ikon. Di bagian Tampilan pilih gaya ikon berwarna (tint), lalu atur \"Warna ikon\".", SettingsRoute.Icons),
    SiriTopic(listOf(listOf("ukuran", "besar", "kecil", "sudut", "bulat"), ICON),
        "Buka menu Ikon, lalu geser \"Ukuran ikon\" atau \"Pembulatan sudut\".", SettingsRoute.Icons),
    SiriTopic(listOf(listOf("ubah", "ganti", "custom"), ICON),
        "Buka \"Ubah ikon aplikasi\", pilih aplikasinya, lalu pilih ikon baru.", SettingsRoute.AppIcons),
    SiriTopic(listOf(listOf("control center", "pusat kontrol", "blur", "gelap")),
        "Buka \"Control Center & Recent Apps\". Di sana ada kekuatan blur, gelapkan latar, dan area swipe.", SettingsRoute.ControlCenter),
    SiriTopic(listOf(listOf("lockscreen", "lock screen", "layar kunci", "pin")),
        "Buka menu Lock Screen untuk wallpaper, jam, widget, dan PIN.", SettingsRoute.LockScreen),
    SiriTopic(listOf(listOf("notif")),
        "Buka menu Notification Center untuk mengatur panel notifikasi.", SettingsRoute.NotificationCenter),
    SiriTopic(listOf(listOf("status bar", "statusbar", "baterai", "sinyal")),
        "Buka menu status bar untuk ikon, baterai, dan sinyal.", SettingsRoute.StatusBar),
    SiriTopic(listOf(listOf("backup", "cadang", "pulihkan", "restore")),
        "Buka menu Backup untuk menyimpan atau memulihkan setelan.", SettingsRoute.Backup),
)

/** Kata yang tidak membantu pencarian. */
private val FILLER = setOf("cara", "gimana", "bagaimana", "caranya", "saya", "aku", "mau", "ingin", "dong", "nih", "yang", "di", "ke", "apa", "bisa", "tolong", "hiosly", "hoisly", "siri")

/** "Tanya Siri": menjawab offline soal setelan Hiosly, lewat ketikan atau suara. */
@Composable
internal fun TanyaSiriCard(indo: Boolean, entries: List<SettingsSearchEntry>, navigate: (SettingsRoute) -> Unit) {
    val context = LocalContext.current
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    var open by remember { mutableStateOf<(() -> Unit)?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context.applicationContext) {}
        tts = engine
        onDispose { engine.shutdown() }
    }

    fun ask(spoken: Boolean) {
        val q = question.lowercase(Locale.ROOT).trim()
        if (q.isEmpty()) return
        val topic = TOPICS.firstOrNull { t -> t.keys.all { group -> group.any { it in q } } }
        if (topic != null) {
            answer = topic.answer
            open = { navigate(topic.route) }
        } else {
            // Cadangan: cari di daftar menu pengaturan, ambil yang paling banyak cocok.
            val words = q.split(' ', '?', ',', '.').filter { it.length > 2 && it !in FILLER }
            val best = entries.map { e ->
                val hay = "${e.title} ${e.subtitle} ${e.keywords}".lowercase(Locale.ROOT)
                e to words.count { it in hay }
            }.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first
            answer = if (best != null) "Coba buka \"${best.title}\": ${best.subtitle}."
                else "Maaf, aku cuma bisa bantu soal setelan Hiosly. Coba tulis misalnya \"sembunyikan nama ikon\"."
            open = best?.onClick
        }
        if (spoken) {
            tts?.language = Locale("id", "ID")
            tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "siri")
        }
    }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && heard != null) {
            question = heard
            ask(spoken = true)
        }
    }

    Column(
        Modifier.fillMaxWidth().background(Color(0xFF5856D6), RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(if (indo) "Tanya Siri" else "Ask Siri", color = Color.White, fontSize = 18.sp)
        BasicTextField(
            value = question,
            onValueChange = { question = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { ask(spoken = false) }),
            modifier = Modifier.fillMaxWidth().background(Color(0x33FFFFFF), RoundedCornerShape(14.dp)).padding(12.dp),
            decorationBox = { field ->
                if (question.isEmpty()) Text("Cara sembunyikan nama ikon?", color = Color(0x99FFFFFF), fontSize = 15.sp)
                field()
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Tanya", color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable { ask(spoken = false) }.padding(8.dp))
            Text("Bicara", color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                // HP tanpa layanan suara: jangan sampai crash.
                runCatching { voice.launch(intent) }.onFailure { answer = "Input suara tidak tersedia di HP ini." }
            }.padding(8.dp))
        }
        if (answer.isNotEmpty()) {
            Text(answer, color = Color.White, fontSize = 14.sp)
            open?.let { go -> Text("Buka menunya", color = Color(0xFFD9D8FF), fontSize = 15.sp, modifier = Modifier.clickable { go() }.padding(vertical = 8.dp)) }
        }
    }
}
