package app.mplayer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class MPlayerProfile(
    val displayName: String,
    val username: String,
    val bio: String,
    val avatarUrl: String
)

object MPlayerAccountRepository {
    private const val BASE = "https://hpllpetkymzmowaodudf.supabase.co"
    private const val PUBLIC_KEY = "sb_publishable_E2O02foG6vCvGVKqc4hVGg_Ui1pv_aa"
    private const val PREFS = "mplayer_account"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun hasSession(context: Context) = !prefs(context).getString("access_token", null).isNullOrBlank()

    suspend fun signUp(context: Context, email: String, password: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val json = request("/auth/v1/signup", JSONObject().put("email", email).put("password", password), null) as JSONObject
            val access = json.optString("access_token")
            val userId = json.optJSONObject("user")?.optString("id").orEmpty()
            if (access.isNotBlank() && userId.isNotBlank()) {
                prefs(context).edit().putString("access_token", access).putString("user_id", userId).apply()
                true
            } else false
        }
    }

    suspend fun signIn(context: Context, email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = request("/auth/v1/token?grant_type=password",
                JSONObject().put("email", email).put("password", password), null) as JSONObject
            val access = json.optString("access_token")
            val userId = json.optJSONObject("user")?.optString("id").orEmpty()
            check(access.isNotBlank() && userId.isNotBlank()) { "Supabase did not return a session." }
            prefs(context).edit().putString("access_token", access).putString("user_id", userId).apply()
        }
    }

    suspend fun saveProfile(context: Context, displayName: String, username: String, bio: String, avatarUrl: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val p = prefs(context)
                val token = p.getString("access_token", null) ?: error("Please sign in again.")
                val userId = p.getString("user_id", null) ?: error("Please sign in again.")
                require(displayName.isNotBlank()) { "Display name is required." }
                require(username.matches(Regex("[a-z0-9_]{3,24}"))) { "Username must be 3–24 characters: a-z, 0-9, _." }
                require(avatarUrl.isBlank() || avatarUrl.startsWith("https://")) { "Avatar URL must use HTTPS." }
                val body = JSONObject()
                    .put("id", userId)
                    .put("display_name", displayName.trim().take(40))
                    .put("username", username)
                    .put("bio", bio.trim().take(160))
                    .put("avatar_url", avatarUrl.trim().take(500))
                request("/rest/v1/mplayer_profiles?on_conflict=id", body, token, "POST",
                    mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
                Unit
            }
        }

    suspend fun loadProfile(context: Context): MPlayerProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val p = prefs(context)
            val token = p.getString("access_token", null) ?: return@runCatching null
            val userId = p.getString("user_id", null) ?: return@runCatching null
            val result = request("/rest/v1/mplayer_profiles?id=eq.$userId&select=display_name,username,bio,avatar_url",
                null, token, "GET")
            val row = (result as? org.json.JSONArray)?.optJSONObject(0) ?: return@runCatching null
            MPlayerProfile(row.optString("display_name"), row.optString("username"),
                row.optString("bio"), row.optString("avatar_url"))
        }.getOrNull()
    }

    fun signOut(context: Context) { prefs(context).edit().clear().apply() }

    private fun request(path: String, body: JSONObject?, token: String?, method: String = "POST",
        extraHeaders: Map<String, String> = emptyMap()): Any {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("apikey", PUBLIC_KEY)
            connection.setRequestProperty("Authorization", "Bearer " + (token ?: PUBLIC_KEY))
            connection.setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(text).optString("message").ifBlank { JSONObject(text).optString("msg") } }.getOrNull()
                error(detail?.takeIf { it.isNotBlank() } ?: "Supabase request failed (HTTP $code).")
            }
            return when {
                text.isBlank() -> JSONObject()
                text.trimStart().startsWith("[") -> org.json.JSONArray(text)
                else -> JSONObject(text)
            }
        } finally { connection.disconnect() }
    }
}
