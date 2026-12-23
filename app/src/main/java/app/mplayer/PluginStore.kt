package app.mplayer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import java.util.zip.ZipInputStream

private data class StorePlugin(val id:String,val name:String,val description:String,val version:String,val category:String,val manifest:String,val feature:String)
private const val PLUGIN_CATALOG_URL = "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/catalog.json"
private const val PLUGIN_BASE_URL = "https://raw.githubusercontent.com/tower0tool-bit/MPlayer/main/plugins/"
private val SUPPORTED_FEATURES = mapOf(
    "equalizer_pro" to "equalizer",
    "spectrum_visualizer" to "visualizer_modes",
    "bass_booster" to "bass_boost",
    "stereo_enhancer" to "stereo_width",
    "tag_editor" to "tag_editor",
    "lyrics" to "lyrics",
    "cover_art" to "cover_art",
    "waveform" to "waveform",
    "themes" to "color_themes",
    "text_motion" to "text_animations"
)
private val REQUIRED_CAPABILITIES = mapOf(
    "equalizer_pro" to setOf("audio.equalizer"),
    "spectrum_visualizer" to setOf("visualizer.fft", "visualizer.edge_fade"),
    "bass_booster" to setOf("audio.bass_boost"),
    "stereo_enhancer" to setOf("audio.virtualizer"),
    "tag_editor" to setOf("library.title_override"),
    "lyrics" to setOf("lyrics.lookup"),
    "cover_art" to setOf("cover_art.lookup"),
    "waveform" to setOf("visualizer.waveform"),
    "themes" to setOf("ui.theme"),
    "text_motion" to setOf("ui.text_animation")
)
private val SUPPORTED_CAPABILITIES = setOf(
    "audio.equalizer",
    "visualizer.fft",
    "visualizer.edge_fade",
    "audio.bass_boost",
    "audio.virtualizer",
    "library.title_override",
    "lyrics.lookup",
    "cover_art.lookup",
    "visualizer.waveform",
    "ui.theme",
    "ui.text_animation"
)

private fun isInternetAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
private fun readLimited(url:String):String {
    val c=URL(url).openConnection().apply { connectTimeout=12000; readTimeout=12000; setRequestProperty("User-Agent","MPlayer-Android") }
    return c.getInputStream().use { input ->
        val out=ByteArrayOutputStream(); val buffer=ByteArray(4096); var total=0
        while(true){ val n=input.read(buffer); if(n<0) break; total+=n; require(total<=64*1024){"Package is too large"}; out.write(buffer,0,n) }
        out.toString(Charsets.UTF_8.name())
    }
}
private fun validatePlugin(body:String):JSONObject {
    val j=JSONObject(body)
    require(j.optInt("schemaVersion")==2 && j.optString("runtime")=="mplayer-native-v1")
    val id=j.optString("id")
    require(id.matches(Regex("[a-z0-9_]{2,40}")))
    require(j.optString("version").matches(Regex("[0-9A-Za-z.+_-]{1,32}")))
    val feature=j.optString("feature")
    require(SUPPORTED_FEATURES[id] == feature) { "No native implementation for this plugin" }
    val caps = j.optJSONArray("capabilities") ?: org.json.JSONArray()
    val declaredCapabilities = (0 until caps.length()).map { caps.optString(it) }.toSet()
    require(declaredCapabilities.all { it in SUPPORTED_CAPABILITIES }) { "Unsupported capability" }
    require(REQUIRED_CAPABILITIES[id].orEmpty().all { it in declaredCapabilities }) {
        "Required native capability is missing"
    }
    return j
}
private fun normalizeGithubUrl(raw:String):String {
    val uri=java.net.URI(raw.trim())
    require(uri.scheme=="https" && uri.host in setOf("github.com","raw.githubusercontent.com"))
    if(uri.host=="raw.githubusercontent.com") return uri.toString()
    val parts=uri.path.trim('/').split("/")
    require(parts.size>=5 && parts[2]=="blob")
    return "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/${parts[3]}/${parts.drop(4).joinToString("/")}"
}

