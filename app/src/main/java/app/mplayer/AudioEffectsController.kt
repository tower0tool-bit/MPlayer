package app.mplayer

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

/**
 * Applies only the native audio features enabled in the plugin store.
 * Android device/firmware support can vary; failures are isolated per effect.
 */
class AudioEffectsController(
    audioSessionId: Int,
    bandLevels: List<Int>,
    bassStrength: Int,
    stereoStrength: Int,
    enableEqualizer: Boolean,
    enableBassBoost: Boolean,
    enableVirtualizer: Boolean
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    init {
        if (audioSessionId > 0) {
            if (enableEqualizer) runCatching {
                equalizer = Equalizer(0, audioSessionId).apply {
                    val range = bandLevelRange
                    for (band in 0 until numberOfBands.toInt()) {
                        val value = bandLevels.getOrElse(band) { 0 }
                        setBandLevel(band.toShort(), value.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                    }
                    enabled = true
                }
            }
            if (enableBassBoost && bassStrength > 0) runCatching {
                bassBoost = BassBoost(0, audioSessionId).apply {
                    setStrength(bassStrength.coerceIn(0, 1000).toShort())
                    enabled = true
                }
            }
            if (enableVirtualizer && stereoStrength > 0) runCatching {
                virtualizer = Virtualizer(0, audioSessionId).apply {
                    setStrength(stereoStrength.coerceIn(0, 1000).toShort())
                    enabled = true
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.enabled = false; equalizer?.release() }
        runCatching { bassBoost?.enabled = false; bassBoost?.release() }
        runCatching { virtualizer?.enabled = false; virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }
}
