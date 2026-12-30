package com.solace.music

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    companion object { var eq: android.media.audiofx.Equalizer? = null }

    override fun onCreate() {
        super.onCreate()
        val audio = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        val player = ExoPlayer.Builder(this).setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build()
        runCatching {
            val id = (getSystemService(AUDIO_SERVICE) as android.media.AudioManager).generateAudioSessionId()
            player.setAudioSessionId(id)
            val prefs = getSharedPreferences("solace", 0)
            eq = android.media.audiofx.Equalizer(0, id).apply {
                repeat(numberOfBands.toInt()) { setBandLevel(it.toShort(), prefs.getInt("eq$it", 0).toShort()) }
                enabled = true
            }
        }
        session = MediaSession.Builder(this, player).setCallback(object : MediaSession.Callback {
            override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>) =
                Futures.immediateFuture(items.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList())
        }).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        eq?.release()
        eq = null
        super.onDestroy()
    }
}
