package com.rsrunning.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.RawRes

/**
 * Lightweight zero-network audio chime player using bundled optical glass WAV chimes.
 * Works reliably on every Android phone even when TTS language packs are missing!
 */
object ChimePlayer {
    fun play(context: Context, @RawRes resId: Int) {
        runCatching {
            val mp = MediaPlayer.create(
                context.applicationContext,
                resId
            ) ?: return
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .build()
            )
            mp.setOnCompletionListener { player ->
                runCatching {
                    player.reset()
                    player.release()
                }
            }
            mp.start()
        }
    }
}
