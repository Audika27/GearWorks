package com.Gearworks.game

import java.io.IOException

sealed interface AuthResult {
    data class SignedIn(val session: SupabaseCloud.Session) : AuthResult
    data object EmailVerificationRequired : AuthResult
    data class Failed(val message: String) : AuthResult
}

/**
 * Validasi dan pemetaan error untuk form login.
 * Panggil dari background thread karena metode di sini melakukan request jaringan.
 */
class AuthService(private val api: SupabaseCloud = SupabaseCloud()) {

    fun signIn(email: String, password: String): AuthResult {
        val address = email.trim()
        validate(address, password)?.let { return AuthResult.Failed(it) }
        return try {
            AuthResult.SignedIn(api.signIn(address, password))
        } catch (error: Exception) {
            AuthResult.Failed(messageFor(error))
        }
    }

    fun signUp(email: String, password: String): AuthResult {
        val address = email.trim()
        validate(address, password)?.let { return AuthResult.Failed(it) }
        return try {
            val result = api.signUp(address, password)
            val session = result.session
            if (session != null) AuthResult.SignedIn(session) else AuthResult.EmailVerificationRequired
        } catch (error: Exception) {
            AuthResult.Failed(messageFor(error))
        }
    }

    private fun validate(email: String, password: String): String? = when {
        email.isBlank() -> "Email belum diisi."
        !EMAIL_PATTERN.matches(email) -> "Format email belum benar."
        password.isBlank() -> "Password belum diisi."
        password.length < MIN_PASSWORD_LENGTH -> "Password minimal $MIN_PASSWORD_LENGTH karakter."
        else -> null
    }

    private fun messageFor(error: Throwable): String {
        val detail = error.message.orEmpty()
        val lower = detail.lowercase()
        return when {
            lower.contains("not confirmed") -> "Email belum diverifikasi. Cek kotak masuk emailmu."
            error is SupabaseCloud.CloudException && error.status == 401 -> "Email atau password salah."
            error is SupabaseCloud.CloudException && error.status == 400 &&
                (lower.contains("invalid") || lower.contains("credential")) -> "Email atau password salah."
            error is SupabaseCloud.CloudException && error.status == 422 && lower.contains("already") ->
                "Email sudah terdaftar. Coba tombol MASUK."
            error is SupabaseCloud.CloudException && error.status == 422 ->
                "Email atau password tidak valid."
            error is SupabaseCloud.CloudException && error.status == 429 ->
                "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
            error is IOException -> "Tidak bisa terhubung. Periksa koneksi internet."
            else -> detail.take(160).ifBlank { "Terjadi kesalahan. Coba lagi." }
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
        val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
