package app.mplayer

import android.Manifest
import android.app.DownloadManager
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.alpha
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.sin
import kotlin.math.cos
import java.security.MessageDigest

private var Bg by mutableStateOf(Color(0xFF0D0A14))
private var Panel by mutableStateOf(Color(0xFF1A1524))
private var Panel2 by mutableStateOf(Color(0xFF282035))
private var Accent by mutableStateOf(Color(0xFFB36BFF))
private var MainText by mutableStateOf(Color(0xFFF5F5F5))
private var Muted by mutableStateOf(Color(0xFFB9AEC9))

private data class MPlayerPalette(val bg: Long, val panel: Long, val panel2: Long, val accent: Long, val muted: Long)
private val MPLAYER_PALETTES = mapOf(
    "purple" to MPlayerPalette(0xFF0D0A14,0xFF1A1524,0xFF282035,0xFFB36BFF,0xFFB9AEC9),
    "blue" to MPlayerPalette(0xFF080E18,0xFF111F32,0xFF1B304B,0xFF5AA9FF,0xFFAFC9E8),
    "green" to MPlayerPalette(0xFF08120E,0xFF12241B,0xFF1D3528,0xFF55D69E,0xFFB1D8C4),
    "red" to MPlayerPalette(0xFF160A0C,0xFF291316,0xFF3A1D22,0xFFFF647C,0xFFE5B9C0),
    "orange" to MPlayerPalette(0xFF160F08,0xFF2A1D10,0xFF3B2A17,0xFFFFA64D,0xFFE5C6A5),
    "pink" to MPlayerPalette(0xFF160B13,0xFF291525,0xFF3B2036,0xFFFF78B7,0xFFE7BBD2),
    "cyan" to MPlayerPalette(0xFF071315,0xFF102528,0xFF19363A,0xFF4DDCE0,0xFFB1D9DA),
    "white" to MPlayerPalette(0xFF101114,0xFF1D1F23,0xFF2B2E34,0xFFE2E5EA,0xFFBEC3CC)
)
private fun applyMPlayerPalette(id: String) {
    val p = MPLAYER_PALETTES[id] ?: MPLAYER_PALETTES.getValue("purple")
    Bg = Color(p.bg); Panel = Color(p.panel); Panel2 = Color(p.panel2)
    Accent = Color(p.accent); MainText = Color(0xFFF5F5F5); Muted = Color(p.muted)
}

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
        "nowPlaying" -> if (ru) "Сейчас играет" else "Now playing"
        "playing" -> if (ru) "Воспроизводится" else "Playing"
        "paused" -> if (ru) "На паузе" else "Paused"
        "localFile" -> if (ru) "Локальный файл" else "Local file"
        "visualizer" -> if (ru) "АУДИОВИЗУАЛИЗАТОР" else "AUDIO VISUALIZER"
        "language" -> if (ru) "Язык приложения" else "App language"
        "popular" -> if (ru) "Популярное" else "Popular"
        "search" -> if (ru) "Поиск" else "Search"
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

private data class TrackCandidate(val track: AudioTrack, val size: Long, val duration: Long)

