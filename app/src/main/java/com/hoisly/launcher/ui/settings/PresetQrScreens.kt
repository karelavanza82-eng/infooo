package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.shape.iosCorner
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.hoisly.launcher.data.HomeSetupStore
import com.hoisly.launcher.data.PresetShare
import com.hoisly.launcher.data.QrCodec
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

private val Backdrop = Color(0xFF0B0D14)

@Composable
private fun PillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).glass(CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

// =====================================================================================================================
// Share: animated QR (camera scan) + one image sheet (scan from image)
// =====================================================================================================================

@Composable
fun PresetQrShareDialog(vm: SettingsViewModel, setup: HomeSetupStore.Setup, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    val built by produceState<PresetShare.Built?>(null, setup.id) {
        value = null
        value = vm.buildPresetShare(setup)
    }
    var index by remember { mutableIntStateOf(0) }
    val frames = built?.frames.orEmpty()
    val media by produceState<com.hoisly.launcher.data.PresetMedia.Packed?>(null, setup.id) { value = vm.buildPresetMedia(setup) }
    LaunchedEffect(frames) {
        index = 0
        while (frames.size > 1) { delay(850); index = (index + 1) % frames.size }
    }
    val qr by produceState<Bitmap?>(null, frames, index) {
        value = frames.getOrNull(index)?.let { withContext(Dispatchers.Default) { QrCodec.render(it, 720) } }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        Column(
            Modifier.fillMaxSize().background(Backdrop).statusBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Bagikan \"${setup.name}\"", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Simpan atau kirim gambar untuk membagikan preset lengkap. Widget foto dikirim kosong, dan gambar lain yang berwajah manusia tidak ikut. Scan kamera hanya membawa tata letak dan gaya tampilan.",
                color = SettingsStyle.SecondaryText, fontSize = 13.sp, textAlign = TextAlign.Center,
            )
            Box(Modifier.size(300.dp).clip(iosCorner(20.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                val bmp = qr
                if (bmp != null) Image(bmp.asImageBitmap(), "QR preset", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else if (built?.tooBig == true) Text("QR tidak dapat dibuat", color = Color.DarkGray, fontSize = 14.sp)
                else com.hoisly.launcher.ui.theme.IosSpinner(Color.Black)
            }
            if (frames.isNotEmpty()) {
                Text("QR ${index + 1} dari ${frames.size}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            if (built?.tooBig == true) Text("Preset terlalu besar untuk dibagikan melalui QR. Kurangi jumlah halaman atau item Home.", color = SettingsStyle.Destructive, fontSize = 12.sp, textAlign = TextAlign.Center)
            note?.let { Text(it, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center) }
            if (media == null) Text("Menyiapkan gambar preset...", color = Color.White, fontSize = 13.sp)
            media?.takeIf { it.skipped > 0 }?.let { Text("${it.skipped} gambar tidak ikut (ada wajah atau gagal diperiksa).", color = Color.White, fontSize = 13.sp) }
            if (frames.isNotEmpty() && media != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Simpan gambar", Modifier.weight(1f)) {
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) { saveSheet(context, frames, setup.name, media?.bytes) }
                        note = if (uri != null) "Tersimpan di Galeri (Pictures/Hoisly)." else "Gagal menyimpan gambar."
                    }
                }
                PillButton("Kirim gambar", Modifier.weight(1f)) {
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) { saveSheet(context, frames, setup.name, media?.bytes) }
                        if (uri == null) { note = "Gagal membuat gambar."; return@launch }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Kirim preset Hoisly").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onSuccess { note = "Wajib kirim sebagai File/Dokumen. Kalau dikirim sebagai foto, isi lengkapnya hilang." }
                            .onFailure { note = "Gagal membuka menu berbagi." }
                    }
                }
            }
            PillButton("Tutup", Modifier.fillMaxWidth(), onClose)
        }
    }
}

