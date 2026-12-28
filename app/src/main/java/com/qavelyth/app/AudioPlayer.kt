package com.qavelyth.app

import android.content.Context
import android.media.MediaPlayer
import android.util.Log

/** Plays the recordings bundled in the app. Needs neither a speech engine nor the internet. */
class AudioPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    /** The learner's chosen speed, applied on top of the normal or slow button. */
    var rate = 1f

    fun play(id: String, speed: Float = 1f): Boolean {
        release()
        return runCatching {
            val next = MediaPlayer()
            player = next
            context.assets.openFd("audio/$id.ogg").use {
                next.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            next.prepare()
            next.playbackParams = next.playbackParams.setSpeed(speed * rate)
            next.start()
        }.onFailure { Log.e("Qavelyth", "Cannot play $id", it) }.isSuccess
    }

    fun release() {
        player?.release()
        player = null
    }
}
