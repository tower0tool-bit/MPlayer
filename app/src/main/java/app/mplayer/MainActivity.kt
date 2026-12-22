package app.mplayer

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.sqrt

private val Background = Color(0xFF08070D)
private val SurfaceDark = Color(0xFF17141F)
private val Purple = Color(0xFFBB86FC)
private val TextColor = Color(0xFFF5F0FF)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        startService(Intent(this, PlaybackService::class.java))
        player = PlaybackService.player
        setContent { MPlayerApp(player) }
    }

    override fun onDestroy() {
        // Playback is owned by PlaybackService and intentionally survives Activity destruction.
        super.onDestroy()
    }
}

@Composable
fun MPlayerApp(player: ExoPlayer) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val preferences = remember { context.getSharedPreferences("mplayer_tracks", android.content.Context.MODE_PRIVATE) }
    var selectedUri by remember { mutableStateOf<String?>(null) }
    var selectedSong by remember { mutableStateOf("Nothing playing") }
    var isPlaying by remember { mutableStateOf(false) }
    var isNowPlaying by remember { mutableStateOf(false) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var trackPosition by remember { mutableLongStateOf(0L) }
    var trackDuration by remember { mutableLongStateOf(0L) }
    var hasRecordPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val visualizerLevels = remember { mutableStateListOf<Float>().apply { repeat(32) { add(0f) } } }
    var audioSessionId by remember { mutableIntStateOf(player.audioSessionId) }
    val tabScope = rememberCoroutineScope()
    val tabShade = remember { Animatable(0f) }
    var tabTransitionVisible by remember { mutableStateOf(false) }

    fun switchTab(tab: Int) {
        if (tab == selectedTab || tabTransitionVisible) return
        tabScope.launch {
            tabTransitionVisible = true
            tabShade.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            selectedTab = tab
            tabShade.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
            tabTransitionVisible = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasRecordPermission = granted }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { audioUri ->
            selectedUri = audioUri.toString()
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, audioUri)
                val embedded = retriever.embeddedPicture
                coverBitmap = embedded?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                val metadataTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }
                    ?: audioUri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?: "Selected audio"
                selectedSong = preferences.getString("title_${audioUri}", metadataTitle) ?: metadataTitle
            } catch (_: Exception) {
                coverBitmap = null
                val metadataTitle = audioUri.lastPathSegment?.substringAfterLast('/') ?: "Selected audio"
                selectedSong = preferences.getString("title_${audioUri}", metadataTitle) ?: metadataTitle
            } finally {
                try { retriever?.release() } catch (_: Exception) {}
            }
            player.setMediaItem(MediaItem.fromUri(audioUri))
            player.prepare()
            player.play()
            isPlaying = true
            isNowPlaying = true
            if (!hasRecordPermission) {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(player) {
        while (true) {
            audioSessionId = player.audioSessionId
            delay(250)
        }
    }

    DisposableEffect(player, hasRecordPermission, audioSessionId) {
        var visualizer: Visualizer? = null
        if (hasRecordPermission && audioSessionId != 0) {
            try {
                @Suppress("DEPRECATION")
                val effect = Visualizer(audioSessionId)
                @Suppress("DEPRECATION")
                val captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                effect.captureSize = captureSize
                effect.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 8) return
                            val values = FloatArray(visualizerLevels.size)
                            val binCount = fft.size / 2
                            for (band in values.indices) {
                                val start = 2 + ((band.toFloat() / values.size) * (binCount - 2)).toInt()
                                val end = 2 + (((band + 1).toFloat() / values.size) * (binCount - 2)).toInt()
                                var peak = 0.0
                                for (bin in start until max(start + 1, end).coerceAtMost(binCount)) {
                                    val real = fft[bin * 2].toInt()
                                    val imaginary = fft[bin * 2 + 1].toInt()
                                    peak = max(peak, sqrt((real * real + imaginary * imaginary).toDouble()))
                                }
                                values[band] = (peak / 95.0).toFloat().coerceIn(0.04f, 1f)
                            }
                            Handler(Looper.getMainLooper()).post {
                                values.forEachIndexed { index, value ->
                                    if (index < visualizerLevels.size) visualizerLevels[index] = value
                                }
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                effect.enabled = true
                visualizer = effect
            } catch (_: Exception) {
                visualizer = null
            }
        }
        onDispose {
            try {
                visualizer?.enabled = false
                visualizer?.release()
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying
            trackPosition = player.currentPosition.coerceAtLeast(0L)
            trackDuration = player.duration.takeIf { it > 0 } ?: 0L
            delay(300)
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = SurfaceDark,
            primary = Purple
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isNowPlaying) {
                    NavigationBar(
                        containerColor = SurfaceDark,
                        contentColor = Purple,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { switchTab(0) },
                            icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                            label = { Text("Home") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { switchTab(1) },
                            icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library") },
                            label = { Text("Library") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { switchTab(2) },
                            icon = { Icon(Icons.Filled.Extension, contentDescription = "Plugins") },
                            label = { Text("Plugins") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isNowPlaying) {
                    NowPlayingScreen(
                        title = selectedSong,
                        cover = coverBitmap,
                        isPlaying = isPlaying,
                        position = trackPosition,
                        duration = trackDuration,
                        levels = visualizerLevels,
                        onBack = { isNowPlaying = false },
                        onPlayPause = {
                            if (player.isPlaying) player.pause() else player.play()
                            isPlaying = player.isPlaying
                        },
                        onSeek = { player.seekTo(it) },
                        onRename = {
                            selectedSong = it
                            selectedUri?.let { uri -> preferences.edit().putString("title_${uri}", it).apply() }
                        }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 20.dp, bottom = 24.dp)
                    ) {
                        Text("MPlayer", color = TextColor, fontSize = 30.sp, lineHeight = 36.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Your music. Your atmosphere.", color = Color.Gray, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(30.dp))

                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(250)) togetherWith
                                    fadeOut(animationSpec = tween(250))
                            },
                            label = "tabFade"
                        ) { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    selectedSong = selectedSong,
                                    isPlaying = isPlaying,
                                    cover = coverBitmap,
                                    onPlay = {
                                        if (player.isPlaying) player.pause() else player.play()
                                        isPlaying = player.isPlaying
                                    },
                                    onOpen = { picker.launch(arrayOf("audio/*")) },
                                    onNowPlaying = { isNowPlaying = true }
                                )
                                1 -> LibraryScreen(onOpen = { picker.launch(arrayOf("audio/*")) })
                                else -> PluginsScreen()
                            }
                        }
                    }
                }
                if (tabTransitionVisible) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = tabShade.value)))
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    selectedSong: String,
    isPlaying: Boolean,
    cover: Bitmap?,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
    onNowPlaying: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Welcome back", color = TextColor, fontSize = 24.sp)
        Spacer(modifier = Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onNowPlaying() },
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cover != null) {
                    androidx.compose.foundation.Image(
                        bitmap = cover.asImageBitmap(),
                        contentDescription = "Album cover",
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF292137)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Album, contentDescription = null, tint = Purple, modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("NOW PLAYING", color = Purple, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(selectedSong, color = TextColor, fontSize = 17.sp, maxLines = 1)
                    Text(if (isPlaying) "Playing" else "Paused", color = Color.Gray, fontSize = 12.sp)
                }
                IconButton(onClick = onPlay) {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = Purple
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(25.dp))
        Text("Your music", color = TextColor, fontSize = 21.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onOpen,
            colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Background),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open audio file")
        }
    }
}

