package com.codetfamz.downloader

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) { DownloaderScreen() }
            }
        }
    }
}

@Composable
fun DownloaderScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Menyiapkan mesin download...") }
    var progress by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                ready = true
                status = "Siap. Paste link video, lalu pilih Video atau MP3."
            } catch (e: Exception) {
                status = "Mesin gagal disiapkan: ${e.message}"
            }
            busy = false
        }
    }

    fun download(audioOnly: Boolean) {
        if (url.isBlank()) {
            status = "Link-nya masih kosong bro."
            return
        }
        busy = true
        progress = 0f
        status = "Mulai download..."
        scope.launch(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "download")
                dir.deleteRecursively()
                dir.mkdirs()

                val request = YoutubeDLRequest(url.trim())
                request.addOption("--no-playlist")
                request.addOption("--restrict-filenames")
                request.addOption("-o", File(dir, "%(title).70s.%(ext)s").absolutePath)
                if (audioOnly) {
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                } else {
                    request.addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                    request.addOption("--merge-output-format", "mp4")
                }

                YoutubeDL.getInstance().execute(request, "download") { p, _, line ->
                    progress = p
                    if (line.isNotBlank()) status = line
                }

                val file = dir.listFiles()?.maxByOrNull { it.lastModified() }
                    ?: throw Exception("File hasil download tidak ditemukan")
                val saved = saveToDownloads(context, file)
                progress = 100f
                status = "Selesai. Tersimpan di $saved"
            } catch (e: Exception) {
                status = "Gagal: ${e.message}"
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("CodetFamz Downloader", style = MaterialTheme.typography.headlineMedium)
        Text("Download video atau audio dari link yang kamu punya hak untuk menyimpannya.")

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Link video") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false
        )

        OutlinedButton(
            onClick = { url = clipboard.getText()?.text ?: "" },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Paste dari Clipboard") }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { download(false) },
                enabled = ready && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("Download Video") }

            Button(
                onClick = { download(true) },
                enabled = ready && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("Download MP3") }
        }

        OutlinedButton(
            enabled = ready && !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                status = "Mengupdate mesin download..."
                scope.launch(Dispatchers.IO) {
                    status = try {
                        val result = YoutubeDL.getInstance()
                            .updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
                        "Update selesai: $result"
                    } catch (e: Exception) {
                        "Update gagal: ${e.message}"
                    }
                    busy = false
                }
            }
        ) { Text("Update Mesin Download") }

        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (progress > 0f) Text("Progress: ${progress.toInt()}%")
        }

        Text(status)
    }
}

fun saveToDownloads(context: Context, file: File): String {
    val mime = when (file.extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "mp4" -> "video/mp4"
        "m4a" -> "audio/mp4"
        "webm" -> "video/webm"
        else -> "application/octet-stream"
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/CodetFamz"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            values
        ) ?: throw Exception("Tidak bisa membuat file di Downloads")

        context.contentResolver.openOutputStream(uri)?.use { output ->
            file.inputStream().use { it.copyTo(output) }
        } ?: throw Exception("Tidak bisa menulis file")

        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        return "Download/CodetFamz/${file.name}"
    }

    val targetDir = File(
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
        "CodetFamz"
    )
    targetDir.mkdirs()
    val target = File(targetDir, file.name)
    file.copyTo(target, overwrite = true)
    return target.absolutePath
}