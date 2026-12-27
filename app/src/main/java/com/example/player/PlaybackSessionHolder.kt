package com.example.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer

/**
 * Process-scoped holder allowing LocalifyPlaybackService (MediaSessionService)
 * and the Compose UI / Equalizer / Video PlayerView to share a single ExoPlayer
 * instance cleanly so background audio never stops when minimizing or locking.
 */
object PlaybackSessionHolder {
    @Volatile
    private var playerInstance: ExoPlayer? = null

    val defaultAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        return playerInstance ?: synchronized(this) {
            playerInstance ?: ExoPlayer.Builder(context.applicationContext)
                // handleAudioFocus = false keeps music playing alongside games/apps (e.g. Roblox)
                // until the user explicitly pauses playback.
                .setAudioAttributes(defaultAudioAttributes, false)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
                .also { playerInstance = it }
        }
    }

    fun getExistingPlayer(): ExoPlayer? = playerInstance
}
