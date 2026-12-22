package app.mplayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.audiofx.Visualizer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.sqrt

private val Bg = Color(0xFF0D0A14)
private val Panel = Color(0xFF1A1524)
private val Panel2 = Color(0xFF282035)
private var Accent by mutableStateOf(Color(0xFFB36BFF))
private var AppGradient by mutableStateOf<androidx.compose.ui.graphics.Brush?>(null)
private val ThemeColors = listOf(Color(0xFFFF4D4D), Color(0xFFFF8A32), Color(0xFFFFD43B), Color(0xFF65D66E), Color(0xFF35C9B5), Color(0xFF3995FF), Color(0xFF655BFF), Color(0xFFB36BFF))
private val ThemeGradients = listOf(listOf(Color(0xFF24123D), Color(0xFF7B2CBF)), listOf(Color(0xFF071B35), Color(0xFF1769AA)), listOf(Color(0xFF321018), Color(0xFFB8324A)), listOf(Color(0xFF102B22), Color(0xFF26966A)), listOf(Color(0xFF2D1B0B), Color(0xFFC07832)), listOf(Color(0xFF17152F), Color(0xFF5750A5)), listOf(Color(0xFF30152E), Color(0xFFB34F9B)), listOf(Color(0xFF092C32), Color(0xFF2795A3)), listOf(Color(0xFF252525), Color(0xFF777777)), listOf(Color(0xFF3A2414), Color(0xFFB79B64)))
private val MainText = Color(0xFFF5F5F5)
private val Muted = Color(0xFFB9AEC9)

private fun tr(lang: String, key: String): String {
    val ru = lang == "ru"
    return when (key) {
        "home" -> if (ru) "Главная" else "Home"
        "library" -> if (ru) "Медиатека" else "Library"
        "plugins" -> if (ru) "Плагины" else "Plugins"
        "settings" -> if (ru) "Настройки" else "Settings"
        "welcome" -> if (ru) "Твоя музыка." else "Your music."
        "recent" -> if (ru) "Недавно слушали" else "Recently played"
        "yourTracks" -> if (ru) "Избранные треки" else "Favorite tracks"
        "yourVibe" -> if (ru) "Твой вайб." else "Your vibe."
        "lastPlayed" -> if (ru) "Последний прослушанный трек" else "Last played track"
        "sourceCode" -> if (ru) "Исходный код" else "Source code"
        "githubQuestion" -> if (ru) "Перенаправить на сайт GitHub?" else "Open GitHub website?"
        "favorite" -> if (ru) "Добавить в избранное" else "Add to favorites"
        "unfavorite" -> if (ru) "Убрать из избранного" else "Remove from favorites"
        "favoritesEmpty" -> if (ru) "Здесь появятся треки, которые ты добавишь в избранное." else "Tracks you add to favorites will appear here."
        "import" -> if (ru) "Импортировать аудио" else "Import audio"
        "openFile" -> if (ru) "Открыть аудиофайл" else "Open audio file"
        "nowPlaying" -> if (ru) "СЕЙЧАС ИГРАЕТ" else "NOW PLAYING"
        "playing" -> if (ru) "Воспроизводится" else "Playing"
        "paused" -> if (ru) "На паузе" else "Paused"
        "localFile" -> if (ru) "Локальный файл" else "Local file"
        "visualizer" -> if (ru) "АУДИОВИЗУАЛИЗАТОР" else "AUDIO VISUALIZER"
        "language" -> if (ru) "Язык приложения" else "App language"
        "russian" -> if (ru) "Русский" else "Russian"
        "english" -> if (ru) "Английский" else "English"
        "appearance" -> if (ru) "Внешний вид" else "Appearance"
        "darkTheme" -> if (ru) "Тёмная тема" else "Dark theme"
        "pluginCenter" -> if (ru) "Центр плагинов" else "Plugin center"
        "pluginDesc" -> if (ru) "Здесь появятся расширения для звука, библиотеки и интерфейса." else "Extensions for audio, library and interface will appear here."
        "comingSoon" -> if (ru) "Каталог скоро появится" else "Plugin catalog is coming soon"
        "pluginLocal" -> if (ru) "Локальные плагины" else "Local plugins"
        "pluginRepo" -> if (ru) "Репозиторий плагинов" else "Plugin repository"
        "pluginRepoDesc" -> if (ru) "Подключение каталога и установка расширений появятся в одном из следующих обновлений." else "Catalog connection and extension installation will arrive in a future update."
        "rename" -> if (ru) "Переименовать трек" else "Rename track"
        "newName" -> if (ru) "Новое название" else "New title"
        "save" -> if (ru) "Сохранить" else "Save"
        "cancel" -> if (ru) "Отмена" else "Cancel"
        "noTrack" -> if (ru) "Пока ничего не играет" else "Nothing playing yet"
        "chooseTrack" -> if (ru) "Выбери аудиофайл, чтобы начать" else "Choose an audio file to get started"
        "settingsTitle" -> if (ru) "Персонализация" else "Personalization"
        "about" -> if (ru) "О MPlayer" else "About MPlayer"
        "version" -> if (ru) "Версия 1.1 • Audio player" else "Version 1.1 • Audio player"
        "back" -> if (ru) "Назад" else "Back"
        "tracksEmpty" -> if (ru) "Добавь первый трек из памяти устройства." else "Add your first track from device storage."
        "track" -> if (ru) "Трек" else "Track"
        else -> key
    }
}

private data class AudioTrack(val uri: String, val title: String, val artist: String)

private fun readDeviceTracks(context: android.content.Context): List<AudioTrack> {
    val tracks = mutableListOf<AudioTrack>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.IS_MUSIC)
    context.contentResolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val uri = android.content.ContentUris.withAppendedId(collection, id).toString()
            val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown track"
            val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: ""
            tracks.add(AudioTrack(uri, title, artist))
        }
    }
    return tracks
}

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        // Create the player before Compose starts. Starting MediaSessionService and
        // reading its companion player immediately can race with service onCreate().
        player = ExoPlayer.Builder(this).build()
        setContent { MPlayerApp(player) }
    }

    override fun onDestroy() {
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }
}

