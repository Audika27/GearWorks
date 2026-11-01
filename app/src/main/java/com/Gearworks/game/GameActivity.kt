package com.Gearworks.game

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class GameActivity : AndroidApplication() {
    private lateinit var game: GearWorksGame
    private lateinit var heroScreenView: HeroScreenView
    private lateinit var factoryScreenView: FactoryScreenView
    private var panelAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
            useGL30 = false
            useAccelerometer = false
            useCompass = false
        }
        game = GearWorksGame()
        val gameView = initializeForView(game, config)
        heroScreenView = HeroScreenView(this).apply { visibility = View.GONE }
        factoryScreenView = FactoryScreenView(this).apply {
            homeVisible = { game.presentedScreen is ForestGdxScreen && !game.heroOverlayVisible }
            homeReveal = { game.forestScreen?.homeReveal ?: 0f }
        }

        game.scenePanelTop = {
            if (game.screen is ZoneGdxScreen) game.zoneScreen?.panelTop ?: 1640f
            else 1662f * (1f - factoryScreenView.panelExpansion) + factoryScreenView.panelOffsetY +
                1352f * (1f - (game.forestScreen?.homeReveal ?: 0f))
        }

        game.onOpenHeroScreen = { runOnUiThread { showHero() } }
        game.onNavigateHome = { runOnUiThread { goPage(false) } }
        game.onNavigateZone = { runOnUiThread { goPage(true) } }
        game.onNavigateToHero = { runOnUiThread { showHero() } }
        game.onNavigateToForest = { runOnUiThread { goPage(false) } }
        game.onNavigateToZone = { runOnUiThread { goPage(true) } }
        game.onOpenFactoryScreen = { runOnUiThread { expandFactory(1f) } }
        game.onToggleZonePanel = { runOnUiThread { toggleZone() } }
        factoryScreenView.onClose = {
            expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f)
        }
        factoryScreenView.onNavigateHero = { showHero() }
        factoryScreenView.onNavigateZone = { goPage(true) }
        heroScreenView.onNavigateHome = { goPage(false) }
        heroScreenView.onNavigateZone = { goPage(true) }

        setContentView(FrameLayout(this).apply {
            val full = FrameLayout.LayoutParams(-1, -1)
            addView(gameView, full)
            addView(factoryScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(heroScreenView, FrameLayout.LayoutParams(-1, -1))
        })
    }

    private fun lockNavigation() {
        game.navigationLocked = true
        factoryScreenView.panelAnimating = true
    }

    private fun finishNavigation() {
        panelAnimator?.cancel()
        factoryScreenView.panelAnimating = false
        game.navigationLocked = false
    }

    private fun animateValue(start: Float, target: Float, durationMs: Long = 620L,
                             update: (Float) -> Unit, after: () -> Unit) {
        if (start == target) { update(target); after(); return }
        panelAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = durationMs
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { update(it.animatedValue as Float); factoryScreenView.invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { update(target); after() }
            })
            start()
        }
    }

    private fun expandFactory(target: Float) {
        lockNavigation()
        animateValue(factoryScreenView.panelExpansion, target,
            update = { factoryScreenView.panelExpansion = it }, after = { finishNavigation() })
    }

    private fun toggleZone() {
        val zone = game.zoneScreen ?: return
        lockNavigation()
        animateValue(zone.panelExpansion, if (zone.panelExpansion < 0.5f) 1f else 0f,
            update = { zone.panelExpansion = it }, after = { finishNavigation() })
    }

    private fun showHero() {
        finishNavigation()
        game.heroOverlayVisible = true
        factoryScreenView.panelExpansion = 0f
        factoryScreenView.panelOffsetY = 0f
        game.zoneScreen?.let { it.panelExpansion = 0f; it.panelOffsetY = 0f }
        heroScreenView.visibility = View.VISIBLE
        heroScreenView.invalidate()
        Gdx.app.postRunnable { Gdx.input.inputProcessor = null }
    }

    private fun switchScene(toZone: Boolean, expanded: Boolean, hidden: Boolean, ready: () -> Unit) {
        heroScreenView.visibility = View.GONE
        game.heroOverlayVisible = false
        if (!toZone) {
            factoryScreenView.panelExpansion = if (expanded) 1f else 0f
            factoryScreenView.panelOffsetY = if (hidden) 3014f else 0f
        }
        Gdx.app.postRunnable {
            if (toZone) {
                val screen = game.zoneScreen ?: ZoneGdxScreen(game).also {
                    it.show()
                    game.zoneScreen = it
                }
                game.setScreen(screen)
                screen.panelExpansion = if (expanded) 1f else 0f
                screen.panelOffsetY = if (hidden) 3014f else 0f
            } else {
                game.activeZone = ActiveZone.FOREST
                val screen = game.forestScreen ?: ForestGdxScreen(game).also {
                    game.forestScreen = it
                }
                game.setScreen(screen)
            }
            // Commit Android overlays only once the destination has actually drawn.
            game.afterSceneFrame = { runOnUiThread {
                factoryScreenView.invalidate()
                if (toZone) {
                    factoryScreenView.panelExpansion = 0f
                    factoryScreenView.panelOffsetY = 0f
                } else game.zoneScreen?.let { it.panelExpansion = 0f; it.panelOffsetY = 0f }
                ready()
            } }
        }
    }

    private fun goPage(toZone: Boolean) {
        val fromZone = game.screen is ZoneGdxScreen
        val expanded = !game.heroOverlayVisible && if (fromZone)
            (game.zoneScreen?.panelExpansion ?: 0f) > 0.99f else factoryScreenView.panelExpansion > 0.99f
        lockNavigation()
        if (fromZone != toZone && expanded) {
            // The old panel leaves completely before the destination panel enters.
            animateValue(0f, 3014f, 450L, update = {
                if (fromZone) game.zoneScreen?.panelOffsetY = it else factoryScreenView.panelOffsetY = it
            }, after = {
                switchScene(toZone, expanded = true, hidden = true) {
                    animateValue(3014f, 0f, 520L, update = {
                        if (toZone) game.zoneScreen?.panelOffsetY = it else factoryScreenView.panelOffsetY = it
                    }, after = { finishNavigation() })
                }
            })
        } else {
            switchScene(toZone, expanded = false, hidden = false) { finishNavigation() }
        }
    }

    override fun onDestroy() {
        panelAnimator?.removeAllListeners()
        panelAnimator?.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        when {
            game.heroOverlayVisible -> goPage(false)
            game.screen is ZoneGdxScreen && (game.zoneScreen?.panelExpansion ?: 0f) > 0f -> toggleZone()
            ::factoryScreenView.isInitialized && factoryScreenView.panelExpansion > 0f -> expandFactory(0f)
            game.screen is ZoneGdxScreen -> goPage(false)
            else -> super.onBackPressed()
        }
    }
}