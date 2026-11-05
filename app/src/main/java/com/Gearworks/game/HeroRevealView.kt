package com.Gearworks.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.hypot

/**
 * Transisi masuk game: scene loading tempa pedang tetap terlihat, lalu membuka
 * lingkaran dari posisi hero sampai frame game pertama menutupi layar.
 *
 * Sebelumnya layer ini hitam polos, sehingga inisialisasi LibGDX terasa seperti
 * black screen yang lama. Sekarang layer memakai backdrop loading + logo supaya
 * perpindahan dari MainActivity terasa menyambung.
 */
class HeroRevealView(context: Context) : View(context) {
    private val mask = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF140B05.toInt() }
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4D000000 }
    private val backdrop: Bitmap? = decodeSampled(R.drawable.bg_game_entry, sampleSize = 1)
    private val logo: Bitmap? = decodeSampled(R.drawable.logo_gearvorks, sampleSize = 2)
    private val logoRect = RectF()
    private var progress = 0f
    private var centerX = 0.5f
    private var centerY = 0.5f
    private var animator: ValueAnimator? = null

    private fun decodeSampled(resId: Int, sampleSize: Int): Bitmap? = try {
        BitmapFactory.decodeResource(
            context.resources,
            resId,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    } catch (_: Throwable) {
        null
    }

    fun reveal(x: Float, y: Float) {
        centerX = x.coerceIn(0f, 1f)
        centerY = y.coerceIn(0f, 1f)
        post {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 900L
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

        canvas.save()
        canvas.clipPath(mask)
        drawBackdrop(canvas)
        drawLogo(canvas)
        canvas.restore()
    }

    private fun drawBackdrop(canvas: Canvas) {
        val bitmap = backdrop
        if (bitmap == null || bitmap.isRecycled) {
            canvas.drawColor(fallbackPaint.color)
            return
        }
        val scale = maxOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val dx = (width - bitmap.width * scale) * 0.5f
        val dy = (height - bitmap.height * scale) * 0.5f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        canvas.restore()
        canvas.drawColor(scrimPaint.color)
    }

    private fun drawLogo(canvas: Canvas) {
        val bitmap = logo ?: return
        if (bitmap.isRecycled) return
        val targetWidth = width * 0.72f
        val targetHeight = targetWidth * bitmap.height / bitmap.width
        val left = (width - targetWidth) * 0.5f
        val top = height * 0.16f
        logoRect.set(left, top, left + targetWidth, top + targetHeight)
        canvas.drawBitmap(bitmap, null, logoRect, null)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        backdrop?.recycle()
        logo?.recycle()
        super.onDetachedFromWindow()
    }
}
