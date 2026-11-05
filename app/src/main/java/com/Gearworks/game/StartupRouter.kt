package com.Gearworks.game

/** Layar startup yang dikelola Compose sebelum LibGDX dibuka. */
enum class AppStartupScreen {
    SPLASH,
    LOGIN,
    LOADING
}

/**
 * Menentukan tujuan setelah splash.
 * Sesi cloud atau pilihan guest yang tersimpan membuat pemain tidak melihat login lagi.
 */
object StartupRouter {
    fun afterSplash(hasSession: Boolean, guestMode: Boolean): AppStartupScreen =
        if (hasSession || guestMode) AppStartupScreen.LOADING else AppStartupScreen.LOGIN
}
