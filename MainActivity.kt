package ir.hzare.video_compressor

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.MediaStore
import android.media.MediaMetadataRetriever
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

private val Green = Color(0xFF2E7D32)
private val Brown = Color(0xFF4E342E)
private val Paper = Color(0xFFF1F8E9)

class MainActivity : ComponentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Brown, background = Paper)) { CompressorApp(::compress, ::share) } } }
    private fun compress(uri: Uri, callback: (String?, String?) -> Unit) {
        executor.execute {
            var transformer: Transformer? = null
            try {
                val meta = MediaMetadataRetriever()
                meta.setDataSource(this, uri)
                val bitrate = meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 2_500_000
                val width = meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val height = meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                meta.release()
                val target = (bitrate * 0.5f).toInt().coerceIn(450_000, 4_000_000)
                val output = File(cacheDir, "compressed_${System.currentTimeMillis()}.mp4")
                val settings = VideoEncoderSettings.Builder().setBitrate(target).build()
                val factory = DefaultEncoderFactory.Builder(this).setRequestedVideoEncoderSettings(settings).build()
                val item = MediaItem.fromUri(uri)
                val edited = EditedMediaItem.Builder(item).apply {
                    if (height > 720) setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(720))))
                }.build()
                transformer = Transformer.Builder(this).setEncoderFactory(factory).addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        val publicUri = copyToMovies(output)
                        runOnUiThread { callback(publicUri?.toString() ?: output.absolutePath, null) }
                    }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        runOnUiThread { callback(null, exportException.localizedMessage ?: "خطا در فشرده‌سازی") }
                    }
                }).build()
                transformer.start(edited, output.absolutePath)
            } catch (e: Exception) { runOnUiThread { callback(null, e.localizedMessage ?: "خطای ناشناخته") } }
        }
    }
    private fun copyToMovies(file: File): Uri? = try {
        val values = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, file.name); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Videos") }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        uri
    } catch (_: Exception) { null }
    private fun share(path: String) {
        try {
            val uri = Uri.parse(path)
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(android.content.Intent.EXTRA_STREAM, uri); addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            startActivity(android.content.Intent.createChooser(intent, "اشتراک‌گذاری ویدیو"))
        } catch (_: Exception) { Toast.makeText(this, "فایل در حافظهٔ برنامه ذخیره شده است", Toast.LENGTH_LONG).show() }
    }
    override fun onDestroy() { executor.shutdown(); super.onDestroy() }
}

@Composable private fun CompressorApp(compress: (Uri, (String?, String?) -> Unit) -> Unit, share: (String) -> Unit) {
    var screen by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }; var size by remember { mutableStateOf(0L) }
    var busy by remember { mutableStateOf(false) }; var result by remember { mutableStateOf<String?>(null) }; var error by remember { mutableStateOf<String?>(null) }; var before by remember { mutableLongStateOf(0L) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { selected = uri; result = null; error = null
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(selected) { selected?.let { uri ->
        name = uri.lastPathSegment?.substringAfterLast('/') ?: "video"
        size = try { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L } catch (_: Exception) { 0L }; before = size
    } }
    Surface(color = Paper, modifier = Modifier.fillMaxSize()) {
        if (!screen) Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Movie, null, tint = Green, modifier = Modifier.size(92.dp))
            Text("مهندس حسین زارع", color = Brown, fontSize = 29.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 28.dp))
            Text("فشرده‌سازی آفلاین ویدیو", color = Brown, fontSize = 17.sp)
            Button(onClick = { screen = true }, modifier = Modifier.fillMaxWidth().padding(top = 36.dp), colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("ورود به برنامه", fontSize = 18.sp) }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("فشرده‌ساز ویدیو", fontSize = 25.sp, color = Brown, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(22.dp))
            Card(onClick = { picker.launch("video/*") }, modifier = Modifier.fillMaxWidth().height(205.dp), shape = RoundedCornerShape(24.dp), border = BorderStroke(2.dp, Green.copy(alpha = .45f)), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CloudUpload, null, tint = Green, modifier = Modifier.size(54.dp))
                    Text(if (selected == null) "برای انتخاب ویدیو لمس کنید" else name, color = Brown, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    if (selected != null) Text("حجم اصلی: ${formatMb(size)} MB", color = Green, modifier = Modifier.padding(top = 5.dp))
                }
            }
            Button(onClick = { val uri = selected; if (uri != null && !busy) { busy = true; error = null; result = null; compress(uri) { path, message -> busy = false; result = path; error = message } } }, enabled = selected != null && !busy, modifier = Modifier.fillMaxWidth().padding(top = 24.dp), colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("فشردن ویدیو", fontSize = 18.sp); if (busy) { Spacer(Modifier.width(12.dp)); CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) } }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp), color = Green)
            error?.let { Text("خطا: $it", color = Color.Red, modifier = Modifier.padding(top = 16.dp)) }
            result?.let { path ->
                val outputSize = remember(path) { if (path.startsWith("content://")) 0L else try { File(path).length() } catch (_: Exception) { 0L } }
                Text("فشرده‌سازی انجام شد", color = Green, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
                Text("حجم اولیه: ${formatMb(before)} MB   •   حجم جدید: ${if (outputSize > 0) formatMb(outputSize) else "در پوشهٔ Movies/Videos"} MB", color = Brown, textAlign = TextAlign.Center)
                Button(onClick = { share(path) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = Brown)) { Text("ذخیره / اشتراک‌گذاری ویدیو") }
            }
            Spacer(Modifier.height(18.dp)); Text("پردازش کاملاً روی دستگاه انجام می‌شود.", color = Brown.copy(alpha = .75f), fontSize = 13.sp)
        }
    }
}
private fun formatMb(bytes: Long): String = String.format(Locale.US, "%.2f", bytes / (1024.0 * 1024.0))
