package com.Gearworks.game

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.Gearworks.game.loading.LoadingScreen

class MainActivity : AppCompatActivity() {

    private var currentScreen: Screen = Screen.LOADING

    enum class Screen {
        LOADING,
        FOREST,
        HERO,
        FACTORY
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        // Fullscreen tanpa status bar persis seperti konfigurasi teman
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentScreen != Screen.FOREST && currentScreen != Screen.LOADING) {
                    showFactoryForestScreen()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        // Tampilkan EXACT Jetpack Compose LoadingScreen buatan teman
        setContent {
            MaterialTheme {
                var isLoading by remember { mutableStateOf(true) }

                if (isLoading) {
                    LoadingScreen(
                        onFinished = {
                            isLoading = false
                            showFactoryForestScreen()
                        }
                    )
                }
            }
        }
    }

    fun showFactoryForestScreen() {
        currentScreen = Screen.FOREST
        val factoryView = FactoryForestView(this).apply {
            onNavigateHero = { showHeroScreen() }
            onNavigateZone = { showFactoryScreen() }
            onEnlargeFactory = { showFactoryScreen() }
        }
        setContentView(factoryView)
    }

    fun showHeroScreen() {
        currentScreen = Screen.HERO
        val heroView = HeroScreenView(this).apply {
            onNavigateHome = { showFactoryForestScreen() }
            onNavigateZone = { showFactoryScreen() }
        }
        setContentView(heroView)
    }

    fun showFactoryScreen() {
        currentScreen = Screen.FACTORY
        val factoryView = FactoryScreenView(this).apply {
            onClose = { showFactoryForestScreen() }
            onNavigateHero = { showHeroScreen() }
        }
        setContentView(factoryView)
    }
}
