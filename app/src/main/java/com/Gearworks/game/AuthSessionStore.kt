package com.Gearworks.game

import android.content.Context

/**
 * Menyimpan sesi Supabase milik pemain di perangkat.
 *
 * Ini bukan pengganti session manager Supabase: token tetap diverifikasi server.
 * Refresh token disimpan supaya pemain tidak perlu login ulang setiap membuka app.
 */
class AuthSessionStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SupabaseCloud.Session? {
        val token = prefs.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val userId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return SupabaseCloud.Session(
            token = token,
            userId = userId,
            refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() },
            email = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() },
            expiresAtMillis = prefs.getLong(KEY_EXPIRES_AT, 0L)
        )
    }

    fun save(session: SupabaseCloud.Session) {
        val previousUserId = prefs.getString(KEY_USER_ID, null)
        val editor = prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.token)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putString(KEY_EMAIL, session.email)
            .putLong(KEY_EXPIRES_AT, session.expiresAtMillis)
            .putBoolean(KEY_GUEST_MODE, false)
        // Nama panggilan tidak boleh terbawa saat akun di device ini berganti.
        if (previousUserId != session.userId) {
            editor.remove(KEY_PLAYER_NAME)
        }
        editor.apply()
    }

    /** Hapus sesi cloud, tetapi pertahankan pilihan guest kalau ada. */
    fun clearSession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EMAIL)
            .remove(KEY_EXPIRES_AT)
            .apply()
    }

    /** Keluar akun: sesi dihapus dan app kembali menampilkan login saat dibuka lagi. */
    fun signOut() {
        prefs.edit().clear().apply()
    }

    fun hasSavedSession(): Boolean = load() != null

    fun isGuestMode(): Boolean = prefs.getBoolean(KEY_GUEST_MODE, false)

    fun setGuestMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_MODE, enabled).apply()
    }

    fun savedEmail(): String? = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun savedPlayerName(): String {
        val stored = prefs.getString(KEY_PLAYER_NAME, null)?.trim()
        if (!stored.isNullOrEmpty()) return stored
        val email = savedEmail()
        if (!email.isNullOrEmpty()) {
            val prefix = email.substringBefore("@").take(12).trim()
            if (prefix.isNotEmpty()) return prefix
        }
        return "Hero"
    }

    fun setPlayerName(name: String) {
        val clean = name.trim().take(12)
        prefs.edit().putString(KEY_PLAYER_NAME, if (clean.isEmpty()) "Hero" else clean).apply()
    }

    private companion object {
        const val PREFS_NAME = "gearworks_auth"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_EMAIL = "email"
        const val KEY_EXPIRES_AT = "expires_at_millis"
        const val KEY_GUEST_MODE = "guest_mode"
        const val KEY_PLAYER_NAME = "player_name"
    }
}