private fun audioContentHash(context: android.content.Context, uri: String): String? = runCatching {
    val digest = MessageDigest.getInstance("SHA-256")
    val input = context.contentResolver.openInputStream(Uri.parse(uri)) ?: return@runCatching null
    input.use { stream ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    digest.digest().joinToString("") { byte -> "%02x".format(byte) }
}.getOrNull()

private fun readDeviceTracks(context: android.content.Context): List<AudioTrack> {
    val candidates = mutableListOf<TrackCandidate>()
    val hidden = context.getSharedPreferences("mplayer_settings", android.content.Context.MODE_PRIVATE)
        .getStringSet("hidden_track_uris", emptySet()).orEmpty()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.IS_MUSIC)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.Audio.Media.RELATIVE_PATH)
        add(MediaStore.Audio.Media.MIME_TYPE)
        add(MediaStore.Audio.Media.SIZE)
        add(MediaStore.Audio.Media.DURATION)
    }.toTypedArray()
    context.contentResolver.query(
        collection,
        projection,
        "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.MIME_TYPE} LIKE ?",
        arrayOf("audio/%"),
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val excludedFolders = listOf(
            "recordings/", "recording/", "voice recorder", "voice_record",
            "callrecord", "call_record", "sound_recorder", "диктофон",
            "whatsapp voice notes", "telegram audio", "viber/voice"
        )
        val voiceName = Regex("^(ptt|aud|rec|voice)[-_ .]", RegexOption.IGNORE_CASE)
        while (cursor.moveToNext()) {
            val name = cursor.getString(nameCol).orEmpty()
            val path = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
            val searchable = "${path.lowercase()}/${name.lowercase()}"
            if (excludedFolders.any { searchable.contains(it) } ||
                voiceName.containsMatchIn(name) ||
                listOf("голосовое", "диктофон", "voice message", "voicemessage", "recording").any { name.contains(it, true) }
            ) continue

            val id = cursor.getLong(idCol)
            val uri = android.content.ContentUris.withAppendedId(collection, id).toString()
            if (uri in hidden) continue
            val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown track"
            val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: ""
            val size = cursor.getLong(sizeCol)
            val duration = cursor.getLong(durationCol)
            candidates.add(TrackCandidate(AudioTrack(uri, title, artist), size, duration))
        }
    }

    // Hash only files with matching sizes: identical audio content is removed from
    // the visible library while the original files remain untouched on the device.
    return candidates.groupBy {
        "${it.size}|${it.duration}|${it.track.title.trim().lowercase()}|${it.track.artist.trim().lowercase()}"
    }.values.flatMap { matchingMetadata ->
        if (matchingMetadata.size < 2 || matchingMetadata.first().size <= 0L) {
            matchingMetadata.map { it.track }
        } else {
            val seenHashes = mutableSetOf<String>()
            matchingMetadata.filter { candidate ->
                val hash = audioContentHash(context, candidate.track.uri)
                hash == null || seenHashes.add(hash)
            }.map { it.track }
        }
    }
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
    val libraryScanScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { applyMPlayerPalette(context.getSharedPreferences("mplayer_plugins", android.content.Context.MODE_PRIVATE).getString("theme_id", "purple") ?: "purple") }
    var splashVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(850)
        splashVisible = false
    }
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var showFirstLaunchWelcome by remember { mutableStateOf(!prefs.getBoolean("welcome_shown", false)) }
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
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { imageUri ->
            runCatching { context.contentResolver.takePersistableUriPermission(imageUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            cover = runCatching { context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            selectedUri?.let { prefs.edit().putString("cover_uri_$it", imageUri.toString()).apply() }
        }
    }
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
    var sharePopularChart by remember { mutableStateOf(prefs.getBoolean("share_popular_chart", false)) }
    var chartListenMs by remember { mutableLongStateOf(0L) }
    var chartSubmittedUri by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedUri, sharePopularChart) { chartListenMs = 0L; chartSubmittedUri = null }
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
        updated.add("$title|${count + 1}")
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
    val waveformSamples = remember { mutableStateListOf<Float>().apply { repeat(128) { add(0.02f) } } }
    var sessionId by remember { mutableIntStateOf(player.audioSessionId) }
    var activePlugins by remember {
        mutableStateOf(context.getSharedPreferences("mplayer_plugins", android.content.Context.MODE_PRIVATE)
            .getStringSet("active", emptySet())?.toSet() ?: emptySet())
    }
    var lyricsResult by remember { mutableStateOf<LyricsResult?>(null) }
    LaunchedEffect(selectedUri, selectedSong, artist, cover, "cover_art" in activePlugins) {
        if (selectedUri != null && cover == null && "cover_art" in activePlugins) {
            val saved = prefs.getString("cover_uri_$selectedUri", null)
            val savedBitmap = saved?.let { runCatching { context.contentResolver.openInputStream(Uri.parse(it))?.use { stream -> BitmapFactory.decodeStream(stream) } }.getOrNull() }
            if (savedBitmap != null) cover = savedBitmap
            else cover = CoverArtRepository.findCover(context, selectedSong, artist)
        }
    }
    var lyricsLoading by remember { mutableStateOf(false) }
    LaunchedEffect(selectedSong, artist, selectedUri, "lyrics" in activePlugins) {
        lyricsResult = null
        if (selectedUri != null && "lyrics" in activePlugins) {
            lyricsLoading = true
            lyricsResult = runCatching { LyricsRepository.search(selectedSong, artist) }.getOrNull()
            lyricsLoading = false
        } else lyricsLoading = false
    }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }

    LaunchedEffect(Unit) {
        if (!audioPermissionGranted) audioPermissionRequest.launch(audioPermission)
    }
    LaunchedEffect(audioPermissionGranted) {
        if (audioPermissionGranted) {
            deviceTracks = try {
                withContext(Dispatchers.IO) { readDeviceTracks(context) }
            } catch (_: Exception) {
                emptyList()
            }
        }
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
        sessionId = player.audioSessionId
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
            sessionId = player.audioSessionId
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
                if (sharePopularChart && selectedUri != null && chartSubmittedUri != selectedUri) {
                    chartListenMs += elapsed
                    if (chartListenMs >= 30_000L) {
                        chartSubmittedUri = selectedUri
                        PopularChartRepository.recordPlay(context, selectedSong, artist)
                    }
                }
            }
            previousPosition = currentPosition
            position = currentPosition
            duration = player.duration.takeIf { it > 0 } ?: 0L
            delay(500)
        }
    }

    DisposableEffect(player, permission, sessionId, isPlaying, activePlugins) {
        var visualizer: Visualizer? = null
        if (("spectrum_visualizer" in activePlugins || "waveform" in activePlugins) && permission && sessionId > 0 && isPlaying) {
            try {
                @Suppress("DEPRECATION")
                val effect = Visualizer(sessionId)
                @Suppress("DEPRECATION")
                effect.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                effect.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, rate: Int) {
                        if (waveform == null || waveform.isEmpty() || "waveform" !in activePlugins) return
                        val output = FloatArray(waveformSamples.size) { index ->
                            val start = index * waveform.size / waveformSamples.size
                            val end = ((index + 1) * waveform.size / waveformSamples.size).coerceAtLeast(start + 1).coerceAtMost(waveform.size)
                            var peak = 0f
                            for (sampleIndex in start until end) {
                                val amplitude = kotlin.math.abs((waveform[sampleIndex].toInt() and 0xFF) - 128) / 128f
                                if (amplitude > peak) peak = amplitude
                            }
                            peak.coerceIn(0.025f, 1f)
                        }
                        Handler(Looper.getMainLooper()).post { output.forEachIndexed { i, value -> waveformSamples[i] = value } }
                    }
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
                            output[i] = ((peak / 34.0).toFloat()).coerceIn(0.025f, 1f)
                        }
                        Handler(Looper.getMainLooper()).post {
                            output.forEachIndexed { i, value -> levels[i] = value }
                        }
                    }
                }, Visualizer.getMaxCaptureRate(), true, true)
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
        Box(Modifier.fillMaxSize().background(Bg)) {
        Scaffold(
            modifier = Modifier.fillMaxSize().background(Bg),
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
                                Triple(Icons.Filled.Search, "search", 2),
                                Triple(Icons.Filled.TrendingUp, "popular", 3),
                                Triple(Icons.Filled.Extension, "plugins", 4),
                                Triple(Icons.Filled.Settings, "settings", 5)
                            )
                            tabs.forEach { (icon, key, index) ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = { Icon(icon, contentDescription = tr(language, key)) },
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
            Box(Modifier.fillMaxSize().padding(padding).background(Bg)) {
                AnimatedContent(
                    targetState = isNowPlaying to selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "screen"
                ) { state ->
                    if (state.first) {
                        Box(Modifier.fillMaxSize()) {
                            NowPlaying(
                                title = selectedSong, artist = artist, cover = cover,
                                playing = isPlaying, position = position, duration = duration,
                                levels = levels, visualizerEnabled = "spectrum_visualizer" in activePlugins, waveformEnabled = "waveform" in activePlugins, waveformSamples = waveformSamples, language = language,
                                lyrics = lyricsResult, lyricsLoading = lyricsLoading,
                                lyricsEnabled = "lyrics" in activePlugins,
                                isFavorite = selectedUri?.let { uri -> favoriteEntries.any { it.substringBefore("|") == uri } } == true,
                                allowTagEditing = "tag_editor" in activePlugins,
                                allowCoverEditing = "cover_art" in activePlugins,
                                onSelectCover = { coverPicker.launch(arrayOf("image/*")) },
                                onToggleFavorite = { selectedUri?.let { toggleFavorite(it, selectedSong, artist) } },
                                onBack = { isNowPlaying = false },
                                onToggle = { if (player.isPlaying) player.pause() else player.play() },
                                onPreviousTrack = {
                                    val index = deviceTracks.indexOfFirst { it.uri == selectedUri }
                                    if (index > 0) playDeviceTrack(deviceTracks[index - 1])
                                    else if (index == 0 && position > 3_000L) player.seekTo(0L)
                                },
                                onNextTrack = {
                                    val index = deviceTracks.indexOfFirst { it.uri == selectedUri }
                                    if (index >= 0 && index < deviceTracks.lastIndex) playDeviceTrack(deviceTracks[index + 1])
                                },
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
                                onScan = {
                                    if (audioPermissionGranted) {
                                        libraryScanScope.launch {
                                            deviceTracks = try {
                                                withContext(Dispatchers.IO) { readDeviceTracks(context) }
                                            } catch (_: Exception) {
                                                emptyList()
                                            }
                                        }
                                    } else audioPermissionRequest.launch(audioPermission)
                                },
                                onOpenTrack = { playDeviceTrack(it) },
                                onRemoveTrack = { track ->
                                    val hidden = prefs.getStringSet("hidden_track_uris", emptySet()).orEmpty().toMutableSet()
                                    hidden.add(track.uri)
                                    prefs.edit().putStringSet("hidden_track_uris", hidden).apply()
                                    deviceTracks = deviceTracks.filterNot { it.uri == track.uri }
                                    val updatedFavorites = favoriteEntries.filterNot { it.substringBefore("|") == track.uri }.toSet()
                                    favoriteEntries = updatedFavorites
                                    prefs.edit().putStringSet("favorite_tracks", updatedFavorites).apply()
                                    if (selectedUri == track.uri) {
                                        player.stop()
                                        selectedUri = null
                                        isPlaying = false
                                        isNowPlaying = false
                                        cover = null
                                    }
                                })
                            2 -> SearchScreen(
                                language,
                                onPlay = { track ->
                                    val streamUrl = track.fullUrl ?: track.previewUrl
                                    if (!streamUrl.isNullOrBlank()) {
                                        selectedUri = streamUrl
                                        selectedSong = track.title
                                        artist = track.artist
                                        cover = null
                                        lastPlayedTitle = track.title
                                        prefs.edit().putString("last_played_title", track.title).apply()
                                        recordPlay(track.title)
                                        player.setMediaItem(MediaItem.fromUri(streamUrl))
                                        player.prepare()
                                        player.play()
                                        sessionId = player.audioSessionId
                                        isPlaying = true
                                        isNowPlaying = true
                                        if (!permission) permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onDownload = { track -> OnlineMusicRepository.download(context, track) }
                            )
                            3 -> PopularChartScreen(language)
                            4 -> PluginStoreScreen(language, context, onActivePluginsChanged = { activePlugins = it }, onThemeChanged = { applyMPlayerPalette(it) })
                            else -> SettingsScreen(
                                language, context,
                                sharePopularChart = sharePopularChart,
                                onSharePopularChart = { sharePopularChart = it; prefs.edit().putBoolean("share_popular_chart", it).apply() },
                                onLanguage = { language = it; prefs.edit().putString("language", it).apply() },
                                totalListenMs = totalListenMs, statsPlays = statsPlays, statsTracks = statsTracks,
                                eqBands = eqBands,
                                onEqBandChange = { index, value -> eqBands[index] = value; prefs.edit().putFloat("eq_band_${index}", value).apply() },
                                bassStrength = bassStrength,
                                onBassChange = { bassStrength = it; prefs.edit().putFloat("eq_bass", it).apply() },
                                stereoStrength = stereoStrength,
                                onStereoChange = { stereoStrength = it; prefs.edit().putFloat("eq_stereo", it).apply() }
                            )
                        }
                    }
                }
            }
        }
        if (showFirstLaunchWelcome) {
            AlertDialog(onDismissRequest = { showFirstLaunchWelcome = false; prefs.edit().putBoolean("welcome_shown", true).apply() },
                title = { Text(if (language == "ru") "Добро пожаловать в MPlayer" else "Welcome to MPlayer") },
                text = { Text(if (language == "ru") "Твой локальный музыкальный плеер. Добавляй музыку с устройства, создавай избранное и настраивай звучание. Файлы остаются на твоём устройстве." else "Your local music player. Add music from your device, build your favorites and tune the sound. Your files stay on your device.") },
                confirmButton = { TextButton(onClick = { showFirstLaunchWelcome = false; prefs.edit().putBoolean("welcome_shown", true).apply() }) { Text(if (language == "ru") "Начать" else "Get started") } },
                containerColor = Panel, titleContentColor = MainText, textContentColor = Muted)
        }
        if (splashVisible) {
            MPlayerStartupSplash()
        }
        }
    }
}

