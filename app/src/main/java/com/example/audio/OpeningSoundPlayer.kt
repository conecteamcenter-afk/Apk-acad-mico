package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.example.R

object OpeningSoundPlayer {

    private var activePlayer: MediaPlayer? = null

    fun playOpeningSound(
        context: Context,
        customAudioUriString: String? = null,
        maxPreviewMillis: Long? = 18_000L
    ) {
        val appContext = context.applicationContext
        stop()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        if (!customAudioUriString.isNullOrBlank()) {
            val startedCustom = runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(appContext, Uri.parse(customAudioUriString))
                    setOnPreparedListener { mp ->
                        mp.start()
                        if (maxPreviewMillis != null && mp.duration > maxPreviewMillis) {
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                                { if (activePlayer === mp) stop() },
                                maxPreviewMillis
                            )
                        }
                    }
                    setOnCompletionListener { mp ->
                        if (activePlayer === mp) activePlayer = null
                        runCatching { mp.release() }
                    }
                    setOnErrorListener { mp, _, _ ->
                        if (activePlayer === mp) activePlayer = null
                        runCatching { mp.release() }
                        playBuiltInRes(appContext, attrs)
                        true
                    }
                    prepareAsync()
                }
                activePlayer = player
            }.isSuccess
            if (startedCustom) return
        }

        playBuiltInRes(appContext, attrs)
    }

    private fun playBuiltInRes(context: Context, attrs: AudioAttributes) {
        runCatching {
            val afd = context.resources.openRawResourceFd(R.raw.opening_unstoppable_chime)
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { mp ->
                    if (activePlayer === mp) activePlayer = null
                    runCatching { mp.release() }
                }
                setOnErrorListener { mp, _, _ ->
                    if (activePlayer === mp) activePlayer = null
                    runCatching { mp.release() }
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
        }.onFailure { err ->
            Log.w("OpeningSoundPlayer", "Não foi possível reproduzir som de abertura: ${err.message}")
        }
    }

    fun stop() {
        val current = activePlayer
        activePlayer = null
        if (current != null) {
            runCatching {
                if (current.isPlaying) current.stop()
            }
            runCatching { current.release() }
        }
    }
}
