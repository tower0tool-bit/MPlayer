package app.mplayer.plugins

/**
 * MPlayer plugins are downloaded as small, validated JSON capability packages.
 * They never contain executable code or load DEX/JAR files from the network.
 * The app maps an allow-listed feature id to its built-in native implementation.
 */
interface MPlayerPlugin {
    val id: String
    val name: String
    val version: String
    val requiredApi: Int
    val feature: PluginFeature
    fun onEnable(context: PluginContext)
    fun onDisable()
}

enum class PluginFeature {
    EQUALIZER,
    SPECTRUM_VISUALIZER,
    BASS_BOOST,
    STEREO_ENHANCER,
    TAG_EDITOR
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
    val feature: PluginFeature,
    val description: String
)
