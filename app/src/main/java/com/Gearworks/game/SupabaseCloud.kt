package com.Gearworks.game

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Personal backup only; no client-authored value is a trusted leaderboard score. */
class SupabaseCloud {
    companion object {
        private const val BASE_URL = "https://wctjsupwclmtnetpvlxe.supabase.co"
        // Publishable key is intended for apps; database permissions are enforced by RLS.
        private const val PUBLISHABLE_KEY = "sb_publishable_GtyrGO29YOvrEPCml87TDA_eT7kelHG"
    }
    data class Session(
        val token: String,
        val userId: String,
        val refreshToken: String? = null,
        val email: String? = null,
        val expiresAtMillis: Long = 0L
    ) {
        fun isExpired(
            nowMillis: Long = System.currentTimeMillis(),
            skewMillis: Long = 5 * 60_000L
        ): Boolean = expiresAtMillis > 0L && nowMillis >= expiresAtMillis - skewMillis
    }

    data class SignUpResult(val session: Session?, val needsEmailVerification: Boolean)
    data class Backup(val revision: Long, val snapshot: JSONObject, val updatedAt: String)
    class CloudException(val status: Int, message: String) : Exception(message)

    private fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): String {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 12000; connection.readTimeout = 12000
            connection.setRequestProperty("apikey", PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(text).optString("msg").ifBlank { JSONObject(text).optString("message") } }.getOrDefault("")
                throw CloudException(status, message.ifBlank { "Koneksi gagal (HTTP $status)" })
            }
            return text
        } finally { connection.disconnect() }
    }
    fun signIn(email: String, password: String): Session {
        val json = JSONObject(call("POST", "/auth/v1/token?grant_type=password", JSONObject().put("email", email).put("password", password)))
        return sessionFrom(json)
    }
    /**
     * Returns a session when email confirmation is disabled, or a result that asks the
     * player to verify their email first.
     */
    fun signUp(email: String, password: String): SignUpResult {
        val json = JSONObject(call("POST", "/auth/v1/signup", JSONObject().put("email", email).put("password", password)))
        val session = if (json.optString("access_token").isNotBlank()) sessionFrom(json) else null
        return SignUpResult(session = session, needsEmailVerification = session == null)
    }
    /** Memperbarui access token memakai refresh token yang tersimpan. */
    fun refresh(session: Session): Session {
        val refreshToken = session.refreshToken
            ?: throw CloudException(401, "Sesi tidak bisa diperbarui. Silakan masuk lagi.")
        val json = JSONObject(call(
            "POST",
            "/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", refreshToken)
        ))
        return sessionFrom(json, fallback = session)
    }

    private fun sessionFrom(json: JSONObject, fallback: Session? = null): Session {
        val user = json.optJSONObject("user")
        val expiresIn = json.optLong("expires_in", 0L)
        val expiresAtSeconds = json.optLong("expires_at", 0L).takeIf { it > 0L }
            ?: if (expiresIn > 0L) System.currentTimeMillis() / 1000L + expiresIn else 0L
        val userId = user?.optString("id")?.takeIf { it.isNotBlank() }
            ?: fallback?.userId
            ?: throw CloudException(401, "Sesi cloud tidak valid. Silakan masuk lagi.")
        return Session(
            token = json.getString("access_token"),
            userId = userId,
            refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                ?: fallback?.refreshToken,
            email = user?.optString("email")?.takeIf { it.isNotBlank() } ?: fallback?.email,
            expiresAtMillis = if (expiresAtSeconds > 0L) expiresAtSeconds * 1000L else 0L
        )
    }
    fun read(session: Session): Backup? {
        val rows = JSONArray(call("GET", "/rest/v1/player_cloud_saves?select=revision,snapshot,updated_at", token = session.token))
        if (rows.length() == 0) return null
        check(rows.length() == 1) { "Hasil cloud tidak valid" }
        val row = rows.getJSONObject(0)
        return Backup(row.getLong("revision"), row.getJSONObject("snapshot"), row.getString("updated_at"))
    }
    fun write(session: Session, snapshot: JSONObject, revision: Long) {
        val body = JSONObject().put("p_snapshot", snapshot).put("p_expected_revision", revision)
        call("POST", "/rest/v1/rpc/write_player_cloud_save", body, session.token)
    }
}
