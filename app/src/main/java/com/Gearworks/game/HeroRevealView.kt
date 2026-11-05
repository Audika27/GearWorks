package com.Gearworks.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Transisi masuk game bergaya tempa pedang.
 *
 * Scene loading terakhir dibekukan sebagai snapshot, lalu:
 * 1. kamera menarik napas (zoom halus + kilau),
 * 2. pedang raksasa menebas layar dari kiri ke kanan,
 * 3. dua belahan scene bergeser dan berputar menjauh,
 * 4. percikan api menutup jahitan tebasan sebelum game terlihat penuh.
 *
 * Kalau snapshot tidak tersedia (mis. GameActivity dibuka langsung), view memakai
 * backdrop loading statis sebagai fallback.
 */
class HeroRevealView(context: Context) : View(context) {
    private data class Spark(
        val x: Float,
        val vx: Float,
        val vy: Float,
        val birth: Float,
        val life: Float,
        val width: Float,
        val color: Int
    )

    private val snapshot: Bitmap? = StartupTransition.take()
    private val fallbackBackdrop: Bitmap? = if (snapshot == null) {
        decodeSampled(R.drawable.bg_game_entry, sampleSize = 1)
    } else {
        null
    }
    private val logo: Bitmap? = if (snapshot == null) {
        decodeSampled(R.drawable.logo_gearvorks, sampleSize = 2)
    } else {
        null
    }
    private val sword: Bitmap? = decodeSampled(R.drawable.sword, sampleSize = 1)

