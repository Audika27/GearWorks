
package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.min

class LoadingScreenView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // Memuat gambar dari folder assets.
    private fun loadBitmap(path: String): Bitmap {
        val bitmap = context.assets.open(path).use {
            BitmapFactory.decodeStream(it)
        }

        return bitmap
            ?: throw IllegalStateException("Gagal memuat aset: $path")
    }

    // Background dan logo GearWorks.
    private val backgroundBitmap = loadBitmap(
        "game/object/OTHER/BG/BG GRASS.png"
    )

    private val logoBitmap = loadBitmap(
        "game/object/OTHER/LOGO/LOGO GEARWORKS.png"
    )

    // Font pixel khusus untuk tulisan loading.
    private val loadingFont = Typeface.createFromAsset(
        context.assets,
        "game/object/OTHER/FONT/04B_03B_.TTF"
    )

    // Paint untuk gambar.
    private val bitmapPaint = Paint()

    // Background hitam transparan di belakang tulisan.
    private val loadingBackgroundPaint = Paint(
        Paint.ANTI_ALIAS_FLAG
    ).apply {
        color = Color.argb(210, 0, 0, 0)
        style = Paint.Style.FILL
    }

    // Garis tipis untuk memperjelas bentuk background.
    private val loadingBorderPaint = Paint(
        Paint.ANTI_ALIAS_FLAG
    ).apply {
        color = Color.rgb(255, 233, 189)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    // Tulisan loading memakai font pixel.
    private val textPaint = Paint().apply {
        color = Color.rgb(255, 233, 189)
        textAlign = Paint.Align.CENTER
        typeface = loadingFont
        setShadowLayer(3f, 0f, 2f, Color.BLACK)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Background memenuhi layar.
        drawBackground(canvas)

        // 2. Logo berada di bagian atas.
        drawLogo(canvas)

        // 3. Tulisan loading berada di tengah layar.
        drawLoadingText(canvas)
    }

    private fun drawBackground(canvas: Canvas) {
        val scale = max(
            width.toFloat() / backgroundBitmap.width,
            height.toFloat() / backgroundBitmap.height
        )

        val drawWidth = backgroundBitmap.width * scale
        val drawHeight = backgroundBitmap.height * scale

        val left = (width - drawWidth) / 2f
        val top = (height - drawHeight) / 2f

        canvas.drawBitmap(
            backgroundBitmap,
            null,
            RectF(
                left,
                top,
                left + drawWidth,
                top + drawHeight
            ),
            bitmapPaint
        )
    }

    private fun drawLogo(canvas: Canvas) {
        val maxWidth = width * 0.78f
        val maxHeight = height * 0.22f

        val scale = min(
            maxWidth / logoBitmap.width,
            maxHeight / logoBitmap.height
        )

        val drawWidth = logoBitmap.width * scale
        val drawHeight = logoBitmap.height * scale

        val left = (width - drawWidth) / 2f
        val top = height * 0.08f

        canvas.drawBitmap(
            logoBitmap,
            null,
            RectF(
                left,
                top,
                left + drawWidth,
                top + drawHeight
            ),
            bitmapPaint
        )
    }

    private fun drawLoadingText(canvas: Canvas) {
        val loadingText = "LOADING..."

        // Ukuran teks menyesuaikan layar.
        textPaint.textSize = min(width * 0.045f, 48f)

        val centerX = width / 2f
        val fontMetrics = textPaint.fontMetrics

        // Posisi teks tepat di tengah secara vertikal.
        val baseline = height / 2f -
                (fontMetrics.ascent + fontMetrics.descent) / 2f

        // Menghitung ukuran background berdasarkan teks.
        val paddingX = textPaint.textSize * 0.65f
        val paddingY = textPaint.textSize * 0.45f

        val textWidth = textPaint.measureText(loadingText)

        val backgroundRect = RectF(
            centerX - textWidth / 2f - paddingX,
            baseline + fontMetrics.ascent - paddingY,
            centerX + textWidth / 2f + paddingX,
            baseline + fontMetrics.descent + paddingY
        )

        val cornerRadius = textPaint.textSize * 0.2f

        // Background hitam transparan.
        canvas.drawRoundRect(
            backgroundRect,
            cornerRadius,
            cornerRadius,
            loadingBackgroundPaint
        )

        // Garis pinggir warna krem.
        canvas.drawRoundRect(
            backgroundRect,
            cornerRadius,
            cornerRadius,
            loadingBorderPaint
        )

        // Teks loading digambar paling akhir.
        canvas.drawText(
            loadingText,
            centerX,
            baseline,
            textPaint
        )
    }
}
