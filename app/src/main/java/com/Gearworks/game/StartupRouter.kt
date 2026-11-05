package com.Gearworks.game

/** Layar startup yang dikelola Compose sebelum LibGDX dibuka. */
enum class AppStartupScreen {
    SPLASH,
    LOADING
}

/**
 * Menentukan alur startup.
 *
 * Splash selalu menuju layar loading tempa pedang. Form login baru diminta
 * setelah animasi loading selesai, dan hanya kalau belum ada sesi cloud
 * maupun pilihan guest yang tersimpan.
 */
object StartupRouter {
    fun afterSplash(): AppStartupScreen = AppStartupScreen.LOADING

    fun loginRequired(hasSession: Boolean, guestMode: Boolean): Boolean =
        !hasSession && !guestMode
}