@Composable
fun MPlayerApp(player: ExoPlayer) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hostActivity = context as? Activity
    // Request the fastest display mode actually exposed by this device.
    // Devices without a 185 Hz mode (for example, POCO F6) keep their own maximum.
    DisposableEffect(hostActivity) {
        val window = hostActivity?.window
        val originalAttributes = window?.attributes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && hostActivity != null && window != null) {
            runCatching {
                @Suppress("DEPRECATION")
                val fastestMode = hostActivity.windowManager.defaultDisplay.supportedModes
                    .maxByOrNull { it.refreshRate }
                if (fastestMode != null) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = fastestMode.modeId
                    }
                }
            }
        }
        onDispose {
            if (window != null && originalAttributes != null) {
                runCatching { window.attributes = originalAttributes }
            }
        }
    }
    val prefs = remember { context.getSharedPreferences("mplayer_settings", android.content.Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(prefs.getString("language", "ru") ?: "ru") }
    var visualEffect by remember { mutableStateOf(prefs.getString("visual_effect", "none") ?: "none") }
    LaunchedEffect(Unit) {
        Accent = ThemeColors[prefs.getInt("theme_color_index", 7).coerceIn(0, ThemeColors.lastIndex)]
        val gradientIndex = prefs.getInt("theme_gradient_index", -1)
        AppGradient = if (gradientIndex in ThemeGradients.indices) {
            Accent = ThemeGradients[gradientIndex].last()
            androidx.compose.ui.graphics.Brush.verticalGradient(ThemeGradients[gradientIndex])
        } else null
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedUri by remember { mutableStateOf<String?>(null) }
    var selectedSong by remember { mutableStateOf(tr(language, "noTrack")) }
    var artist by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var isNowPlaying by remember { mutableStateOf(false) }
    // System Back never finishes the activity: close the player first, then return to Home.
    BackHandler(enabled = true) {
        if (isNowPlaying) isNowPlaying = false else if (selectedTab != 0) selectedTab = 0
    }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_AUDIO" else Manifest.permission.READ_EXTERNAL_STORAGE
    var audioPermissionGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) }
    var deviceTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var favoriteEntries by remember { mutableStateOf(prefs.getStringSet("favorite_tracks", emptySet())?.toSet() ?: emptySet()) }
    var lastPlayedTitle by remember { mutableStateOf(prefs.getString("last_played_title", "") ?: "") }
    var totalListenMs by remember { mutableLongStateOf(prefs.getLong("stats_total_ms", 0L)) }
    var statsPlays by remember { mutableIntStateOf(prefs.getInt("stats_plays", 0)) }
    var statsTracks by remember { mutableStateOf(prefs.getStringSet("stats_tracks", emptySet())?.toSet() ?: emptySet()) }
    val eqBands = remember { mutableStateListOf<Float>().apply { repeat(5) { add(prefs.getFloat("eq_band_$it", 0f)) } } }
    var bassStrength by remember { mutableFloatStateOf(prefs.getFloat("eq_bass", 0f)) }
    var stereoStrength by remember { mutableFloatStateOf(prefs.getFloat("eq_stereo", 0f)) }
    fun recordPlay(title: String) {
        statsPlays += 1
        prefs.edit().putInt("stats_plays", statsPlays).apply()
        val updated = statsTracks.toMutableSet()
        val old = updated.firstOrNull { it.substringBeforeLast("|") == title }
        val count = old?.substringAfterLast("|")?.toIntOrNull() ?: 0
        if (old != null) updated.remove(old)
        updated.add("$"+"{title}|$"+"{count + 1}")
        statsTracks = updated
        prefs.edit().putStringSet("stats_tracks", updated).apply()
    }
    val favoriteTracks = remember(favoriteEntries, deviceTracks, selectedUri, selectedSong, artist) {
        favoriteEntries.mapNotNull { entry ->
            val parts = entry.split("|", limit = 3)
            if (parts.size == 3) AudioTrack(parts[0], parts[1], parts[2]) else null
        }
    }
    fun toggleFavorite(uri: String, title: String, trackArtist: String) {
        val updated = favoriteEntries.toMutableSet()
        val existing = updated.firstOrNull { it.substringBefore("|") == uri }
        if (existing != null) updated.remove(existing) else updated.add("$uri|$title|$trackArtist")
        favoriteEntries = updated
        prefs.edit().putStringSet("favorite_tracks", updated).apply()
    }
    val audioPermissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> audioPermissionGranted = granted }
    val levels = remember { mutableStateListOf<Float>().apply { repeat(40) { add(0.02f) } } }
    var sessionId by remember { mutableIntStateOf(player.audioSessionId) }
    var activePlugins by remember {
        mutableStateOf(context.getSharedPreferences("mplayer_plugins", android.content.Context.MODE_PRIVATE)
            .getStringSet("active", emptySet())?.toSet() ?: emptySet())
    }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }

    LaunchedEffect(Unit) {
        if (!audioPermissionGranted) audioPermissionRequest.launch(audioPermission)
    }
    LaunchedEffect(audioPermissionGranted) {
        if (audioPermissionGranted) deviceTracks = runCatching { readDeviceTracks(context) }.getOrDefault(emptyList())
    }

    fun playDeviceTrack(track: AudioTrack) {
        val audio = Uri.parse(track.uri)
        selectedUri = track.uri
        selectedSong = prefs.getString("title_${track.uri}", track.title) ?: track.title
        artist = track.artist
        lastPlayedTitle = selectedSong
        prefs.edit().putString("last_played_title", selectedSong).apply()
        recordPlay(selectedSong)
        var retriever: MediaMetadataRetriever? = null
        try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, audio)
            val bytes = retriever.embeddedPicture
            cover = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        } catch (_: Exception) { cover = null } finally { try { retriever?.release() } catch (_: Exception) {} }
        player.setMediaItem(MediaItem.fromUri(audio)); player.prepare(); player.play()
        isPlaying = true; isNowPlaying = true
        if (!permission) permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { audio ->
            selectedUri = audio.toString()
            try {
                context.contentResolver.takePersistableUriPermission(audio, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, audio)
                val bytes = retriever.embeddedPicture
                cover = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                selectedSong = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf(String::isNotBlank)
                    ?: audio.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?: tr(language, "track")
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
            } catch (_: Exception) {
                cover = null
                selectedSong = audio.lastPathSegment?.substringAfterLast('/') ?: tr(language, "track")
                artist = ""
            } finally {
                try { retriever?.release() } catch (_: Exception) {}
            }
            lastPlayedTitle = selectedSong
            prefs.edit().putString("last_played_title", selectedSong).apply()
            recordPlay(selectedSong)
            player.setMediaItem(MediaItem.fromUri(audio))
            player.prepare()
            player.play()
            isPlaying = true
            isNowPlaying = true
            if (!permission) permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(language) {
        if (selectedUri == null) selectedSong = tr(language, "noTrack")
    }

    LaunchedEffect(player) {
        var previousPosition = player.currentPosition.coerceAtLeast(0L)
        while (true) {
            sessionId = player.audioSessionId
            isPlaying = player.isPlaying
            val currentPosition = player.currentPosition.coerceAtLeast(0L)
            if (player.isPlaying && currentPosition > previousPosition) {
                val elapsed = (currentPosition - previousPosition).coerceAtMost(1000L)
                totalListenMs += elapsed
                prefs.edit().putLong("stats_total_ms", totalListenMs).apply()
            }
            previousPosition = currentPosition
            position = currentPosition
            duration = player.duration.takeIf { it > 0 } ?: 0L
            delay(500)
        }
    }

    DisposableEffect(player, permission, sessionId, isPlaying, activePlugins) {
        var visualizer: Visualizer? = null
        if ("spectrum_visualizer" in activePlugins && permission && sessionId > 0 && isPlaying) {
            try {
                @Suppress("DEPRECATION")
                val effect = Visualizer(sessionId)
                @Suppress("DEPRECATION")
                effect.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                effect.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, rate: Int) = Unit
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, rate: Int) {
                        if (fft == null || fft.size < 16) return
                        val output = FloatArray(levels.size)
                        val maxBin = (fft.size / 2 - 1).coerceAtLeast(2)
                        for (i in output.indices) {
                            // Logarithmic band spacing gives bass and treble their own movement.
                            val low = (1.0 + (maxBin - 1) * (i.toDouble() / output.size).let { it * it * it }).toInt().coerceIn(1, maxBin)
                            val high = (1.0 + (maxBin - 1) * ((i + 1.0) / output.size).let { it * it * it }).toInt().coerceIn(low + 1, maxBin + 1)
                            var peak = 0.0
                            for (bin in low until high) {
                                val real = fft[bin * 2].toInt()
                                val imag = fft[bin * 2 + 1].toInt()
                                peak = max(peak, sqrt((real * real + imag * imag).toDouble()))
                            }
                            output[i] = ((peak / 78.0).toFloat()).coerceIn(0.025f, 1f)
                        }
                        Handler(Looper.getMainLooper()).post {
                            output.forEachIndexed { i, value -> levels[i] = value }
                        }
                    }
                }, Visualizer.getMaxCaptureRate() / 2, false, true)
                effect.enabled = true
                visualizer = effect
            } catch (_: Exception) { visualizer = null }
        }
        onDispose {
            try { visualizer?.enabled = false; visualizer?.release() } catch (_: Exception) {}
        }
    }

    DisposableEffect(sessionId, eqBands.toList(), bassStrength, stereoStrength, activePlugins) {
        val controller = AudioEffectsController(
            sessionId, eqBands.map { (it * 10f).toInt() },
            (bassStrength * 10f).toInt(), (stereoStrength * 10f).toInt(),
            enableEqualizer = true, // The built-in EQ must work even when no optional plugin is installed.
            enableBassBoost = "bass_booster" in activePlugins,
            enableVirtualizer = "stereo_enhancer" in activePlugins
        )
        onDispose { controller.release() }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = MainText, onSurface = MainText
    )) {
        Scaffold(
            modifier = Modifier.fillMaxSize().background(AppGradient ?: androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Bg, Bg))),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isNowPlaying) {
                    Column {
                        // Persistent mini-player stays above navigation on every app tab.
                        if (selectedUri != null) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)
                                    .clip(RoundedCornerShape(15.dp)).background(Panel2)
                                    .clickable { isNowPlaying = true }.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArt(cover, Modifier.size(42.dp), 9.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(selectedSong, color = MainText, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(artist.ifBlank { tr(language, "localFile") }, color = Muted,
                                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        null, tint = Accent)
                                }
                            }
                        }
                        NavigationBar(containerColor = Color(0xFF181818), contentColor = MainText) {
                            val tabs = listOf(
                                Triple(Icons.Filled.Home, "home", 0),
                                Triple(Icons.Filled.LibraryMusic, "library", 1),
                                Triple(Icons.Filled.Extension, "plugins", 2),
                                Triple(Icons.Filled.Settings, "settings", 3)
                            )
                            tabs.forEach { (icon, key, index) ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = { Icon(icon, contentDescription = tr(language, key)) },
                                    label = { Text(tr(language, key), maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Accent,
                                        selectedTextColor = Accent,
                                        indicatorColor = Accent.copy(alpha = 0.14f),
                                        unselectedIconColor = Muted,
                                        unselectedTextColor = Muted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                AnimatedContent(
                    targetState = isNowPlaying to selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "screen"
                ) { state ->
                    if (state.first) {
                        Box(Modifier.fillMaxSize()) {
                            cover?.let { bitmap ->
                                Image(
                                    bitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().blur(38.dp)
                                )
                            }
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .70f)))
                            Box(Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color(0x442B1045), Color(0x990D0A14))
                                )
                            ))
                            NowPlaying(
                                title = selectedSong, artist = artist, cover = cover,
                                playing = isPlaying, position = position, duration = duration,
                                levels = levels, language = language,
                                isFavorite = selectedUri?.let { uri -> favoriteEntries.any { it.substringBefore("|") == uri } } == true,
                                allowTagEditing = "tag_editor" in activePlugins,
                                onToggleFavorite = { selectedUri?.let { toggleFavorite(it, selectedSong, artist) } },
                                onBack = { isNowPlaying = false },
                                onToggle = { if (player.isPlaying) player.pause() else player.play() },
                                onSeek = { player.seekTo(it) },
                                onRename = { name ->
                                    selectedSong = name
                                    lastPlayedTitle = name
                                    prefs.edit().putString("last_played_title", name).apply()
                                    selectedUri?.let { prefs.edit().putString("title_$it", name).apply() }
                                }
                            )
                        }
                    } else {
                        when (state.second) {
                            0 -> HomeScreen(language, selectedSong, artist, cover, isPlaying, selectedUri != null, favoriteTracks,
                                lastPlayedTitle = lastPlayedTitle,
                                onOpenPlayer = { if (selectedUri != null) isNowPlaying = true },
                                onOpenFavorite = { playDeviceTrack(it) },
                                onRemoveFavorite = { track -> toggleFavorite(track.uri, track.title, track.artist) },
                                onToggle = { if (player.isPlaying) player.pause() else player.play() })
                            1 -> LibraryScreen(language, deviceTracks, selectedUri,
                                onImport = { picker.launch(arrayOf("audio/*")) },
                                onScan = { if (audioPermissionGranted) deviceTracks = runCatching { readDeviceTracks(context) }.getOrDefault(emptyList()) else audioPermissionRequest.launch(audioPermission) },
                                onOpenTrack = { playDeviceTrack(it) })
                            2 -> PluginStoreScreen(language, context, onActivePluginsChanged = { activePlugins = it })
                            else -> SettingsScreen(
                                language, context,
                                onLanguage = { language = it; prefs.edit().putString("language", it).apply() },
                                visualEffect = visualEffect,
                                onEffectChange = { visualEffect = it; prefs.edit().putString("visual_effect", it).apply() },
                                totalListenMs = totalListenMs, statsPlays = statsPlays, statsTracks = statsTracks,
                                eqBands = eqBands,
                                onEqBandChange = { index, value -> eqBands[index] = value; prefs.edit().putFloat("eq_band_$"+"{index}", value).apply() },
                                bassStrength = bassStrength,
                                onBassChange = { bassStrength = it; prefs.edit().putFloat("eq_bass", it).apply() },
                                stereoStrength = stereoStrength,
                                onStereoChange = { stereoStrength = it; prefs.edit().putFloat("eq_stereo", it).apply() }
                            )
                        }
                    }
                }
                WeatherEffectsOverlay(visualEffect)
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, color = MainText, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Spacer(Modifier.height(5.dp))
            Text(subtitle, color = Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun HomeScreen(
    lang: String, title: String, artist: String, cover: Bitmap?, playing: Boolean, hasTrack: Boolean,
    favorites: List<AudioTrack>, lastPlayedTitle: String,
    onOpenPlayer: () -> Unit, onOpenFavorite: (AudioTrack) -> Unit, onRemoveFavorite: (AudioTrack) -> Unit, onToggle: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MPLAYER", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(5.dp))
                    ScreenHeader(tr(lang, "welcome"))
                    Text(tr(lang, "yourVibe"), color = Muted, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { if (hasTrack) onOpenPlayer() },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF21182E))
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(tr(lang, "recent").uppercase(), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(16.dp))
                    Text(tr(lang, "lastPlayed"), color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(5.dp))
                    Text((if (lastPlayedTitle.isNotBlank()) lastPlayedTitle else tr(lang, "noTrack")),
                        color = MainText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(cover, Modifier.size(82.dp), 15.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (hasTrack) title else tr(lang, "noTrack"), color = MainText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (hasTrack && artist.isNotBlank()) artist else tr(lang, "chooseTrack"), color = Muted, fontSize = 13.sp, maxLines = 2)
                        }
                        FilledIconButton(onClick = { if (hasTrack) onToggle() }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Color.White)) {
                            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(lang, "yourTracks"), color = MainText, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${favorites.size}", color = Muted, fontSize = 13.sp)
            }
            if (favorites.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                    Text(tr(lang, "favoritesEmpty"), color = Muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(18.dp))
                }
            }
        }
        items(favorites, key = { it.uri }) { track ->
            Card(modifier = Modifier.fillMaxWidth().clickable { onOpenFavorite(track) },
                colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Panel2), contentAlignment = Alignment.Center) { Icon(Icons.Filled.MusicNote, null, tint = Accent) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = MainText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist.ifBlank { tr(lang, "localFile") }, color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = { onRemoveFavorite(track) }) { Icon(Icons.Filled.Favorite, null, tint = Accent) }
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(lang: String, tracks: List<AudioTrack>, currentUri: String?, onImport: () -> Unit, onScan: () -> Unit, onOpenTrack: (AudioTrack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { ScreenHeader(tr(lang, "library"), "${tracks.size} ${if (lang == "ru") "треков на устройстве" else "tracks on device"}") }
            IconButton(onClick = onScan) { Icon(Icons.Filled.Refresh, if (lang == "ru") "Обновить" else "Refresh", tint = Accent) }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text(if (lang == "ru") "Добавить аудиофайл" else "Add audio file")
        }
        Spacer(Modifier.height(12.dp))
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (lang == "ru") "Музыка не найдена. Проверь разрешение и обнови список." else "No music found. Check permission and refresh.", color = Muted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(tracks.size) { index ->
                    val track = tracks[index]
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (track.uri == currentUri) Panel2 else Panel).clickable { onOpenTrack(track) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Accent.copy(alpha = .14f)), contentAlignment = Alignment.Center) { Icon(Icons.Filled.MusicNote, null, tint = Accent) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = MainText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.ifBlank { tr(lang, "localFile") }, color = Muted, fontSize = 12.sp, maxLines = 1)
                        }
                        Icon(if (track.uri == currentUri) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow, null, tint = Accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginsScreen(lang: String) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        ScreenHeader(tr(lang, "pluginCenter"), tr(lang, "pluginDesc"))
        Spacer(Modifier.height(24.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(Accent.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Extension, null, tint = Accent, modifier = Modifier.size(29.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(tr(lang, "comingSoon"), color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(7.dp))
                Text(tr(lang, "pluginRepoDesc"), color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        PluginInfoRow(Icons.Filled.Inventory2, tr(lang, "pluginLocal"), tr(lang, "comingSoon"))
        PluginInfoRow(Icons.Filled.CloudDownload, tr(lang, "pluginRepo"), "MPlayer-Plugins")
    }
}

@Composable
private fun PluginInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MainText, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Muted)
    }
}

@Composable
private fun SettingsScreen(
    lang: String, context: android.content.Context, onLanguage: (String) -> Unit,
    visualEffect: String, onEffectChange: (String) -> Unit,
    totalListenMs: Long, statsPlays: Int, statsTracks: Set<String>,
    eqBands: List<Float>, onEqBandChange: (Int, Float) -> Unit,
    bassStrength: Float, onBassChange: (Float) -> Unit,
    stereoStrength: Float, onStereoChange: (Float) -> Unit
) {
    var showGithubDialog by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    val prefs = remember { context.getSharedPreferences("mplayer_settings", android.content.Context.MODE_PRIVATE) }
    val names = if (lang == "ru") listOf("Красный","Оранжевый","Жёлтый","Зелёный","Бирюзовый","Синий","Индиго","Фиолетовый") else listOf("Red","Orange","Yellow","Green","Teal","Blue","Indigo","Violet")
    val gradients = if (lang == "ru") listOf("Фиолетовый","Синий","Красный","Зелёный","Оранжевый","Индиго","Розовый","Бирюзовый","Серый","Жёлтый") else listOf("Purple","Blue","Red","Green","Orange","Indigo","Pink","Teal","Gray","Yellow")
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(20.dp)) {
        if (panel == "stats") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { panel = "" }) { Icon(Icons.Filled.ArrowBack, null, tint = MainText) }
                ScreenHeader(if (lang == "ru") "Статистика" else "Statistics")
            }
            Spacer(Modifier.height(18.dp))
            val hours = totalListenMs / 3_600_000L
            val minutes = (totalListenMs / 60_000L) % 60L
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatsValueCard(if (lang == "ru") "Время" else "Listening time", "${hours}ч ${minutes}м", Modifier.weight(1f))
                StatsValueCard(if (lang == "ru") "Запуски" else "Plays", statsPlays.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            StatsValueCard(if (lang == "ru") "Уникальных треков" else "Unique tracks", statsTracks.size.toString(), Modifier.fillMaxWidth())
            Spacer(Modifier.height(22.dp))
            Text(if (lang == "ru") "Чаще всего включали" else "Most played", color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            val topTracks = statsTracks.mapNotNull { entry ->
                val split = entry.lastIndexOf("|")
                if (split > 0) (entry.substring(0, split) to (entry.substring(split + 1).toIntOrNull() ?: 0)) else null
            }.sortedByDescending { it.second }.take(10)
            if (topTracks.isEmpty()) Text(if (lang == "ru") "Статистика появится после прослушивания музыки." else "Statistics will appear after you listen to music.", color = Muted, fontSize = 13.sp)
            topTracks.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                    Text(item.first, color = MainText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.second}", color = Muted)
                }
            }
        } else if (panel == "equalizer") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { panel = "" }) { Icon(Icons.Filled.ArrowBack, null, tint = MainText) }
                ScreenHeader(if (lang == "ru") "Эквалайзер" else "Equalizer", if (lang == "ru") "Системная обработка звука" else "System audio processing")
            }
            Spacer(Modifier.height(18.dp))
            Text(if (lang == "ru") "Полосы частот" else "Frequency bands", color = Muted, fontSize = 13.sp)
            val bandNames = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
            eqBands.forEachIndexed { index, value ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(bandNames[index], color = MainText, modifier = Modifier.width(66.dp), fontSize = 12.sp)
                    Slider(value = value, onValueChange = { onEqBandChange(index, it) }, valueRange = -15f..15f, modifier = Modifier.weight(1f))
                    Text("%+.0f".format(value), color = Muted, modifier = Modifier.width(38.dp), fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(if (lang == "ru") "Усиление басов" else "Bass boost", color = MainText, fontWeight = FontWeight.SemiBold)
            Slider(value = bassStrength, onValueChange = onBassChange, valueRange = 0f..100f)
            Text("${bassStrength.toInt()}%", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Text(if (lang == "ru") "Стереорасширение" else "Stereo widening", color = MainText, fontWeight = FontWeight.SemiBold)
            Slider(value = stereoStrength, onValueChange = onStereoChange, valueRange = 0f..100f)
            Text("${stereoStrength.toInt()}%", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = {
                for (i in eqBands.indices) onEqBandChange(i, 0f)
                onBassChange(0f); onStereoChange(0f)
            }) { Text(if (lang == "ru") "Сбросить настройки" else "Reset settings") }
            Text(if (lang == "ru") "Эффекты применяются к текущей аудиосессии. Поддержка отдельных эффектов зависит от прошивки Android." else "Effects apply to the current audio session. Individual effects depend on Android firmware support.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        } else if (panel == "permissions") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { panel = "" }) { Icon(Icons.Filled.ArrowBack, if (lang == "ru") "Назад" else "Back", tint = MainText) }
                Column(Modifier.weight(1f)) {
                    ScreenHeader(if (lang == "ru") "О разрешениях…" else "About permissions",
                        if (lang == "ru") "Документ версии 1.1" else "Document version 1.1")
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(if (lang == "ru") "Зачем нужны разрешения" else "Why permissions are needed",
                color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(if (lang == "ru")
                "MPlayer использует системные возможности Android только для воспроизведения музыки, отображения визуализатора и работы аудиоэффектов. Ниже перечислены разрешения, объявленные приложением."
                else "MPlayer uses Android system capabilities for music playback, the visualizer and audio effects. The permissions declared by the app are listed below.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(18.dp))
            PermissionInfoCard(if (lang == "ru") "Музыкальные файлы" else "Music files",
                if (lang == "ru") "READ_MEDIA_AUDIO (Android 13 и новее) и READ_EXTERNAL_STORAGE (Android 12 и старее). Нужны, чтобы находить и показывать аудиофайлы в медиатеке. Для файлов, выбранных вручную, Android предоставляет отдельный доступ через системный выбор файла." else "READ_MEDIA_AUDIO (Android 13 and newer) and READ_EXTERNAL_STORAGE (Android 12 and older). These allow MPlayer to list audio files in your library. Files selected manually use Android's system file picker.")
            PermissionInfoCard(if (lang == "ru") "Визуализатор" else "Visualizer",
                if (lang == "ru") "RECORD_AUDIO используется системным API Android Visualizer для получения данных частот воспроизводимого звука. MPlayer не записывает речь с микрофона и не отправляет аудиоданные на сервер." else "RECORD_AUDIO is required by Android's Visualizer API to receive frequency data from audio being played. MPlayer does not record microphone conversations or upload audio.")
            PermissionInfoCard(if (lang == "ru") "Аудиоэффекты" else "Audio effects",
                if (lang == "ru") "MODIFY_AUDIO_SETTINGS позволяет подключать и настраивать системные аудиоэффекты, например эквалайзер и усиление баса. Само по себе это разрешение не даёт приложению доступ к личным файлам." else "MODIFY_AUDIO_SETTINGS allows MPlayer to configure system audio effects such as the equalizer and bass boost. It does not grant access to personal files.")
            PermissionInfoCard(if (lang == "ru") "Воспроизведение в фоне" else "Background playback",
                if (lang == "ru") "FOREGROUND_SERVICE и FOREGROUND_SERVICE_MEDIA_PLAYBACK нужны службе воспроизведения, чтобы музыка могла продолжать играть, когда приложение свёрнуто. Android показывает системное уведомление управления воспроизведением." else "FOREGROUND_SERVICE and FOREGROUND_SERVICE_MEDIA_PLAYBACK allow the playback service to keep music playing while the app is in the background. Android displays its media playback notification.")
            PermissionInfoCard(if (lang == "ru") "Интернет" else "Internet",
                if (lang == "ru") "INTERNET используется магазином плагинов для загрузки каталога и описаний плагинов с GitHub. Музыка, обложки, локальные файлы и личные данные не отправляются в репозиторий MPlayer." else "INTERNET is used by the plugin store to retrieve its catalog and plugin descriptions from GitHub. Music, cover art, local files and personal data are not sent to the MPlayer repository.")
            PermissionInfoCard(if (lang == "ru") "Уведомления" else "Notifications",
                if (lang == "ru") "MPlayer не запрашивает отдельное разрешение POST_NOTIFICATIONS. Уведомление управления фоновой музыкой относится к системной службе воспроизведения Android. Его отображение регулируется настройками Android." else "MPlayer does not request the POST_NOTIFICATIONS permission. The background media playback notification belongs to Android's playback service and is controlled by Android notification settings.")
            Spacer(Modifier.height(8.dp))
            Text(if (lang == "ru") "Локальная работа и безопасность" else "Local operation and security",
                color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(if (lang == "ru")
                "Музыка и выбранные файлы обрабатываются на устройстве. У MPlayer нет собственного сервера для хранения музыкальной библиотеки или профиля пользователя. Сетевое обращение предусмотрено для получения каталога плагинов с GitHub; оно не предназначено для передачи вашей музыки или личных данных. Вы можете пользоваться локальным проигрывателем без установки плагинов."
                else "Music and selected files are processed on your device. MPlayer has no own server for storing your music library or user profile. Network access is used to retrieve the plugin catalog from GitHub; it is not used to send your music or personal data. You can use the local player without installing plugins.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(16.dp))
            Text(if (lang == "ru") "MPlayer • Документ 1.1" else "MPlayer • Document 1.1",
                color = Muted, fontSize = 11.sp)
        } else {
            ScreenHeader(tr(lang,"settingsTitle"),tr(lang,"settings"))
            Spacer(Modifier.height(22.dp))
            Text(tr(lang,"language"),color=Muted,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(5.dp)) {
                listOf("ru" to tr(lang,"russian"),"en" to tr(lang,"english")).forEach { (code,label) ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if(lang==code) Accent else Color.Transparent).clickable { onLanguage(code) }.padding(13.dp),contentAlignment=Alignment.Center) { Text(label,color=if(lang==code) Color.White else Muted) }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsActionCard(if (lang == "ru") "Статистика" else "Statistics", if (lang == "ru") "История прослушиваний" else "Listening insights", panel == "stats", Modifier.weight(1f)) { panel = "stats" }
                SettingsActionCard(if (lang == "ru") "Эквалайзер" else "Equalizer", if (lang == "ru") "Настройка звучания" else "Sound tuning", panel == "equalizer", Modifier.weight(1f)) { panel = "equalizer" }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                SettingsActionCard(if(lang=="ru") "Темы" else "Themes",if(lang=="ru") "Цвета и градиенты" else "Colors and gradients",panel=="themes",Modifier.weight(1f)) { panel=if(panel=="themes") "" else "themes" }
                SettingsActionCard(if(lang=="ru") "Эффекты" else "Effects",if(lang=="ru") "Анимация фона" else "Background animation",panel=="effects",Modifier.weight(1f)) { panel=if(panel=="effects") "" else "effects" }
            }
            if(panel=="themes") {
                Spacer(Modifier.height(14.dp))
                Text(if(lang=="ru") "Цвета радуги" else "Rainbow colors",color=Muted,fontSize=13.sp)
                Spacer(Modifier.height(10.dp))
                for(row in 0..1) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    (row*4 until row*4+4).forEach { i ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Panel).clickable {
                            Accent=ThemeColors[i]; AppGradient=null
                            prefs.edit().putInt("theme_color_index",i).putInt("theme_gradient_index",-1).apply()
                        }.padding(vertical=11.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.size(29.dp).clip(CircleShape).background(ThemeColors[i]))
                            Text(names[i],color=Muted,fontSize=10.sp,maxLines=1)
                        }
                    }
                }
                Spacer(Modifier.height(17.dp))
                Text(if(lang=="ru") "10 градиентов" else "10 gradients",color=Muted,fontSize=13.sp)
                Spacer(Modifier.height(10.dp))
                for(row in 0..4) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    (row*2 until row*2+2).forEach { i ->
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Panel).clickable {
                            AppGradient=androidx.compose.ui.graphics.Brush.verticalGradient(ThemeGradients[i])
                            Accent=ThemeGradients[i].last()
                            prefs.edit().putInt("theme_gradient_index",i).apply()
                        }.padding(11.dp),verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp,30.dp).clip(RoundedCornerShape(8.dp)).background(androidx.compose.ui.graphics.Brush.linearGradient(ThemeGradients[i])))
                            Spacer(Modifier.width(7.dp))
                            Text(gradients[i],color=MainText,fontSize=11.sp,maxLines=1)
                        }
                    }
                }
            }
            if(panel=="effects") {
                Spacer(Modifier.height(14.dp))
                Text(if(lang=="ru") "Эффекты окружения" else "Ambient effects",color=Muted,fontSize=13.sp)
                Spacer(Modifier.height(8.dp))
                val effects=listOf("none" to (if(lang=="ru") "Выключено" else "Off"),"rain" to (if(lang=="ru") "Дождь" else "Rain"),"snow" to (if(lang=="ru") "Снег" else "Snow"),"leaves" to (if(lang=="ru") "Листопад" else "Falling leaves"))
                effects.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (key,label) ->
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if(visualEffect==key) Accent.copy(alpha=.2f) else Panel).clickable { onEffectChange(key) }.padding(15.dp),contentAlignment=Alignment.Center) {
                                Text(label,color=if(visualEffect==key) Accent else MainText,fontWeight=FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).clickable { panel="permissions" }.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Filled.Security,null,tint=Accent,modifier=Modifier.size(25.dp)); Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(if(lang=="ru") "О разрешениях…" else "About permissions…",color=MainText,fontWeight=FontWeight.SemiBold)
                    Text(if(lang=="ru") "Доступ к файлам и безопасность" else "File access and security",color=Muted,fontSize=11.sp)
                }
                Icon(Icons.Filled.ChevronRight,null,tint=Muted)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).clickable { showGithubDialog=true }.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Filled.Code,null,tint=Accent,modifier=Modifier.size(25.dp)); Spacer(Modifier.width(13.dp))
                Text(tr(lang,"sourceCode"),color=MainText,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f)); Icon(Icons.Filled.OpenInNew,null,tint=Muted)
            }
            Spacer(Modifier.height(20.dp))
            Text(tr(lang,"about"),color=Muted,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq,null,tint=Accent,modifier=Modifier.size(30.dp)); Spacer(Modifier.width(13.dp))
                Column { Text("MPlayer",color=MainText,fontWeight=FontWeight.Bold); Text(tr(lang,"version"),color=Muted,fontSize=12.sp) }
            }
        }
    }
    if(showGithubDialog) AlertDialog(onDismissRequest={showGithubDialog=false},title={Text(tr(lang,"sourceCode"))},text={Text(tr(lang,"githubQuestion"))},
        confirmButton={TextButton(onClick={showGithubDialog=false;runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/tower0tool-bit/MPlayer"))) }}) { Text(if(lang=="ru") "Перейти" else "Open") }},
        dismissButton={TextButton(onClick={showGithubDialog=false}) { Text(tr(lang,"cancel")) }},containerColor=Panel,titleContentColor=MainText,textContentColor=MainText)
}

@Composable
private fun StatsValueCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp)) {
        Text(title, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(7.dp))
        Text(value, color = MainText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PermissionInfoCard(title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(15.dp)).background(Panel).padding(15.dp)) {
        Text(title, color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Text(description, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun SettingsActionCard(title:String,subtitle:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(if(selected) Accent.copy(alpha=.18f) else Panel).clickable(onClick=onClick).padding(14.dp)) {
        Text(title,color=if(selected) Accent else MainText,fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(3.dp)); Text(subtitle,color=Muted,fontSize=10.sp,maxLines=1)
    }
}

@Composable
private fun WeatherEffectsOverlay(effect:String) {
    if(effect=="none") return
    val transition=androidx.compose.animation.core.rememberInfiniteTransition(label="ambient")
    val progress by transition.animateFloat(0f,1f,animationSpec=androidx.compose.animation.core.infiniteRepeatable(animation=tween(if(effect=="rain") 1100 else 5200,easing=androidx.compose.animation.core.LinearEasing)),label="ambientProgress")
    Canvas(Modifier.fillMaxSize()) {
        val count=if(effect=="rain") 42 else 28
        for(i in 0 until count) {
            val seed=(i*73%101)/101f
            val x=(seed*size.width+(if(effect=="leaves") progress*42f else 0f))%size.width
            val y=((i*137f/count+progress)%1f)*size.height
            when(effect) {
                "rain" -> drawLine(Accent.copy(alpha=.23f),androidx.compose.ui.geometry.Offset(x,y),androidx.compose.ui.geometry.Offset(x-4f,y+17f),1.3f)
                "snow" -> drawCircle(Color.White.copy(alpha=.48f),1.5f+(i%3)*.7f,androidx.compose.ui.geometry.Offset(x,y))
                "leaves" -> rotate((progress*360f+i*37f)%360f,androidx.compose.ui.geometry.Offset(x,y)) {
                    drawOval(listOf(Color(0xFFE5A34B),Color(0xFFB96B35),Color(0xFF8F9B45))[i%3].copy(alpha=.62f),androidx.compose.ui.geometry.Offset(x-3f,y-6f),androidx.compose.ui.geometry.Size(6f,12f))
                }
            }
        }
    }
}

@Composable
private fun NowPlaying(
    title: String, artist: String, cover: Bitmap?, playing: Boolean, position: Long, duration: Long,
    levels: SnapshotStateList<Float>, language: String, isFavorite: Boolean, allowTagEditing: Boolean, onToggleFavorite: () -> Unit,
    onBack: () -> Unit, onToggle: () -> Unit,
    onSeek: (Long) -> Unit, onRename: (String) -> Unit
) {
    var showRename by remember { mutableStateOf(false) }
    var edited by remember(title) { mutableStateOf(title) }
    var seek by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val progress = if (duration > 0) if (dragging) seek else (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Column(Modifier.fillMaxSize().pointerInput(Unit) {
        var drag = 0f
        detectVerticalDragGestures(onDragEnd = { if (drag > 90f) onBack(); drag = 0f }, onDragCancel = { drag = 0f }) { change, amount ->
            if (amount > 0) drag += amount else if (drag > 0f) drag = (drag + amount).coerceAtLeast(0f)
        }
    }.padding(horizontal = 22.dp).padding(top = 6.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, tr(language, "back"), tint = MainText) }
            Text(tr(language, "nowPlaying"), color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (allowTagEditing) IconButton(onClick = { edited = title; showRename = true }) { Icon(Icons.Filled.Edit, tr(language, "rename"), tint = Accent) }
        }
        Spacer(Modifier.height(12.dp))
        CoverArt(cover, Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(1f).clip(RoundedCornerShape(20.dp)), 20.dp, large = true)
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = MainText, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(artist.ifBlank { tr(language, "localFile") }, color = Muted, fontSize = 14.sp)
            }
            IconButton(onClick = onToggleFavorite) { Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, tr(language, if (isFavorite) "unfavorite" else "favorite"), tint = Accent) }
        }
        Spacer(Modifier.height(14.dp))
        Slider(value = progress, onValueChange = { seek = it; dragging = true }, onValueChangeFinished = {
            onSeek((seek * duration).toLong()); dragging = false
        }, enabled = duration > 0, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Panel2))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeLabel(if (dragging) (seek * duration).toLong() else position), color = Muted, fontSize = 11.sp)
            Text(timeLabel(duration), color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onSeek((position - 10_000L).coerceAtLeast(0L)) }) { Icon(Icons.Filled.Replay10, null, tint = MainText, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.width(24.dp))
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(66.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Color.White)) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(24.dp))
            IconButton(onClick = { onSeek((position + 10_000L).coerceAtMost(duration)) }) { Icon(Icons.Filled.Forward10, null, tint = MainText, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(20.dp))
        FrequencyVisualizer(levels, playing)
    }

    if (showRename) AlertDialog(
        onDismissRequest = { showRename = false },
        title = { Text(tr(language, "rename")) },
        text = { OutlinedTextField(value = edited, onValueChange = { edited = it }, singleLine = true, label = { Text(tr(language, "newName")) }) },
        confirmButton = { TextButton(onClick = { edited.trim().takeIf { it.isNotEmpty() }?.let(onRename); showRename = false }) { Text(tr(language, "save")) } },
        dismissButton = { TextButton(onClick = { showRename = false }) { Text(tr(language, "cancel")) } },
        containerColor = Panel, titleContentColor = MainText, textContentColor = MainText
    )
}

