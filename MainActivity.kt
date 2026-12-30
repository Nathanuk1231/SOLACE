package com.solace.music

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

private val Ink = Color(0xFF090A0F)
private val Panel = Color(0xFF151721)
private val Panel2 = Color(0xFF1D2030)
private val Accent = Color(0xFFB69CFF)
private val Muted = Color(0xFF9A9CAD)
private val White = Color(0xFFF5F3FA)

data class AudioTrack(val uri: Uri, val title: String, val favourite: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SolaceApp() }
    }
}

@Composable
private fun SolaceApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tracks = remember { mutableStateListOf<AudioTrack>() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val player = remember { ExoPlayer.Builder(context).build() }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    val importAudio = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && column >= 0) cursor.getString(column) else null
            } ?: "Unknown track"
            if (tracks.none { it.uri == uri }) tracks.add(AudioTrack(uri, name))
        }
    }

    fun playTrack(index: Int) {
        if (index !in tracks.indices) return
        currentIndex = index
        player.setMediaItem(MediaItem.fromUri(tracks[index].uri))
        player.prepare()
        player.play()
        isPlaying = true
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF171426), Ink)))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SØLACE", color = White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text("YOUR MUSIC. YOUR SPACE.", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
                    }
                    Icon(Icons.Default.Headphones, contentDescription = null, tint = Accent, modifier = Modifier.size(28.dp))
                }

                when (selectedTab) {
                    0 -> HomeScreen(
                        trackCount = tracks.size,
                        onImport = { importAudio.launch(arrayOf("audio/*")) },
                        onOpenLibrary = { selectedTab = 1 }
                    )
                    1 -> LibraryScreen(
                        tracks = tracks,
                        query = query,
                        onQueryChange = { query = it },
                        onImport = { importAudio.launch(arrayOf("audio/*")) },
                        onPlay = { playTrack(it) },
                        onToggleFavourite = { index ->
                            tracks[index] = tracks[index].copy(favourite = !tracks[index].favourite)
                        }
                    )
                    else -> ConnectScreen()
                }

                if (currentIndex in tracks.indices) {
                    MiniPlayer(
                        track = tracks[currentIndex],
                        playing = isPlaying,
                        onPlayPause = {
                            if (player.isPlaying) {
                                player.pause()
                                isPlaying = false
                            } else {
                                player.play()
                                isPlaying = true
                            }
                        },
                        onPrevious = { if (currentIndex > 0) playTrack(currentIndex - 1) },
                        onNext = { if (currentIndex < tracks.lastIndex) playTrack(currentIndex + 1) }
                    )
                }

                NavigationBar(containerColor = Color(0xFF101119), contentColor = White) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, selectedTextColor = Accent, indicatorColor = Panel2)
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "Library") },
                        label = { Text("Library") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, selectedTextColor = Accent, indicatorColor = Panel2)
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Headphones, contentDescription = "Connect") },
                        label = { Text("Connect") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, selectedTextColor = Accent, indicatorColor = Panel2)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(trackCount: Int, onImport: () -> Unit, onOpenLibrary: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(8.dp))
        Text("GOOD MUSIC,\nNO DISTRACTIONS.", color = White, fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Everything starts with your library.", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(190.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF55477F), Color(0xFF24243C), Color(0xFF171923))), RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
                Text("YOUR SOUNDTRACK", color = Color(0xFFD9CEFF), fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Text("Make it yours.", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("$trackCount tracks in your library", color = Color(0xFFD0CCDD), fontSize = 12.sp)
            }
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0x55FFFFFF), modifier = Modifier.align(Alignment.CenterEnd).size(94.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onImport,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("  Import music", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenLibrary),
            color = Panel,
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = Accent)
                Text("  Open your library", color = White, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("MADE FOR YOUR MUSIC", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text("A calm home for the tracks you already own.", color = White, fontSize = 14.sp)
    }
}

@Composable
private fun LibraryScreen(
    tracks: List<AudioTrack>,
    query: String,
    onQueryChange: (String) -> Unit,
    onImport: () -> Unit,
    onPlay: (Int) -> Unit,
    onToggleFavourite: (Int) -> Unit
) {
    val filtered = tracks.withIndex().filter {
        it.value.title.contains(query, ignoreCase = true)
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("YOUR LIBRARY", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("${tracks.size} imported tracks", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search your music", color = Muted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Muted) },
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = onImport, colors = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = White)) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("  Add tracks")
        }
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = Muted, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Your library is waiting.", color = White, fontWeight = FontWeight.SemiBold)
                    Text("Import audio files to get started.", color = Muted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(filtered) { _, indexed ->
                    val originalIndex = indexed.index
                    val track = indexed.value
                    Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.clickable { onPlay(originalIndex) }.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(42.dp).background(Panel2, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = Accent)
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(track.title, color = White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("LOCAL AUDIO", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                            }
                            IconButton(onClick = { onToggleFavourite(originalIndex) }) {
                                Icon(Icons.Default.Favorite, contentDescription = "Favourite", tint = if (track.favourite) Accent else Muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectScreen() {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("CONNECT", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Your services, in one place.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        ProviderCard("Spotify", "Connection planned", "Official playback and account rules apply.")
        ProviderCard("SoundCloud", "Connection planned", "Only permitted API playback will be supported.")
        ProviderCard("YouTube Music", "Connection planned", "Catalogue access does not automatically grant audio-streaming rights.")
        Spacer(Modifier.height(12.dp))
        Text("These are roadmap placeholders, not active account connections yet.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun ProviderCard(name: String, status: String, detail: String) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(status, color = Accent, fontSize = 10.sp)
            }
            Spacer(Modifier.height(5.dp))
            Text(detail, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MiniPlayer(
    track: AudioTrack,
    playing: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Surface(color = Panel2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(Color(0xFF343047), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = Accent)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(track.title, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("NOW PLAYING", color = Muted, fontSize = 8.sp, letterSpacing = 1.sp)
            }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = White) }
            IconButton(onClick = onPlayPause) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (playing) "Pause" else "Play", tint = Accent)
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = White) }
        }
    }
}
