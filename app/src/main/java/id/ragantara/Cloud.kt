package id.ragantara

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.UUID

// Semua fungsi memblokir: panggil dari Dispatchers.IO.
class Cloud(context: Context) {
    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    val signedIn get() = prefs.contains("refresh")

    private fun post(path: String, body: String, token: String? = null, prefer: String? = null): String {
        val c = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.doOutput = true
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            c.setRequestProperty("Content-Type", "application/json")
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            prefer?.let { c.setRequestProperty("Prefer", it) }
            c.outputStream.use { it.write(body.toByteArray()) }
            val ok = c.responseCode in 200..299
            val text = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(ok) { runCatching { JSONObject(text).let { it.optString("msg", it.optString("message", text)) } }.getOrDefault(text) }
            return text
        } finally { c.disconnect() }
    }

    private fun keep(json: JSONObject) = prefs.edit()
        .putString("access", json.getString("access_token"))
        .putString("refresh", json.getString("refresh_token"))
        .putString("user", json.getJSONObject("user").getString("id")).apply()

    private fun credentials(email: String, password: String) =
        JSONObject().put("email", email).put("password", password).toString()

    fun signIn(email: String, password: String) =
        keep(JSONObject(post("/auth/v1/token?grant_type=password", credentials(email, password))))

    // false berarti pengguna harus konfirmasi email dulu
    fun signUp(email: String, password: String): Boolean {
        val json = JSONObject(post("/auth/v1/signup", credentials(email, password)))
        if (!json.has("access_token")) return false
        keep(json)
        return true
    }

    // pemilik tiap berkas rekaman; sengaja tidak dihapus saat keluar
    private val owners = context.getSharedPreferences("owners", Context.MODE_PRIVATE)

    private fun claim(files: List<File>, user: String) {
        val edit = owners.edit()
        files.filter { !owners.contains(it.name) }.forEach { edit.putString(it.name, user) }
        edit.apply()
    }

    fun signOut(saved: List<File>) {
        prefs.getString("user", null)?.let { claim(saved, it) }
        prefs.edit().clear().apply()
    }

    private fun refresh() = keep(JSONObject(post("/auth/v1/token?grant_type=refresh_token",
        JSONObject().put("refresh_token", prefs.getString("refresh", "")).toString())))

    // id diturunkan dari pengguna + berkas, jadi unggah ulang tidak menggandakan
    fun upload(files: List<File>) {
        refresh()
        val token = prefs.getString("access", null)
        val user = prefs.getString("user", null)!!
        val ignore = "resolution=ignore-duplicates,return=minimal"
        claim(files, user)
        for (f in files.filter { owners.getString(it.name, null) == user }) {
            val pts = Store.read(f)
            if (pts.isEmpty()) continue
            val s = stats(pts)
            val elapsed = (pts.last().time - pts.first().time) / 1000
            val id = UUID.nameUUIDFromBytes("$user/${f.name}".toByteArray()).toString()
            post("/rest/v1/activities", JSONObject()
                .put("id", id).put("user_id", user).put("sport", "run").put("title", "Aktivitas")
                .put("started_at", Instant.ofEpochMilli(pts.first().time).toString())
                .put("elapsed_s", elapsed).put("moving_s", minOf(s.movingMs / 1000, elapsed))
                .put("distance_m", Math.round(s.meters * 10) / 10.0).toString(), token, ignore)
            val arr = JSONArray()
            pts.forEach { arr.put(JSONArray().put(it.time).put(it.lat).put(it.lng).put(it.accuracy.toDouble()).put(it.segment)) }
            post("/rest/v1/activity_tracks", JSONObject()
                .put("activity_id", id).put("user_id", user).put("points", arr).toString(), token, ignore)
        }
    }
}
