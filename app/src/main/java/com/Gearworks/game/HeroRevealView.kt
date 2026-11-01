package com.Gearworks.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.hypot

/** A black veil with a growing circular opening anchored to the rendered hero. */
class HeroRevealView(context: Context) : View(context) {
    private val mask = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private var progress = 0f
    private var centerX = 0.5f
    private var centerY = 0.5f
    private var animator: ValueAnimator? = null

    fun reveal(x: Float, y: Float) {
        centerX = x.coerceIn(0f, 1f)
        centerY = y.coerceIn(0f, 1f)
        post {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1100L
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                    if (progress >= 1f) visibility = GONE
                }
                start()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val x = centerX * width
        val y = centerY * height
        val radius = hypot(maxOf(x, width - x), maxOf(y, height - y)) + 2f
        mask.rewind()
        mask.fillType = Path.FillType.EVEN_ODD
        mask.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        if (progress > 0f) mask.addCircle(x, y, radius * progress, Path.Direction.CW)
        canvas.drawPath(mask, paint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
