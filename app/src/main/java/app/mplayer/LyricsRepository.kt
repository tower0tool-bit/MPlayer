package app.mplayer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URLEncoder
import java.net.URL

data class LyricLine(val timeMs: Long?, val text: String)
data class LyricsResult(val lines: List<LyricLine>, val synchronized: Boolean, val source: String = "LRCLIB")

object LyricsRepository {
    suspend fun search(title: String, artist: String): LyricsResult? = withContext(Dispatchers.IO) {
        if (title.isBlank() || title.equals("Unknown track", true)) return@withContext null
        val query = buildString {
            append("https://lrclib.net/api/search?track_name=")
            append(URLEncoder.encode(title, "UTF-8"))
            if (artist.isNotBlank()) {
                append("&artist_name=")
                append(URLEncoder.encode(artist, "UTF-8"))
            }
        }
        val connection = URL(query).openConnection().apply {
            connectTimeout = 10000
            readTimeout = 12000
            setRequestProperty("User-Agent", "MPlayer/1.2 (Android music player)")
            setRequestProperty("Accept", "application/json")
        }
        val body = connection.getInputStream().bufferedReader().use { it.readText().take(512 * 1024) }
        val array = JSONArray(body)
        if (array.length() == 0) return@withContext null
        val candidates = (0 until array.length()).map { array.getJSONObject(it) }
        val best = candidates.firstOrNull { item ->
            item.optString("syncedLyrics").isNotBlank()
        } ?: candidates.firstOrNull { item -> item.optString("plainLyrics").isNotBlank() }
            ?: return@withContext null
        val synced = best.optString("syncedLyrics").takeIf { it.isNotBlank() }
        val plain = best.optString("plainLyrics").takeIf { it.isNotBlank() }
        val raw = synced ?: plain ?: return@withContext null
        val lines = if (synced != null) parseLrc(raw) else raw.lines()
            .map { LyricLine(null, it.trim()) }.filter { it.text.isNotBlank() }
        if (lines.isEmpty()) null else LyricsResult(lines, synced != null)
    }

    private fun parseLrc(source: String): List<LyricLine> {
        val pattern = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\]")
        return source.lines().flatMap { row ->
            val matches = pattern.findAll(row).toList()
            val text = pattern.replace(row, "").trim()
            if (text.isBlank()) emptyList() else matches.map { match ->
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fraction = match.groupValues[3].padEnd(3, '0').take(3).ifBlank { "0" }.toLong()
                LyricLine((minutes * 60 + seconds) * 1000 + fraction, text)
            }
        }.sortedBy { it.timeMs ?: Long.MAX_VALUE }
    }
}
