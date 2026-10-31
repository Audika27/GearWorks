package com.Gearworks.game

import android.os.Bundle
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
                runOnUiThread { factoryScreenView.visibility = View.VISIBLE }
            }
            factoryScreenView.onClose = {
                factoryScreenView.visibility = View.GONE
                com.badlogic.gdx.Gdx.app.postRunnable { game.navigateToForest() }
            }
            factoryScreenView.onNavigateHero = {
                factoryScreenView.visibility = View.GONE
                heroScreenView.visibility = View.VISIBLE
            }
            factoryScreenView.onNavigateZone = {
                factoryScreenView.visibility = View.GONE
                com.badlogic.gdx.Gdx.app.postRunnable { game.navigateToZone() }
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

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::factoryScreenView.isInitialized && factoryScreenView.visibility == View.VISIBLE) {
            factoryScreenView.visibility = View.GONE
        } else if (::heroScreenView.isInitialized && heroScreenView.visibility == View.VISIBLE) {
            heroScreenView.visibility = View.GONE
            game.navigateToForest()
        } else {
            super.onBackPressed()
        }
    }
}