@Composable
fun PluginStoreScreen(language:String,context:Context,onActivePluginsChanged:(Set<String>)->Unit,onThemeChanged:(String)->Unit) {
    val prefs=remember { context.getSharedPreferences("mplayer_plugins",Context.MODE_PRIVATE) }
    val installed=remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("installed",emptySet()).orEmpty()) } }
    val active=remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("active",emptySet()).orEmpty()) } }
    var catalog by remember { mutableStateOf<List<StorePlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var internetAvailable by remember { mutableStateOf(isInternetAvailable(context)) }
    var selectedCategory by remember { mutableStateOf("visual") }
    var showHelp by remember { mutableStateOf(false) }
    var showGithubImport by remember { mutableStateOf(false) }
    var githubUrl by remember { mutableStateOf("") }
    var showThemesDialog by remember { mutableStateOf(false) }
    var showTextMotionDialog by remember { mutableStateOf(false) }
    var selectedTextMotion by remember { mutableStateOf(prefs.getString("text_motion_style","fade") ?: "fade") }
    val textMotionOptions = listOf("fade" to "Плавное появление", "slide" to "Сдвиг", "scale" to "Увеличение", "typewriter" to "По буквам", "none" to "Без анимации")
    var selectedTheme by remember { mutableStateOf(prefs.getString("theme_id","purple") ?: "purple") }
    val themeOptions = listOf("purple" to "Фиолетовая", "blue" to "Синяя", "green" to "Зелёная", "red" to "Красная", "orange" to "Оранжевая", "pink" to "Розовая", "cyan" to "Бирюзовая", "white" to "Серая")
    val scope=rememberCoroutineScope()
    val ru=language=="ru"
    val pluginDir=remember { File(context.filesDir,"plugins").apply { mkdirs() } }

    fun installedVersion(id:String):String?=runCatching { JSONObject(File(pluginDir,"$id.json").readText()).optString("version").takeIf{it.isNotBlank()} }.getOrNull()
    fun savePlugin(body:String) {
        val manifest=validatePlugin(body); val id=manifest.getString("id")
        val file=File(pluginDir,"$id.json"); val temp=File(pluginDir,"$id.json.tmp")
        temp.writeText(body); check(temp.renameTo(file) || (file.delete() && temp.renameTo(file)))
        if(id !in installed) installed.add(id)
        prefs.edit().putStringSet("installed",installed.toSet()).apply()
    }
    suspend fun loadCatalog() {
        internetAvailable=isInternetAvailable(context)
        if(!internetAvailable){ loading=false; error=if(ru)"Для магазина требуется подключение к интернету." else "An internet connection is required for the store."; return }
        loading=true; error=null
        try { catalog=withContext(Dispatchers.IO) {
            val j=JSONObject(readLimited(PLUGIN_CATALOG_URL)); require(j.optInt("schemaVersion")==2)
            val a=j.getJSONArray("plugins")
            (0 until a.length()).map { i -> val x=a.getJSONObject(i); val id=x.getString("id"); val feature=x.getString("feature"); val manifest=x.getString("manifest")
                require(id.matches(Regex("[a-z0-9_]{2,40}")) && manifest=="$id.json" && SUPPORTED_FEATURES[id]==feature)
                StorePlugin(id,x.getString("name"),x.getString("description"),x.getString("version"),x.optString("category","Tools"),manifest,feature)
            }
        } } catch(e:Exception){ error=if(ru)"Не удалось загрузить каталог. Проверь подключение к интернету." else "Could not load catalog. Check your internet connection." }
        finally { loading=false }
    }
    val packagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            busyId="import"
            try {
                val body=withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri).use { stream ->
                        requireNotNull(stream)
                        val mime = context.contentResolver.getType(uri).orEmpty()
                        val name = uri.lastPathSegment.orEmpty().lowercase()
                        if (mime.contains("zip") || name.endsWith(".zip")) {
                            val zip=ZipInputStream(stream); var found:String?=null; var entries=0
                            while(true){ val entry=zip.nextEntry ?: break; if(!entry.isDirectory && entry.name.endsWith(".json",true)) {
                                entries++; require(entries==1){"Archive must contain one manifest"}
                                val out=ByteArrayOutputStream(); val buf=ByteArray(4096); var total=0
                                while(true){ val n=zip.read(buf); if(n<0) break; total+=n; require(total<=64*1024){"Manifest too large"}; out.write(buf,0,n) }
                                found=out.toString(Charsets.UTF_8.name())
                            }; zip.closeEntry() }
                            requireNotNull(found){"No JSON manifest in ZIP"}
                        } else {
                            val out=ByteArrayOutputStream(); val buf=ByteArray(4096); var total=0
                            while(true){ val n=stream.read(buf); if(n<0) break; total+=n; require(total<=64*1024){"Manifest too large"}; out.write(buf,0,n) }
                            out.toString(Charsets.UTF_8.name())
                        }
                    }
                }
                withContext(Dispatchers.IO){ validatePlugin(body) }
                savePlugin(body); error=if(ru)"Плагин импортирован." else "Plugin imported."
            } catch(e:Exception){ error=if(ru)"Импорт не выполнен: архив или манифест некорректен." else "Import failed: invalid archive or manifest." }
            finally { busyId=null }
        }
    }
    LaunchedEffect(Unit){ loadCatalog() }

    Column(Modifier.fillMaxSize().padding(horizontal=18.dp).padding(top=22.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if(ru)"Магазин плагинов" else "Plugin store",color=Color(0xFFF5F5F5),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.headlineSmall)
                Text(if(ru)"Расширяй возможности MPlayer" else "Extend MPlayer",color=Color(0xFFB9AEC9),style=MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick={showHelp=true},modifier=Modifier.size(42.dp).background(Color(0xFFB36BFF),CircleShape)) {
                Icon(Icons.Default.Help,contentDescription=if(ru)"Как установить плагины" else "Plugin installation help",tint=Color.White)
            }
            IconButton(onClick={scope.launch { loadCatalog() }},enabled=!loading){ Icon(Icons.Default.Refresh,null,tint=Color(0xFFB36BFF)) }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { packagePicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/json", "text/plain")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = busyId == null,
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.UploadFile, null)
            Spacer(Modifier.width(8.dp))
            Text(if (ru) "Импортировать плагин" else "Import plugin")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showGithubImport = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = busyId == null,
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.CloudDownload, null)
            Spacer(Modifier.width(8.dp))
            Text(if (ru) "Импортировать с GitHub" else "Import from GitHub")
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF1A1524),RoundedCornerShape(14.dp)).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf("visual" to (if(ru)"Визуал" else "Visual"),"tools" to (if(ru)"Инструменты" else "Tools")).forEach { (key,label) ->
                Box(Modifier.weight(1f).background(if(selectedCategory==key) Color(0xFFB36BFF).copy(alpha=.20f) else Color.Transparent,RoundedCornerShape(11.dp)).clickable{selectedCategory=key}.padding(vertical=12.dp),contentAlignment=Alignment.Center) {
                    Text(label,color=if(selectedCategory==key) Color(0xFFB36BFF) else Color(0xFFB9AEC9),fontWeight=FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if(busyId=="import") LinearProgressIndicator(Modifier.fillMaxWidth(),color=Color(0xFFB36BFF))
        error?.let { Text(it,color=if(it.contains("не удалось")||it.contains("failed")) Color(0xFFFFB4AB) else Color(0xFFB9AEC9),style=MaterialTheme.typography.bodySmall) }
        if(loading && catalog.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=Color(0xFFB36BFF))}
        else {
            val visible=catalog.filter { if(selectedCategory=="visual") it.category.equals("Visual",true) else !it.category.equals("Visual",true) }
            LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)) {
                items(visible,key={it.id}) { plugin ->
                    val localVersion=installedVersion(plugin.id); val isInstalled=plugin.id in installed && localVersion!=null
                    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF1A1524)),shape=RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.size(44.dp).background(Color(0xFFB36BFF).copy(alpha=.14f),RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center) { Icon(Icons.Default.Extension,null,tint=Color(0xFFB36BFF),modifier=Modifier.size(24.dp)) }
                                Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) {
                                    Text(plugin.name,color=Color.White,fontWeight=FontWeight.SemiBold)
                                    Text("${plugin.category} • v${plugin.version}",color=Color(0xFFB9AEC9),style=MaterialTheme.typography.labelSmall)
                                }
                                if(isInstalled && plugin.id=="themes") IconButton(onClick={showThemesDialog=true}) { Icon(Icons.Default.Settings,contentDescription=if(ru)"Темы" else "Themes",tint=Color(0xFFB36BFF)) }
                                if(isInstalled && plugin.id=="text_motion") IconButton(onClick={showTextMotionDialog=true}) { Icon(Icons.Default.Settings,contentDescription=if(ru)"Анимация текста" else "Text animation",tint=Color(0xFFB36BFF)) }
                                if(isInstalled) Text(if(ru)"Установлен" else "Installed",color=Color(0xFFB36BFF),style=MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(10.dp)); Text(plugin.description,color=Color(0xFFB9AEC9),style=MaterialTheme.typography.bodySmall)
                            if(isInstalled) Row(verticalAlignment=Alignment.CenterVertically) {
                                Text(if(ru)"v$localVersion" else "v$localVersion",modifier=Modifier.weight(1f),color=Color(0xFFB9AEC9),style=MaterialTheme.typography.labelSmall)
                                Switch(checked=plugin.id in active,onCheckedChange={enabled->if(enabled)active.add(plugin.id) else active.remove(plugin.id);prefs.edit().putStringSet("active",active.toSet()).apply();onActivePluginsChanged(active.toSet())})
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                                if(isInstalled) TextButton(onClick={installed.remove(plugin.id);active.remove(plugin.id);File(pluginDir,"${plugin.id}.json").delete();prefs.edit().putStringSet("installed",installed.toSet()).putStringSet("active",active.toSet()).apply();onActivePluginsChanged(active.toSet())}){Text(if(ru)"Удалить" else "Remove")}
                                Button(onClick={
                                    scope.launch { internetAvailable=isInternetAvailable(context); if(!internetAvailable){error=if(ru)"Для загрузки плагина требуется подключение к интернету." else "An internet connection is required to download plugins.";return@launch}
                                        busyId=plugin.id; try { val body=withContext(Dispatchers.IO){readLimited(PLUGIN_BASE_URL+plugin.manifest)}; val m=validatePlugin(body); require(m.getString("id")==plugin.id && m.getString("version")==plugin.version && m.getString("feature")==plugin.feature); savePlugin(body) }
                                        catch(e:Exception){error=if(ru)"Не удалось установить плагин." else "Plugin installation failed."} finally{busyId=null}
                                    }
                                },enabled=busyId==null && internetAvailable) { if(busyId==plugin.id) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp) else Icon(Icons.Default.CloudDownload,null); Spacer(Modifier.width(6.dp)); Text(if(isInstalled){if(ru)"Обновить" else "Update"}else{if(ru)"Установить" else "Install"}) }
                            }
                        }
                    }
                }
                val imported=installed.filter { id -> catalog.none{it.id==id} && installedVersion(id)!=null }
                if(imported.isNotEmpty()) item { Text(if(ru)"Импортированные" else "Imported",color=Color.White,fontWeight=FontWeight.Bold) }
                items(imported,key={it}) { id ->
                    val m=runCatching{JSONObject(File(pluginDir,"$id.json").readText())}.getOrNull()
                    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF1A1524))) {
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)){Text(m?.optString("name",id)?:id,color=Color.White);Text("v${m?.optString("version","—")}",color=Color(0xFFB9AEC9),style=MaterialTheme.typography.labelSmall)}
                            Switch(checked=id in active,onCheckedChange={on->if(on)active.add(id) else active.remove(id);prefs.edit().putStringSet("active",active.toSet()).apply();onActivePluginsChanged(active.toSet())})
                            IconButton(onClick={installed.remove(id);active.remove(id);File(pluginDir,"$id.json").delete();prefs.edit().putStringSet("installed",installed.toSet()).putStringSet("active",active.toSet()).apply();onActivePluginsChanged(active.toSet())}){Text("×",color=Color.White)}
                        }
                    }
                }
            }
        }
    }

    if(showThemesDialog) AlertDialog(
        onDismissRequest={showThemesDialog=false},
        title={Text(if(ru)"Цвет темы" else "Theme color")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                themeOptions.forEach { (id,label) ->
                    val color = when(id) {
                        "purple" -> Color(0xFFB36BFF); "blue" -> Color(0xFF5AA9FF)
                        "green" -> Color(0xFF55D69E); "red" -> Color(0xFFFF647C)
                        "orange" -> Color(0xFFFFA64D); "pink" -> Color(0xFFFF78B7)
                        "cyan" -> Color(0xFF4DDCE0); else -> Color(0xFFE2E5EA)
                    }
                    Row(Modifier.fillMaxWidth().clickable { selectedTheme=id; prefs.edit().putString("theme_id",id).apply(); onThemeChanged(id); showThemesDialog=false }.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).background(color,CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Text(if(ru) label else when(id) { "purple"->"Purple";"blue"->"Blue";"green"->"Green";"red"->"Red";"orange"->"Orange";"pink"->"Pink";"cyan"->"Cyan";else->"Gray" },modifier=Modifier.weight(1f),color=Color.White)
                        if(selectedTheme==id) Icon(Icons.Default.Settings,null,tint=color)
                    }
                }
            }
        },
        confirmButton={TextButton(onClick={showThemesDialog=false}){Text("OK")}},
        containerColor=Color(0xFF1A1524),titleContentColor=Color.White,textContentColor=Color(0xFFB9AEC9)
    )


    if(showTextMotionDialog) AlertDialog(
        onDismissRequest={showTextMotionDialog=false},
        title={Text(if(ru)"Анимация текста" else "Text animation")},
        text={Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            textMotionOptions.forEach { (id,label) ->
                Row(Modifier.fillMaxWidth().clickable {
                    selectedTextMotion=id
                    prefs.edit().putString("text_motion_style",id).apply()
                    showTextMotionDialog=false
                }.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(if(ru) label else when(id) {
                        "fade"->"Fade"; "slide"->"Slide"; "scale"->"Scale"; "typewriter"->"Typewriter"; else->"None"
                    },modifier=Modifier.weight(1f),color=Color.White)
                    if(selectedTextMotion==id) Icon(Icons.Default.Settings,null,tint=Color(0xFFB36BFF))
                }
            }
        }},
        confirmButton={TextButton(onClick={showTextMotionDialog=false}){Text("OK")}},
        containerColor=Color(0xFF1A1524),titleContentColor=Color.White,textContentColor=Color(0xFFB9AEC9)
    )

    if(showGithubImport) AlertDialog(onDismissRequest={showGithubImport=false},title={Text(if(ru)"Импорт из GitHub" else "Import from GitHub")},text={
        OutlinedTextField(value=githubUrl,onValueChange={githubUrl=it},singleLine=true,label={Text(if(ru)"Ссылка на JSON-пакет" else "JSON package URL")},placeholder={Text("https://github.com/.../blob/.../plugin.json")})
    },confirmButton={TextButton(onClick={
        val url=runCatching{normalizeGithubUrl(githubUrl)}.getOrNull()
        if(url==null){error=if(ru)"Поддерживаются только HTTPS-ссылки GitHub." else "Only HTTPS GitHub links are supported."}
        else {showGithubImport=false;scope.launch {
            internetAvailable=isInternetAvailable(context)
            if(!internetAvailable){error=if(ru)"Для импорта по ссылке требуется подключение к интернету." else "An internet connection is required for GitHub import.";return@launch}
            busyId="github"
            try{val body=withContext(Dispatchers.IO){readLimited(url)};withContext(Dispatchers.IO){validatePlugin(body)};savePlugin(body);error=if(ru)"Плагин импортирован." else "Plugin imported."}
            catch(e:Exception){error=if(ru)"Не удалось импортировать пакет. Проверь ссылку и манифест." else "Import failed. Check the URL and manifest."}
            finally{busyId=null}
        }}
    }){Text(if(ru)"Импортировать" else "Import")}},dismissButton={TextButton(onClick={showGithubImport=false}){Text(if(ru)"Отмена" else "Cancel")}},containerColor=Color(0xFF1A1524),titleContentColor=Color.White,textContentColor=Color.White)
    if(showHelp) AlertDialog(onDismissRequest={showHelp=false},title={Text(if(ru)"Как устанавливать плагины?" else "How to install plugins?")},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(if(ru)"Из каталога: выбери категорию и нажми «Установить». Для каталога требуется подключение к интернету." else "Catalog: choose a category and tap Install. An internet connection is required.")
            Text(if(ru)"Нажми «Импортировать плагин» и выбери JSON-манифест или ZIP-архив с одним JSON-манифестом." else "Tap Import plugin and choose a JSON manifest or a ZIP archive containing one JSON manifest.")
            Text(if(ru)"Из GitHub: нажми GitHub и вставь HTTPS-ссылку на JSON-файл пакета." else "GitHub: tap GitHub and paste an HTTPS link to a plugin JSON package.")
            Text(if(ru)"Из Telegram: загляни в канал MPlayer Catalog — каталог дополнений MPlayer с описаниями плагинов, новыми версиями, обновлениями и инструкциями. Скачай ZIP-пакет из публикации и добавь его через «Импорт ZIP»." else "Telegram: visit MPlayer Catalog — a hub for MPlayer add-ons with plugin descriptions, new releases, updates and installation guides. Download a ZIP package from a post and add it with Import ZIP.")
            Text(if(ru)"MPlayer проверяет формат, версию среды, идентификатор и разрешённые возможности. Пакеты не запускают произвольный код." else "MPlayer validates the format, runtime, ID and allowed capabilities. Packages cannot execute arbitrary code.")
        }
    },confirmButton={TextButton(onClick={showHelp=false}){Text("OK")}},containerColor=Color(0xFF1A1524),titleContentColor=Color.White,textContentColor=Color(0xFFB9AEC9))
}
