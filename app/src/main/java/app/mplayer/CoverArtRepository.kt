package app.mplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object CoverArtRepository {
    suspend fun findCover(context: Context, title: String, artist: String): Bitmap? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        val key = (artist + "_" + title).lowercase().replace(Regex("[^a-z0-9]+"), "_").take(100)
        val cacheDir = File(context.cacheDir, "cover_art").apply { mkdirs() }
        val cached = File(cacheDir, "$key.jpg")
        if (cached.exists()) BitmapFactory.decodeFile(cached.absolutePath)?.let { return@withContext it }
        try {
            val query = if (artist.isBlank()) "recording:\"$title\"" else "recording:\"$title\" AND artist:\"$artist\""
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl = URL("https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=5")
            val searchConnection = (searchUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "MPlayer/1.0 (Android music player)")
            }
            val response = searchConnection.inputStream.bufferedReader().use { it.readText() }
            searchConnection.disconnect()
            val recordings = JSONObject(response).optJSONArray("recordings") ?: return@withContext null
            var result: Bitmap? = null
            for (i in 0 until recordings.length()) {
                val releases = recordings.optJSONObject(i)?.optJSONArray("releases") ?: continue
                for (j in 0 until releases.length()) {
                    val releaseId = releases.optJSONObject(j)?.optString("id").orEmpty()
                    if (releaseId.isBlank()) continue
                    val artUrl = URL("https://coverartarchive.org/release/$releaseId/front-500")
                    val artConnection = (artUrl.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 7000
                        readTimeout = 7000
                        instanceFollowRedirects = true
                    }
                    val bitmap = runCatching { artConnection.inputStream.use { BitmapFactory.decodeStream(it) } }.getOrNull()
                    artConnection.disconnect()
                    if (bitmap != null) {
                        runCatching { cached.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
                        result = bitmap
                        break
                    }
                }
                if (result != null) break
            }
            result
        } catch (_: Exception) {
            null
        }
    }
}
