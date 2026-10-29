package com.Gearworks.game

import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Let the game view use the full phone screen.
        // Do not add system-bar padding to the root, because it changes
        // the view aspect ratio and can make the game layout look stretched.
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val root = findViewById<FrameLayout>(R.id.main)

        // Show the loading screen first, then switch to the forest factory.
        root.postDelayed({
            root.removeAllViews()
            root.addView(
                FactoryForestView(this),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }, 1800L)
    }
}
