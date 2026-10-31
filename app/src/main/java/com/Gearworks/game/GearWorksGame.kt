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

    var onOpenHeroScreen: (() -> Unit)? = null
    var scenePanelTop: (() -> Float)? = null
    val visibleSceneHeight: Float get() = (scenePanelTop?.invoke() ?: 1662f).coerceIn(1662f, 3014f)
    @Volatile var heroOverlayVisible = false
    @Volatile var navigationLocked = false
    var onNavigateHome: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var onToggleZonePanel: (() -> Unit)? = null
    var onOpenFactoryScreen: (() -> Unit)? = null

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
        try {
            val screen = forestScreen ?: ForestGdxScreen(this).also { forestScreen = it }
            setScreen(screen)
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in navigateToForest()", e)
        }
    }

    fun navigateToZone() {
        try {
            val screen = zoneScreen ?: ZoneGdxScreen(this).also { candidate ->
                // Keep the previous page visible until the new GL resources are ready.
                candidate.show()
                zoneScreen = candidate
            }
            setScreen(screen)
        } catch (e: Throwable) {
            Log.e("GearWorksGame", "CRASH in navigateToZone()", e)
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
