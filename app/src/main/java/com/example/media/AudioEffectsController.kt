package com.example.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log

/**
 * Hardware-accelerated Audio FX controller for Equalizer, Bass Boost, and Virtualizer.
 */
class AudioEffectsController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    var isBassBoostSupported: Boolean = false
        private set
    var isVirtualizerSupported: Boolean = false
        private set
    var numberOfBands: Short = 0
        private set
    var minBandLevel: Short = 0
        private set
    var maxBandLevel: Short = 0
        private set

    fun initAudioEffects(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        release()

        try {
            val eq = Equalizer(0, audioSessionId).apply { enabled = false }
            numberOfBands = eq.numberOfBands
            val range = eq.bandLevelRange
            minBandLevel = range[0]
            maxBandLevel = range[1]
            equalizer = eq
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init Equalizer: ${e.message}")
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                isBassBoostSupported = strengthSupported
                enabled = false
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init BassBoost: ${e.message}")
        }

        try {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                isVirtualizerSupported = strengthSupported
                enabled = false
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init Virtualizer: ${e.message}")
        }
    }

    fun setBassBoostStrength(strength: Int) { // 0 to 1000
        try {
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.enabled = strength > 0
                bassBoost?.setStrength(strength.coerceIn(0, 1000).toShort())
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting bass boost: ${e.message}")
        }
    }

    fun setVirtualizerStrength(strength: Int) { // 0 to 1000
        try {
            if (virtualizer?.strengthSupported == true) {
                virtualizer?.enabled = strength > 0
                virtualizer?.setStrength(strength.coerceIn(0, 1000).toShort())
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting virtualizer: ${e.message}")
        }
    }

    fun setBandLevel(band: Short, level: Short) {
        try {
            equalizer?.enabled = true
            equalizer?.setBandLevel(band, level)
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting band level: ${e.message}")
        }
    }

    fun getBandFreq(band: Short): Int {
        return try {
            (equalizer?.getCenterFreq(band) ?: 0) / 1000
        } catch (e: Exception) {
            0
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {}
        equalizer = null

        try {
            bassBoost?.release()
        } catch (_: Exception) {}
        bassBoost = null

        try {
            virtualizer?.release()
        } catch (_: Exception) {}
        virtualizer = null
    }
}
