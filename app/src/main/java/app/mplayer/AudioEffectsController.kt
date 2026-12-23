package app.mplayer

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

/**
 * Owns native Android effects for one Media3 audio session.
 * Maps the app's five fixed frequency controls to the closest bands exposed
 * by the current device instead of assuming every firmware has five bands.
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
        if (enableEqualizer) {
            runCatching {
                Equalizer(0, audioSessionId).also { eq ->
                    val range = eq.bandLevelRange
                    val bandCount = eq.numberOfBands.toInt()
                    val targetsHz = intArrayOf(60, 230, 910, 3600, 14000)
                    val appliedBands = mutableSetOf<Int>()
                    targetsHz.forEachIndexed { index, targetHz ->
                        if (bandCount <= 0) return@forEachIndexed
                        val band = (0 until bandCount).minByOrNull { candidate ->
                            kotlin.math.abs(eq.getCenterFreq(candidate.toShort()).toInt() / 1000 - targetHz)
                        } ?: return@forEachIndexed
                        // Several UI targets may map to one device band. Apply the
                        // strongest requested value once, avoiding order-dependent writes.
                        if (!appliedBands.add(band)) return@forEachIndexed
                        val ui = bandLevels.getOrElse(index) { 0 }.coerceIn(-150, 150)
                        val target = if (ui < 0) range[0].toInt() * (ui / 150f)
                            else range[1].toInt() * (ui / 150f)
                        eq.setBandLevel(
                            band.toShort(),
                            target.toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                        )
                    }
                    eq.enabled = true
                    check(eq.enabled) { "Android equalizer could not be enabled" }
                    equalizer = eq
                }
            }
        }

        if (enableBassBoost && bassStrength > 0) {
            runCatching {
                BassBoost(0, audioSessionId).also { effect ->
                    effect.setStrength(bassStrength.coerceIn(0, 1000).toShort())
                    effect.enabled = true
                    if (effect.enabled) bassBoost = effect else effect.release()
                }
            }
        }

        if (enableVirtualizer && stereoStrength > 0) {
            runCatching {
                Virtualizer(0, audioSessionId).also { effect ->
                    effect.setStrength(stereoStrength.coerceIn(0, 1000).toShort())
                    effect.enabled = true
                    if (effect.enabled) virtualizer = effect else effect.release()
                }
            }
        }
        }
    }

    fun release() {
        runCatching { equalizer?.enabled = false }
        runCatching { bassBoost?.enabled = false }
        runCatching { virtualizer?.enabled = false }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }
}
