package com.Gearworks.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class StoryOverlayVisualTest {

    @Test
    fun renderAllMvpScenesAndVerifyControls() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        HeroGameState.playerName = "Alex"

        val outDir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "vn_captures")
        outDir.mkdirs()

        lateinit var view: StoryOverlayView
        lateinit var director: StoryDirector
        val w = 1080
        val h = 2400

        inst.runOnMainSync {
            view = StoryOverlayView(ctx)
            director = StoryDirector(StoryScenes.all)
            view.director = director
            director.onSceneStarted = { s -> view.showScene(s) }
            director.onBeat = { b -> view.showBeat(b) }
            director.onSceneEnded = { view.hideOverlay() }
            director.attach()

            val wSpec = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            view.measure(wSpec, hSpec)
            view.layout(0, 0, w, h)
        }

        fun saveSettledCapture(name: String) {
            Thread.sleep(280L)
            inst.runOnMainSync {
                val down = MotionEvent.obtain(10L, 10L, MotionEvent.ACTION_DOWN, w * 0.5f, h * 0.80f, 0)
                val up = MotionEvent.obtain(10L, 25L, MotionEvent.ACTION_UP, w * 0.5f, h * 0.80f, 0)
                view.onTouchEvent(down)
                view.onTouchEvent(up)
                down.recycle()
                up.recycle()

                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                view.draw(canvas)
                FileOutputStream(File(outDir, "$name.png")).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                bmp.recycle()
            }
        }

        fun finishCurrentScene() {
            inst.runOnMainSync {
                var safety = 0
                while (director.isPlaying && safety++ < 60) {
                    if (director.currentBeat is StoryBeat.Choose) director.choose(0) else director.advance()
                }
            }
        }

        // 1. Prologue: Shadow + Hero on BG FORGE DARK + choice beat
        inst.runOnMainSync {
            assertTrue(director.startScene("prologue_awakening", force = true))
            assertTrue(view.isShowing)
            repeat(2) { director.advance() }
        }
        saveSettledCapture("scene_prologue")

        inst.runOnMainSync {
            var safety = 0
            while (director.isPlaying && safety++ < 25) {
                if (director.currentBeat is StoryBeat.Choose) {
                    break
                }
                director.advance()
            }
        }
        saveSettledCapture("scene_prologue_choice")

        inst.runOnMainSync {
            if (director.currentBeat is StoryBeat.Choose) director.choose(0)
            while (director.isPlaying) {
                if (director.currentBeat is StoryBeat.Choose) director.choose(0) else director.advance()
            }
        }

        // 2. Ch1 Smelter: Mera + Kakek Smith on BG FORGE
        finishCurrentScene()
        inst.runOnMainSync {
            assertTrue(director.startScene("ch1_smelter", force = true))
            var safety = 0
            while (director.isPlaying && safety++ < 25) {
                val cur = director.currentBeat
                if (cur is StoryBeat.Say && cur.speaker == StorySpeaker.MERA) break
                if (cur is StoryBeat.Choose) director.choose(0) else director.advance()
            }
        }
        saveSettledCapture("scene_ch1_smelter")

        // 3. Ch1 First Sword: Memory dreamscape
        finishCurrentScene()
        inst.runOnMainSync {
            assertTrue(director.startScene("ch1_first_sword", force = true))
            repeat(2) { director.advance() }
        }
        saveSettledCapture("scene_ch1_memory")

        // 4. Ch1 Outro: Multi-cast (Ardan + Barnaby + Hero/Smith) & Choice buttons
        finishCurrentScene()
        inst.runOnMainSync {
            assertTrue(director.startScene("ch1_outro", force = true))
            var safety = 0
            while (director.isPlaying && safety++ < 40) {
                val cur = director.currentBeat
                if (cur is StoryBeat.Say && cur.speaker == StorySpeaker.ARDAN) break
                if (cur is StoryBeat.Choose) director.choose(0) else director.advance()
            }
        }
        saveSettledCapture("scene_ch1_outro_cast")

        inst.runOnMainSync {
            var safety = 0
            while (director.isPlaying && safety++ < 40) {
                if (director.currentBeat is StoryBeat.Choose) break
                director.advance()
            }
        }
        saveSettledCapture("scene_ch1_outro_choice")

        inst.runOnMainSync {
            val fullTextField = view.javaClass.getDeclaredField("fullText").apply { isAccessible = true }
            assertFalse((fullTextField.get(view) as String).contains("{player}"))
        }
    }
}
