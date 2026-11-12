package com.Gearworks.game

import android.util.Log
import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.graphics.g2d.SpriteBatch

enum class ActiveZone {
    FOREST,
    MINING,
    MONSTER,
    CRYSTAL
}

class GearWorksGame(initialForest: ForestProgress? = null) : Game() {

    lateinit var batch: SpriteBatch

    @Volatile var teleportRunning = false
    @Volatile var teleportProgress = 0f
    val travelShiftX: Float get() = if (teleportRunning) ZoneTravelMotion.shiftX(teleportProgress) else 0f
    val travelLift: Float get() = if (teleportRunning) ZoneTravelMotion.lift(teleportProgress) else 0f
    val travelZoom: Float get() = if (teleportRunning) ZoneTravelMotion.zoom(teleportProgress) else 1f
    @Volatile var menuZone = false
    @Volatile var heroRevealX = 0.5f
    @Volatile var heroRevealY = 0.5f
    @Volatile var activeZone: ActiveZone = ActiveZone.FOREST

    // Single shared world and hero controller across all screens (continuous simulation)
    val characterAnimations = CharacterAnimations()
    val world = ForestWorld()
    val heroController = HeroController(world)
    val forestRestored = initialForest != null && runCatching { initialForest.restore(world, heroController) }.isSuccess
    @Volatile var forestProgress = ForestProgress.capture(world, heroController)
    val miningManager = MiningZoneManager(this)
    val crystalManager = CrystalZoneManager(this)

    @Volatile var presentedScreen: com.badlogic.gdx.Screen? = null
        private set
    var onFirstFrame: (() -> Unit)? = null
    var afterSceneFrame: (() -> Unit)? = null

    var forestScreen: ForestGdxScreen? = null
    var zoneScreen: ZoneGdxScreen? = null

    var onHeroDefeated: (() -> Unit)? = null
    var onOpenHeroScreen: (() -> Unit)? = null
    var scenePanelTop: (() -> Float)? = null
    val visibleSceneHeight: Float get() = (scenePanelTop?.invoke() ?: 1640f).coerceIn(1640f, 3014f)
    @Volatile var heroOverlayVisible = false
    @Volatile var navigationLocked = false
    @Volatile var topMenuDropdownOpen = false
    @Volatile var compactMenuMotion = 0f
    val compactTitleMotion: Float get() = (compactMenuMotion / 0.45f).coerceIn(0f, 1f)
    val compactBodyMotion: Float get() = ((compactMenuMotion - 0.20f) / 0.80f).coerceIn(0f, 1f)
    var onNavigateHome: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var onNavigateToHero: (() -> Unit)? = null
    var onNavigateToForest: (() -> Unit)? = null
    var onNavigateToZone: (() -> Unit)? = null
    var onToggleZonePanel: (() -> Unit)? = null
    var onOpenFactoryScreen: (() -> Unit)? = null
    var onOpenQuest: (() -> Unit)? = null
    var onOpenMerchant: (() -> Unit)? = null
    var onOpenZone2Portal: (() -> Unit)? = null
    var zoneBgmMusic: Music? = null

    fun syncZoneBgm(isBossArenaActive: Boolean = false) {
        try {
            val bgm = zoneBgmMusic ?: return
            val shouldPlay = !isBossArenaActive
            if (shouldPlay) {
                if (!bgm.isPlaying) {
                    bgm.volume = 0.35f
                    bgm.play()
                }
            } else {
                if (bgm.isPlaying) {
                    bgm.pause()
                }
            }
        } catch (e: Throwable) {
            Log.w("GearWorksGame", "Error syncing zone BGM", e)
        }
    }

    override fun create() {
        try {
            batch = SpriteBatch()
            characterAnimations.preload()
            try {
                val themeFile = Gdx.files.internal("game/object/AUDIO/bgm_theme.ogg")
                if (themeFile.exists()) {
                    zoneBgmMusic = Gdx.audio.newMusic(themeFile).apply {
                        isLooping = true
                        volume = 0.35f
                    }
                    syncZoneBgm(isBossArenaActive = false)
                }
            } catch (e: Throwable) {
                Log.w("GearWorksGame", "Could not load zone BGM theme", e)
            }
            val initialScreen = ForestGdxScreen(this)
            forestScreen = initialScreen
            setScreen(initialScreen)
            // Prepare Zone before the first visible Home frame, rather than on its first tap.
            val input = com.badlogic.gdx.Gdx.input.inputProcessor
            val chop = world.onChopSound
            val fall = world.onTreeFallSound
            val pickup = world.onWoodPickupSound
            val sparks = world.onImpactSparks
            try {
                zoneScreen = ZoneGdxScreen(this).also { it.show() }
                miningManager.load()
            } finally {
                // Warming assets must not redirect the active Forest's effects or input.
                world.onChopSound = chop
                world.onTreeFallSound = fall
                world.onWoodPickupSound = pickup
                world.onImpactSparks = sparks
                com.badlogic.gdx.Gdx.input.inputProcessor = input
            }
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in create()", e)
        }
    }

    override fun render() {
        super.render()
        val firstFrame = presentedScreen == null
        presentedScreen = screen
        if (firstFrame) {
            onFirstFrame?.invoke()
            onFirstFrame = null
        }
        afterSceneFrame?.let { callback ->
            afterSceneFrame = null
            callback()
        }
    }

    fun navigateToForest() {
        val task = Runnable {
            try {
                activeZone = ActiveZone.FOREST
                val screen = forestScreen ?: ForestGdxScreen(this).also { forestScreen = it }
                setScreen(screen)
            } catch (e: Throwable) {
                Log.e("GearWorksGame", "CRASH in navigateToForest()", e)
            }
        }
        val app = com.badlogic.gdx.Gdx.app
        if (app != null) app.postRunnable(task) else task.run()
    }

    fun navigateToZone(destinationIndex: Int = -1) {
        val task = Runnable {
            try {
                val screen = zoneScreen ?: ZoneGdxScreen(this).also { candidate ->
                    candidate.show()
                    zoneScreen = candidate
                }
                if (destinationIndex >= 0) screen.setDestination(destinationIndex)
                setScreen(screen)
            } catch (e: Throwable) {
                Log.e("GearWorksGame", "CRASH in navigateToZone()", e)
            }
        }
        val app = com.badlogic.gdx.Gdx.app
        if (app != null) app.postRunnable(task) else task.run()
    }

    fun navigateToHero() {
        try {
            onOpenHeroScreen?.invoke() ?: run {
                onNavigateToHero?.invoke()
            }
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in navigateToHero()", e)
        }
    }

    override fun dispose() {
        super.dispose()
        try {
            forestScreen?.dispose()
            zoneScreen?.dispose()
            miningManager.dispose()
            crystalManager.dispose()
            characterAnimations.dispose()
            zoneBgmMusic?.dispose()
            batch.dispose()
        } catch (_: Throwable) {}
    }
}