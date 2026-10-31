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
            factoryScreenView = FactoryScreenView(this).apply { visibility = View.INVISIBLE }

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

    private var factoryTransition = false
    private var transitionId = 0

    private fun openFactory() {
        if (factoryTransition || factoryScreenView.visibility == View.VISIBLE) return
        factoryScreenView.post {
            if (factoryTransition || factoryScreenView.visibility == View.VISIBLE) return@post
            val distance = factoryScreenView.height.toFloat()
            if (distance <= 0f) return@post
            factoryTransition = true
            val id = ++transitionId
            factoryScreenView.animate().withEndAction(null).cancel()
            factoryScreenView.translationY = distance
            factoryScreenView.visibility = View.VISIBLE
            factoryScreenView.animate().translationY(0f).setDuration(460L)
                .setInterpolator(DecelerateInterpolator(1.5f)).withEndAction {
                    if (id == transitionId) factoryTransition = false
                }.start()
        }
    }

    private fun closeFactory(after: () -> Unit = {}) {
        if (factoryTransition || factoryScreenView.visibility != View.VISIBLE) return
        factoryTransition = true
        val id = ++transitionId
        factoryScreenView.animate().withEndAction(null).cancel()
        factoryScreenView.animate().translationY(factoryScreenView.height.toFloat()).setDuration(400L)
            .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator()).withEndAction {
                if (id == transitionId) {
                    factoryScreenView.visibility = View.INVISIBLE
                    factoryTransition = false
                    after()
                }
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
                val reveal = game.forestScreen?.homeReveal ?: 0f
                val panelY = 1662f + 1352f * (1f - reveal)
                canvas.clipRect(left, top, left + 1354f * scale, top + (2830f + 184f * (1f - reveal)) * scale)
                canvas.translate(left, top + panelY * scale)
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
            if (!showingHome() || factoryTransition || factoryScreenView.visibility == View.VISIBLE || (game.forestScreen?.homeReveal ?: 0f) < 0.99f) return false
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
