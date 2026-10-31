package com.Gearworks.game

import android.os.Bundle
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
            factoryScreenView = FactoryScreenView(this).apply { visibility = View.GONE }

            game.onOpenFactoryScreen = {
                runOnUiThread { openFactory() }
            }
            factoryScreenView.onClose = {
                closeFactory { com.badlogic.gdx.Gdx.app.postRunnable { game.navigateToForest() } }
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
                addView(createFactoryPreview(), FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                ))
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

    private fun openFactory() {
        if (factoryScreenView.visibility == View.VISIBLE) return
        factoryScreenView.animate().cancel()
        factoryScreenView.translationY = factoryScreenView.height.toFloat()
        factoryScreenView.visibility = View.VISIBLE
        factoryScreenView.animate().translationY(0f).setDuration(340L)
            .setInterpolator(DecelerateInterpolator()).withEndAction(null).start()
    }

    private fun closeFactory(after: () -> Unit = {}) {
        factoryScreenView.animate().cancel()
        factoryScreenView.animate().translationY(factoryScreenView.height.toFloat()).setDuration(260L)
            .setInterpolator(DecelerateInterpolator()).withEndAction {
                factoryScreenView.visibility = View.GONE
                factoryScreenView.translationY = 0f
                after()
            }.start()
    }

    private fun createFactoryPreview(): View = object : View(this) {
        private var trackingExpand = false
        private fun showingHome() = game.screen is ForestGdxScreen &&
            heroScreenView.visibility != View.VISIBLE

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (showingHome()) {
                val scale = min(width / 1354f, height / 3014f)
                val left = (width - 1354f * scale) / 2f
                val top = (height - 3014f * scale) / 2f
                canvas.save()
                canvas.translate(left, top + 1662f * scale)
                canvas.scale(scale, scale * (1168f / 1120f))
                factoryScreenView.drawHomePreview(canvas)
                canvas.restore()
            }
            postInvalidateOnAnimation()
        }

        private fun onExpand(event: MotionEvent): Boolean {
            val scale = min(width / 1354f, height / 3014f)
            val x = (event.x - (width - 1354f * scale) / 2f) / scale
            val y = ((event.y - (height - 3014f * scale) / 2f) / scale - 1662f) * 1120f / 1168f
            return x in 1125f..1300f && y in 50f..235f
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!showingHome() || factoryScreenView.visibility == View.VISIBLE) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    trackingExpand = onExpand(event)
                    return trackingExpand
                }
                MotionEvent.ACTION_UP -> {
                    if (!trackingExpand) return false
                    trackingExpand = false
                    if (onExpand(event)) { performClick(); openFactory() }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> { trackingExpand = false; return true }
            }
            return trackingExpand
        }

        override fun performClick(): Boolean { super.performClick(); return true }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::factoryScreenView.isInitialized && factoryScreenView.visibility == View.VISIBLE) {
            closeFactory()
        } else if (::heroScreenView.isInitialized && heroScreenView.visibility == View.VISIBLE) {
            heroScreenView.visibility = View.GONE
            game.navigateToForest()
        } else {
            super.onBackPressed()
        }
    }
}
