package com.solace.music

import android.content.ComponentName
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.*

private val accents = listOf(0xFFB69CFF, 0xFF5AA9FF, 0xFFFF6B7A, 0xFF4FD8A0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Solace() }
    }
}

@Composable
private fun Solace() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("solace", 0) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
    var black by remember { mutableStateOf(prefs.getBoolean("black", false)) }
    var accent by remember { mutableStateOf(prefs.getInt("accent", 0)) }
    var vinyl by remember { mutableStateOf(prefs.getBoolean("vinyl", true)) }
    var effect by remember { mutableStateOf(prefs.getInt("effect", 0)) }
    var lyrics by rememberSaveable { mutableStateOf(false) }
    var lists by remember { mutableStateOf(loadLists(context)) }
    var queue by rememberSaveable { mutableStateOf(false) }
    var tracks by remember { mutableStateOf(loadTracks(context)) }
    var player by remember { mutableStateOf<MediaController?>(null) }
    var current by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var full by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val greeting = rememberSaveable { listOf("Welcome back", "Good to see you", "Press play", "What are we hearing?").random() }

    DisposableEffect(Unit) {
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        future.addListener({ if (!future.isCancelled) player = future.get() }, ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(future) }
    }
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        if (p.mediaItemCount == 0 && tracks.isNotEmpty()) {
            val i = tracks.indexOfFirst { it.uri == prefs.getString("last", null) }
            p.setMediaItems(tracks.map { it.item() }, maxOf(i, 0), if (i < 0) 0 else prefs.getLong("pos", 0))
            p.prepare()
        }
        while (true) {
            current = p.currentMediaItem?.mediaId
            playing = p.isPlaying
            position = p.currentPosition
            duration = p.duration.coerceAtLeast(0)
            current?.let { prefs.edit().putString("last", it).putLong("pos", position).apply() }
            delay(500)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            val added = withContext(Dispatchers.IO) { uris.filter { u -> tracks.none { it.uri == u.toString() } }.map { readTrack(context, it) } }
            tracks = tracks + added
            saveTracks(context, tracks)
            player?.addMediaItems(added.map { it.item() })
            player?.prepare()
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch {
            context.contentResolver.takePersistableUriPermission(tree, 1)
            val added = withContext(Dispatchers.IO) { audioIn(context, tree).filter { u -> tracks.none { it.uri == u.toString() } }.map { readTrack(context, it) } }
            tracks = tracks + added
            saveTracks(context, tracks)
            player?.addMediaItems(added.map { it.item() })
            player?.prepare()
        }
    }
    fun play(list: List<Track>, i: Int) {
        player?.run { setMediaItems(list.map { it.item() }, i, 0); prepare(); play() }
    }
    fun favourite(uri: String) {
        tracks = tracks.map { if (it.uri == uri) it.copy(fav = !it.fav) else it }
        saveTracks(context, tracks)
    }

    fun changeLists(new: Map<String, List<String>>) { lists = new; saveLists(context, new) }

    val main = Color(accents[accent])
    val base = if (dark) darkColorScheme(primary = main) else lightColorScheme(primary = main, onPrimary = Color.Black)
    val scheme = if (dark && black) base.copy(background = Color.Black) else base
    MaterialTheme(colorScheme = scheme) {
        Surface(Modifier.fillMaxSize(), color = scheme.background) {
            Effects(effect, main)
            Column(Modifier.safeDrawingPadding()) {
                val now = tracks.find { it.uri == current }
                if (queue) {
                    BackHandler { queue = false }
                    QueueScreen(player, current) { queue = false }
                } else if (full && now != null) {
                    BackHandler { full = false }
                    IconButton({ full = false }) { Icon(Icons.Default.ArrowBack, "Back") }
                    var angle by remember { mutableStateOf(0f) }
                    LaunchedEffect(playing) {
                        var last = withFrameMillis { it }
                        while (playing) withFrameMillis { angle = (angle + (it - last) * 0.05f) % 360; last = it }
                    }
                    val art = @Composable { m: Modifier ->
                        Box(m, contentAlignment = Alignment.Center) {
                            Box(Modifier.fillMaxHeight().aspectRatio(1f, true).rotate(if (vinyl) angle else 0f)
                                .background(Color(0xFF111114), if (vinyl) CircleShape else RoundedCornerShape(28.dp))
                                .border(2.dp, main, if (vinyl) CircleShape else RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                                if (vinyl) Box(Modifier.fillMaxSize(0.7f).border(1.dp, Color.DarkGray, CircleShape))
                                Text("Ø", color = main, fontSize = 64.sp)
                            }
                            if (vinyl) Tonearm(playing, main)
                        }
                    }
                    val controls = @Composable { m: Modifier ->
                        Column(m.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(now.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text(now.artist, color = main)
                            Slider(position.toFloat().coerceAtMost(duration.toFloat()), { position = it.toLong(); player?.seekTo(position) },
                                valueRange = 0f..maxOf(duration, 1L).toFloat())
                            Text("${time(position)}  /  ${time(duration)}", fontSize = 12.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Btn(Icons.Default.Shuffle, "Shuffle", if (player?.shuffleModeEnabled == true) main else Color.Gray) { player?.run { shuffleModeEnabled = !shuffleModeEnabled } }
                                Btn(Icons.Default.SkipPrevious, "Previous") { player?.seekToPrevious() }
                                Btn(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", main) { player?.run { if (isPlaying) pause() else play() } }
                                Btn(Icons.Default.SkipNext, "Next") { player?.seekToNext() }
                                Btn(Icons.Default.Repeat, "Repeat", if (player?.repeatMode == Player.REPEAT_MODE_ALL) main else Color.Gray) {
                                    player?.run { repeatMode = if (repeatMode == Player.REPEAT_MODE_ALL) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ALL }
                                }
                            }
                            TextButton({ queue = true }) { Text("Queue") }
                            TextButton({ lyrics = !lyrics }) { Text(if (lyrics) "Hide lyrics" else "Lyrics") }
                            if (lyrics) Lyrics(now, position)
                            Btn(if (now.fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favourite", main) { favourite(now.uri) }
                        }
                    }
                    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE)
                        Row(Modifier.fillMaxSize().padding(16.dp)) { art(Modifier.weight(1f).fillMaxHeight()); controls(Modifier.weight(1f)) }
                    else Column(Modifier.fillMaxSize().padding(24.dp)) { art(Modifier.weight(1f).fillMaxWidth()); controls(Modifier.fillMaxWidth()) }
                } else {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text("SØLACE", fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp, color = main)
                        Text("YOUR MUSIC. YOUR SPACE.", fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                    if (tab == 3) Box(Modifier.weight(1f)) { PlaylistScreen(tracks, lists, ::changeLists, ::play) }
                    else if (tab == 4) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
                        Toggle("Dark mode", dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                        Toggle("True black", black) { black = it; prefs.edit().putBoolean("black", it).apply() }
                        Toggle("Spinning vinyl", vinyl) { vinyl = it; prefs.edit().putBoolean("vinyl", it).apply() }
                        TextButton({ effect = (effect + 1) % 4; prefs.edit().putInt("effect", effect).apply() }) {
                            Text("Background: " + listOf("None", "Snow", "Rain", "Stars")[effect])
                        }
                        Equaliser()
                        Text("Accent colour")
                        Row { accents.forEachIndexed { i, c ->
                            Box(Modifier.padding(8.dp).size(44.dp).background(Color(c), CircleShape)
                                .border(if (i == accent) 3.dp else 0.dp, scheme.onBackground, CircleShape)
                                .clickable { accent = i; prefs.edit().putInt("accent", i).apply() })
                        } }
                    } else {
                        val shown = if (tab == 2) tracks.filter { "${it.title} ${it.artist}".contains(query, true) } else tracks
                        val list = if (tab == 0) shown.filter { it.fav } else shown
                        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            item {
                                if (tab == 0) {
                                    Text(greeting, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                    TextButton({ if (tracks.isNotEmpty()) play(tracks.shuffled(), 0) }) { Text("Shuffle all") }
                                    Text("Favourites")
                                }
                                if (tab == 1) {
                                    Button({ picker.launch(arrayOf("audio/*")) }) { Text("Add music") }
                                    Button({ folder.launch(null) }) { Text("Add a folder") }
                                    Text("MP3, FLAC and M4A supported", fontSize = 12.sp)
                                }
                                if (tab == 2) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search your music") }, singleLine = true)
                                if (list.isEmpty()) Text("Nothing here yet.", Modifier.padding(top = 24.dp))
                            }
                            itemsIndexed(list) { i, t ->
                                Row(Modifier.fillMaxWidth().clickable { play(list, i); full = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (t.uri == current) main else scheme.onBackground)
                                        Text(t.artist, fontSize = 12.sp, maxLines = 1, color = Color.Gray)
                                    }
                                    Btn(if (t.fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favourite", main) { favourite(t.uri) }
                                    RowMenu(t, player, lists, ::changeLists)
                                }
                            }
                        }
                    }
                    if (now != null) Surface(Modifier.padding(horizontal = 12.dp).clickable { full = true }, shape = RoundedCornerShape(18.dp), tonalElevation = 6.dp) {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(now.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Btn(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", main) { player?.run { if (isPlaying) pause() else play() } }
                            Btn(Icons.Default.SkipNext, "Next") { player?.seekToNext() }
                        }
                    }
                    NavigationBar(Modifier.padding(12.dp).height(72.dp), containerColor = scheme.surfaceVariant.copy(alpha = 0.6f), windowInsets = WindowInsets(0)) {
                        listOf("Home" to Icons.Default.Home, "Library" to Icons.Default.LibraryMusic, "Search" to Icons.Default.Search, "Lists" to Icons.Default.List, "Settings" to Icons.Default.Settings)
                            .forEachIndexed { i, (name, icon) -> NavigationBarItem(tab == i, { tab = i }, { Icon(icon, name) }, label = { Text(name) }) }
                    }
                }
            }
        }
    }
}

private fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
private fun Btn(icon: ImageVector, label: String, tint: Color = LocalContentColor.current, onClick: () -> Unit) =
    IconButton(onClick) { Icon(icon, label, tint = tint) }

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(on, change)
    }
