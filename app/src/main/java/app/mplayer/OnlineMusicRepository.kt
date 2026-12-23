package app.mplayer

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String?,
    val previewUrl: String?,
    val storeUrl: String?,
    val fullUrl: String?,
    val downloadUrl: String?,
    val source: String,
    val durationMs: Long
)

object OnlineMusicRepository {
    suspend fun search(query: String): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val term = query.trim()
        if (term.length < 2) return@withContext emptyList()
        val results = mutableListOf<OnlineTrack>()
        runCatching { searchApple(term) }.getOrNull()?.let(results::addAll)
        runCatching { searchArchive(term) }.getOrNull()?.let(results::addAll)
        runCatching { searchProviderPages(term) }.getOrNull()?.let(results::addAll)
        results.distinctBy { it.id }.take(50)
    }


    private data class WebProvider(val name: String, val domain: String)

    private suspend fun searchProviderPages(query: String): List<OnlineTrack> = coroutineScope {
        val providers = listOf(
            WebProvider("SoundCloud", "soundcloud.com"),
            WebProvider("VK Музыка", "vk.com"),
            WebProvider("Яндекс Музыка", "music.yandex.ru"),
            WebProvider("Звук", "zvuk.com"),
            WebProvider("Spotify", "open.spotify.com"),
            WebProvider("Bandcamp", "bandcamp.com"),
            WebProvider("Jamendo", "jamendo.com")
        )
        providers.map { provider ->
            async(Dispatchers.IO) {
                runCatching {
                    val q = "site:${provider.domain} \"$query\""
                    val endpoint = "https://www.bing.com/search?format=rss&q=${enc(q)}"
                    val xml = read(URL(endpoint))
                    Regex("(?is)<item>(.*?)</item>").findAll(xml).take(4).mapNotNull { match ->
                        val item = match.groupValues[1]
                        val title = xmlTag(item, "title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val link = xmlTag(item, "link")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
                        val host = runCatching { URL(link).host.lowercase() }.getOrDefault("")
                        if (host != provider.domain && !host.endsWith(".${provider.domain}")) return@mapNotNull null
                        val description = xmlTag(item, "description").orEmpty()
                        OnlineTrack(
                            id = "web:${provider.domain}:${link.hashCode()}",
                            title = title,
                            artist = description.take(180),
                            album = provider.name,
                            artworkUrl = null,
                            previewUrl = null,
                            storeUrl = link,
                            fullUrl = null,
                            downloadUrl = null,
                            source = "Веб-поиск • ${provider.name}",
                            durationMs = 0L
                        )
                    }.toList()
                }.getOrDefault(emptyList())
            }
        }.flatMap { it.await() }
    }

    private fun xmlTag(source: String, tag: String): String? {
        val raw = Regex("(?is)<$tag[^>]*>(.*?)</$tag>").find(source)?.groupValues?.get(1) ?: return null
        return raw.replace("<![CDATA[", "").replace("]]>", "")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").trim()
    }

    private fun searchApple(query: String): List<OnlineTrack> {
        val url = URL("https://itunes.apple.com/search?term=${enc(query)}&entity=song&limit=18&country=rs")
        val json = JSONObject(read(url))
        val array = json.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val preview = item.optString("previewUrl").takeIf { it.startsWith("https://") }
                val title = item.optString("trackName").takeIf { it.isNotBlank() } ?: continue
                add(OnlineTrack(
                    id = "apple:${item.optLong("trackId")}",
                    title = title,
                    artist = item.optString("artistName"),
                    album = item.optString("collectionName"),
                    artworkUrl = item.optString("artworkUrl100").takeIf { it.startsWith("https://") },
                    previewUrl = preview,
                    storeUrl = item.optString("trackViewUrl").takeIf { it.startsWith("https://") },
                    fullUrl = null,
                    downloadUrl = null,
                    source = "Apple каталог",
                    durationMs = item.optLong("trackTimeMillis")
                ))
            }
        }
    }

    private fun searchArchive(query: String): List<OnlineTrack> {
        val safe = query.replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().replace(Regex("\\s+"), " ")
        if (safe.length < 2) return emptyList()
        val expression = "mediatype:audio AND (title:\"$safe\" OR creator:\"$safe\")"
        val endpoint = "https://archive.org/advancedsearch.php?q=${enc(expression)}&fl[]=identifier&fl[]=title&fl[]=creator&rows=12&page=1&output=json"
        val response = JSONObject(read(URL(endpoint)))
        val docs = response.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        return buildList {
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val id = doc.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                val metadataJson = runCatching { JSONObject(read(URL("https://archive.org/metadata/${encPath(id)}"))) }.getOrNull() ?: continue
                val metadata = metadataJson.optJSONObject("metadata") ?: continue
                val license = (metadata.optString("licenseurl") + " " + metadata.optString("license")).lowercase()
                val allowed = license.contains("creativecommons.org/publicdomain") ||
                    license.contains("creativecommons.org/licenses/by/") ||
                    license.contains("creativecommons.org/licenses/by-sa/") ||
                    license.contains("creativecommons.org/publicdomain/zero")
                if (!allowed) continue
                val files = metadataJson.optJSONArray("files") ?: continue
                var audioName: String? = null
                for (f in 0 until files.length()) {
                    val file = files.optJSONObject(f) ?: continue
                    val name = file.optString("name")
                    val format = file.optString("format").lowercase()
                    val isMp3 = name.endsWith(".mp3", true) || format.contains("mp3")
                    val size = file.optString("size").toLongOrNull() ?: Long.MAX_VALUE
                    if (isMp3 && size in 1..150_000_000L && file.optString("source") != "derivative") {
                        audioName = name
                        break
                    }
                }
                val fileName = audioName ?: continue
                val title = metadata.optString("title").takeIf { it.isNotBlank() } ?: doc.optString("title")
                if (title.isBlank()) continue
                val creator = metadata.optString("creator").takeIf { it.isNotBlank() } ?: doc.optString("creator")
                val fileUrl = "https://archive.org/download/${encPath(id)}/${encPath(fileName)}"
                add(OnlineTrack(
                    id = "archive:$id",
                    title = title,
                    artist = creator,
                    album = "Internet Archive",
                    artworkUrl = "https://archive.org/services/img/${encPath(id)}",
                    previewUrl = fileUrl,
                    storeUrl = "https://archive.org/details/${encPath(id)}",
                    fullUrl = fileUrl,
                    downloadUrl = fileUrl,
                    source = "Internet Archive • CC/PD",
                    durationMs = 0L
                ))
            }
        }
    }

    suspend fun resolveLink(rawLink: String): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val link = rawLink.trim()
        val parsed = runCatching { URL(link) }.getOrNull()
            ?: throw IllegalArgumentException("Нужна корректная ссылка")
        if (parsed.protocol != "https" && parsed.protocol != "http") throw IllegalArgumentException("Поддерживаются только HTTP(S)-ссылки")
        val host = parsed.host.lowercase()
        if (host.isBlank()) throw IllegalArgumentException("Некорректный адрес")

        val audioPath = parsed.path.lowercase()
        val audioExt = listOf(".mp3", ".m4a", ".aac", ".flac", ".wav", ".ogg", ".opus")
            .firstOrNull { audioPath.endsWith(it) }
        if (audioExt != null) {
            val name = parsed.path.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Online audio" }
            return@withContext listOf(OnlineTrack(
                id = "direct:${link.hashCode()}", title = name, artist = host, album = "Прямая ссылка",
                artworkUrl = null, previewUrl = link, storeUrl = link, fullUrl = link, downloadUrl = link,
                source = "Прямая аудиоссылка", durationMs = 0L
            ))
        }

        val appleId = Regex("/(\\d{6,})(?:[/?].*)?$").find(parsed.path)?.groupValues?.get(1)
            ?: Regex("[?&]i=(\\d{6,})").find(parsed.query.orEmpty())?.groupValues?.get(1)
        if (host.endsWith("music.apple.com") && appleId != null) {
            val json = JSONObject(read(URL("https://itunes.apple.com/lookup?id=${enc(appleId)}&entity=song&country=rs")))
            val item = json.optJSONArray("results")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull() }
            if (item != null) {
                val title = item.optString("trackName").ifBlank { "Apple Music track" }
                val artist = item.optString("artistName")
                val track = OnlineTrack(
                    id = "apple-link:$appleId", title = title, artist = artist,
                    album = item.optString("collectionName"),
                    artworkUrl = item.optString("artworkUrl100").takeIf { it.startsWith("https://") },
                    previewUrl = item.optString("previewUrl").takeIf { it.startsWith("https://") },
                    storeUrl = link, fullUrl = null, downloadUrl = null,
                    source = "Apple Music • распознано по ссылке", durationMs = item.optLong("trackTimeMillis")
                )
                val alternatives = runCatching { searchArchive("$title $artist") }.getOrDefault(emptyList())
                return@withContext (alternatives + track).distinctBy { it.id }.take(20)
            }
        }

        val html = runCatching { read(URL(link)) }.getOrNull().orEmpty()
        fun meta(property: String): String? {
            val patterns = listOf(
                Regex("(?is)<meta[^>]+property=[\\"']$property[\\"'][^>]+content=[\\"'](.*?)[\\"'][^>]*>"),
                Regex("(?is)<meta[^>]+content=[\\"'](.*?)[\\"'][^>]+property=[\\"']$property[\\"'][^>]*>")
            )
            return patterns.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
                ?.replace("&amp;", "&")?.replace("&quot;", "\\"")?.trim()
        }
        val pageTitle = meta("og:title") ?: Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)?.trim()
        val description = meta("og:description").orEmpty()
        val cleanTitle = pageTitle?.replace(Regex("\\s*[|•–-]\\s*(Spotify|YouTube|SoundCloud|Apple Music|Яндекс Музыка|VK Музыка).*", RegexOption.IGNORE_CASE), "")?.trim()
        if (cleanTitle.isNullOrBlank()) {
            return@withContext listOf(OnlineTrack(
                id = "link:${link.hashCode()}", title = "Ссылка на музыкальную площадку",
                artist = host, album = "Откройте источник", artworkUrl = null, previewUrl = null,
                storeUrl = link, fullUrl = null, downloadUrl = null, source = "Внешняя площадка",
                durationMs = 0L
            ))
        }
        val catalog = runCatching { searchApple(cleanTitle) }.getOrDefault(emptyList())
        val archive = runCatching { searchArchive(cleanTitle) }.getOrDefault(emptyList())
        val sourceTrack = OnlineTrack(
            id = "link:${link.hashCode()}", title = cleanTitle,
            artist = description.take(160).ifBlank { host }, album = host,
            artworkUrl = meta("og:image")?.takeIf { it.startsWith("https://") },
            previewUrl = null, storeUrl = link, fullUrl = null, downloadUrl = null,
            source = "Ссылка • распознано по странице", durationMs = 0L
        )
        (archive + catalog + sourceTrack).distinctBy { it.id }.take(25)
    }

    suspend fun loadArtwork(url: String): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            try { connection.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) } }
            finally { connection.disconnect() }
        }.getOrNull()
    }

    fun download(context: Context, track: OnlineTrack): Long? {
        val url = track.downloadUrl ?: return null
        val safeName = track.title.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(80).ifBlank { "MPlayer track" }
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(track.title)
            .setDescription("MPlayer • ${track.artist}")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "MPlayer/$safeName.mp3")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        return runCatching {
            (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        }.getOrNull()
    }

    private fun read(url: URL): String {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "MPlayer Android")
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun encPath(value: String): String = value.split("/").joinToString("/") { enc(it).replace("+", "%20") }
}