@Composable
private fun MPlayerStartupSplash() {
    val wordAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(420),
        label = "startupWordAlpha"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF050408)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "MPlayer",
            modifier = Modifier.alpha(wordAlpha),
            color = Color(0xFFEDE5F7),
            fontSize = 38.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1.4).sp
        )
    }
}

@Composable
private fun AmbientBeatBackground(levels: SnapshotStateList<Float>, playing: Boolean) {
    val energy = if (playing && levels.isNotEmpty()) levels.average().toFloat().coerceIn(0f, 1f) else 0f
    val pulse by animateFloatAsState(
        targetValue = energy,
        animationSpec = tween(durationMillis = 180),
        label = "ambientBeatPulse"
    )
    Canvas(Modifier.fillMaxSize()) {
        val strength = (0.20f + pulse * 0.20f).coerceIn(0.20f, 0.40f)
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(Color(0xFF8E35D8).copy(alpha = strength), Color(0xFF4B237A).copy(alpha = strength * 0.55f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.30f),
                radius = size.maxDimension * 0.82f
            )
        )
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
private fun LibraryScreen(
    lang: String,
    tracks: List<AudioTrack>,
    currentUri: String?,
    onImport: () -> Unit,
    onScan: () -> Unit,
    onOpenTrack: (AudioTrack) -> Unit,
    onRemoveTrack: (AudioTrack) -> Unit
) {
    var pendingRemoval by remember { mutableStateOf<AudioTrack?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ScreenHeader(
                    tr(lang, "library"),
                    "${tracks.size} ${if (lang == "ru") "треков" else "tracks"}"
                )
            }
            IconButton(onClick = onScan) {
                Icon(Icons.Filled.Refresh, if (lang == "ru") "Обновить" else "Refresh", tint = Accent)
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onImport,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(if (lang == "ru") "Добавить аудиофайл" else "Add audio file")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (lang == "ru") "Дубликаты скрываются автоматически. Голосовые сообщения и записи диктофона не добавляются." else "Duplicates are hidden automatically. Voice messages and recorder files are excluded.",
            color = Muted,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (lang == "ru") "Музыка не найдена. Проверь разрешение и обнови список." else "No music found. Check permission and refresh.",
                    color = Muted
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(tracks, key = { it.uri }) { track ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (track.uri == currentUri) Panel2 else Panel)
                            .clickable { onOpenTrack(track) }
                            .padding(start = 12.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Accent.copy(alpha = .14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.MusicNote, null, tint = Accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = MainText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.ifBlank { tr(lang, "localFile") }, color = Muted, fontSize = 12.sp, maxLines = 1)
                        }
                        Icon(
                            if (track.uri == currentUri) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                            null,
                            tint = Accent
                        )
                        IconButton(onClick = { pendingRemoval = track }) {
                            Icon(Icons.Filled.DeleteOutline, if (lang == "ru") "Удалить из библиотеки" else "Remove from library", tint = Muted)
                        }
                    }
                }
            }
        }
    }
    pendingRemoval?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(if (lang == "ru") "Убрать трек?" else "Remove track?") },
            text = {
                Text(
                    if (lang == "ru") "«${track.title}» будет убран из библиотеки MPlayer. Файл останется на устройстве."
                    else "“${track.title}” will be removed from the MPlayer library. The file will stay on your device."
                )
            },
            confirmButton = {
                TextButton(onClick = { onRemoveTrack(track); pendingRemoval = null }) {
                    Text(if (lang == "ru") "Удалить из библиотеки" else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(if (lang == "ru") "Отмена" else "Cancel")
                }
            },
            containerColor = Panel,
            titleContentColor = MainText,
            textContentColor = Muted
        )
    }
}

