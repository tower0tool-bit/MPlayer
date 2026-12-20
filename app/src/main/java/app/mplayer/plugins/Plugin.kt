package app.mplayer.plugins

/**
 * Stable host-side contract for future first-party and third-party extensions.
 * External executable code is intentionally not loaded in this starter build.
 */
interface MPlayerPlugin {
    val id: String
    val name: String
    val version: String
    val requiredApi: Int
    val permissions: Set<PluginPermission>
    fun onEnable(context: PluginContext)
    fun onDisable()
}

enum class PluginPermission {
    READ_CURRENT_TRACK,
    READ_PLAYBACK_STATE,
    PROVIDE_VISUALIZER,
    PROVIDE_LYRICS,
    MODIFY_AUDIO_EFFECTS
}

data class PluginContext(
    val apiVersion: Int,
    val appVersion: String
)

data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val requiredApi: Int,
    val permissions: Set<PluginPermission>
)
