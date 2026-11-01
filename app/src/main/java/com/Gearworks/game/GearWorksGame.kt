package com.Gearworks.game

import android.util.Log
import com.badlogic.gdx.Game
import com.badlogic.gdx.graphics.g2d.SpriteBatch

enum class ActiveZone {
    FOREST,
    MINING,
    MONSTER
}

class GearWorksGame : Game() {

    lateinit var batch: SpriteBatch

    var activeZone: ActiveZone = ActiveZone.FOREST

    // Single shared world and hero controller across all screens (continuous simulation)
    val world = ForestWorld()
    val heroController = HeroController(world)
    val miningManager = MiningZoneManager(this)

    @Volatile var presentedScreen: com.badlogic.gdx.Screen? = null
        private set
    var afterSceneFrame: (() -> Unit)? = null

    var forestScreen: ForestGdxScreen? = null
    var zoneScreen: ZoneGdxScreen? = null

    var onOpenHeroScreen: (() -> Unit)? = null
    var scenePanelTop: (() -> Float)? = null
    val visibleSceneHeight: Float get() = (scenePanelTop?.invoke() ?: 1662f).coerceIn(1662f, 3014f)
    @Volatile var heroOverlayVisible = false
    @Volatile var navigationLocked = false
    var onNavigateHome: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var onNavigateToHero: (() -> Unit)? = null
    var onNavigateToForest: (() -> Unit)? = null
    var onNavigateToZone: (() -> Unit)? = null
    var onToggleZonePanel: (() -> Unit)? = null
    var onOpenFactoryScreen: (() -> Unit)? = null

    override fun create() {
        try {
            batch = SpriteBatch()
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
        try {
            super.render()
            presentedScreen = screen
            afterSceneFrame?.let { callback ->
                afterSceneFrame = null
                callback()
            }
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in render()", e)
        }
    }

    fun navigateToForest() {
        val task = Runnable {
            try {
                onNavigateHome?.invoke()
                onNavigateToForest?.invoke()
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
                onNavigateZone?.invoke()
                onNavigateToZone?.invoke()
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
            onOpenHeroScreen?.invoke()
            onNavigateToHero?.invoke()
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
            batch.dispose()
        } catch (_: Throwable) {}
    }
}