@Composable
private fun CoverArt(bitmap: Bitmap?, modifier: Modifier, radius: androidx.compose.ui.unit.Dp, large: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(Color(0xFF302342)), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize())
        else Icon(Icons.Filled.GraphicEq, null, tint = Accent, modifier = Modifier.size(if (large) 92.dp else 30.dp))
    }
}

@Composable
private fun MiniWaveform() {
    Row(Modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        val heights = listOf(5, 9, 14, 8, 18, 11, 7, 15, 19, 10, 6, 13, 17, 8, 12, 5, 15, 9, 18, 7, 12, 16, 8, 5, 13, 18, 9, 14, 6, 11, 17, 8)
        heights.forEachIndexed { i, h ->
            Box(Modifier.weight(1f).height(h.dp).clip(CircleShape).background(if (i < 11) Accent else Accent.copy(alpha = .35f)))
        }
    }
}

@Composable
private fun FrequencyVisualizer(levels: SnapshotStateList<Float>, playing: Boolean) {
    val animated = levels.mapIndexed { index, level ->
        animateFloatAsState(
            targetValue = if (playing) level else 0.025f,
            animationSpec = tween(durationMillis = 75 + (index % 5) * 18),
            label = "fftBar$index"
        ).value
    }
    Canvas(Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(horizontal = 10.dp, vertical = 10.dp)) {
        val count = animated.size
        if (count == 0) return@Canvas
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (count - 1)) / count
        animated.forEachIndexed { index, value ->
            val h = (size.height * value.coerceIn(.025f, 1f)).coerceAtLeast(2.dp.toPx())
            val x = index * (width + gap)
            val edgeFade = ((minOf(index, count - 1 - index) + 1) / 5f).coerceIn(.08f, 1f)
            drawRoundRect(
                color = Accent.copy(alpha = (.48f + value * .52f).coerceIn(.48f, 1f) * edgeFade),
                topLeft = androidx.compose.ui.geometry.Offset(x, size.height - h),
                size = androidx.compose.ui.geometry.Size(width, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(width / 2, width / 2)
            )
        }
    }
}

private fun timeLabel(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
