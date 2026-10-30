package com.Gearworks.game

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kunci orientasi ke Portrait agar tidak berputar dan tidak mengulang loading screen
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        // Let the game view use the full phone screen.
        // Do not add system-bar padding to the root, because it changes
        // the view aspect ratio and can make the game layout look stretched.
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        rootLayout = findViewById(R.id.main)

        // Show the loading screen first, then switch to the forest factory.
        rootLayout.postDelayed({
            showFactoryForestScreen()
        }, 1800L)
    }

    fun showFactoryForestScreen() {
        rootLayout.removeAllViews()
        val factoryView = FactoryForestView(this).apply {
            onNavigateHero = {
                showHeroScreen()
            }
        }
        rootLayout.addView(
            factoryView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    fun showHeroScreen() {
        rootLayout.removeAllViews()
        val heroView = HeroScreenView(this).apply {
            onNavigateHome = {
                showFactoryForestScreen()
            }
        }
        rootLayout.addView(
            heroView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }
}
