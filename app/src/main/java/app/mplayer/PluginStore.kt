package app.mplayer

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.io.File

private data class StorePlugin(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val category: String,
    val manifest: String
)

private const val PLUGIN_CATALOG_URL =
    "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/catalog.json"
private const val PLUGIN_BASE_URL =
    "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/"

@Composable
fun PluginStoreScreen(language: String, context: Context, onActivePluginsChanged: (Set<String>) -> Unit) {
    val prefs = remember { context.getSharedPreferences("mplayer_plugins", Context.MODE_PRIVATE) }
    val installed = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("installed", emptySet()).orEmpty())
        }
    }
    val active = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("active", emptySet()).orEmpty()) }
    }
    var catalog by remember { mutableStateOf<List<StorePlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ru = language == "ru"

    suspend fun loadCatalog() {
        loading = true
        error = null
        try {
            catalog = withContext(Dispatchers.IO) {
                val json = JSONObject(URL(PLUGIN_CATALOG_URL).readText())
                val array = json.getJSONArray("plugins")
                (0 until array.length()).map { i ->
                    val item = array.getJSONObject(i)
                    StorePlugin(
                        item.getString("id"), item.getString("name"),
                        item.getString("description"), item.getString("version"),
                        item.getString("category"), item.getString("manifest")
                    )
                }
            }
        } catch (e: Exception) {
            error = if (ru) "Не удалось загрузить каталог. Проверь интернет." else "Couldn't load catalog. Check your connection."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadCatalog() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (ru) "Магазин плагинов" else "Plugin store", color = Color(0xFFF5F5F5), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                Text(if (ru) "Расширяй возможности MPlayer" else "Extend MPlayer", color = Color(0xFFB9AEC9), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { scope.launch { loadCatalog() } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFB36BFF))
            }
        }
        Spacer(Modifier.height(18.dp))
        if (loading && catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFB36BFF)) }
        } else if (error != null && catalog.isEmpty()) {
            Text(error!!, color = Color(0xFFB9AEC9))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(catalog, key = { it.id }) { plugin ->
                    val isInstalled = installed.contains(plugin.id)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1524)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(44.dp).background(Color(0xFFB36BFF).copy(alpha = .14f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Extension, null, tint = Color(0xFFB36BFF))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(plugin.name, color = Color(0xFFF5F5F5), fontWeight = FontWeight.SemiBold)
                                    Text("${plugin.category} • v${plugin.version}", color = Color(0xFFB9AEC9), style = MaterialTheme.typography.labelSmall)
                                }
                                if (isInstalled) Text(if (ru) "Установлен" else "Installed", color = Color(0xFFB36BFF), style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(plugin.description, color = Color(0xFFB9AEC9), style = MaterialTheme.typography.bodySmall)
                            if (isInstalled && plugin.id in setOf("equalizer_pro", "bass_booster", "stereo_enhancer")) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (ru) "Включить эффект" else "Enable effect",
                                        color = Color(0xFFB9AEC9), modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = plugin.id in active,
                                        onCheckedChange = { enabled ->
                                            if (enabled) active.add(plugin.id) else active.remove(plugin.id)
                                            prefs.edit().putStringSet("active", active.toSet()).apply()
                                            onActivePluginsChanged(active.toSet())
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFFB36BFF))
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                            } else if (isInstalled) {
                                Text(
                                    if (ru) "Плагин установлен; его функция ещё подключается." else "Installed; this feature is still being integrated.",
                                    color = Color(0xFFD2A8FF), style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (isInstalled) {
                                    OutlinedButton(onClick = {
                                        installed.remove(plugin.id)
                                        prefs.edit().putStringSet("installed", installed.toSet()).apply()
                                        File(context.filesDir, "plugins/${plugin.id}.json").delete()
                                        active.remove(plugin.id)
                                        prefs.edit().putStringSet("active", active.toSet()).apply()
                                        onActivePluginsChanged(active.toSet())
                                    }) { Text(if (ru) "Удалить" else "Uninstall") }
                                } else {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                busyId = plugin.id
                                                try {
                                                    val body = withContext(Dispatchers.IO) { URL(PLUGIN_BASE_URL + plugin.manifest).readText() }
                                                    val manifest = JSONObject(body)
                                                    require(manifest.getString("id") == plugin.id)
                                                    val dir = File(context.filesDir, "plugins").apply { mkdirs() }
                                                    File(dir, "${plugin.id}.json").writeText(body)
                                                    installed.add(plugin.id)
                                                    prefs.edit().putStringSet("installed", installed.toSet()).apply()
                                                } catch (_: Exception) {
                                                    error = if (ru) "Не удалось скачать плагин." else "Plugin download failed."
                                                } finally { busyId = null }
                                            }
                                        },
                                        enabled = busyId == null
                                    ) {
                                        if (busyId == plugin.id) {
                                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                            Spacer(Modifier.width(8.dp))
                                        } else {
                                            Icon(Icons.Default.CloudDownload, null)
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(if (ru) "Скачать" else "Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
