package com.solace.music

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

data class Track(val uri: String, val title: String, val artist: String, val fav: Boolean = false) {
    fun item(): MediaItem = MediaItem.Builder().setMediaId(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).build()).build()
}

fun loadTracks(c: Context): List<Track> = runCatching {
    val a = JSONArray(c.getSharedPreferences("solace", 0).getString("tracks", "[]"))
    List(a.length()) { a.getJSONObject(it).run { Track(getString("u"), getString("t"), getString("a"), getBoolean("f")) } }
}.getOrDefault(emptyList())

fun saveTracks(c: Context, list: List<Track>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("u", it.uri).put("t", it.title).put("a", it.artist).put("f", it.fav)) }
    c.getSharedPreferences("solace", 0).edit().putString("tracks", a.toString()).apply()
}

fun readTrack(c: Context, uri: Uri): Track {
    runCatching { c.contentResolver.takePersistableUriPermission(uri, 1) }
    val file = c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Unknown track"
    val m = MediaMetadataRetriever()
    var title: String? = null
    var artist: String? = null
    runCatching {
        m.setDataSource(c, uri)
        title = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        artist = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
    }
    runCatching { m.release() }
    return Track(uri.toString(), title ?: file.substringBeforeLast('.'), artist ?: "Unknown artist")
}
