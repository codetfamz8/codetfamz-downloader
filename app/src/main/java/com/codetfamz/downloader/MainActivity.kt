package com.codetfamz.downloader

import android.content.ContentUris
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
val Muted = Color(0xFF8A94AD)

data class HistoryItem(val url: String, val fileName: String)
data class DownloadedFile(val uri: Uri, val name: String, val size: Long, val mime: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) { DownloaderScreen() }
            }
        }
    }
}

@Composable
fun DownloaderScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("codetfamz", Context.MODE_PRIVATE) }

    var page by remember { mutableStateOf("download") }
    var url by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("Terbaik") }
    var status by remember { mutableStateOf("Menyiapkan mesin download...") }
    var progress by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    var history by remember { mutableStateOf(loadHistory(prefs)) }
    var files by remember { mutableStateOf<List<DownloadedFile>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                ready = true
                status = "Siap. Paste link, pilih resolusi, beres."
            } catch (e: Exception) {
                status = "Mesin gagal disiapkan: ${e.message}"
            }
            busy = false
        }
    }

    LaunchedEffect(page, refresh) {
        if (page == "video") {
            files = withContext(Dispatchers.IO) { loadDownloadedFiles(context) }
        }
    }

    fun download() {
        if (url.isBlank()) {
            status = "Link-nya masih kosong bro."
            return
        }
        val link = url.trim()
        busy = true
        progress = 0f
        status = "Mulai download..."
        scope.launch(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "download")
                dir.deleteRecursively()
                dir.mkdirs()

                val request = YoutubeDLRequest(link)
                request.addOption("--no-playlist")
                request.addOption("--restrict-filenames")
                request.addOption("-o", File(dir, "%(title).70s.%(ext)s").absolutePath)

                if (format == "MP3") {
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                } else {
                    val height = when (format) {
                        "1080p" -> "[height<=1080]"
                        "720p" -> "[height<=720]"
                        "480p" -> "[height<=480]"
                        "360p" -> "[height<=360]"
                        else -> ""
                    }
                    request.addOption(
                        "-f",
                        "bestvideo$height[ext=mp4]+bestaudio[ext=m4a]/best$height[ext=mp4]/best$height/best"
                    )
                    request.addOption("--merge-output-format", "mp4")
                }

                YoutubeDL.getInstance().execute(request, "download") { p, _, line ->
                    progress = p
                    if (line.isNotBlank()) status = line
                }

                val file = dir.listFiles()?.maxByOrNull { it.lastModified() }
                    ?: throw Exception("File hasil download tidak ditemukan")
                val saved = saveToDownloads(context, file)

                val newHistory = (listOf(HistoryItem(link, file.name)) + history).take(50)
                history = newHistory
                saveHistory(prefs, newHistory)
                refresh++

                progress = 100f
                status = "Selesai. Tersimpan di $saved"
            } catch (e: Exception) {
                status = "Gagal: ${e.message}"
            }
            busy = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                "codetfamz_",
                color = Green,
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

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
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
                            fontSize = 28.sp
                        )
                        Text(
                            "Downloader",
                            color = Green,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp
                        )
                    }
                    Text(
                        "// paste link, pilih resolusi, beres.",
                        color = Muted,
                        fontFamily = FontFamily.Monospace
                    )

                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Link video") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Green,
                            unfocusedBorderColor = Muted,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Green,
                            focusedLabelColor = Green,
                            unfocusedLabelColor = Muted
                        )
                    )

                    OutlinedButton(
                        onClick = { url = clipboard.getText()?.text ?: "" },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Paste dari Clipboard",
                            color = Green,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Text(
                        "> resolusi / format",
                        color = Green,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )

                    listOf("Terbaik", "1080p", "720p", "480p", "360p", "MP3")
                        .chunked(3)
                        .forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowItems.forEach { item ->
                                    val selected = format == item
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                if (selected) Green else Panel,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) Green else Muted,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { format = item }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            item,
                                            color = if (selected) Color.Black else Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                    Button(
                        onClick = { download() },
                        enabled = ready && !busy,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Green,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            if (format == "MP3") "Download MP3" else "Download $format",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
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

                    Text(status, color = Color.White, fontFamily = FontFamily.Monospace)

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
                    ) {
                        Text(
                            "Update Mesin Download",
                            color = Muted,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                "history" -> {
                    Text(
                        "> history",
                        color = Green,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                    if (history.isEmpty()) {
                        Text(
                            "// belum ada history. Download dulu bro.",
                            color = Muted,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        history.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(10.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    item.fileName,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    item.url,
                                    color = Muted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                                Button(
                                    onClick = {
                                        url = item.url
                                        page = "download"
                                        status = "Link dari history siap. Pilih resolusi, terus Download."
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Green,
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Text("Download Lagi", fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                history = emptyList()
                                saveHistory(prefs, emptyList())
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Hapus Semua History",
                                color = Color.Red,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                "video" -> {
                    Text(
                        "> video download",
                        color = Green,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                    if (files.isEmpty()) {
                        Text(
                            "// belum ada file. Hasil download muncul di sini.",
                            color = Muted,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        files.forEach { file ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(10.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    file.name,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "%.1f MB".format(file.size / 1024.0 / 1024.0),
                                    color = Muted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(
                                                    file.uri,
                                                    file.mime.ifBlank { "/" }
                                                )
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Green,
                                            contentColor = Color.Black
                                        )
                                    ) { Text("▶ Putar", fontFamily = FontFamily.Monospace) }

                                    OutlinedButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                context.contentResolver.delete(file.uri, null, null)
                                                refresh++
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            "Hapus",
                                            color = Color.Red,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "donate" -> {
                    Text(
                        "> donate",
                        color = Green,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                    Text(
                        "// aplikasi ini gratis. Kalau ngebantu, traktir kopi lewat Saweria ya.",
                        color = Muted,
                        fontFamily = FontFamily.Monospace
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
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Green,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            "Donate via Saweria",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "saweria.co/codetfamz8",
                        color = Muted,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(Panel).padding(vertical = 10.dp)
        ) {
            listOf(
                "download" to "> download",
                "history" to "> history",
                "video" to "> video",
                "donate" to "> donate"
            ).forEach { (key, label) ->
                Box(
                    modifier = Modifier.weight(1f).clickable { page = key }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (page == key) Green else Muted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (page == key) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

fun loadHistory(prefs: android.content.SharedPreferences): List<HistoryItem> {
    val raw = prefs.getString("history", "") ?: ""
    if (raw.isBlank()) return emptyList()
    return raw.lines().mapNotNull { line ->
        val parts = line.split("\t")
        if (parts.size >= 2) HistoryItem(parts[0], parts[1]) else null
    }
}

fun saveHistory(prefs: android.content.SharedPreferences, history: List<HistoryItem>) {
    prefs.edit()
        .putString("history", history.joinToString("\n") { "${it.url}\t${it.fileName}" })
        .apply()
}

fun loadDownloadedFiles(context: Context): List<DownloadedFile> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
    val result = mutableListOf<DownloadedFile>()
    val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val projection = arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.MIME_TYPE
    )
    context.contentResolver.query(
        collection,
        projection,
        "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
        arrayOf("%CodetFamz%"),
        "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        while (cursor.moveToNext()) {
            result.add(
                DownloadedFile(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol)),
                    name = cursor.getString(nameCol) ?: "file",
                    size = cursor.getLong(sizeCol),
                    mime = cursor.getString(mimeCol) ?: ""
                )
            )
        }
    }
    return result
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