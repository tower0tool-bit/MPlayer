package app.mplayer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import java.io.File
import java.net.URL

private data class StorePlugin(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val category: String,
    val manifest: String,
    val feature: String
)

private const val PLUGIN_CATALOG_URL =
    "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/catalog.json"
private const val PLUGIN_BASE_URL =
    "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/"
private val SUPPORTED_FEATURES = setOf(
    "equalizer", "visualizer_modes", "bass_boost", "stereo_width", "tag_editor"
)

private fun isWifiConnected(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun readLimited(url: String): String {
    val connection = URL(url).openConnection().apply {
        connectTimeout = 12_000
        readTimeout = 12_000
        setRequestProperty("User-Agent", "MPlayer-Android")
    }
    return connection.getInputStream().use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 64 * 1024) { "Plugin package is too large" }
            output.write(buffer, 0, count)
        }
        output.toString(Charsets.UTF_8.name())
    }
}

@Composable
fun PluginStoreScreen(language: String, context: Context, onActivePluginsChanged: (Set<String>) -> Unit) {
    val prefs = remember { context.getSharedPreferences("mplayer_plugins", Context.MODE_PRIVATE) }
    val installed = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("installed", emptySet()).orEmpty()) }
    }
    val active = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("active", emptySet()).orEmpty()) }
    }
    var catalog by remember { mutableStateOf<List<StorePlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var wifiAvailable by remember { mutableStateOf(isWifiConnected(context)) }
    var selectedCategory by remember { mutableStateOf("visual") }
    val scope = rememberCoroutineScope()
    val ru = language == "ru"
    val pluginDir = remember { File(context.filesDir, "plugins").apply { mkdirs() } }

    fun installedVersion(id: String): String? = runCatching {
        val file = File(pluginDir, "$id.json")
        if (!file.isFile) null else JSONObject(file.readText()).optString("version").takeIf { it.isNotBlank() }
    }.getOrNull()

    suspend fun loadCatalog() {
        wifiAvailable = isWifiConnected(context)
        if (!wifiAvailable) {
            loading = false
            error = if (ru) "Магазин работает только через Wi‑Fi. Подключись к Wi‑Fi и повтори." else "The store uses Wi-Fi only. Connect to Wi-Fi and try again."
            return
        }
        loading = true
        error = null
        try {
            catalog = withContext(Dispatchers.IO) {
                val json = JSONObject(readLimited(PLUGIN_CATALOG_URL))
                require(json.optInt("schemaVersion") == 2) { "Unsupported catalog schema" }
                val array = json.getJSONArray("plugins")
                (0 until array.length()).map { i ->
                    val item = array.getJSONObject(i)
                    val id = item.getString("id")
                    val feature = item.getString("feature")
                    val manifest = item.getString("manifest")
                    require(id.matches(Regex("[a-z0-9_]{2,40}")))
                    require(manifest == "$id.json")
                    require(feature in SUPPORTED_FEATURES)
                    StorePlugin(id, item.getString("name"), item.getString("description"),
                        item.getString("version"), item.getString("category"), manifest, feature)
                }
            }
        } catch (e: Exception) {
            error = if (ru) "Не удалось загрузить каталог: проверь Wi‑Fi и попробуй ещё раз." else "Couldn't load the catalog. Check Wi-Fi and retry."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadCatalog() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (ru) "Магазин плагинов" else "Plugin store",
                    color = Color(0xFFF5F5F5), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall)
                Text(if (ru) "Загрузка и обновления только по Wi‑Fi" else "Downloads and updates over Wi-Fi only",
                    color = Color(0xFFB9AEC9), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { scope.launch { loadCatalog() } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFB36BFF))
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF1A1524), RoundedCornerShape(14.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("visual" to (if (ru) "Визуал" else "Visual"),
                "tools" to (if (ru) "Инструменты" else "Tools")).forEach { (key, label) ->
                Box(Modifier.weight(1f).background(
                    if (selectedCategory == key) Color(0xFFB36BFF).copy(alpha = .20f) else Color.Transparent,
                    RoundedCornerShape(11.dp)
                ).clickable { selectedCategory = key }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center) {
                    Text(label, color = if (selectedCategory == key) Color(0xFFB36BFF) else Color(0xFFB9AEC9),
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!wifiAvailable) {
            Text(if (ru) "Мобильный интернет не используется. Подключись к Wi‑Fi для доступа к GitHub." else "Mobile data is never used. Connect to Wi-Fi to access GitHub.",
                color = Color(0xFFD2A8FF), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
        }
        if (loading && catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFFB36BFF))
            }
        } else if (catalog.isEmpty()) {
            Text(error ?: if (ru) "Каталог пока недоступен." else "Catalog is unavailable.",
                color = Color(0xFFB9AEC9))
        } else {
            error?.let { Text(it, color = Color(0xFFFFB4AB), style = MaterialTheme.typography.bodySmall) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(catalog.filter { if (selectedCategory == "visual") it.category.equals("Visual", true) else !it.category.equals("Visual", true) }, key = { it.id }) { plugin ->
                    val isInstalled = installed.contains(plugin.id) && installedVersion(plugin.id) != null
                    val localVersion = installedVersion(plugin.id)
                    val updateAvailable = isInstalled && localVersion != plugin.version
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1524)),
                        shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(44.dp).background(Color(0xFFB36BFF).copy(alpha = .14f),
                                    RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Extension, null, tint = Color(0xFFB36BFF))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(plugin.name, color = Color(0xFFF5F5F5), fontWeight = FontWeight.SemiBold)
                                    Text("${plugin.category} • v${plugin.version}", color = Color(0xFFB9AEC9),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                if (updateAvailable) Text(if (ru) "Есть обновление" else "Update",
                                    color = Color(0xFFFFC66D), style = MaterialTheme.typography.labelSmall)
                                else if (isInstalled) Text(if (ru) "Установлен" else "Installed",
                                    color = Color(0xFFB36BFF), style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(plugin.description, color = Color(0xFFB9AEC9),
                                style = MaterialTheme.typography.bodySmall)
                            if (isInstalled) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(if (ru) "Локальная версия: ${localVersion ?: "—"}" else "Installed version: ${localVersion ?: "—"}",
                                            color = Color(0xFFB9AEC9), style = MaterialTheme.typography.labelSmall)
                                        Text(if (ru) "Функция: ${plugin.feature}" else "Feature: ${plugin.feature}",
                                            color = Color(0xFFB9AEC9), style = MaterialTheme.typography.labelSmall)
                                    }
                                    Switch(checked = plugin.id in active, onCheckedChange = { enabled ->
                                        if (enabled) active.add(plugin.id) else active.remove(plugin.id)
                                        prefs.edit().putStringSet("active", active.toSet()).apply()
                                        onActivePluginsChanged(active.toSet())
                                    }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFFB36BFF)))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (isInstalled) {
                                    OutlinedButton(onClick = {
                                        installed.remove(plugin.id)
                                        active.remove(plugin.id)
                                        File(pluginDir, "${plugin.id}.json").delete()
                                        prefs.edit().putStringSet("installed", installed.toSet())
                                            .putStringSet("active", active.toSet()).apply()
                                        onActivePluginsChanged(active.toSet())
                                    }) { Text(if (ru) "Удалить" else "Uninstall") }
                                    Spacer(Modifier.width(8.dp))
                                }
                                Button(onClick = {
                                    scope.launch {
                                        wifiAvailable = isWifiConnected(context)
                                        if (!wifiAvailable) {
                                            error = if (ru) "Скачивание разрешено только по Wi‑Fi." else "Downloads are Wi-Fi only."
                                            return@launch
                                        }
                                        busyId = plugin.id
                                        error = null
                                        try {
                                            val body = withContext(Dispatchers.IO) { readLimited(PLUGIN_BASE_URL + plugin.manifest) }
                                            val manifest = JSONObject(body)
                                            require(manifest.getString("id") == plugin.id)
                                            require(manifest.getString("version") == plugin.version)
                                            require(manifest.getString("feature") == plugin.feature)
                                            require(manifest.getInt("schemaVersion") == 2)
                                            require(manifest.getString("runtime") == "mplayer-native-v1")
                                            val temp = File(pluginDir, "${plugin.id}.json.tmp")
                                            temp.writeText(body)
                                            val target = File(pluginDir, "${plugin.id}.json")
                                            if (target.exists()) target.delete()
                                            check(temp.renameTo(target)) { "Could not save plugin package" }
                                            if (!installed.contains(plugin.id)) installed.add(plugin.id)
                                            prefs.edit().putStringSet("installed", installed.toSet()).apply()
                                        } catch (e: Exception) {
                                            error = if (ru) "Не удалось установить плагин. Проверь Wi‑Fi и пакет на GitHub." else "Installation failed. Check Wi-Fi and the GitHub package."
                                        } finally { busyId = null }
                                    }
                                }, enabled = busyId == null && wifiAvailable) {
                                    if (busyId == plugin.id) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Icon(Icons.Default.CloudDownload, null)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (updateAvailable) { if (ru) "Обновить" else "Update" }
                                        else if (isInstalled) { if (ru) "Переустановить" else "Reinstall" }
                                        else { if (ru) "Скачать" else "Download" })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
