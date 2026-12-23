package app.mplayer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class PopularTrack(
    val key: String,
    val title: String,
    val artist: String,
    val plays: Long
)

/**
 * Shared chart backend.
 *
 * Uses the public Supabase publishable key only.
 * Never put a secret/service_role key in the Android app.
 */
object PopularChartRepository {
    private const val SUPABASE_URL = "https://hpllpetkymzmowaodudf.supabase.co"
    private const val SUPABASE_ANON_KEY = "sb_publishable_E2O02foG6vCvGVKqc4hVGg_Ui1pv_aa"

    val isConfigured: Boolean
        get() = SUPABASE_URL.startsWith("https://") && SUPABASE_ANON_KEY.isNotBlank()

    private fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences("mplayer_chart", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", created).apply()
        return created
    }

    suspend fun recordPlay(context: Context, title: String, artist: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!isConfigured || title.isBlank()) return@withContext false
            val body = JSONObject()
                .put("p_title", title.take(160))
                .put("p_artist", artist.take(160))
                .put("p_device_id", deviceId(context))
            runCatching {
                (request("mplayer_record_play", body) as? JSONObject)?.optBoolean("result", false) ?: false
            }.getOrDefault(false)
        }

    suspend fun loadChart(period: String = "all", limit: Int = 50): List<PopularTrack> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) return@withContext emptyList()
            val body = JSONObject()
                .put("p_period", period)
                .put("p_limit", limit.coerceIn(1, 100))
            runCatching {
                val response = request("mplayer_popular_chart", body)
                val array = when (response) {
                    is JSONArray -> response
                    is JSONObject -> response.optJSONArray("data") ?: JSONArray()
                    else -> JSONArray()
                }
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        add(
                            PopularTrack(
                                key = item.optString("track_key"),
                                title = item.optString("title"),
                                artist = item.optString("artist"),
                                plays = item.optLong("plays")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    private fun request(function: String, body: JSONObject): Any {
        val base = SUPABASE_URL.trimEnd('/')
        val connection = (URL("$base/rest/v1/rpc/$function").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            connection.setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Supabase HTTP $code")
            return when {
                text.isBlank() -> JSONObject()
                text.trimStart().startsWith("[") -> JSONArray(text)
                text.trimStart().startsWith("{") -> JSONObject(text)
                text.trim() == "true" || text.trim() == "false" -> JSONObject().put("result", text.trim().toBoolean())
                else -> JSONObject()
            }
        } finally {
            connection.disconnect()
        }
    }
}
