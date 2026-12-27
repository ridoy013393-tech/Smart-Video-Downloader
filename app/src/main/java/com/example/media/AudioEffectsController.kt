package com.example.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqPreset(
    val name: String,
    /** Normalized gains in range -1.0f..1.0f mapped across device EQ bands. */
    val bandGains: List<Float>,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0
)

/**
 * Hardware-accelerated Audio FX controller for Equalizer, Bass Boost,
 * 3D Virtualizer, and LoudnessEnhancer (Volume Boost up to +200%).
 */
class AudioEffectsController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    var isBassBoostSupported: Boolean = false
        private set
    var isVirtualizerSupported: Boolean = false
        private set
    var isLoudnessSupported: Boolean = false
        private set
    var numberOfBands: Short = 0
        private set
    var minBandLevel: Short = -1500
        private set
    var maxBandLevel: Short = 1500
        private set

    private val _bassBoostStrength = MutableStateFlow(0)
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    private val _virtualizerStrength = MutableStateFlow(0)
    val virtualizerStrength: StateFlow<Int> = _virtualizerStrength.asStateFlow()

    private val _loudnessGainMb = MutableStateFlow(0)
    val loudnessGainMb: StateFlow<Int> = _loudnessGainMb.asStateFlow()

    private val _selectedPreset = MutableStateFlow("Flat")
    val selectedPreset: StateFlow<String> = _selectedPreset.asStateFlow()

    private val _bandLevels = MutableStateFlow<List<Short>>(emptyList())
    val bandLevels: StateFlow<List<Short>> = _bandLevels.asStateFlow()

    fun initAudioEffects(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        val savedBass = _bassBoostStrength.value
        val savedVirt = _virtualizerStrength.value
        val savedLoudness = _loudnessGainMb.value
        val savedBands = _bandLevels.value

        release()

        try {
            val eq = Equalizer(0, audioSessionId).apply { enabled = false }
            numberOfBands = eq.numberOfBands
            val range = eq.bandLevelRange
            if (range != null && range.size >= 2) {
                minBandLevel = range[0]
                maxBandLevel = range[1]
            }
            equalizer = eq
            if (savedBands.size == numberOfBands.toInt()) {
                savedBands.forEachIndexed { idx, lvl ->
                    val clamped = lvl.coerceIn(minBandLevel, maxBandLevel)
                    eq.setBandLevel(idx.toShort(), clamped)
                }
                eq.enabled = savedBands.any { it != 0.toShort() }
            } else {
                _bandLevels.value = List(numberOfBands.toInt()) { 0.toShort() }
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init Equalizer: ${e.message}")
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                isBassBoostSupported = strengthSupported
                enabled = savedBass > 0 && strengthSupported
                if (strengthSupported && savedBass > 0) {
                    setStrength(savedBass.coerceIn(0, 1000).toShort())
                }
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init BassBoost: ${e.message}")
        }

        try {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                isVirtualizerSupported = strengthSupported
                enabled = savedVirt > 0 && strengthSupported
                if (strengthSupported && savedVirt > 0) {
                    setStrength(savedVirt.coerceIn(0, 1000).toShort())
                }
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Failed to init Virtualizer: ${e.message}")
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                isLoudnessSupported = true
                enabled = savedLoudness > 0
                if (savedLoudness > 0) {
                    setTargetGain(savedLoudness.coerceIn(0, MAX_LOUDNESS_GAIN_MB))
                }
            }
        } catch (e: Exception) {
            isLoudnessSupported = false
            Log.w("AudioEffects", "Failed to init LoudnessEnhancer: ${e.message}")
        }
    }

    fun setBassBoostStrength(strength: Int) { // 0 to 1000
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        _selectedPreset.value = "Custom"
        try {
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.enabled = clamped > 0
                bassBoost?.setStrength(clamped.toShort())
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting bass boost: ${e.message}")
        }
    }

    fun setVirtualizerStrength(strength: Int) { // 0 to 1000
        val clamped = strength.coerceIn(0, 1000)
        _virtualizerStrength.value = clamped
        _selectedPreset.value = "Custom"
        try {
            if (virtualizer?.strengthSupported == true) {
                virtualizer?.enabled = clamped > 0
                virtualizer?.setStrength(clamped.toShort())
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting virtualizer: ${e.message}")
        }
    }

    /**
     * Software Loudness / Volume Boost gain in millibels (0 = 100%, 1000 = ~200% perceived loudness).
     */
    fun setLoudnessGainMb(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, MAX_LOUDNESS_GAIN_MB)
        _loudnessGainMb.value = clamped
        try {
            loudnessEnhancer?.enabled = clamped > 0
            loudnessEnhancer?.setTargetGain(clamped)
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting loudness gain: ${e.message}")
        }
    }

    fun setBandLevel(band: Short, level: Short) {
        val clamped = level.coerceIn(minBandLevel, maxBandLevel)
        val updated = _bandLevels.value.toMutableList()
        while (updated.size < numberOfBands.toInt()) {
            updated.add(0.toShort())
        }
        if (band.toInt() in updated.indices) {
            updated[band.toInt()] = clamped
            _bandLevels.value = updated
        }
        _selectedPreset.value = "Custom"
        try {
            equalizer?.enabled = true
            equalizer?.setBandLevel(band, clamped)
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error setting band level: ${e.message}")
        }
    }

    fun applyPreset(preset: EqPreset) {
        val count = numberOfBands.toInt().coerceAtLeast(0)
        val levels = MutableList(count) { idx ->
            val gain = if (preset.bandGains.isEmpty()) 0f else {
                val srcIdx = if (count <= 1) 0 else {
                    (idx.toFloat() / (count - 1).toFloat() * (preset.bandGains.size - 1)).toInt()
                        .coerceIn(0, preset.bandGains.lastIndex)
                }
                preset.bandGains[srcIdx]
            }
            val raw = if (gain >= 0f) {
                (gain * maxBandLevel).toInt()
            } else {
                (-gain * minBandLevel).toInt()
            }
            raw.coerceIn(minBandLevel.toInt(), maxBandLevel.toInt()).toShort()
        }

        _bandLevels.value = levels
        try {
            equalizer?.let { eq ->
                eq.enabled = levels.any { it != 0.toShort() }
                levels.forEachIndexed { idx, lvl ->
                    eq.setBandLevel(idx.toShort(), lvl)
                }
            }
        } catch (e: Exception) {
            Log.w("AudioEffects", "Error applying EQ preset: ${e.message}")
        }

        _bassBoostStrength.value = preset.bassBoost.coerceIn(0, 1000)
        try {
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.enabled = preset.bassBoost > 0
                bassBoost?.setStrength(preset.bassBoost.coerceIn(0, 1000).toShort())
            }
        } catch (_: Exception) {}

        _virtualizerStrength.value = preset.virtualizer.coerceIn(0, 1000)
        try {
            if (virtualizer?.strengthSupported == true) {
                virtualizer?.enabled = preset.virtualizer > 0
                virtualizer?.setStrength(preset.virtualizer.coerceIn(0, 1000).toShort())
            }
        } catch (_: Exception) {}

        _selectedPreset.value = preset.name
    }

    fun resetAll() {
        applyPreset(PRESETS.first())
        setLoudnessGainMb(0)
    }

    fun getBandFreq(band: Short): Int {
        return try {
            (equalizer?.getCenterFreq(band) ?: 0) / 1000
        } catch (_: Exception) {
            0
        }
    }

    fun getVolumeBoostPercent(): Int {
        return 100 + ((_loudnessGainMb.value.toFloat() / MAX_LOUDNESS_GAIN_MB.toFloat()) * 100f).toInt()
    }

    fun release() {
        try { equalizer?.release() } catch (_: Exception) {}
        equalizer = null

        try { bassBoost?.release() } catch (_: Exception) {}
        bassBoost = null

        try { virtualizer?.release() } catch (_: Exception) {}
        virtualizer = null

        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        loudnessEnhancer = null
    }

    companion object {
        const val MAX_LOUDNESS_GAIN_MB = 1500 // +15 dB (~200% perceived loudness)

        val PRESETS = listOf(
            EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f), bassBoost = 0, virtualizer = 0),
            EqPreset("Bass Boost", listOf(0.8f, 0.55f, 0.05f, 0.1f, 0.2f), bassBoost = 700, virtualizer = 150),
            EqPreset("Cinema", listOf(0.6f, 0.25f, 0.15f, 0.35f, 0.5f), bassBoost = 550, virtualizer = 650),
            EqPreset("Vocal", listOf(-0.3f, 0.15f, 0.7f, 0.6f, 0.15f), bassBoost = 0, virtualizer = 200),
            EqPreset("Podcast", listOf(-0.45f, 0.0f, 0.65f, 0.75f, 0.25f), bassBoost = 0, virtualizer = 0),
            EqPreset("Pop", listOf(-0.1f, 0.35f, 0.55f, 0.3f, 0.1f), bassBoost = 250, virtualizer = 300),
            EqPreset("Rock", listOf(0.65f, 0.3f, -0.15f, 0.35f, 0.65f), bassBoost = 400, virtualizer = 350),
            EqPreset("Jazz", listOf(0.35f, 0.15f, -0.1f, 0.25f, 0.45f), bassBoost = 200, virtualizer = 450),
            EqPreset("Night", listOf(-0.35f, 0.25f, 0.5f, 0.3f, -0.25f), bassBoost = 150, virtualizer = 100)
        )
    }
}
