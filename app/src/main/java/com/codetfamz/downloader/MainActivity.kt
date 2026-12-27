package com.codetfamz.downloader

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

val Bg = Color(0xFF0B1226)
val Panel = Color(0xFF111A33)
val Green = Color(0xFF2EE66B)
val Muted = Color(0xFF8B98B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    DownloaderScreen()
                }
            }
        }
    }
}

@Composable
fun DownloaderScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var page by remember { mutableStateOf("download") }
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

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        // Header
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 36.dp)) {
            Text(
                "codetfamz_",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Text(
                "// downloader v2.0",
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
        }

        // Isi halaman
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (page) {
                "download" -> {
                    Row {
                        Text(
                            "CodetFamz ",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp
                        )
                        Text(
                            "Downloader",
                            color = Green,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp
                        )
                    }
                    Text(
                        "// paste link, pilih resolusi, beres.",
                        color = Muted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    )

                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("https://...", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Green,
                            unfocusedBorderColor = Muted,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Green,
                            unfocusedLabelColor = Muted,
                            cursorColor = Green
                        )
                    )

                    OutlinedButton(
                        onClick = { url = clipboard.getText()?.text ?: "" },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Green)
                    ) { Text("> paste dari clipboard", fontFamily = FontFamily.Monospace) }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { download(false) },
                            enabled = ready && !busy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green,
                                contentColor = Color.Black
                            )
                        ) {
                            Text(
                                "Download Video",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { download(true) },
                            enabled = ready && !busy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Green)
                        ) { Text("Download MP3", fontFamily = FontFamily.Monospace) }
                    }

                    if (busy) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Green,
                            trackColor = Panel
                        )
                        if (progress > 0f) {
                            Text(
                                "Progress: ${progress.toInt()}%",
                                color = Green,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Text(status, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 13.sp)

                    TextButton(
                        enabled = ready && !busy,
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
                    ) {
                        Text(
                            "> update mesin download",
                            color = Muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }

                "history" -> {
                    PageTitle("History", "// link yang pernah lu pake.")
                    EmptyBox("Belum ada history.\nNanti kita bikin kesimpen otomatis di tahap 2.")
                }

                "video" -> {
                    PageTitle("Video Download", "// file di folder downloads, bisa diputar & dihapus.")
                    EmptyBox("Belum ada daftar file.\nNanti kita bikin di tahap 3.")
                }

                "donate" -> {
                    PageTitle(
                        "Donate",
                        "// tool ini gratis. kalau ngebantu, traktir kopi boleh banget."
                    )
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://saweria.co/codetfamz8")
                                )
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Green,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            "Donasi di Saweria",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Menu bawah
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Panel)
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            MenuItem("> download", page == "download") { page = "download" }
            MenuItem("> history", page == "history") { page = "history" }
            MenuItem("> video", page == "video") { page = "video" }
            MenuItem("> donate", page == "donate") { page = "donate" }
        }
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Text(
        title,
        color = Color.White,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp
    )
    Text(subtitle, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
}

@Composable
fun EmptyBox(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Muted, RoundedCornerShape(8.dp))
            .background(Panel, RoundedCornerShape(8.dp))
            .padding(16.dp)
    ) {
        Text(text, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
    }
}

@Composable
fun MenuItem(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (active) Green else Muted,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        fontSize = 12.sp,
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    )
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