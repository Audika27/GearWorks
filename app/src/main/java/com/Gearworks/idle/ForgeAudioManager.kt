package com.gearworks.idle
import com.Gearworks.game.R

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "ForgeAudio"

// Master BGM gain. 0.85 keeps the theme audible on phone speakers while SFX still cut through.
private const val BGM_VOLUME = 0.85f

class ForgeAudioManager(context: Context) {

    private val appContext: Context = context.applicationContext

    private var soundPool: SoundPool? = null
    private val readySoundIds: MutableSet<Int> = Collections.newSetFromMap(ConcurrentHashMap())

    private val strikeBiteIds = IntArray(5)
    private var lastBiteIndex: Int = -1
    private var shineSoundId: Int = 0
    private var quenchSoundId: Int = 0
    private var startSoundId: Int = 0

    private var mediaPlayer: MediaPlayer? = null
    private var fadeJob: Job? = null
    private val audioScope = CoroutineScope(Dispatchers.Main)

    @Volatile
    private var isReleased: Boolean = false

    init {
        initSoundPool()
    }

    private fun initSoundPool() {
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val sp = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(audioAttributes)
                .build()

            sp.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    readySoundIds.add(sampleId)
                } else {
                    Log.w(TAG, "SoundPool sample load failed: id=$sampleId status=$status")
                }
            }

            // Load 16-bit PCM uncompressed Mono WAV assets (5 best anvil strike bites + shine, quench, start)
            strikeBiteIds[0] = sp.load(appContext, R.raw.sfx_forge_bite_1, 1)
            strikeBiteIds[1] = sp.load(appContext, R.raw.sfx_forge_bite_2, 1)
            strikeBiteIds[2] = sp.load(appContext, R.raw.sfx_forge_bite_3, 1)
            strikeBiteIds[3] = sp.load(appContext, R.raw.sfx_forge_bite_4, 1)
            strikeBiteIds[4] = sp.load(appContext, R.raw.sfx_forge_bite_5, 1)
            shineSoundId = sp.load(appContext, R.raw.sfx_sword_shine, 1)
            quenchSoundId = sp.load(appContext, R.raw.sfx_quench_steam, 1)
            startSoundId = sp.load(appContext, R.raw.sfx_game_start, 1)

            soundPool = sp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to init SoundPool", e)
        }
    }

    /**
     * Start playing the OST theme.
     * Starts at 0ms and loops continuously with headroom volume to prevent speaker clipping.
     */
    fun startBgm(startPositionMs: Int = 0) {
        if (isReleased) {
            isReleased = false
            if (soundPool == null) initSoundPool()
        }

        fadeJob?.cancel()
        fadeJob = null

        try {
            if (mediaPlayer == null) {
                val mp = MediaPlayer()
                val bgmAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                mp.setAudioAttributes(bgmAttributes)

                val afd = appContext.resources.openRawResourceFd(R.raw.bgm_theme)
                if (afd != null) {
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                } else {
                    Log.e(TAG, "Could not open bgm_theme resource FD")
                    return
                }

                mp.isLooping = true
                // Master BGM volume dinaikkan supaya tema tempa terdengar jelas di speaker HP.
                mp.setVolume(BGM_VOLUME, BGM_VOLUME)

                mp.setOnErrorListener { player, what, extra ->
                    Log.w(TAG, "MediaPlayer error: what=$what extra=$extra. Resetting player.")
                    try {
                        player.reset()
                        player.release()
                    } catch (_: Exception) {}
                    if (mediaPlayer === player) mediaPlayer = null
                    true
                }

                mp.prepare()
                if (startPositionMs > 0) {
                    mp.seekTo(startPositionMs)
                }
                mp.start()
                mediaPlayer = mp
            } else {
                mediaPlayer?.let { mp ->
                    if (!mp.isPlaying) {
                        if (startPositionMs > 0) {
                            mp.seekTo(startPositionMs)
                        }
                        mp.setVolume(BGM_VOLUME, BGM_VOLUME)
                        mp.start()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in startBgm", e)
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {}
            mediaPlayer = null
        }
    }

    /**
     * Seek the OST theme to a specific time.
     */
    fun seekBgm(positionMs: Int) {
        try {
            mediaPlayer?.seekTo(positionMs)
        } catch (_: Exception) { }
    }

    /**
     * Smoothly fade out the OST theme without DAC zipper noise.
     */
    fun fadeBgm(durationMs: Long = 500L, onComplete: () -> Unit = {}) {
        val mp = mediaPlayer ?: run {
            onComplete()
            return
        }
        fadeJob?.cancel()
        fadeJob = audioScope.launch {
            val steps = 8
            val stepTime = (durationMs / steps).coerceAtLeast(20L)
            val initialVol = BGM_VOLUME
            for (i in 1..steps) {
                delay(stepTime)
                if (isReleased || mediaPlayer == null) break
                val vol = (initialVol * (1f - i.toFloat() / steps)).coerceAtLeast(0f)
                try {
                    mp.setVolume(vol, vol)
                } catch (_: Exception) { break }
            }
            try {
                if (mediaPlayer === mp) {
                    mp.stop()
                    mp.release()
                    mediaPlayer = null
                }
            } catch (_: Exception) { }
            onComplete()
        }
    }

    /**
     * Play blacksmith anvil hammer strike using the 5 best extracted bites from the user's audio.
     * Cycles through bites 1..4 without immediate repetition during normal forging, and triggers
     * bite 5 (bright high-harmonic masterwork ring) on the final climax blow.
     */
    fun playAnvilStrike(pitch: Float = 1.0f, volume: Float = 0.72f) {
        if (isReleased) return
        val sp = soundPool ?: return
        val biteIdx = if (pitch >= 1.14f) {
            4 // Bite #5: bright 3953Hz climax ring for the final forging blow
        } else {
            val nextIdx = (lastBiteIndex + 1) % 4
            lastBiteIndex = nextIdx
            nextIdx
        }
        val sampleId = strikeBiteIds[biteIdx]
        val finalVol = volume.coerceIn(0f, 1f)
        // Keep playback rate close to 1.0f so the natural metallic ring of each bite stays authentic
        val naturalRate = (1.0f + (pitch - 1.0f) * 0.35f).coerceIn(0.94f, 1.08f)
        if (sampleId != 0 && readySoundIds.contains(sampleId)) {
            sp.play(sampleId, finalVol, finalVol, 2, 0, naturalRate)
        } else {
            // Fallback to first loaded bite if needed
            val fallback = strikeBiteIds.firstOrNull { it != 0 && readySoundIds.contains(it) } ?: 0
            if (fallback != 0) {
                sp.play(fallback, finalVol, finalVol, 2, 0, naturalRate)
            }
        }
    }

    /**
     * Play brilliant resonant blade chime when the forging heat reaches the tip.
     */
    fun playSwordShine(volume: Float = 0.60f) {
        if (isReleased) return
        val sp = soundPool ?: return
        if (shineSoundId != 0 && readySoundIds.contains(shineSoundId)) {
            sp.play(shineSoundId, volume, volume, 2, 0, 1.0f)
        }
    }

    /**
     * Play quench steam hiss when the newly forged blade is cooled in water.
     */
    fun playQuenchSteam(volume: Float = 0.50f) {
        if (isReleased) return
        val sp = soundPool ?: return
        if (quenchSoundId != 0 && readySoundIds.contains(quenchSoundId)) {
            sp.play(quenchSoundId, volume, volume, 1, 0, 1.0f)
        }
    }

    /**
     * Play crisp sword slice confirmation SFX when the player taps anywhere to start.
     */
    fun playGameStart(volume: Float = 0.60f) {
        if (isReleased) return
        val sp = soundPool ?: return
        if (startSoundId != 0 && readySoundIds.contains(startSoundId)) {
            sp.play(startSoundId, volume, volume, 3, 0, 1.0f)
        }
    }

    fun release() {
        isReleased = true
        fadeJob?.cancel()
        fadeJob = null
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) { }
        try {
            soundPool?.release()
            soundPool = null
            readySoundIds.clear()
        } catch (_: Exception) { }
    }
}
