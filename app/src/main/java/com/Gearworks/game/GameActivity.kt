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
    private var heroTransitionRunning = false
    private lateinit var transitionShield: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
            useGL30 = false
            useAccelerometer = false
            useCompass = false
        }
        game = GearWorksGame()
        val startupVeil = HeroRevealView(this)
        game.onFirstFrame = {
            runOnUiThread { startupVeil.reveal(game.heroRevealX, game.heroRevealY) }
        }
        val gameView = initializeForView(game, config)
        heroScreenView = HeroScreenView(this).apply { visibility = View.GONE }
        factoryScreenView = FactoryScreenView(this).apply {
            homeVisible = { !game.heroOverlayVisible || heroTransitionRunning }
            homeReveal = { game.forestScreen?.homeReveal ?: 0f }
            menuTitleMotion = { game.compactTitleMotion }
            menuBodyMotion = { game.compactBodyMotion }
            zoneVisible = { game.menuZone }
            activeDestination = { when (game.activeZone) {
                ActiveZone.MINING -> 0
                ActiveZone.MONSTER -> 2
                else -> 1
            } }
            onSelectDestination = { index -> Gdx.app.postRunnable { game.zoneScreen?.selectSharedDestination(index) } }
            onSelectFocus = { focus -> Gdx.app.postRunnable { game.zoneScreen?.selectSharedFocus(focus) } }
            onNavigateHome = { goPage(false) }
        }

        game.scenePanelTop = {
            1640f * (1f - factoryScreenView.panelExpansion) + factoryScreenView.panelOffsetY +
                1374f * (1f - (game.forestScreen?.homeReveal ?: 0f))
        }

        game.onOpenHeroScreen = { runOnUiThread { showHero() } }
        game.onNavigateHome = { runOnUiThread { goPage(false) } }
        game.onNavigateZone = { runOnUiThread { goPage(true) } }
        game.onOpenFactoryScreen = { runOnUiThread { expandFactory(1f) } }
        game.onToggleZonePanel = { runOnUiThread { expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f) } }
        factoryScreenView.onClose = {
            expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f)
        }
        factoryScreenView.onNavigateHero = { showHero() }
        factoryScreenView.onNavigateZone = { goPage(true) }
        heroScreenView.onNavigateHome = { goPage(false) }
        heroScreenView.onNavigateZone = { goPage(true) }

        transitionShield = View(this).apply {
            visibility = View.GONE
            isClickable = true
        }
        setContentView(FrameLayout(this).apply {
            val full = FrameLayout.LayoutParams(-1, -1)
            addView(gameView, full)
            addView(factoryScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(heroScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(transitionShield, FrameLayout.LayoutParams(-1, -1))
            addView(startupVeil, FrameLayout.LayoutParams(-1, -1))
        })
    }

    private fun lockNavigation() {
        game.navigationLocked = true
        factoryScreenView.panelAnimating = true
    }

    private fun finishNavigation() {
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
        if (game.navigationLocked) return
        lockNavigation()
        animateValue(factoryScreenView.panelExpansion, target,
            update = { factoryScreenView.panelExpansion = it }, after = { finishNavigation() })
    }

    private fun fadeHero(entering: Boolean, after: () -> Unit) {
        lockNavigation()
        heroTransitionRunning = true
        transitionShield.visibility = View.VISIBLE
        heroScreenView.alpha = if (entering) 0f else 1f
        heroScreenView.visibility = View.VISIBLE
        heroScreenView.invalidate()
        // Keep the destination world and its panel painted underneath the full-screen Hero.
        factoryScreenView.invalidate()
        animateValue(if (entering) 0f else 1f, if (entering) 1f else 0f, 450L,
            update = { heroScreenView.alpha = it }, after = {
                after()
                heroTransitionRunning = false
                transitionShield.visibility = View.GONE
                factoryScreenView.invalidate()
                finishNavigation()
            })
    }

    private fun showHero() {
        if (game.navigationLocked || game.heroOverlayVisible) return
        game.heroOverlayVisible = true
        Gdx.app.postRunnable { Gdx.input.inputProcessor = null }
        fadeHero(entering = true) {
            // Reset the underlying panel only after Hero has become fully opaque.
            factoryScreenView.panelExpansion = 0f
            factoryScreenView.panelOffsetY = 0f
            game.zoneScreen?.let { it.panelExpansion = 0f; it.panelOffsetY = 0f }
        }
    }

    private fun goPage(toZone: Boolean) {
        if (game.navigationLocked) return
        if (game.heroOverlayVisible) {
            game.menuZone = toZone
            fadeHero(entering = false) {
                game.heroOverlayVisible = false
                heroScreenView.visibility = View.GONE
                heroScreenView.alpha = 1f
            }
            return
        }
        if (game.menuZone == toZone) return
        lockNavigation()
        // The world, native panel, header background and navigation never switch surfaces.
        // Only the content and heading leave and enter inside their existing clips.
        animateValue(0f, 1f, 420L, update = { game.compactMenuMotion = it }, after = {
            game.menuZone = toZone
            animateValue(1f, 0f, 460L, update = { game.compactMenuMotion = it },
                after = { finishNavigation() })
        })
    }

    override fun onDestroy() {
        panelAnimator?.removeAllListeners()
        panelAnimator?.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (game.navigationLocked) return
        when {
            game.heroOverlayVisible -> goPage(false)
            factoryScreenView.panelExpansion > 0f -> expandFactory(0f)
            game.menuZone -> goPage(false)
            else -> super.onBackPressed()
        }
    }
}
