package com.codetfamz.downloader

import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Thread {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
            } catch (e: Exception) { e.printStackTrace() }
        }.start()
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
    }
}

data class Item(
    val id: String = UUID.randomUUID().toString(),
    val url: String, val type: String, val quality: String,
    val progress: Float = 0f, val status: String = "lagi download"
)

val Bg = Brush.verticalGradient(listOf(Color(0xFF0A1931), Color(0xFF0F2544)))
val Card = Color(0xFF162C4B)
val Hijau = Color(0xFF3CFF00)
val Abu = Color(0xFFB4C5DF)

fun platform(url: String) = when {
    "tiktok" in url -> "TikTok"
    "instagram" in url -> "Instagram"
    "facebook" in url || "fb.watch" in url -> "Facebook"
    "youtu" in url -> "YouTube"
    else -> "Link"
}

@Composable
fun App() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var layar by remember { mutableStateOf("beranda") }
    var url by remember { mutableStateOf("") }
    var tipe by remember { mutableStateOf("video") }
    var kualitas by remember { mutableStateOf("1080p") }
    var pesan by remember { mutableStateOf("") }
    val downloads = remember { mutableStateListOf<Item>() }

    fun ubah(id: String, progress: Float, status: String) {
        val i = downloads.indexOfFirst { it.id == id }
        if (i != -1) downloads[i] = downloads[i].copy(progress = progress, status = status)
    }

    fun download() {
        val link = url.trim()
        if (!link.startsWith("http")) { pesan = "tempel link yang bener dulu bro"; return }
        val item = Item(url = link, type = tipe, quality = kualitas)
        downloads.add(0, item)
        layar = "riwayat"
        pesan = ""
        scope.launch(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                val folder = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "CodetFamz"
                )
                if (!folder.exists()) folder.mkdirs()
                val req = YoutubeDLRequest(link)
                req.addOption("-o", File(folder, "%(title)s.%(ext)s").absolutePath)
                req.addOption("--no-mtime")
                if (item.type == "audio") {
                    req.addOption("-x")
                    req.addOption("--audio-format", "mp3")
                    req.addOption("--audio-quality", if (item.quality == "320 kbps") "0" else "5")
                } else {
                    val h = item.quality.removeSuffix("p")
                    req.addOption("-f", "bv*[height<=$h]+ba/b[height<=$h]/b")
                    req.addOption("--merge-output-format", "mp4")
                }
                YoutubeDL.getInstance().execute(req, item.id) { progress, _, _ ->
                    scope.launch { ubah(item.id, progress / 100f, "lagi download") }
                }
                withContext(Dispatchers.Main) { ubah(item.id, 1f, "selesai") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { ubah(item.id, 0f, "gagal: ${e.message}") }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().padding(bottom = 64.dp)) {
            when (layar) {
                "beranda" -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).background(Color(0xFF041434), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text("C↓", color = Hijau, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("FAMZDL", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("tempel link, download", color = Abu, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    OutlinedTextField(
                        value = url, onValueChange = { url = it },
                        placeholder = { Text("tempel link di sini") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = {
                        val clip = clipboard.getText()?.text?.trim().orEmpty()
                        if (clip.isNotEmpty()) url = clip else pesan = "clipboard kosong bro"
                    }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("tempel") }

                    if (url.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(16.dp)) {
                            Text(platform(url), color = Hijau, fontWeight = FontWeight.Bold)
                            Text(url, color = Abu, fontSize = 12.sp, maxLines = 2)
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("video", "audio").forEach { t ->
                            Button(
                                onClick = { tipe = t; kualitas = if (t == "video") "1080p" else "320 kbps" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (tipe == t) Color(0xFF1D2E4D) else Card
                                )
                            ) { Text(if (t == "video") "VIDEO (MP4)" else "AUDIO (MP3)") }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val pilihan = if (tipe == "video")
                        listOf("2160p", "1080p", "720p", "480p", "360p")
                    else listOf("320 kbps", "192 kbps")
                    pilihan.chunked(2).forEach { baris ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            baris.forEach { q ->
                                Box(
                                    Modifier.weight(1f).background(
                                        if (kualitas == q) Color(0xFF1B2A4A) else Card,
                                        RoundedCornerShape(12.dp)
                                    ).clickable { kualitas = q }.padding(16.dp)
                                ) {
                                    Text(
                                        if (q == "2160p") "4K Ultra HD" else q,
                                        color = if (kualitas == q) Hijau else Color.White
                                    )
                                }
                            }
                            if (baris.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (pesan.isNotEmpty()) Text(pesan, color = Color(0xFFF87171))
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { download() },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF35A05A))
                    ) {
                        Text(
                            "download ${if (tipe == "video") "MP4" else "MP3"} ($kualitas)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                "riwayat" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Text("riwayat", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(16.dp))
                    if (downloads.isEmpty())
                        Text("belum ada yang didownload", color = Abu)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(downloads) { item ->
                            Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(16.dp)) {
                                Text("${platform(item.url)} • ${item.type} ${item.quality}",
                                    color = Color.White, fontWeight = FontWeight.Bold)
                                Text(item.url, color = Abu, fontSize = 12.sp, maxLines = 1)
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { item.progress },
                                    modifier = Modifier.fillMaxWidth(), color = Hijau
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("${(item.progress * 100).toInt()}% • ${item.status}",
                                    color = Abu, fontSize = 12.sp)
                            }
                        }
                    }
                }

                else -> Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(30.dp))
                    Box(
                        Modifier.size(110.dp).background(Color(0xFF041434), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("C↓", color = Hijau, fontSize = 40.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(16.dp))
                    Text("FAMZDL", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("versi 2.0", color = Abu)
                    Spacer(Modifier.height(24.dp))
                    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(16.dp)) {
                        Text("selesai didownload: ${downloads.count { it.status == "selesai" }} file", color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text("hasilnya kesimpen di folder Download/CodetFamz", color = Abu, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("bisa download dari YouTube, TikTok, Instagram, Facebook", color = Abu, fontSize = 13.sp)
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color(0xFF0E1729)).padding(vertical = 8.dp)
        ) {
            listOf("beranda", "riwayat", "tentang").forEach { nama ->
                TextButton(onClick = { layar = nama }, modifier = Modifier.weight(1f)) {
                    Text(nama, color = if (layar == nama) Hijau else Abu,
                        fontWeight = if (layar == nama) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}