package com.zouhu.speedlimit.data.audio

import android.media.AudioManager
import android.media.ToneGenerator

class BeepPlayer {
    private var tone: ToneGenerator? = null

    fun beep() {
        val started = playOnce()
        if (!started) {
            // AudioTrack inside ToneGenerator can be invalidated by Bluetooth HFP/A2DP
            // route changes or audioserver restart; recreate once and retry.
            release()
            playOnce()
        }
    }

    private fun playOnce(): Boolean {
        val generator = tone ?: runCatching {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
        }.getOrNull()?.also { tone = it } ?: return false
        return runCatching {
            generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
        }.getOrDefault(false)
    }

    fun release() {
        runCatching { tone?.release() }
        tone = null
    }
}