@Composable
fun NowPlayingScreen(
    title: String,
    cover: Bitmap?,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    levels: SnapshotStateList<Float>,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onRename: (String) -> Unit
) {
    var showRename by remember { mutableStateOf(false) }
    var editedTitle by remember(title) { mutableStateOf(title) }
    var sliderPosition by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val progress = if (duration > 0) {
        if (dragging) sliderPosition else (position.toFloat() / duration).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Back", tint = TextColor)
            }
            Text("NOW PLAYING", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = { editedTitle = title; showRename = true }) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename track", tint = Purple)
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        if (cover != null) {
            androidx.compose.foundation.Image(
                bitmap = cover.asImageBitmap(),
                contentDescription = "Album cover",
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp))
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF211A30)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Album, contentDescription = null, tint = Purple, modifier = Modifier.size(110.dp))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextColor, fontSize = 22.sp, maxLines = 2)
                Text("Локальный файл", color = Color.Gray, fontSize = 13.sp)
            }
            IconButton(onClick = { editedTitle = title; showRename = true }) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = Purple)
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Slider(
            value = progress,
            onValueChange = {
                sliderPosition = it
                dragging = true
            },
            onValueChangeFinished = {
                onSeek((sliderPosition * duration).toLong())
                dragging = false
            },
            enabled = duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Purple,
                activeTrackColor = Purple,
                inactiveTrackColor = Color(0xFF393343)
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(if (dragging) (sliderPosition * duration).toLong() else position), color = Color.Gray, fontSize = 12.sp)
            Text(formatTime(duration), color = Color.Gray, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onSeek((position - 10_000L).coerceAtLeast(0L)) }) {
                Icon(Icons.Filled.Replay10, contentDescription = "Back 10 seconds", tint = TextColor, modifier = Modifier.size(30.dp))
            }
            Spacer(modifier = Modifier.width(24.dp))
            FilledIconButton(
                onClick = onPlayPause,
                modifier = Modifier.size(68.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple, contentColor = Background)
            ) {
                Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play or pause", modifier = Modifier.size(36.dp))
            }
            Spacer(modifier = Modifier.width(24.dp))
            IconButton(onClick = { onSeek((position + 10_000L).coerceAtMost(duration)) }) {
                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = TextColor, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("FREQUENCY VISUALIZER", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Purple)
        }
        Spacer(modifier = Modifier.height(8.dp))
        FrequencyVisualizer(levels = levels, isPlaying = isPlaying)
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Название трека") },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    singleLine = true,
                    label = { Text("Новое название") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = editedTitle.trim()
                    if (clean.isNotEmpty()) onRename(clean)
                    showRename = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Отмена") }
            },
            containerColor = SurfaceDark,
            titleContentColor = TextColor,
            textContentColor = TextColor
        )
    }
}

