package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF

/** One layout and tint policy for the navigation on Home, Zone and full-screen Hero. */
class GameNavigationRenderer(private val context: Context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = false }
    private val bounds = RectF()
    private val activeTint = PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
    private val idleTint = PorterDuffColorFilter(Color.rgb(184, 184, 184), PorterDuff.Mode.SRC_IN)
    private fun loadMask(path: String): Bitmap? = try {
        val bitmap = context.assets.open("game/object/OTHER/MENU/$path").use { BitmapFactory.decodeStream(it) }
        bitmap?.let {
            val pixels = IntArray(it.width * it.height)
            it.getPixels(pixels, 0, it.width, 0, 0, it.width, it.height)
            // Preserve the helmet's eye openings and each icon's internal details when tinted.
            for (i in pixels.indices) {
                val color = pixels[i]
                if (maxOf(Color.red(color), Color.green(color), Color.blue(color)) < 65) pixels[i] = Color.TRANSPARENT
            }
            Bitmap.createBitmap(pixels, it.width, it.height, Bitmap.Config.ARGB_8888)
        }
    } catch (_: Exception) { null }
    private val icons = arrayOf(loadMask("Home icon.png"), loadMask("Hero icon.png"), loadMask("Zone icon.png"))
    private val labels = arrayOf(loadMask("HOME label.png"), loadMask("HERO label.png"), loadMask("ZONE label.png"))

    fun draw(canvas: Canvas, activeIndex: Int, register: (Int, RectF) -> Unit) {
        paint.colorFilter = null
        paint.color = Color.rgb(73, 53, 45)
        canvas.drawRect(0f, 2830f, 1354f, 3014f, paint)
        paint.color = Color.rgb(34, 30, 28)
        canvas.drawRect(29f, 2859f, 1332f, 2991f, paint)
        for (index in 0..2) {
            val x = 45f + 431f * index
            val y = 2870f
            paint.colorFilter = null
            if (index == activeIndex) {
                paint.color = Color.rgb(245, 194, 99)
                bounds.set(x, y, x + 415f, y + 108f)
                canvas.drawRoundRect(bounds, 5f, 5f, paint)
                paint.color = Color.rgb(224, 157, 57)
                bounds.set(x + 5f, y + 5f, x + 410f, y + 103f)
                canvas.drawRoundRect(bounds, 3f, 3f, paint)
            }
            if (index > 0) {
                paint.color = Color.rgb(73, 53, 45)
                canvas.drawRect(x - 8f, y + 10f, x - 5f, y + 98f, paint)
            }
            paint.colorFilter = if (index == activeIndex) activeTint else idleTint
            icons[index]?.let { icon -> drawFit(canvas, icon, x + 207.5f, y + 9f, 62f, 60f) }
            labels[index]?.let { label -> drawFit(canvas, label, x + 207.5f, y + 81f, 110f, 23f) }
            register(index, RectF(x, 2850f, x + 415f, 3014f))
        }
        paint.colorFilter = null
    }

    private fun drawFit(canvas: Canvas, bitmap: Bitmap, cx: Float, top: Float, width: Float, height: Float) {
        val scale = minOf(width / bitmap.width, height / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        bounds.set(cx - w / 2f, top, cx + w / 2f, top + h)
        canvas.drawBitmap(bitmap, null, bounds, paint)
    }
}
