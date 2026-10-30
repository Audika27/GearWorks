package com.Gearworks.game

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private var factoryScreen: FactoryScreenView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        rootLayout = findViewById(R.id.main)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (factoryScreen != null) {
                    showForest()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        // Buka layar FACTORY langsung sesuai referensi rancangan Arsy
        showFactory()
    }

    private fun showFactory() {
        rootLayout.removeAllViews()
        val screen = FactoryScreenView(this)
        screen.onClose = { showForest() }
        factoryScreen = screen
        rootLayout.addView(
            screen,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun showForest() {
        rootLayout.removeAllViews()
        factoryScreen = null
        val forest = FactoryForestView(this)
        forest.onEnlargeFactory = { showFactory() }
        rootLayout.addView(
            forest,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }
}
