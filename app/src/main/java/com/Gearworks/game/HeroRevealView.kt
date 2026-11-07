package com.Gearworks.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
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
 * Transisi masuk game sinematik tempa pedang (Zero-Lag & Zero-Halaman Kosong):
 * 1. Layar loading langsung fade-out ke hitam pekat (blackout) saat ditekan.
 * 2. Di dalam kegelapan total, bilah pedang raksasa menebas menembus layar.
 * 3. Efek visual tebasan proper (fx_slash_arc) melengkung membakar kegelapan dengan percikan api.
 * 4. Dari celah retakan tebasan, cahaya ilahi keemasan (fx_light_burst) memancar perlahan dan merekah.
 * 5. Tirai kegelapan terbelah dua dan menjauh, menampilkan gameplay LibGDX secara mulus dan instan tanpa lag.
 */
class HeroRevealView(context: Context) : View(context) {

    var onRevealFinished: (() -> Unit)? = null

    private data class Spark(
        val x: Float,
        val vx: Float,
        val vy: Float,
        val birth: Float,
        val life: Float,
        val width: Float,
        val color: Int
    )

    private val sword: Bitmap? = decodeSampled(R.drawable.sword, sampleSize = 1)
    private val slashArc: Bitmap? = decodeSampled(R.drawable.fx_slash_arc, sampleSize = 1)
    private val lightBurst: Bitmap? = decodeSampled(R.drawable.fx_light_burst, sampleSize = 1)

