package com.Gearworks.game

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class GameActivity : AndroidApplication() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var heroScreenView: HeroScreenView
    private lateinit var game: GearWorksGame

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
            val gdxView = initializeForView(game, config)

            rootContainer = FrameLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            rootContainer.addView(gdxView)

            heroScreenView = HeroScreenView(this).apply {
                visibility = View.GONE
                onNavigateHome = {
                    runOnUiThread {
                        visibility = View.GONE
                        game.navigateToForest()
                    }
                }
                onNavigateZone = {
                    runOnUiThread {
                        visibility = View.GONE
                        game.navigateToZone(2)
                    }
                }
            }
            rootContainer.addView(
                heroScreenView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            game.onNavigateToHero = {
                runOnUiThread {
                    heroScreenView.visibility = View.VISIBLE
                    heroScreenView.invalidate()
                }
            }
            game.onNavigateToForest = {
                runOnUiThread {
                    heroScreenView.visibility = View.GONE
                }
            }
            game.onNavigateToZone = {
                runOnUiThread {
                    heroScreenView.visibility = View.GONE
                }
            }

            setContentView(rootContainer)
        } catch (e: Throwable) {
            Log.e("GameActivity", "CRASH in initialize", e)
        }
    }

    override fun onBackPressed() {
        if (::heroScreenView.isInitialized && heroScreenView.visibility == View.VISIBLE) {
            heroScreenView.visibility = View.GONE
        } else if (::game.isInitialized && game.screen is ZoneGdxScreen) {
            game.navigateToForest()
        } else {
            super.onBackPressed()
        }
    }
}
