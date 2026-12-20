package app.mplayer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

private val Ink = Color(0xFF09090D)
private val Surface = Color(0xFF17151E)
private val Purple = Color(0xFFB58AFF)
private val Muted = Color(0xFFAAA1B5)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent {
            MPlayerApp(
                onChooseAudio = { uri ->
                    player.setMediaItem(MediaItem.fromUri(uri))
                    player.prepare()
                    player.play()
                },
                onTogglePlayback = {
                    if (player.isPlaying) player.pause() else player.play()
                },
                isPlayingProvider = { player.isPlaying }
            )
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
private fun MPlayerApp(
    onChooseAudio: (Uri) -> Unit,
    onTogglePlayback: () -> Unit,
    isPlayingProvider: () -> Boolean
) {
    var selectedName by remember { mutableStateOf("Выбери свой трек") }
    var isPlaying by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("Главная") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedName = uri.lastPathSegment?.substringAfterLast('/') ?: "Локальный аудиофайл"
            onChooseAudio(uri)
            isPlaying = true
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Surface,
            primary = Purple,
            onPrimary = Ink,
            onBackground = Color(0xFFF6F1FC),
            onSurface = Color(0xFFF6F1FC)
        )
    ) {
        Column(
            Modifier.fillMaxSize().background(Ink).padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MPlayer", fontSize = 31.sp, fontWeight = FontWeight.Bold)
                    Text("MUSIC · MODULAR · PERSONAL", color = Purple, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Icon(Icons.Default.LibraryMusic, null, tint = Purple, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Главная", "Библиотека", "Плагины").forEach { item ->
                    FilterChip(
                        selected = tab == item,
                        onClick = { tab = item },
                        label = { Text(item) }
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            AnimatedContent(targetState = tab, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "screen") { screen ->
                when (screen) {
                    "Главная" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("СЕЙЧАС ИГРАЕТ", color = Purple, fontSize = 11.sp, letterSpacing = 2.sp)
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f)
                                    .background(
                                        Brush.linearGradient(listOf(Color(0xFF302044), Color(0xFF15111D))),
                                        RoundedCornerShape(28.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.MusicNote, null, tint = Purple, modifier = Modifier.size(72.dp))
                                    Spacer(Modifier.height(14.dp))
                                    Text(selectedName, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                                    Text("Локальная музыка", color = Muted, fontSize = 12.sp)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(selectedName, fontWeight = FontWeight.SemiBold)
                                    Text("MPlayer · Local", color = Muted, fontSize = 12.sp)
                                }
                                Icon(Icons.Default.FavoriteBorder, null, tint = Purple)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {}) { Icon(Icons.Default.SkipPrevious, null) }
                                FilledIconButton(
                                    onClick = { onTogglePlayback(); isPlaying = !isPlaying },
                                    modifier = Modifier.size(62.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple)
                                ) {
                                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Ink, modifier = Modifier.size(32.dp))
                                }
                                IconButton(onClick = {}) { Icon(Icons.Default.SkipNext, null) }
                            }
                            OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Выбрать аудиофайл")
                            }
                        }
                    }
                    "Библиотека" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Моя музыка", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text("Добавляй локальные аудиофайлы через системный выбор файлов.", color = Muted)
                            Button(onClick = { picker.launch(arrayOf("audio/*")) }) { Text("Импортировать трек") }
                        }
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Плагины", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text("Плагинная архитектура будет добавлена отдельным модулем. Импорт стороннего кода пока отключён для безопасности.", color = Muted)
                            listOf("Visualizer", "Lyrics", "Audio Effects", "Scrobbling").forEach { name ->
                                Surface(color = Surface, shape = RoundedCornerShape(16.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(name, fontWeight = FontWeight.Medium)
                                            Text("Планируемое расширение", color = Muted, fontSize = 11.sp)
                                        }
                                        Text("SOON", color = Purple, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text("MPLAYER · BUILD 001", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
        }
    }
}
