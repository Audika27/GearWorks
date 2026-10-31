package com.Gearworks.game

import android.util.Log
import com.badlogic.gdx.Game
import com.badlogic.gdx.graphics.g2d.SpriteBatch

class GearWorksGame : Game() {

    lateinit var batch: SpriteBatch

    // Single shared world and hero controller across all screens (continuous simulation)
    val world = ForestWorld()
    val heroController = HeroController(world)

    var forestScreen: ForestGdxScreen? = null
    var zoneScreen: ZoneGdxScreen? = null

    var onNavigateToHero: (() -> Unit)? = null
    var onNavigateToForest: (() -> Unit)? = null
    var onNavigateToZone: (() -> Unit)? = null

    override fun create() {
        try {
            batch = SpriteBatch()
            val initialScreen = ForestGdxScreen(this)
            forestScreen = initialScreen
            setScreen(initialScreen)
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in create()", e)
        }
    }

    fun navigateToForest() {
        val task = Runnable {
            try {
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

    fun navigateToZone(destinationIndex: Int = 2) {
        val task = Runnable {
            try {
                onNavigateToZone?.invoke()
                val screen = zoneScreen ?: ZoneGdxScreen(this).also { zoneScreen = it }
                screen.setDestination(destinationIndex)
                setScreen(screen)
            } catch (e: Throwable) {
                Log.e("GearWorksGame", "CRASH in navigateToZone()", e)
            }
        }
        val app = com.badlogic.gdx.Gdx.app
        if (app != null) app.postRunnable(task) else task.run()
    }

    override fun render() {
        try {
            super.render()
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in render()", e)
        }
    }

    fun navigateToHero() {
        try {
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
            batch.dispose()
        } catch (_: Throwable) {}
    }
}
