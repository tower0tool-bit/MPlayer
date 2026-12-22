package app.mplayer

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

/**
 * Owns first-party Android audio effects for the current ExoPlayer audio session.
 * Effects are enabled only when the matching plugin is installed and activated.
 */
class AudioEffectsController(
    audioSessionId: Int,
    enabledPlugins: Set<String>
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    init {
        if (audioSessionId > 0) {
        if ("equalizer_pro" in enabledPlugins) {
            runCatching {
                equalizer = Equalizer(0, audioSessionId).apply {
                    val range = bandLevelRange
                    for (band in 0 until numberOfBands.toInt()) {
                        setBandLevel(band.toShort(), 0.toShort().coerceIn(range[0], range[1]))
                    }
                    enabled = true
                }
            }
        }

        if ("bass_booster" in enabledPlugins) {
            runCatching {
                bassBoost = BassBoost(0, audioSessionId).apply {
                    setStrength(650.toShort())
                    enabled = true
                }
            }
        }

        if ("stereo_enhancer" in enabledPlugins) {
            runCatching {
                virtualizer = Virtualizer(0, audioSessionId).apply {
                    setStrength(550.toShort())
                    enabled = true
                }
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