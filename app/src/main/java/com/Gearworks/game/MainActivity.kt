package com.Gearworks.game

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gearworks.idle.LoadingScreen
import com.gearworks.idle.SplashScreen

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        // Fullscreen tanpa status bar
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Alur Startup: Logo (Splash) -> Loading tempa pedang -> Login di scene loading (jika perlu) -> LibGDX Game
        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val authStore = remember { AuthSessionStore(context.applicationContext) }
                var currentScreen by remember { mutableStateOf(AppStartupScreen.SPLASH) }
                var loginRequired by remember { mutableStateOf(false) }

                Crossfade(
                    targetState = currentScreen,
                    animationSpec = tween(durationMillis = 400),
                    label = "AppStartupTransition"
                ) { screen ->
                    when (screen) {
                        AppStartupScreen.SPLASH -> {
                            SplashScreen(
                                onFinished = {
                                    loginRequired = StartupRouter.loginRequired(
                                        hasSession = authStore.hasSavedSession(),
                                        guestMode = authStore.isGuestMode()
                                    )
                                    currentScreen = StartupRouter.afterSplash()
                                }
                            )
                        }
                        AppStartupScreen.LOADING -> {
                            LoadingScreen(
                                onFinished = { launchLibGdxGame() },
                                loginRequired = loginRequired,
                                onSignedIn = { session -> authStore.save(session) },
                                onContinueAsGuest = { authStore.setGuestMode(true) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun launchLibGdxGame() {
        val intent = Intent(this, GameActivity::class.java)
        startActivity(intent)
        // Transisi instan tanpa jeda/window crossfade blank
        overridePendingTransition(0, 0)
        finish()
    }
}