@Composable
fun FrequencyVisualizer(levels: SnapshotStateList<Float>, isPlaying: Boolean) {
    val animatedLevels = levels.map { level ->
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (isPlaying) level else 0f,
            animationSpec = tween(durationMillis = 90),
            label = "spectrumBar"
        ).value
    }
    Canvas(
        modifier = Modifier.fillMaxWidth().height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        val count = levels.size
        if (count == 0) return@Canvas
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (count - 1)) / count
        animatedLevels.forEachIndexed { index, level ->
            val barHeight = (size.height * level.coerceIn(0.04f, 1f)).coerceAtLeast(3.dp.toPx())
            val left = index * (barWidth + gap)
            drawRoundRect(
                color = Purple.copy(alpha = 0.55f + level.coerceIn(0f, 1f) * 0.45f),
                topLeft = androidx.compose.ui.geometry.Offset(left, size.height - barHeight),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2, barWidth / 2)
            )
        }
    }
}

@Composable
fun LibraryScreen(onOpen: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Your Library", color = TextColor, fontSize = 25.sp)
        Spacer(modifier = Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onOpen() },
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = Purple)
                Spacer(modifier = Modifier.width(15.dp))
                Text("Import local music", color = TextColor)
            }
        }
    }
}

@Composable
fun PluginsScreen() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Plugins", color = TextColor, fontSize = 25.sp)
        Spacer(modifier = Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Icon(Icons.Filled.Extension, contentDescription = null, tint = Purple, modifier = Modifier.size(35.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("Plugin system", color = TextColor, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Plugin catalog and .mplugin import are coming soon.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
