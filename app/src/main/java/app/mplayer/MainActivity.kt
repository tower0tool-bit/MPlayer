
package app.mplayer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

private val Background = Color(0xFF08070D)
private val Surface = Color(0xFF17141F)
private val Purple = Color(0xFFBB86FC)
private val TextColor = Color(0xFFF5F0FF)

class MainActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            MPlayerApp(player)
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun MPlayerApp(player: ExoPlayer) {

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSong by remember { mutableStateOf("Nothing playing") }
    var isPlaying by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            selectedSong = it.lastPathSegment ?: "Selected audio"
            player.setMediaItem(MediaItem.fromUri(it))
            player.prepare()
            player.play()
            isPlaying = true
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Surface,
            primary = Purple
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(20.dp)
        ) {

            Text(
                text = "MPlayer",
                color = TextColor,
                fontSize = 30.sp
            )

            Text(
                text = "Your music. Your atmosphere.",
                color = Color.Gray,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(30.dp))

            AnimatedVisibility(
                visible = true,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                when (selectedTab) {

                    0 -> HomeScreen(
                        selectedSong = selectedSong,
                        isPlaying = isPlaying,
                        onPlay = {
                            if (isPlaying) {
                                player.pause()
                            } else {
                                player.play()
                            }
                            isPlaying = !isPlaying
                        },
                        onOpen = {
                            picker.launch(arrayOf("audio/*"))
                        }
                    )

                    1 -> LibraryScreen(
                        onOpen = {
                            picker.launch(arrayOf("audio/*"))
                        }
                    )

                    else -> PluginsScreen()
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            NavigationBar(
                containerColor = Surface,
                contentColor = Purple
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(Icons.Filled.Home, contentDescription = "Home")
                    },
                    label = { Text("Home") }
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(Icons.Filled.LibraryMusic, contentDescription = "Library")
                    },
                    label = { Text("Library") }
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(Icons.Filled.Extension, contentDescription = "Plugins")
                    },
                    label = { Text("Plugins") }
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    selectedSong: String,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onOpen: () -> Unit
) {
    Column {

        Text(
            text = "Welcome back",
            color = TextColor,
            fontSize = 24.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = Surface
            )
        ) {
            Column(
                modifier = Modifier.padding(22.dp)
            ) {

                Icon(
                    Icons.Filled.Album,
                    contentDescription = null,
                    tint = Purple,
                    modifier = Modifier.size(55.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Now Playing",
                    color = Purple,
                    fontSize = 14.sp
                )

                Text(
                    text = selectedSong,
                    color = TextColor,
                    fontSize = 20.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = onPlay,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Purple,
                            contentColor = Background
                        )
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause
                            else Icons.Filled.PlayArrow,
                            contentDescription = "Play or pause"
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = if (isPlaying) "Playing" else "Paused",
                        color = Color.Gray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            text = "Your music",
            color = TextColor,
            fontSize = 21.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpen,
            colors = ButtonDefaults.buttonColors(
                containerColor = Purple,
                contentColor = Background
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                Icons.Filled.FolderOpen,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open audio file")
        }
    }
}

@Composable
fun LibraryScreen(onOpen: () -> Unit) {
    Column {
        Text(
            text = "Your Library",
            color = TextColor,
            fontSize = 25.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen() },
            colors = CardDefaults.cardColors(
                containerColor = Surface
            ),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.LibraryMusic,
                    contentDescription = null,
                    tint = Purple
                )

                Spacer(modifier = Modifier.width(15.dp))

                Text(
                    "Import local music",
                    color = TextColor
                )
            }
        }
    }
}

@Composable
fun PluginsScreen() {
    Column {
        Text(
            text = "Plugins",
            color = TextColor,
            fontSize = 25.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Surface
            ),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Icon(
                    Icons.Filled.Extension,
                    contentDescription = null,
                    tint = Purple,
                    modifier = Modifier.size(35.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Plugin system",
                    color = TextColor,
                    fontSize = 18.sp
                )

                Text(
                    "Plugin catalog and .mplugin import are coming soon.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
        }
    }
}
