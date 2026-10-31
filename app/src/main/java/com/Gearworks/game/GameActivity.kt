package com.Gearworks.game

import android.os.Bundle
import android.animation.ValueAnimator
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import kotlin.math.min
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class GameActivity : AndroidApplication() {

    private lateinit var game: GearWorksGame
    private lateinit var heroScreenView: HeroScreenView
    private lateinit var factoryScreenView: FactoryScreenView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val config = AndroidApplicationConfiguration().apply {
                useImmersiveMode = true
                useGL30 = false
                useAccelerometer = false
                useCompass = false
            }

            game = GearWorksGame()
            val gameView = initializeForView(game, config)

            heroScreenView = HeroScreenView(this).apply {
                visibility = View.GONE
            }
            factoryScreenView = FactoryScreenView(this).apply {
                homeVisible = { game.screen is ForestGdxScreen && heroScreenView.visibility != View.VISIBLE }
                homeReveal = { game.forestScreen?.homeReveal ?: 0f }
            }

            game.onOpenFactoryScreen = {
                runOnUiThread { openFactory() }
            }
            factoryScreenView.onClose = {
                if (factoryScreenView.panelExpansion < 0.5f) openFactory()
                else closeFactory { com.badlogic.gdx.Gdx.app.postRunnable { game.navigateToForest() } }
            }
            factoryScreenView.onNavigateHero = {
                closeFactory { heroScreenView.visibility = View.VISIBLE }
            }
            factoryScreenView.onNavigateZone = {
                closeFactory { com.badlogic.gdx.Gdx.app.postRunnable { game.navigateToZone() } }
            }

            // Bottom navigation callbacks
            game.onOpenHeroScreen = {
                runOnUiThread {
                    heroScreenView.visibility = View.VISIBLE
                    heroScreenView.invalidate()
                }
            }

            heroScreenView.onNavigateHome = {
                runOnUiThread { heroScreenView.visibility = View.GONE }
                com.badlogic.gdx.Gdx.app.postRunnable {
                    game.navigateToForest()
                }
            }

            heroScreenView.onNavigateZone = {
                runOnUiThread { heroScreenView.visibility = View.GONE }
                com.badlogic.gdx.Gdx.app.postRunnable {
                    game.navigateToZone()
                }
            }

            val rootLayout = FrameLayout(this).apply {
                addView(
                    gameView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    heroScreenView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(factoryScreenView, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                ))
            }

            setContentView(rootLayout)
        } catch (e: Throwable) {
            Log.e("GameActivity", "CRASH in initialize", e)
        }
    }

    private var factoryAnimator: ValueAnimator? = null

    private fun animateFactory(target: Float, after: () -> Unit = {}) {
        if (factoryScreenView.panelAnimating) return
        val start = factoryScreenView.panelExpansion
        if (start == target) return
        factoryScreenView.panelAnimating = true
        factoryAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = 620L
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener {
                factoryScreenView.panelExpansion = it.animatedValue as Float
                factoryScreenView.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    factoryScreenView.panelExpansion = target
                    factoryScreenView.panelAnimating = false
                    after()
                }
            })
            start()
        }
    }

    private fun openFactory() = animateFactory(1f)
    private fun closeFactory(after: () -> Unit = {}) = animateFactory(0f, after)

    override fun onDestroy() {
        factoryAnimator?.removeAllListeners()
        factoryAnimator?.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::factoryScreenView.isInitialized && factoryScreenView.panelExpansion > 0f) {
            closeFactory()
        } else if (::heroScreenView.isInitialized && heroScreenView.visibility == View.VISIBLE) {
            heroScreenView.visibility = View.GONE
            game.navigateToForest()
        } else {
            super.onBackPressed()
        }
    }
}
