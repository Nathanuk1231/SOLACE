package com.solace.music

import android.content.Context
import android.net.Uri
import android.os.PowerManager
import android.provider.DocumentsContract
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.*
import org.json.JSONArray

fun audioIn(c: Context, tree: Uri): List<Uri> {
    val out = mutableListOf<Uri>()
    fun walk(id: String) {
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        c.contentResolver.query(kids, arrayOf("document_id", "mime_type", "_display_name"), null, null, null)?.use {
            while (it.moveToNext()) {
                val child = it.getString(0)
                if (it.getString(1) == DocumentsContract.Document.MIME_TYPE_DIR) walk(child)
                else if (it.getString(2).substringAfterLast('.').lowercase() in listOf("mp3", "flac", "m4a"))
                    out.add(DocumentsContract.buildDocumentUriUsingTree(tree, child))
            }
        }
    }
    runCatching { walk(DocumentsContract.getTreeDocumentId(tree)) }
    return out
}

@Composable
fun Effects(kind: Int, color: Color) {
    val power = LocalContext.current.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (kind == 0 || power.isPowerSaveMode) return
    var time by remember { mutableStateOf(0L) }
    LaunchedEffect(kind) { while (true) withFrameMillis { time = it } }
    Canvas(Modifier.fillMaxSize()) {
        repeat(70) { i ->
            val x = (i * 0.618034f % 1f) * size.width
            val speed = when (kind) { 1 -> 0.05f; 2 -> 0.6f; else -> 0f }
            val y = (i * 137f % size.height + (time % 1_000_000) * speed) % size.height
            val c = color.copy(alpha = if (kind == 3) 0.2f + 0.4f * ((time / 40 + i * 13) % 50) / 50f else 0.35f)
            if (kind == 2) drawLine(c, Offset(x, y), Offset(x, y + 30f), 2f)
            else drawCircle(c, 2f + i % 3, Offset(x, y))
        }
    }
}

@Composable
fun Lyrics(track: Track, position: Long) {
    var lines by remember(track.uri) { mutableStateOf(listOf(-1L to "Searching…")) }
    LaunchedEffect(track.uri) {
        lines = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://lrclib.net/api/search?track_name=${Uri.encode(track.title)}&artist_name=${Uri.encode(track.artist)}"
                val hit = JSONArray(java.net.URL(url).readText()).getJSONObject(0)
                val synced = if (hit.isNull("syncedLyrics")) "" else hit.getString("syncedLyrics")
                Regex("""\[(\d+):(\d+\.\d+)]\s*(.*)""").findAll(synced).map {
                    val (m, s, text) = it.destructured
                    (m.toLong() * 60000 + (s.toFloat() * 1000).toLong()) to text
                }.toList().ifEmpty { listOf(-1L to hit.getString("plainLyrics")) }
            }.getOrDefault(listOf(-1L to "No lyrics available."))
        }
    }
    val now = lines.indexOfLast { it.first <= position }.coerceAtLeast(0)
    Column {
        for (i in now - 1..now + 2) lines.getOrNull(i)?.let {
            Text(it.second, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                color = if (i == now) MaterialTheme.colorScheme.primary else Color.Gray)
        }
    }
}

@Composable
fun Equaliser() {
    val eq = PlaybackService.eq ?: return Text("Play a song to use the equaliser.")
    val prefs = LocalContext.current.getSharedPreferences("solace", 0)
    Text("Equaliser")
    val range = eq.bandLevelRange
    repeat(eq.numberOfBands.toInt()) { i ->
        val band = i.toShort()
        var level by remember { mutableStateOf(eq.getBandLevel(band).toFloat()) }
        Text("${eq.getCenterFreq(band) / 1000} Hz   ${(level / 100).toInt()} dB")
        Slider(level, {
            level = it
            eq.setBandLevel(band, it.toInt().toShort())
            prefs.edit().putInt("eq$i", it.toInt()).apply()
        }, valueRange = range[0].toFloat()..range[1].toFloat())
    }
}
