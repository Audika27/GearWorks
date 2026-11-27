package com.Gearworks.game

import android.graphics.Bitmap

/**
 * Snapshot satu kali dari LoadingScreen ke GameActivity.
 *
 * Dipakai supaya transisi masuk game dimulai dari frame yang benar-benar terakhir
 * dilihat pemain (pedang selesai ditempa), bukan dari background statis.
 */
object StartupTransition {
    @Volatile
    private var snapshot: Bitmap? = null

    fun put(bitmap: Bitmap?) {
        snapshot?.recycle()
        snapshot = bitmap
    }

    fun take(): Bitmap? {
        val bitmap = snapshot
        snapshot = null
        return bitmap
    }

    fun clear() {
        snapshot?.recycle()
        snapshot = null
    }
}
