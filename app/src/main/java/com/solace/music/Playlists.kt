package com.solace.music

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import org.json.JSONArray
import org.json.JSONObject

fun loadLists(c: Context): Map<String, List<String>> = runCatching {
    val o = JSONObject(c.getSharedPreferences("solace", 0).getString("lists", "{}")!!)
    o.keys().asSequence().associateWith { name -> o.getJSONArray(name).let { a -> List(a.length()) { a.getString(it) } } }
}.getOrDefault(emptyMap())

fun saveLists(c: Context, lists: Map<String, List<String>>) {
    val o = JSONObject()
    lists.forEach { (name, uris) -> o.put(name, JSONArray(uris)) }
    c.getSharedPreferences("solace", 0).edit().putString("lists", o.toString()).apply()
}

@Composable
private fun Label(text: String, modifier: Modifier, color: Color = Color.Unspecified) =
    Text(text, modifier.padding(vertical = 12.dp), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun RowMenu(track: Track, player: Player?, lists: Map<String, List<String>>, change: (Map<String, List<String>>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(Icons.Default.MoreVert, "More") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Play next") }, {
                player?.run { addMediaItem(currentMediaItemIndex + 1, track.item()); prepare() }
                open = false
            })
            DropdownMenuItem({ Text("Add to queue") }, { player?.run { addMediaItem(track.item()); prepare() }; open = false })
            lists.forEach { (name, uris) ->
                DropdownMenuItem({ Text("Add to $name") }, {
                    if (track.uri !in uris) change(lists + (name to uris + track.uri))
                    open = false
                })
            }
        }
    }
}

@Composable
fun PlaylistScreen(tracks: List<Track>, lists: Map<String, List<String>>, change: (Map<String, List<String>>) -> Unit, play: (List<Track>, Int) -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    val uris = open?.let { lists[it] }
    val songs = uris?.mapNotNull { u -> tracks.find { it.uri == u } } ?: emptyList()
    val free = name.isNotBlank() && name !in lists
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            if (uris != null) {
                TextButton({ open = null; name = "" }) { Text("‹ All playlists") }
                Text(open!!, style = MaterialTheme.typography.headlineSmall)
                Row {
                    TextButton({ if (songs.isNotEmpty()) play(songs, 0) }) { Text("Play") }
                    TextButton({ if (songs.isNotEmpty()) play(songs.shuffled(), 0) }) { Text("Shuffle") }
                    TextButton({ change(lists - open!!); open = null }) { Text("Delete") }
                }
            }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(if (uris == null) "New playlist name" else "Rename to") })
            Button({
                val old = open
                if (old == null) change(lists + (name to emptyList()))
                else { change(lists - old + (name to lists.getValue(old))); open = name }
                name = ""
            }, enabled = free) { Text(if (uris == null) "Create" else "Rename") }
            if (uris != null && songs.isEmpty()) Text("Add songs from the ⋮ menu in your library.")
        }
        if (uris == null) items(lists.keys.toList()) { Label("$it  (${lists.getValue(it).size})", Modifier.fillMaxWidth().clickable { open = it; name = "" }) }
        else itemsIndexed(songs) { i, t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(t.title, Modifier.weight(1f).clickable { play(songs, i) })
                IconButton({ change(lists + (open!! to uris - t.uri)) }) { Icon(Icons.Default.Close, "Remove") }
            }
        }
    }
}

@Composable
fun QueueScreen(player: Player?, current: String?, close: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val items = remember(version, current, player) { List(player?.mediaItemCount ?: 0) { player!!.getMediaItemAt(it) } }
    fun edit(action: Player.() -> Unit) { player?.action(); version++ }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row {
            TextButton(close) { Text("‹ Back") }
            TextButton({ edit { clearMediaItems() }; close() }) { Text("Clear queue") }
        }
        if (player?.shuffleModeEnabled == true) Text("Shuffle is on, so the play order differs from this list.")
        LazyColumn {
            itemsIndexed(items) { i, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(item.mediaMetadata.title?.toString() ?: "Unknown", Modifier.weight(1f).clickable { edit { seekTo(i, 0); play() } },
                        if (item.mediaId == current) MaterialTheme.colorScheme.primary else Color.Unspecified)
                    IconButton({ edit { moveMediaItem(i, i - 1) } }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move up") }
                    IconButton({ edit { moveMediaItem(i, i + 1) } }, enabled = i < items.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Move down") }
                    IconButton({ edit { removeMediaItem(i) } }) { Icon(Icons.Default.Close, "Remove") }
                }
            }
        }
    }
}

@Composable
fun Tonearm(playing: Boolean, color: Color) {
    val arm by animateFloatAsState(if (playing) 1f else 0f, label = "arm")
    Canvas(Modifier.fillMaxHeight().aspectRatio(1f, true)) {
        val pivot = Offset(size.width * 0.93f, size.height * 0.07f)
        drawLine(Color.LightGray, pivot, Offset(size.width * (0.98f - 0.2f * arm), size.height * (0.55f - 0.2f * arm)), 4.dp.toPx())
        drawCircle(color, 9.dp.toPx(), pivot)
    }
}
