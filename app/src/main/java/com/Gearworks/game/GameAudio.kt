package com.Gearworks.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File

/**
 * GearWorks - Low-latency SFX audio engine using SoundPool.
 */
class GameAudio(context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var chopId: Int = 0
    private var treeFallId: Int = 0
    private var pickupId: Int = 0

    init {
        chopId = loadSound(context, "game/object/AUDIO/chop.wav")
        treeFallId = loadSound(context, "game/object/AUDIO/tree_fall.wav")
        pickupId = loadSound(context, "game/object/AUDIO/wood_pickup.wav")
    }

    private fun loadSound(context: Context, path: String): Int {
        return try {
            val afd = context.assets.openFd(path)
            soundPool.load(afd, 1)
        } catch (_: Exception) {
            try {
                val tempFile = File(context.cacheDir, path.replace('/', '_'))
                if (!tempFile.exists()) {
                    context.assets.open(path).use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                soundPool.load(tempFile.absolutePath, 1)
            } catch (_: Exception) {
                0
            }
        }
    }

    /** Plays snappy wooden chop impact with natural pitch randomization. */
    fun playChop() {
        if (chopId != 0) {
            val pitch = 0.94f + (Math.random().toFloat() * 0.12f)
            soundPool.play(chopId, 0.9f, 0.9f, 1, 0, pitch)
        }
    }

    /** Plays deep tree cracking, toppling, and ground crash sound. */
    fun playTreeFall() {
        if (treeFallId != 0) {
            soundPool.play(treeFallId, 1.0f, 1.0f, 2, 0, 1.0f)
        }
    }

    /** Plays cheerful, sweet reward pickup chime. */
    fun playPickup() {
        if (pickupId != 0) {
            soundPool.play(pickupId, 0.85f, 0.85f, 1, 0, 1.0f)
        }
    }

    fun release() {
        soundPool.release()
    }
}