    private val scenePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val logoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val swordPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF140B05.toInt() }
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topPath = Path()
    private val bottomPath = Path()
    private val cutPath = Path()
    private val logoRect = RectF()
    private val density = resources.displayMetrics.density

    // Titik tebasan sengaja tidak lurus supaya terasa seperti retakan logam.
    private val cutX = floatArrayOf(-0.08f, 0.10f, 0.24f, 0.40f, 0.56f, 0.72f, 0.88f, 1.08f)
    private val cutY = floatArrayOf(0.70f, 0.66f, 0.69f, 0.60f, 0.63f, 0.53f, 0.56f, 0.47f)
    private val sparks = createSparks()

    private var progress = 0f
    private var focusY = 0.58f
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

    private fun createSparks(): List<Spark> {
        val random = Random(2026)
        val colors = intArrayOf(0xFFFFD27A.toInt(), 0xFFFF8A24.toInt(), 0xFFFFF3C4.toInt())
        return List(46) {
            Spark(
                x = 0.02f + random.nextFloat() * 0.96f,
                vx = random.nextFloat() * 0.9f - 0.45f,
                vy = -0.18f - random.nextFloat() * 0.75f,
                birth = 0.27f + random.nextFloat() * 0.11f,
                life = 0.24f + random.nextFloat() * 0.38f,
                width = 1.4f + random.nextFloat() * 2.4f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    /** x/y adalah posisi hero dari LibGDX; tebasan digeser agar melewati area hero. */
    fun reveal(x: Float, y: Float) {
        @Suppress("UNUSED_VARIABLE")
        val heroX = x.coerceIn(0f, 1f)
        focusY = y.coerceIn(0.40f, 0.67f)
        val startAnim = {
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1150L
                interpolator = LinearInterpolator()
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        progress = 1f
                        visibility = GONE
                    }
                })
                start()
            }
        }
        if (isAttachedToWindow) {
            startAnim()
        } else {
            post { startAnim() }
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        buildPaths(w, h)

        val p = progress.coerceIn(0f, 1f)
        val zoom = 1f + 0.035f * smoothstep(0f, 0.30f, p)
        val split = smoothstep(0.34f, 0.72f, p)
        val fade = 1f - smoothstep(0.60f, 0.98f, p)
        val sceneAlpha = (fade * 255f).toInt()

        val shakeAmount = if (p in 0.28f..0.55f) {
            (1f - (p - 0.28f) / 0.27f).coerceIn(0f, 1f) * 10f * density
        } else {
            0f
        }
        val shakeX = sin(p * 95f) * shakeAmount
        val shakeY = cos(p * 77f) * shakeAmount * 0.55f

        canvas.save()
        canvas.translate(shakeX, shakeY)
        drawHalf(canvas, topPath, -1f, split, zoom, sceneAlpha, w, h)
        drawHalf(canvas, bottomPath, 1f, split, zoom, sceneAlpha, w, h)
        drawCut(canvas, p, w, h)
        canvas.restore()

        drawFlash(canvas, p, w, h)
        drawSword(canvas, p, w, h)
        drawSparks(canvas, p, w, h)
    }

    private fun buildPaths(w: Float, h: Float) {
        val xs = FloatArray(cutX.size) { cutX[it] * w }
        val ys = FloatArray(cutX.size) { cutYAt(cutX[it]) * h }

        cutPath.reset()
        cutPath.moveTo(xs[0], ys[0])
        for (i in 1..xs.lastIndex) cutPath.lineTo(xs[i], ys[i])

        topPath.reset()
        topPath.moveTo(0f, 0f)
        topPath.lineTo(w, 0f)
        topPath.lineTo(xs.last(), ys.last())
        for (i in xs.lastIndex - 1 downTo 0) topPath.lineTo(xs[i], ys[i])
        topPath.close()

        bottomPath.reset()
        bottomPath.moveTo(0f, h)
        bottomPath.lineTo(w, h)
        bottomPath.lineTo(xs.last(), ys.last())
        for (i in xs.lastIndex - 1 downTo 0) bottomPath.lineTo(xs[i], ys[i])
        bottomPath.close()
    }

    private fun drawHalf(
        canvas: Canvas,
        path: Path,
        direction: Float,
        split: Float,
        zoom: Float,
        alpha: Int,
        w: Float,
        h: Float
    ) {
        if (alpha <= 0) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        canvas.save()
        canvas.translate(direction * 0.10f * w * split, direction * 0.14f * h * split)
        canvas.rotate(direction * 2.4f * split, cx, cy)
        canvas.scale(zoom, zoom, cx, cy)
        canvas.clipPath(path)
        drawScene(canvas, alpha, w, h)
        canvas.restore()
    }

    private fun drawScene(canvas: Canvas, alpha: Int, w: Float, h: Float) {
        val bitmap = snapshot?.takeIf { !it.isRecycled } ?: fallbackBackdrop?.takeIf { !it.isRecycled }
        if (bitmap == null) {
            fallbackPaint.alpha = alpha
            canvas.drawRect(0f, 0f, w, h, fallbackPaint)
            return
        }

        scenePaint.alpha = alpha
        val scale = maxOf(w / bitmap.width, h / bitmap.height)
        val dx = (w - bitmap.width * scale) * 0.5f
        val dy = (h - bitmap.height * scale) * 0.5f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.drawBitmap(bitmap, 0f, 0f, scenePaint)
        canvas.restore()

        if (snapshot == null) {
            scrimPaint.color = Color.argb((0x55 * alpha / 255), 0, 0, 0)
            canvas.drawRect(0f, 0f, w, h, scrimPaint)
            drawLogo(canvas, alpha, w, h)
        }
    }

    private fun drawLogo(canvas: Canvas, alpha: Int, w: Float, h: Float) {
        val bitmap = logo ?: return
        if (bitmap.isRecycled) return
        val targetWidth = w * 0.72f
        val targetHeight = targetWidth * bitmap.height / bitmap.width
        val left = (w - targetWidth) * 0.5f
        val top = h * 0.16f
        logoRect.set(left, top, left + targetWidth, top + targetHeight)
        logoPaint.alpha = alpha
        canvas.drawBitmap(bitmap, null, logoRect, logoPaint)
    }

    private fun drawCut(canvas: Canvas, p: Float, w: Float, h: Float) {
        val slash = smoothstep(0.06f, 0.34f, p)
        if (slash <= 0f) return
        val alive = 1f - smoothstep(0.36f, 0.62f, p)
        if (alive <= 0f) return

        buildPartialCutPath(slash, w, h)
        val alpha = (alive * 255f).toInt()

        cutPaint.strokeWidth = 34f * density
        cutPaint.color = Color.argb((alpha * 0.18f).toInt(), 255, 94, 0)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 18f * density
        cutPaint.color = Color.argb((alpha * 0.58f).toInt(), 255, 126, 18)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 7f * density
        cutPaint.color = Color.argb(alpha, 255, 212, 104)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 2f * density
        cutPaint.color = Color.argb(alpha, 255, 252, 232)
        canvas.drawPath(cutPath, cutPaint)
    }

    private fun buildPartialCutPath(fraction: Float, w: Float, h: Float) {
        val firstX = cutX.first()
        val lastX = cutX.last()
        val targetX = firstX + (lastX - firstX) * fraction.coerceIn(0f, 1f)
        val xs = FloatArray(cutX.size) { cutX[it] * w }
        val ys = FloatArray(cutX.size) { cutYAt(cutX[it]) * h }

        cutPath.reset()
        cutPath.moveTo(xs[0], ys[0])
        if (targetX <= xs[0]) return
        var i = 0
        while (i < xs.lastIndex) {
            if (targetX >= xs[i + 1]) {
                cutPath.lineTo(xs[i + 1], ys[i + 1])
            } else {
                val t = ((targetX - xs[i]) / (xs[i + 1] - xs[i])).coerceIn(0f, 1f)
                cutPath.lineTo(xs[i] + (xs[i + 1] - xs[i]) * t, ys[i] + (ys[i + 1] - ys[i]) * t)
                return
            }
            i++
        }
    }

    private fun drawFlash(canvas: Canvas, p: Float, w: Float, h: Float) {
        val flash = when {
            p < 0.24f -> 0f
            p < 0.31f -> (p - 0.24f) / 0.07f
            p < 0.44f -> 1f - (p - 0.31f) / 0.13f
            else -> 0f
        }
        if (flash <= 0f) return
        flashPaint.color = Color.argb((flash * 0.45f * 255f).toInt(), 255, 241, 205)
        canvas.drawRect(0f, 0f, w, h, flashPaint)
    }

    private fun drawSword(canvas: Canvas, p: Float, w: Float, h: Float) {
        val bitmap = sword ?: return
        if (bitmap.isRecycled) return
        val sweep = smoothstep(0.08f, 0.34f, p)
        if (sweep <= 0f || sweep >= 1f) return

        val alpha = (sin(PI.toFloat() * sweep).coerceAtLeast(0.14f) * 235f).toInt()
        val scale = (w * 0.58f) / bitmap.width
        val tipU = 0.965f
        val tipV = 0.045f

        // Tiga lapis: dua ghost trail di belakang + bilah utama.
        for (i in 2 downTo 0) {
            val trail = i * 0.035f
            val fraction = (sweep - trail).coerceIn(0f, 1f)
            val tip = pointAt(fraction, w, h)
            val ahead = pointAt((fraction + 0.015f).coerceAtMost(1f), w, h)
            val angle = Math.toDegrees(
                atan2(
                    (ahead.second - tip.second).toDouble(),
                    (ahead.first - tip.first).toDouble()
                )
            ).toFloat()
            val layerAlpha = when (i) {
                0 -> alpha
                1 -> (alpha * 0.20f).toInt()
                else -> (alpha * 0.09f).toInt()
            }
            if (layerAlpha <= 0) continue

            swordPaint.alpha = layerAlpha
            canvas.save()
            canvas.translate(tip.first, tip.second)
            // Sprite pedang menghadap kanan-atas sekitar -45.5 derajat.
            canvas.rotate(angle + 45.5f)
            canvas.scale(scale, scale)
            canvas.translate(-bitmap.width * tipU, -bitmap.height * tipV)
            canvas.drawBitmap(bitmap, 0f, 0f, swordPaint)
            canvas.restore()
        }
    }

    private fun drawSparks(canvas: Canvas, p: Float, w: Float, h: Float) {
        for (spark in sparks) {
            val age = p - spark.birth
            if (age <= 0f || age >= spark.life) continue
            val life = age / spark.life
            val x = (spark.x + spark.vx * age * 1.7f) * w
            val y = (cutYAt(spark.x) + spark.vy * age * 1.7f + 0.9f * age * age) * h
            val dx = spark.vx * w * 0.030f
            val dy = spark.vy * h * 0.030f
            val alpha = ((1f - life) * 0.95f * 255f).toInt()
            sparkPaint.strokeWidth = spark.width * density
            sparkPaint.color = Color.argb(
                alpha,
                Color.red(spark.color),
                Color.green(spark.color),
                Color.blue(spark.color)
            )
            canvas.drawLine(x, y, x - dx, y - dy, sparkPaint)
        }
    }

    private fun pointAt(fraction: Float, w: Float, h: Float): Pair<Float, Float> {
        val firstX = cutX.first()
        val lastX = cutX.last()
        val xNorm = firstX + (lastX - firstX) * fraction.coerceIn(0f, 1f)
        return (xNorm * w) to (cutYAt(xNorm) * h)
    }

    private fun cutYAt(x: Float): Float {
        val offset = focusY - 0.58f
        var i = 0
        while (i < cutX.lastIndex - 1 && x > cutX[i + 1]) i++
        val base = if (x <= cutX[0]) {
            cutY[0]
        } else if (x >= cutX.last()) {
            cutY.last()
        } else {
            val t = ((x - cutX[i]) / (cutX[i + 1] - cutX[i])).coerceIn(0f, 1f)
            cutY[i] + (cutY[i + 1] - cutY[i]) * t
        }
        return (base + offset).coerceIn(0.03f, 0.97f)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        snapshot?.recycle()
        fallbackBackdrop?.recycle()
        logo?.recycle()
        sword?.recycle()
        super.onDetachedFromWindow()
    }
}