@Composable
private fun PopularChartScreen(lang: String) {
    var period by remember { mutableStateOf("all") }
    var tracks by remember { mutableStateOf<List<PopularTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(period, refreshKey) {
        loading = true
        tracks = PopularChartRepository.loadChart(period, 50)
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ScreenHeader(if (lang == "ru") "Популярное" else "Popular",
                    if (lang == "ru") "Общий чарт пользователей MPlayer" else "MPlayer community chart")
            }
            IconButton(onClick = { refreshKey++ }) {
                Icon(Icons.Filled.Refresh, if (lang == "ru") "Обновить" else "Refresh", tint = Accent)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to (if (lang == "ru") "Всё время" else "All time"),
                "week" to (if (lang == "ru") "Неделя" else "Week"),
                "month" to (if (lang == "ru") "Месяц" else "Month")).forEach { (value, label) ->
                FilterChip(selected = period == value, onClick = { period = value }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent.copy(alpha = .22f), selectedLabelColor = Accent))
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            !PopularChartRepository.isConfigured -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.CloudOff, null, tint = Accent, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(if (lang == "ru") "Онлайн-чарт ещё не подключён" else "Online chart is not connected yet",
                            color = MainText, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(if (lang == "ru") "Подключим бесплатный сервер Supabase — после этого здесь появится общий рейтинг." else "Connect the free Supabase backend to show the shared ranking here.",
                            color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
            tracks.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (lang == "ru") "Пока нет прослушиваний. Чарт заполнится, когда пользователи начнут делиться статистикой." else "No plays yet. The chart will fill as users opt in to share listening stats.",
                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(tracks, key = { it.key }) { track ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${tracks.indexOf(track) + 1}", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp))
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Panel2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.MusicNote, null, tint = Accent)
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = MainText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.ifBlank { if (lang == "ru") "Неизвестный исполнитель" else "Unknown artist" },
                                color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(track.plays.toString(), color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}


@Composable
private fun SearchScreen(
    lang: String,
    onPlay: (OnlineTrack) -> Unit,
    onDownload: (OnlineTrack) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showWebDownloader by remember { mutableStateOf(false) }
    var webSource by remember { mutableStateOf("hitmo") }
    var showSourceWarning by remember { mutableStateOf(false) }
    if (showWebDownloader) {
        BackHandler(enabled = true) { showWebDownloader = false }
        WebDownloaderScreen(lang = lang, source = webSource, onBack = { showWebDownloader = false })
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 22.dp)) {
        ScreenHeader(if (lang == "ru") "Поиск музыки" else "Music search",
            if (lang == "ru") "Музыка из интернет-каталогов" else "Discover music online")
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(if (lang == "ru") "Название или исполнитель" else "Track or artist") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Accent) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent, unfocusedBorderColor = Panel2,
                    focusedTextColor = MainText, unfocusedTextColor = MainText,
                    focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted
                )
            )
            FilledIconButton(
                onClick = {
                    val term = query.trim()
                    if (term.length >= 2) scope.launch {
                        loading = true
                        searched = true
                        error = false
                        val found = runCatching { OnlineMusicRepository.search(term) }
                        results = found.getOrDefault(emptyList())
                        error = found.isFailure
                        loading = false
                    }
                },
                enabled = query.trim().length >= 2 && !loading,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent)
            ) { Icon(Icons.Filled.ArrowForward, if (lang == "ru") "Искать" else "Search") }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = { webSource = "hitmo"; showSourceWarning = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Accent.copy(alpha = 0.16f), contentColor = Accent),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Public, null)
                Spacer(Modifier.width(6.dp))
                Text("Hitmo", maxLines = 1)
            }
            FilledTonalButton(
                onClick = { webSource = "jamendo"; showSourceWarning = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Accent.copy(alpha = 0.16f), contentColor = Accent),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.LibraryMusic, null)
                Spacer(Modifier.width(6.dp))
                Text("Jamendo", maxLines = 1)
            }
        }
        if (showSourceWarning) {
            AlertDialog(
                onDismissRequest = { showSourceWarning = false },
                title = { Text(if (webSource == "hitmo") "Сторонний источник Hitmo" else "Jamendo") },
                text = {
                    Text(
                        if (webSource == "hitmo")
                            "Вы открываете сторонний сайт Hitmo. MPlayer не проверяет права на размещение отдельных треков. Используйте только материалы, которые разрешено скачивать. Если сам сайт предлагает кнопку скачивания, MPlayer сможет принять этот файл через системный загрузчик. Скачивай только материалы, на которые у тебя есть права."
                        else
                            "Jamendo предоставляет музыку на условиях лицензий авторов. Перед скачиванием проверьте условия лицензии конкретной композиции."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showSourceWarning = false; showWebDownloader = true }) {
                        Text(if (lang == "ru") "Продолжить" else "Continue")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSourceWarning = false }) {
                        Text(if (lang == "ru") "Отмена" else "Cancel")
                    }
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (lang == "ru") "В Hitmo открой страницу нужного трека и нажми предлагаемую сайтом кнопку скачивания. Файл попадёт в папку Музыка/MPlayer." else "Open a track on Hitmo and use the site's own download button. The file will be saved to Music/MPlayer.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (lang == "ru") "Поиск по SoundCloud, VK, Яндекс Музыке, Звуку, Spotify и другим сайтам. Стрелка откроет страницу источника; скачивание доступно только там, где оно разрешено." else "Search SoundCloud, VK, Yandex Music, ZVUK, Spotify and more. Open source pages with the arrow; downloads are enabled only where permitted.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp
        )
        Spacer(Modifier.height(12.dp))
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (lang == "ru") "Не удалось выполнить поиск. Проверь подключение и попробуй ещё раз." else "Search failed. Check your connection and try again.", color = Muted)
            }
            searched && results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (lang == "ru") "Ничего не найдено." else "No results found.", color = Muted)
            }
            !searched -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.TravelExplore, null, tint = Accent, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (lang == "ru") "Найди музыку по всему интернету" else "Search music across the web", color = MainText, fontWeight = FontWeight.SemiBold)
                    Text(if (lang == "ru") "Каталоги, музыкальные сервисы и открытые загрузки." else "Catalogues, streaming services and open downloads.", color = Muted, fontSize = 12.sp)
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(results, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OnlineTrackArtwork(track.artworkUrl, Modifier.size(54.dp))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = MainText, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.ifBlank { track.album }, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.source, color = Accent, fontSize = 10.sp, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { onPlay(track) }, enabled = track.previewUrl != null || track.fullUrl != null) {
                                Icon(Icons.Filled.PlayCircle, if (lang == "ru") "Слушать" else "Play", tint = Accent, modifier = Modifier.size(29.dp))
                            }
                            if (track.downloadUrl != null) {
                                IconButton(onClick = { onDownload(track) }) {
                                    Icon(Icons.Filled.Download, if (lang == "ru") "Скачать" else "Download", tint = Muted)
                                }
                            } else if (track.storeUrl != null) {
                                IconButton(onClick = {
                                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(track.storeUrl))) }
                                }) {
                                    Icon(Icons.Filled.OpenInNew, if (lang == "ru") "Открыть источник" else "Open source", tint = Muted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebDownloaderScreen(lang: String, source: String, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val startUrl = if (source == "hitmo") "https://ru.hitmoxx.com/" else "https://www.jamendo.com/start"
    val sourceLabel = if (source == "hitmo") "Hitmo" else "Jamendo"
    var pageTitle by remember { mutableStateOf(sourceLabel) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    BackHandler(enabled = true) {
        val current = webView
        if (current?.canGoBack() == true) current.goBack() else onBack()
    }
    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, if (lang == "ru") "Назад" else "Back", tint = MainText) }
            Column(Modifier.weight(1f)) {
                Text(pageTitle, color = MainText, fontWeight = FontWeight.SemiBold)
                Text(if (source == "hitmo") "ru.hitmoxx.com" else "jamendo.com", color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { webView?.reload() }) {
                Icon(Icons.Filled.Refresh, if (lang == "ru") "Обновить" else "Reload", tint = Accent)
            }
            IconButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(startUrl))) }
            }) { Icon(Icons.Filled.OpenInBrowser, if (lang == "ru") "Открыть в браузере" else "Open in browser", tint = Muted) }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webView = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    webChromeClient = object : WebChromeClient() {
                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) pageTitle = title
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                            if (url.isNullOrBlank()) return false
                            val uri = Uri.parse(url)
                            if (uri.scheme == "http" || uri.scheme == "https") return false
                            return true
                        }
                    }
                    if (source == "hitmo" || source == "jamendo") setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                        runCatching {
                            val request = DownloadManager.Request(Uri.parse(url))
                            val cookies = CookieManager.getInstance().getCookie(url)
                            if (!cookies.isNullOrBlank()) request.addRequestHeader("Cookie", cookies)
                            if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
                            request.setMimeType(mimeType)
                            val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
                            request.setTitle(filename)
                            request.setDescription(if (lang == "ru") "Загрузка через MPlayer • проверь права на файл" else "Downloading with MPlayer")
                            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            request.setAllowedOverMetered(true)
                            request.setAllowedOverRoaming(false)
                            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "MPlayer/$filename")
                            val manager = ctx.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
                            manager.enqueue(request)
                            android.widget.Toast.makeText(ctx, if (lang == "ru") "Загрузка добавлена" else "Download started", android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            android.widget.Toast.makeText(ctx, if (lang == "ru") "Не удалось начать загрузку" else "Could not start download", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                    loadUrl(startUrl)
                }
            },
            update = { view -> webView = view }
        )
    }
}

