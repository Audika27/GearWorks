package com.Gearworks.game

import android.os.Bundle
import android.util.Log
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class GameActivity : AndroidApplication() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val config = AndroidApplicationConfiguration().apply {
                useImmersiveMode = true
                useGL30 = false
                useAccelerometer = false
                useCompass = false
            }
            initialize(GearWorksGame(), config)
        } catch (e: Throwable) {
            Log.e("GameActivity", "CRASH in initialize", e)
        }
    }
}