    // Pre-allocated Paint & Matrix objects (ZERO-ALLOCATION in onDraw untuk performa 60fps tanpa drop frame)
    private val swordPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val arcPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val burstPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val darkCurtainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF060302.toInt() }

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
    private val arcMatrix = Matrix()
    private val burstMatrix = Matrix()
    private val density = resources.displayMetrics.density

    // Titik tebasan retakan busur sabit (crescent arc) membelah kegelapan dari kiri-atas ke kanan-bawah
    private val cutX = floatArrayOf(-0.05f, 0.12f, 0.32f, 0.54f, 0.76f, 0.94f, 1.08f)
    private val cutY = floatArrayOf(0.38f, 0.33f, 0.36f, 0.45f, 0.58f, 0.72f, 0.86f)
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
        val colors = intArrayOf(0xFFFFD27A.toInt(), 0xFFFF8A24.toInt(), 0xFFFFF3C4.toInt(), 0xFFFFFFFF.toInt())
        return List(48) {
            Spark(
                x = 0.02f + random.nextFloat() * 0.96f,
                vx = random.nextFloat() * 0.9f - 0.45f,
                vy = -0.20f - random.nextFloat() * 0.85f,
                birth = 0.18f + random.nextFloat() * 0.14f,
                life = 0.26f + random.nextFloat() * 0.40f,
                width = 1.6f + random.nextFloat() * 2.6f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    fun reveal(x: Float, y: Float) {
        @Suppress("UNUSED_VARIABLE")
        val heroX = x.coerceIn(0f, 1f)
        focusY = y.coerceIn(0.40f, 0.67f)
        val startAnim = {
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1550L // Durasi tebasan yang pas, cepat, dan dramatis
                interpolator = LinearInterpolator()
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        progress = 1f
                        visibility = GONE
                        onRevealFinished?.invoke()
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

        // 1. Tirai Kegelapan (Dark Blackout Curtain)
        // Dimulai dari 100% gelap gulita (tidak ada halaman kosong!), lalu terbelah dua membuka gameplay
        val curtainFadeOut = 1f - smoothstep(0.60f, 0.95f, p)
        val split = smoothstep(0.40f, 0.88f, p)
        val zoom = 1f + 0.03f * smoothstep(0.15f, 0.45f, p)

        // Getaran layar saat pedang menebas (0.18 .. 0.48)
        val shakeAmount = if (p in 0.18f..0.48f) {
            (1f - (p - 0.18f) / 0.30f).coerceIn(0f, 1f) * 10f * density
        } else {
            0f
        }
        val shakeX = sin(p * 95f) * shakeAmount
        val shakeY = cos(p * 77f) * shakeAmount * 0.55f

        // Gambar belahan tirai gelap
        if (curtainFadeOut > 0.005f) {
            canvas.save()
            canvas.translate(shakeX, shakeY)
            val curtainAlpha = (curtainFadeOut * 255f).toInt()
            if (split <= 0.001f) {
                darkCurtainPaint.alpha = curtainAlpha
                canvas.drawRect(0f, 0f, w, h, darkCurtainPaint)
            } else {
                drawDarkHalf(canvas, topPath, -1f, split, zoom, curtainAlpha, w, h)
                drawDarkHalf(canvas, bottomPath, 1f, split, zoom, curtainAlpha, w, h)
            }
            canvas.restore()
        }

        // 2. Aset Tebasan Pedang & Busur Api Proper (fx_slash_arc) (0.15 .. 0.44)
        drawSlashArc(canvas, p, w, h)

        // 3. Bilah Pedang Raksasa Menebas Kegelapan (0.16 .. 0.42)
        drawSword(canvas, p, w, h)

        // 4. Aset Cahaya Ilahi Merekah dari Retakan (fx_light_burst) (0.28 .. 0.85)
        drawEmergingLight(canvas, p, w, h)

        // 5. Garis Retakan Panas Incandescent (0.20 .. 0.70)
        canvas.save()
        canvas.translate(shakeX, shakeY)
        drawCut(canvas, p, w, h)
        canvas.restore()

        // 6. Percikan Api Tempa Melayang (0.18 .. 0.65)
        drawSparks(canvas, p, w, h)

        // 7. Flash Cahaya Hangat saat Tebasan Terbuka (0.32 .. 0.48)
        drawFlash(canvas, p, w, h)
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

    private fun drawDarkHalf(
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
        canvas.translate(direction * 0.12f * w * split, direction * 0.20f * h * split)
        canvas.rotate(direction * 2.8f * split, cx, cy)
        canvas.scale(zoom, zoom, cx, cy)
        canvas.clipPath(path)
        darkCurtainPaint.alpha = alpha
        canvas.drawRect(-w * 0.25f, -h * 0.25f, w * 1.25f, h * 1.25f, darkCurtainPaint)
        canvas.restore()
    }

    /**
     * Menggambar aset busur tebasan api proper (fx_slash_arc) di sepanjang jalur tebasan pedang.
     */
    private fun drawSlashArc(canvas: Canvas, p: Float, w: Float, h: Float) {
        val bitmap = slashArc ?: return
        if (bitmap.isRecycled) return

        val arcProgress = smoothstep(0.15f, 0.44f, p)
        if (arcProgress <= 0.01f || arcProgress >= 0.99f) return

        val alpha = (sin(PI.toFloat() * arcProgress) * 255f).toInt()
        if (alpha <= 5) return

        arcPaint.alpha = alpha
        val targetW = w * 1.50f
        val scale = targetW / bitmap.width
        val cx = w * 0.52f
        val cy = h * 0.54f

        arcMatrix.reset()
        arcMatrix.postTranslate(-bitmap.width * 0.5f, -bitmap.height * 0.5f)
        arcMatrix.postRotate(24f)
        arcMatrix.postScale(scale, scale * (0.90f + 0.30f * arcProgress))
        arcMatrix.postTranslate(cx, cy)

        canvas.drawBitmap(bitmap, arcMatrix, arcPaint)
    }

    /**
     * Menggambar aset cahaya ilahi (fx_light_burst) yang memancar keluar perlahan dari celah tebasan.
     */
    private fun drawEmergingLight(canvas: Canvas, p: Float, w: Float, h: Float) {
        val bitmap = lightBurst ?: return
        if (bitmap.isRecycled) return

        val lightIn = smoothstep(0.24f, 0.52f, p)
        val lightOut = 1f - smoothstep(0.65f, 0.92f, p)
        val intensity = (lightIn * lightOut).coerceIn(0f, 1f)
        if (intensity <= 0.01f) return

        val alpha = (intensity * 255f).toInt()
        val expand = smoothstep(0.30f, 0.85f, p)

        burstPaint.alpha = alpha
        val baseSize = w * (0.90f + expand * 0.90f)
        val scaleX = baseSize / bitmap.width
        val scaleY = (baseSize * (0.55f + expand * 0.45f)) / bitmap.height
        val cx = w * 0.50f
        val cy = cutYAt(0.50f) * h

        burstMatrix.reset()
        burstMatrix.postTranslate(-bitmap.width * 0.5f, -bitmap.height * 0.5f)
        burstMatrix.postRotate(-14f)
        burstMatrix.postScale(scaleX, scaleY)
        burstMatrix.postTranslate(cx, cy)

        canvas.drawBitmap(bitmap, burstMatrix, burstPaint)
    }

    private fun drawCut(canvas: Canvas, p: Float, w: Float, h: Float) {
        val slash = smoothstep(0.15f, 0.42f, p)
        if (slash <= 0f) return
        val alive = 1f - smoothstep(0.42f, 0.72f, p)
        if (alive <= 0f) return

        buildPartialCutPath(slash, w, h)
        val alpha = (alive * 255f).toInt()

        cutPaint.strokeWidth = 28f * density
        cutPaint.color = Color.argb((alpha * 0.22f).toInt(), 255, 95, 0)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 14f * density
        cutPaint.color = Color.argb((alpha * 0.65f).toInt(), 255, 140, 25)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 5f * density
        cutPaint.color = Color.argb(alpha, 255, 225, 120)
        canvas.drawPath(cutPath, cutPaint)

        cutPaint.strokeWidth = 2f * density
        cutPaint.color = Color.argb(alpha, 255, 255, 250)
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
            p < 0.32f -> 0f
            p < 0.38f -> (p - 0.32f) / 0.06f
            p < 0.48f -> 1f - (p - 0.38f) / 0.10f
            else -> 0f
        }
        if (flash <= 0f) return
        flashPaint.color = Color.argb((flash * 0.42f * 255f).toInt(), 255, 244, 210)
        canvas.drawRect(0f, 0f, w, h, flashPaint)
    }

    private fun drawSword(canvas: Canvas, p: Float, w: Float, h: Float) {
        val bitmap = sword ?: return
        if (bitmap.isRecycled) return
        val sweep = smoothstep(0.14f, 0.44f, p)
        if (sweep <= 0f || sweep >= 1f) return

        val alpha = (sin(PI.toFloat() * sweep).coerceAtLeast(0.18f) * 255f).toInt()
        val targetBladeLen = w * 1.55f
        val scale = targetBladeLen / 686.0f

        val hiltU = 140f / bitmap.width.toFloat()
        val hiltV = 520f / bitmap.height.toFloat()

        // 4 lapis motion trail berkecepatan tinggi yang bertumpu pada tangan swordsman (bukan terbang/ngelempar)
        for (i in 3 downTo 0) {
            val trail = i * 0.055f
            val rawFraction = (sweep - trail).coerceIn(0f, 1f)

            // Kurva dinamis combat slash super-smooth: windup tenang -> tebasan hipersonik kilat -> follow-through tegas
            val fraction = when {
                rawFraction <= 0.15f -> 0.08f * (rawFraction / 0.15f) * (rawFraction / 0.15f)
                rawFraction <= 0.75f -> {
                    val sub = (rawFraction - 0.15f) / 0.60f
                    0.08f + 0.80f * (1f - (1f - sub) * (1f - sub) * (1f - sub))
                }
                else -> {
                    val sub = (rawFraction - 0.75f) / 0.25f
                    0.88f + 0.12f * kotlin.math.sqrt(sub.toDouble()).toFloat()
                }
            }

            // Posisi hilt (pegangan tangan swordsman): bertumpu kokoh di kiri bawah (lunge stabil)
            val hx = w * (0.05f + 0.12f * fraction)
            val hy = h * (0.80f - 0.08f * fraction)

            // Rotasi ayunan tebasan autentik dari sudut siap tebas (-86°) menyapu turun ke follow-through (+24°)
            val swingAngle = -86f + 110f * fraction
            val rotDeg = swingAngle + 45.6f

            val layerAlpha = when (i) {
                0 -> alpha
                1 -> (alpha * 0.55f).toInt()
                2 -> (alpha * 0.30f).toInt()
                else -> (alpha * 0.14f).toInt()
            }
            if (layerAlpha <= 0) continue

            swordPaint.alpha = layerAlpha
            canvas.save()
            canvas.translate(hx, hy)
            canvas.rotate(rotDeg)
            canvas.scale(scale, scale)
            canvas.translate(-bitmap.width * hiltU, -bitmap.height * hiltV)
            canvas.drawBitmap(bitmap, 0f, 0f, swordPaint)
            canvas.restore()
        }
    }

    private fun drawSparks(canvas: Canvas, p: Float, w: Float, h: Float) {
        for (spark in sparks) {
            val age = p - spark.birth
            if (age <= 0f || age >= spark.life) continue
            val life = age / spark.life
            val x = (spark.x + spark.vx * age * 1.8f) * w
            val y = (cutYAt(spark.x) + spark.vy * age * 1.8f + 0.95f * age * age) * h
            val dx = spark.vx * w * 0.032f
            val dy = spark.vy * h * 0.032f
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
        sword?.recycle()
        slashArc?.recycle()
        lightBurst?.recycle()
        super.onDetachedFromWindow()
    }
}