@Composable
private fun OnlineTrackArtwork(url: String?, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = if (url.isNullOrBlank()) null else OnlineMusicRepository.loadArtwork(url)
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Panel2), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.MusicNote, null, tint = Accent)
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
    lang: String, context: android.content.Context,
    sharePopularChart: Boolean, onSharePopularChart: (Boolean) -> Unit,
    onLanguage: (String) -> Unit,
    totalListenMs: Long, statsPlays: Int, statsTracks: Set<String>,
    eqBands: List<Float>, onEqBandChange: (Int, Float) -> Unit,
    bassStrength: Float, onBassChange: (Float) -> Unit,
    stereoStrength: Float, onStereoChange: (Float) -> Unit
) {
    var showGithubDialog by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    val prefs = remember { context.getSharedPreferences("mplayer_settings", android.content.Context.MODE_PRIVATE) }
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(20.dp)) {
        if (panel == "profile") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { panel = "" }) { Icon(Icons.Filled.ArrowBack, null, tint = MainText) }
                ScreenHeader(if (lang == "ru") "Профиль MPlayer" else "MPlayer profile")
            }
            Spacer(Modifier.height(14.dp))
            ProfileScreen(lang, context)
        } else if (panel == "stats") {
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
            val eqPresets = listOf(
                (if (lang == "ru") "Ровный" else "Flat") to listOf(0f, 0f, 0f, 0f, 0f),
                (if (lang == "ru") "Басы" else "Bass") to listOf(10f, 7f, 0f, -2f, -3f),
                (if (lang == "ru") "Вокал" else "Vocal") to listOf(-3f, 0f, 6f, 8f, 3f),
                (if (lang == "ru") "Высокие" else "Treble") to listOf(-4f, -2f, 0f, 6f, 10f)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                eqPresets.forEach { (name, values) ->
                    TextButton(
                        onClick = { values.forEachIndexed { index, value -> onEqBandChange(index, value) } },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                    ) { Text(name, fontSize = 11.sp, maxLines = 1) }
                }
            }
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
                if (lang == "ru") "INTERNET нужен для поиска музыки в онлайн-каталогах и загрузки обложек/доступных записей. Также, только если вы включили участие в общем чарте, отправляется название трека и исполнитель после 30 секунд прослушивания. Локальные аудиофайлы не отправляются." else "INTERNET is used for the plugin catalog and, only if you opt in to the shared chart, to send a track title and artist after 30 seconds of listening. Audio, covers and files are never uploaded.")
            PermissionInfoCard(if (lang == "ru") "Уведомления" else "Notifications",
                if (lang == "ru") "MPlayer не запрашивает отдельное разрешение POST_NOTIFICATIONS. Уведомление управления фоновой музыкой относится к системной службе воспроизведения Android. Его отображение регулируется настройками Android." else "MPlayer does not request the POST_NOTIFICATIONS permission. The background media playback notification belongs to Android's playback service and is controlled by Android notification settings.")
            Spacer(Modifier.height(8.dp))
            Text(if (lang == "ru") "Локальная работа и безопасность" else "Local operation and security",
                color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(if (lang == "ru")
                "Музыка и выбранные файлы обрабатываются на устройстве. При выключенном переключателе общего чарта статистика не отправляется. Если вы добровольно включите участие, после 30 секунд реального воспроизведения на сервер отправятся только название трека, исполнитель и случайный идентификатор установки для защиты от повторного учёта. Аудио, обложки и файлы не передаются. Участие можно отключить в любой момент."
                else "Music and selected files are processed on your device. MPlayer has no own server for storing your music library or user profile. Network access is used to retrieve the plugin catalog from GitHub; it is not used to send your music or personal data. You can use the local player without installing plugins.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(16.dp))
            Text(if (lang == "ru") "MPlayer • Документ 1.1" else "MPlayer • Document 1.1",
                color = Muted, fontSize = 11.sp)
        } else {
            ScreenHeader(tr(lang,"settingsTitle"),tr(lang,"settings"))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).clickable { panel = "profile" }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountCircle, null, tint = Accent, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (lang == "ru") "Мой профиль" else "My profile", color = MainText, fontWeight = FontWeight.SemiBold)
                    Text(if (lang == "ru") "Аккаунт, имя и @username" else "Account, name and @username", color = Muted, fontSize = 11.sp)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = Muted)
            }
            Spacer(Modifier.height(22.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(tr(lang, "language"), color = MainText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("ru" to tr(lang, "russian"), "en" to tr(lang, "english")).forEach { (code, label) ->
                            Box(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (lang == code) Accent else Panel2)
                                    .clickable { onLanguage(code) }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = if (lang == code) Color.White else MainText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (lang == "ru") "Общий чарт MPlayer" else "MPlayer shared chart", color = MainText, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(if (lang == "ru") "Отправлять название и исполнителя после 30 секунд прослушивания. Музыка и файлы не отправляются." else "Share track title and artist after 30 seconds of listening. Audio and files are never uploaded.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                Switch(checked = sharePopularChart, onCheckedChange = onSharePopularChart)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsActionCard(if (lang == "ru") "Статистика" else "Statistics", if (lang == "ru") "История прослушиваний" else "Listening insights", panel == "stats", Modifier.weight(1f)) { panel = "stats" }
                SettingsActionCard(if (lang == "ru") "Эквалайзер" else "Equalizer", if (lang == "ru") "Настройка звучания" else "Sound tuning", panel == "equalizer", Modifier.weight(1f)) { panel = "equalizer" }
            }
            Spacer(Modifier.height(12.dp))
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
private fun NowPlaying(
    title: String, artist: String, cover: Bitmap?, playing: Boolean, position: Long, duration: Long,
    levels: SnapshotStateList<Float>, visualizerEnabled: Boolean, waveformEnabled: Boolean, waveformSamples: SnapshotStateList<Float>, language: String, lyrics: LyricsResult?, lyricsLoading: Boolean, lyricsEnabled: Boolean,
    isFavorite: Boolean, allowTagEditing: Boolean, allowCoverEditing: Boolean, onSelectCover: () -> Unit, onToggleFavorite: () -> Unit,
    onBack: () -> Unit, onToggle: () -> Unit,
    onPreviousTrack: () -> Unit, onNextTrack: () -> Unit,
    onSeek: (Long) -> Unit, onRename: (String) -> Unit
) {
    var showRename by remember { mutableStateOf(false) }
    val textMotionPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("mplayer_plugins", android.content.Context.MODE_PRIVATE)
    val textMotionStyle = remember { textMotionPrefs.getString("text_motion_style", "fade") ?: "fade" }
    var typedTitleLength by remember(title, textMotionStyle) { mutableIntStateOf(if (textMotionStyle == "typewriter") 0 else title.length) }
    LaunchedEffect(title, textMotionStyle) {
        if (textMotionStyle == "typewriter") {
            typedTitleLength = 0
            for (index in title.indices) { delay(24); typedTitleLength = index + 1 }
        } else typedTitleLength = title.length
    }
    var showLyrics by remember { mutableStateOf(false) }
    var edited by remember(title) { mutableStateOf(title) }
    var seek by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val progress = if (duration > 0) if (dragging) seek else (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Box(Modifier.fillMaxSize()) {
        // Dynamic Cover Art: softly blurred artwork becomes an ambient backdrop.
        if (cover != null) {
            Image(
                bitmap = cover!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(42.dp).alpha(0.30f)
            )
            Box(Modifier.fillMaxSize().background(Bg.copy(alpha = 0.78f)))
        }
        if (visualizerEnabled) BackgroundSpectrumVisualizer(levels, playing, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().pointerInput(Unit) {
            var drag = 0f
            detectVerticalDragGestures(onDragEnd = { if (drag > 90f) onBack(); drag = 0f }, onDragCancel = { drag = 0f }) { change, amount ->
                if (amount > 0) drag += amount else if (drag > 0f) drag = (drag + amount).coerceAtLeast(0f)
            }
        }.padding(horizontal = 22.dp).padding(top = 8.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, tr(language, "back"), tint = MainText) }
                }
                Text(
                    tr(language, "nowPlaying"),
                    color = Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Row {
                        if (allowCoverEditing) IconButton(onClick = onSelectCover) { Icon(Icons.Filled.Image, if (language == "ru") "Выбрать обложку" else "Choose cover", tint = Accent) }
                        if (allowTagEditing) IconButton(onClick = { edited = title; showRename = true }) {
                            Icon(Icons.Filled.Edit, tr(language, "rename"), tint = Accent)
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val lyricsVisible = showLyrics && lyricsEnabled
                // Reserve a little extra room below the lyrics panel so it sits
                // visibly higher between the cover and the playback controls.
                val lyricsSpace = if (lyricsVisible) 166.dp else 0.dp
                val coverSide = minOf(maxWidth, (maxHeight - lyricsSpace).coerceAtLeast(0.dp) * 0.90f)
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CoverArt(
                            cover,
                            Modifier.size(coverSide).alpha(0.88f),
                            20.dp,
                            large = true
                        )
                        if (playing) AmbientParticleField(levels, Modifier.size(coverSide))
                    }
                    if (lyricsVisible) {
                        LyricsCoverPanel(
                            lyrics, lyricsLoading, position, language,
                            modifier = Modifier.fillMaxWidth().height(124.dp)
                        )
                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = title,
                        transitionSpec = {
                            when (textMotionStyle) {
                                "slide" -> (fadeIn(tween(260)) + androidx.compose.animation.slideInVertically(tween(300)) { it / 3 }) togetherWith (fadeOut(tween(180)) + androidx.compose.animation.slideOutVertically(tween(220)) { -it / 4 })
                                "scale" -> (fadeIn(tween(260)) + androidx.compose.animation.scaleIn(tween(300), initialScale = 0.88f)) togetherWith (fadeOut(tween(180)) + androidx.compose.animation.scaleOut(tween(220), targetScale = 1.06f))
                                "none" -> androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                else -> fadeIn(tween(300)) togetherWith fadeOut(tween(220))
                            }
                        },
                        label = "textMotionTitle"
                    ) { animatedTitle ->
                        Text(if (textMotionStyle == "typewriter" && animatedTitle == title) animatedTitle.take(typedTitleLength) else animatedTitle, color = MainText, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(artist.ifBlank { tr(language, "localFile") }, color = Muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (lyricsEnabled) {
                    IconButton(onClick = { showLyrics = !showLyrics }) {
                        Icon(Icons.Filled.TextFields, if (language == "ru") "Показать текст песни" else "Show lyrics",
                            tint = if (showLyrics) Accent else Muted)
                    }
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        tr(language, if (isFavorite) "unfavorite" else "favorite"), tint = Accent)
                }
            }
            val smoothProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(durationMillis = 480, easing = androidx.compose.animation.core.LinearEasing),
                label = "smoothPlaybackProgress"
            )
            if (waveformEnabled) {
                TrackWaveform(samples = waveformSamples, progress = progress, enabled = duration > 0,
                    onSeek = { fraction -> seek = fraction; dragging = false; onSeek((fraction * duration).toLong()) },
                    onDragSeek = { fraction -> seek = fraction; dragging = true },
                    onDragFinished = { onSeek((seek * duration).toLong()); dragging = false })
            } else {
                Slider(value = if (dragging) seek else smoothProgress, onValueChange = { seek = it; dragging = true }, onValueChangeFinished = {
                    onSeek((seek * duration).toLong()); dragging = false
                }, enabled = duration > 0, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Panel2))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(timeLabel(if (dragging) (seek * duration).toLong() else position), color = Muted, fontSize = 11.sp)
                Text(timeLabel(duration), color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSeek((position - 10_000L).coerceAtLeast(0L)) }) {
                    Icon(Icons.Filled.Replay10, if (language == "ru") "Назад на 10 секунд" else "Back 10 seconds", tint = MainText, modifier = Modifier.size(27.dp))
                }
                IconButton(onClick = onPreviousTrack) {
                    Icon(Icons.Filled.SkipPrevious, if (language == "ru") "Предыдущий трек" else "Previous track", tint = MainText, modifier = Modifier.size(30.dp))
                }
                FilledIconButton(onClick = onToggle, modifier = Modifier.size(66.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Color.White)) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onNextTrack) {
                    Icon(Icons.Filled.SkipNext, if (language == "ru") "Следующий трек" else "Next track", tint = MainText, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { onSeek((position + 10_000L).coerceAtMost(duration)) }) {
                    Icon(Icons.Filled.Forward10, if (language == "ru") "Вперёд на 10 секунд" else "Forward 10 seconds", tint = MainText, modifier = Modifier.size(27.dp))
                }
            }
        }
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
private fun LyricsCoverPanel(lyrics: LyricsResult?, loading: Boolean, position: Long, language: String, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            loading -> CircularProgressIndicator(color = Accent, strokeWidth = 2.dp)
            lyrics == null || lyrics.lines.isEmpty() -> Text(
                if (language == "ru") "Текст песни не найден" else "Lyrics not found",
                color = MainText.copy(alpha = .72f), fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            else -> {
                val activeIndex = if (lyrics.synchronized) {
                    lyrics.lines.indexOfLast { line -> line.timeMs?.let { it <= position } == true }.coerceAtLeast(0)
                } else 0
                AnimatedContent(
                    targetState = activeIndex,
                    transitionSpec = {
                        if (targetState >= initialState) {
                            (fadeIn(tween(220)) + androidx.compose.animation.slideInVertically(tween(220)) { it / 6 }) togetherWith
                                (fadeOut(tween(180)) + androidx.compose.animation.slideOutVertically(tween(180)) { -it / 6 })
                        } else {
                            (fadeIn(tween(220)) + androidx.compose.animation.slideInVertically(tween(220)) { -it / 6 }) togetherWith
                                (fadeOut(tween(180)) + androidx.compose.animation.slideOutVertically(tween(180)) { it / 6 })
                        }
                    },
                    label = "lyricLineTransition",
                    modifier = Modifier.fillMaxWidth()
                ) { index ->
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        lyrics.lines.getOrNull(index - 1)?.let {
                            Text(it.text, color = MainText.copy(alpha = .28f), fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(5.dp))
                        }
                        Text(
                            lyrics.lines.getOrNull(index)?.text.orEmpty(),
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                            color = Color.White, fontSize = 18.sp, lineHeight = 23.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        lyrics.lines.getOrNull(index + 1)?.let {
                            Spacer(Modifier.height(5.dp))
                            Text(it.text, color = MainText.copy(alpha = .28f), fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverArt(bitmap: Bitmap?, modifier: Modifier, radius: androidx.compose.ui.unit.Dp, large: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(Color(0xFF302342)), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize())
        else Icon(Icons.Filled.GraphicEq, null, tint = Accent, modifier = Modifier.size(if (large) 92.dp else 30.dp))
    }
}

@Composable
private fun TrackWaveform(
    samples: List<Float>, progress: Float, enabled: Boolean,
    onSeek: (Float) -> Unit, onDragSeek: (Float) -> Unit, onDragFinished: () -> Unit
) {
    Canvas(
        Modifier.fillMaxWidth().height(58.dp)
            .pointerInput(enabled, samples.size) {
                if (enabled) detectTapGestures { point ->
                    onSeek((point.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled, samples.size) {
                if (enabled) detectDragGestures(onDragEnd = onDragFinished, onDragCancel = onDragFinished) { change, _ ->
                    onDragSeek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        if (samples.isEmpty()) return@Canvas
        val centerY = size.height / 2f
        val step = size.width / samples.size
        val barWidth = (step * .58f).coerceAtLeast(1.5f)
        samples.forEachIndexed { index, raw ->
            val amplitude = raw.coerceIn(.035f, 1f)
            val barHeight = (size.height * .88f * amplitude).coerceAtLeast(3.dp.toPx())
            val x = index * step + (step - barWidth) / 2f
            val fraction = index.toFloat() / samples.size
            drawRoundRect(
                color = if (fraction <= progress) Accent else Accent.copy(alpha = .28f),
                topLeft = androidx.compose.ui.geometry.Offset(x, centerY - barHeight / 2f),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
        val playheadX = size.width * progress.coerceIn(0f, 1f)
        drawLine(Color.White.copy(alpha = .9f), androidx.compose.ui.geometry.Offset(playheadX, 0f),
            androidx.compose.ui.geometry.Offset(playheadX, size.height), strokeWidth = 1.5.dp.toPx())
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
private fun AmbientParticleField(levels: SnapshotStateList<Float>, modifier: Modifier = Modifier) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "ambientParticles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(12000, easing = androidx.compose.animation.core.LinearEasing)
        ),
        label = "ambientParticlePhase"
    )
    Canvas(modifier) {
        val count = 54
        val average = if (levels.isEmpty()) 0.12f else levels.average().toFloat().coerceIn(0.03f, 0.8f)
        for (i in 0 until count) {
            val seed = i * 2.3999632f
            val drift = phase + seed
            val x = (0.5f + 0.43f * sin(drift * 0.72f + i * 0.31f)).coerceIn(0.03f, 0.97f) * size.width
            val y = (0.5f + 0.46f * cos(drift * 0.51f + i * 0.19f)).coerceIn(0.04f, 0.96f) * size.height
            val radius = (1.8f + (i % 5) * 0.9f) * (0.85f + average)
            val alpha = (0.30f + average * 0.20f) * (0.55f + 0.45f * sin(drift + i).let { (it + 1f) / 2f })
            drawCircle(
                color = Accent.copy(alpha = alpha.coerceIn(0.18f, 0.48f)),
                radius = radius,
                center = androidx.compose.ui.geometry.Offset(x, y)
            )
        }
    }
}

@Composable
private fun BackgroundSpectrumVisualizer(levels: SnapshotStateList<Float>, playing: Boolean, modifier: Modifier = Modifier) {
    val animated = levels.mapIndexed { index, level ->
        animateFloatAsState(
            targetValue = if (playing) level else 0.015f,
            animationSpec = tween(durationMillis = 110 + (index % 5) * 22),
            label = "backgroundFft$index"
        ).value
    }
    Canvas(modifier) {
        val count = animated.size
        if (count == 0) return@Canvas
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (count - 1)) / count
        // Keep the spectrum around a slightly lowered center line. The lower
        // reflection is deliberately shorter so it stays behind the controls.
        val baseline = size.height * .62f
        animated.forEachIndexed { index, value ->
            val edgeFade = ((minOf(index, count - 1 - index) + 1) / 5f).coerceIn(.18f, 1f)
            val normalized = value.coerceIn(.025f, 1f)
            val upperHeight = (size.height * (.07f + .22f * normalized)).coerceAtLeast(3.dp.toPx())
            val lowerHeight = upperHeight * .42f
            val x = index * (width + gap)
            drawRoundRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(Accent.copy(alpha = .42f * edgeFade), Accent.copy(alpha = .24f * edgeFade), Accent.copy(alpha = .07f * edgeFade)),
                    startY = baseline - upperHeight,
                    endY = baseline
                ),
                topLeft = androidx.compose.ui.geometry.Offset(x, baseline - upperHeight),
                size = androidx.compose.ui.geometry.Size(width, upperHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(width / 2, width / 2)
            )
            drawRoundRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(Accent.copy(alpha = .20f * edgeFade), Accent.copy(alpha = .06f * edgeFade)),
                    startY = baseline,
                    endY = baseline + lowerHeight
                ),
                topLeft = androidx.compose.ui.geometry.Offset(x, baseline),
                size = androidx.compose.ui.geometry.Size(width, lowerHeight),
            )
        }
    }
}

private fun timeLabel(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}


@Composable
private fun ProfileScreen(lang: String, context: android.content.Context) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(MPlayerAccountRepository.hasSession(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(signedIn) {
        if (signedIn) {
            busy = true
            val profile = MPlayerAccountRepository.loadProfile(context)
            if (profile != null) {
                displayName = profile.displayName
                username = profile.username
                bio = profile.bio
                avatarUrl = profile.avatarUrl
            }
            busy = false
        }
    }

    if (!signedIn) {
        Text(if (lang == "ru") "Войди или создай аккаунт MPlayer." else "Sign in or create your MPlayer account.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(value = email, onValueChange = { email = it.trim() }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Email") }, singleLine = true)
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (lang == "ru") "Пароль" else "Password") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            if (email.isBlank() || password.length < 6) {
                message = if (lang == "ru") "Укажи email и пароль не короче 6 символов." else "Enter an email and a password of at least 6 characters."
            } else {
                busy = true; message = ""
                scope.launch {
                    val result = MPlayerAccountRepository.signIn(context, email, password)
                    busy = false
                    if (result.isSuccess) signedIn = true
                    else message = result.exceptionOrNull()?.message ?: "Sign in failed"
                }
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(if (busy) "…" else if (lang == "ru") "Войти" else "Sign in")
        }
        OutlinedButton(onClick = {
            if (email.isBlank() || password.length < 6) {
                message = if (lang == "ru") "Укажи email и пароль не короче 6 символов." else "Enter an email and a password of at least 6 characters."
            } else {
                busy = true; message = ""
                scope.launch {
                    val result = MPlayerAccountRepository.signUp(context, email, password)
                    busy = false
                    if (result.isSuccess) {
                        if (result.getOrNull() == true) signedIn = true
                        else message = if (lang == "ru") "Аккаунт создан. Подтверди адрес по ссылке в письме, затем войди." else "Account created. Confirm your email using the link we sent, then sign in."
                    } else message = result.exceptionOrNull()?.message ?: "Sign up failed"
                }
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(if (lang == "ru") "Создать аккаунт" else "Create account")
        }
    } else {
        Text(if (lang == "ru") "Настрой свой публичный профиль" else "Set up your public profile", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = displayName, onValueChange = { displayName = it.take(40) }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (lang == "ru") "Имя" else "Display name") }, singleLine = true)
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(value = username, onValueChange = { username = it.lowercase().filter { c -> (c in 'a'..'z') || (c in '0'..'9') || c == '_' }.take(24) },
            modifier = Modifier.fillMaxWidth(), label = { Text("@username") }, singleLine = true,
            supportingText = { Text(if (lang == "ru") "Латинские буквы, цифры и _; от 3 до 24 символов." else "Letters, numbers and _; 3–24 characters.") })
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(value = bio, onValueChange = { bio = it.take(160) }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (lang == "ru") "О себе" else "About") }, minLines = 2)
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(value = avatarUrl, onValueChange = { avatarUrl = it.take(500) }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (lang == "ru") "Ссылка на аватар (необязательно)" else "Avatar URL (optional)") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            busy = true; message = ""
            scope.launch {
                val result = MPlayerAccountRepository.saveProfile(context, displayName, username, bio, avatarUrl)
                busy = false
                message = if (result.isSuccess) {
                    if (lang == "ru") "Профиль сохранён." else "Profile saved."
                } else result.exceptionOrNull()?.message ?: "Save failed"
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy && displayName.isNotBlank() && username.length >= 3) {
            Text(if (busy) "…" else if (lang == "ru") "Сохранить профиль" else "Save profile")
        }
        TextButton(onClick = {
            MPlayerAccountRepository.signOut(context)
            signedIn = false; message = ""
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (lang == "ru") "Выйти из аккаунта" else "Sign out", color = Muted)
        }
    }
    if (message.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(message, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
