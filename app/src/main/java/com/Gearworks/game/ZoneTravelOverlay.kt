package com.Gearworks.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Hero-focused iris and golden teleport trail; the island motion itself remains in LibGDX. */
class ZoneTravelOverlay(context: Context) : View(context) {
    var game: GearWorksGame? = null
    var phase = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mask = Path()
    override fun onDraw(canvas: Canvas) {
        val scene = game ?: return
        if (phase <= 0f || phase >= 1f) return
        val x = scene.heroRevealX.coerceIn(0f, 1f) * width
        val y = scene.heroRevealY.coerceIn(0f, 1f) * height
        val maxRadius = hypot(maxOf(x, width - x), maxOf(y, height - y))
        val minRadius = minOf(width, height) * 0.14f
        val radius = minRadius + (maxRadius - minRadius) * ZoneTravelMotion.opening(phase)
        mask.rewind()
        mask.fillType = Path.FillType.EVEN_ODD
        mask.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        mask.addCircle(x, y, radius, Path.Direction.CW)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(238, 10, 13, 16)
        canvas.drawPath(mask, paint)
        val glow = sin(Math.PI.toFloat() * phase).coerceIn(0f, 1f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * resources.displayMetrics.density
        paint.color = Color.argb((210 * glow).toInt(), 255, 208, 90)
        canvas.drawCircle(x, y, minRadius * (0.85f + 0.12f * sin(phase * 20f)), paint)
        paint.style = Paint.Style.FILL
        for (i in 0 until 18) {
            val angle = phase * 14f + i * 2.39996f
            val distance = minRadius * (0.3f + (i % 7) * 0.13f)
            val px = x + cos(angle) * distance
            val py = y + sin(angle) * distance * 0.55f + (1f - phase) * minRadius * 0.25f
            paint.color = Color.argb((190f * glow).toInt(), 255, 210 + i % 3 * 12, 90)
            canvas.drawCircle(px, py, (0.75f + (i % 3) * 0.35f) * resources.displayMetrics.density, paint)
        }
    }
}