private fun saveSheet(context: Context, frames: List<String>, title: String, media: ByteArray?): Uri? = runCatching {
    val sheet = QrCodec.sheet(frames, title)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Hoisly-preset-${title.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').take(24)}-${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Hoisly")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
    try {
        val output = resolver.openOutputStream(uri) ?: error("Tidak bisa membuka file gambar")
        output.use {
            check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) { "Gagal mengodekan gambar QR" }
            media?.let { zip -> it.write(com.hoisly.launcher.data.PresetMedia.trailer(zip)) }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        uri
    } catch (error: Throwable) {
        resolver.delete(uri, null, null)
        throw error
    } finally {
        sheet.recycle()
    }
}.getOrNull()

// =====================================================================================================================
// Scan: live camera or image(s) from the gallery
// =====================================================================================================================

@Composable
fun PresetQrScanDialog(onResult: (PresetShare.Shared) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val assembler = remember { PresetShare.Assembler() }
    var received by remember { mutableIntStateOf(0) }
    var expected by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf<ByteArray?>(null) }
    var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }

    fun feed(texts: List<String>) {
        if (done) return
        var changed = false
        texts.mapNotNull { PresetShare.parseFrame(it) }.forEach { if (assembler.add(it)) changed = true }
        if (!changed) return
        received = assembler.received; expected = assembler.expected
        if (assembler.isComplete) {
            val shared = assembler.result()?.also { it.media = attached }
            if (shared == null) { status = "QR terbaca tapi isinya rusak. Coba scan ulang."; assembler.reset(); received = 0; expected = 0 }
            else { done = true; onResult(shared) }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            status = "Membaca gambar..."
            val texts = withContext(Dispatchers.IO) {
                uris.flatMap { uri ->
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { data ->
                            com.hoisly.launcher.data.PresetMedia.read(data)?.let { attached = it }
                            BitmapFactory.decodeByteArray(data, 0, data.size)
                        }?.let { bmp ->
                            QrCodec.decodeBitmap(bmp).also { bmp.recycle() }
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                }
            }
            if (texts.isEmpty()) status = "Tidak ada QR Hoisly di gambar itu."
            else {
                feed(texts)
                if (!done) status = if (expected > 0) "Terbaca $received dari $expected QR. Pilih gambar lain yang berisi sisanya." else "Tidak ada QR Hoisly di gambar itu."
            }
        }
    }
    LaunchedEffect(Unit) { if (!hasCamera) permission.launch(Manifest.permission.CAMERA) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        Column(Modifier.fillMaxSize().background(Backdrop).statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Scan QR preset", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.fillMaxWidth().weight(1f).clip(iosCorner(24.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                if (hasCamera) {
                    CameraPreview(lifecycleOwner, context) { text -> feed(listOf(text)) }
                } else {
                    Text("Izin kamera belum diberikan. Kamu tetap bisa scan dari gambar.", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                }
            }
            val progress = if (expected > 0) "Terbaca $received dari $expected QR" else "Arahkan kamera ke QR preset Hoisly"
            Text(status ?: progress, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (status != null && expected > 0) Text(progress, color = SettingsStyle.SecondaryText, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (!hasCamera) PillButton("Aktifkan kamera", Modifier.fillMaxWidth()) { permission.launch(Manifest.permission.CAMERA) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Scan dari gambar", Modifier.weight(1f)) { pickImages.launch("image/*") }
                PillButton("Tutup", Modifier.weight(1f), onClose)
            }
        }
    }
}

@Composable
private fun CameraPreview(lifecycleOwner: androidx.lifecycle.LifecycleOwner, context: Context, onText: (String) -> Unit) {
    val executor = remember { Executors.newSingleThreadExecutor() }
    val main = remember { ContextCompat.getMainExecutor(context) }
    val latest = androidx.compose.runtime.rememberUpdatedState(onText)
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            runCatching {
                val p = future.get(); provider = p
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis.setAnalyzer(executor) { image ->
                    try {
                        val plane = image.planes[0]
                        val buffer = plane.buffer
                        val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
                        QrCodec.decodeLuma(bytes, plane.rowStride, image.width, image.height)?.let { text -> main.execute { latest.value(text) } }
                    } finally { image.close() }
                }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, main)
        onDispose { runCatching { provider?.unbindAll() }; executor.shutdown() }
    }
    AndroidView({ previewView }, Modifier.fillMaxSize())
}
